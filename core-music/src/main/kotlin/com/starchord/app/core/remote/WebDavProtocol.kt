package com.starchord.app.core.remote

import com.starchord.app.core.model.RemoteServerConfig
import com.starchord.app.core.model.Track
import com.starchord.app.core.model.TrackSourceType
import com.starchord.app.core.text.MojibakeRepair
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.URI
import java.net.URLDecoder
import java.util.Base64
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

data class WebDavEntry(
    val href: String,
    val absoluteUrl: String,
    val name: String,
    val isDirectory: Boolean,
    val contentType: String?,
    val contentLength: Long
)

data class WebDavDirectoryListing(
    val subdirectories: List<WebDavEntry>,
    val tracks: List<Track>
)

/**
 * Pure Kotlin/JVM WebDAV PROPFIND multistatus parser supporting Alist/OpenList,
 * Caddy, Rclone, Nginx WebDAV, Synology/QNAP/fnOS NAS.
 */
object WebDavProtocol {

    private val audioExtensions = setOf("flac", "wav", "mp3", "m4a", "aac", "ogg", "opus")
    private val coverFileNames = setOf("cover.jpg", "cover.jpeg", "cover.png", "folder.jpg", "folder.png", "front.jpg", "front.png", "album.jpg")

    fun buildBasicAuthHeader(username: String, password: String): String? {
        if (username.isBlank() && password.isBlank()) return null
        val raw = "$username:$password".toByteArray(Charsets.UTF_8)
        return "Basic " + Base64.getEncoder().encodeToString(raw)
    }

    fun buildDirectoryUrl(server: RemoteServerConfig, relativeOrPath: String = server.rootPath): String {
        val base = SubsonicProtocol.normalizeBaseUrl(server.baseUrl).trimEnd('/')
        val trimmed = relativeOrPath.trim()
        if (trimmed.isEmpty() || trimmed == "/") return "$base/"
        val encodedPath = trimmed.split('/')
            .filter { it.isNotEmpty() }
            .joinToString("/") { encodePathSegment(it) }
        return "$base/$encodedPath/"
    }

    private fun encodePathSegment(segment: String): String {
        val sb = StringBuilder(segment.length)
        var i = 0
        while (i < segment.length) {
            val ch = segment[i]
            // Preserve existing percent-encoding (%XX)
            if (ch == '%' && i + 2 < segment.length &&
                segment[i + 1].isHexDigit() && segment[i + 2].isHexDigit()
            ) {
                sb.append(segment, i, i + 3)
                i += 3
                continue
            }
            if (isUnreservedOrSubDelim(ch)) {
                sb.append(ch)
            } else {
                val bytes = ch.toString().toByteArray(Charsets.UTF_8)
                for (b in bytes) {
                    sb.append('%')
                    sb.append(String.format(Locale.US, "%02X", b.toInt() and 0xFF))
                }
            }
            i++
        }
        return sb.toString()
    }

    private fun Char.isHexDigit(): Boolean =
        this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    private fun isUnreservedOrSubDelim(c: Char): Boolean =
        c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' ||
            c == '-' || c == '.' || c == '_' || c == '~' ||
            c == '!' || c == '$' || c == '&' || c == '\'' ||
            c == '(' || c == ')' || c == '*' || c == '+' ||
            c == ',' || c == ';' || c == '=' || c == ':' || c == '@'

    fun parsePropfindXml(
        xmlContent: String,
        requestedDirUrl: String,
        server: RemoteServerConfig
    ): WebDavDirectoryListing {
        if (xmlContent.isBlank()) return WebDavDirectoryListing(emptyList(), emptyList())

        val requestedUri = runCatching { URI(requestedDirUrl) }.getOrNull() ?: return WebDavDirectoryListing(emptyList(), emptyList())
        val requestedNormPath = normalizePath(requestedUri.rawPath ?: "/")

        val doc = runCatching {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                try {
                    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                } catch (_: Throwable) {
                    // Ignore if XML parser implementation does not support this feature
                }
            }
            factory.newDocumentBuilder().parse(InputSource(StringReader(xmlContent.removePrefix("\uFEFF"))))
        }.getOrNull() ?: return WebDavDirectoryListing(emptyList(), emptyList())

        val responseNodes = doc.getElementsByTagNameNS("*", "response")
        val entries = mutableListOf<WebDavEntry>()

        for (i in 0 until responseNodes.length) {
            val respEl = responseNodes.item(i) as? Element ?: continue
            val hrefRaw = firstChildTextNS(respEl, "href")?.trim().orEmpty()
            if (hrefRaw.isEmpty()) continue

            val resolvedUri = runCatching { requestedUri.resolve(hrefRaw) }.getOrNull() ?: continue
            val entryNormPath = normalizePath(resolvedUri.rawPath ?: "/")

            // Skip the queried directory itself
            if (entryNormPath == requestedNormPath) continue

            val isCollection = hasElementNS(respEl, "collection")
            val contentType = firstChildTextNS(respEl, "getcontenttype")?.trim()?.takeIf { it.isNotEmpty() }
            val contentLength = firstChildTextNS(respEl, "getcontentlength")?.trim()?.toLongOrNull() ?: 0L
            val displayName = firstChildTextNS(respEl, "displayname")?.trim()?.takeIf { it.isNotEmpty() }
                ?: decodeLastSegment(entryNormPath)

            entries += WebDavEntry(
                href = hrefRaw,
                absoluteUrl = resolvedUri.toASCIIString(),
                name = displayName,
                isDirectory = isCollection || hrefRaw.endsWith("/"),
                contentType = contentType,
                contentLength = contentLength
            )
        }

        val dirs = entries.filter { it.isDirectory }
        val files = entries.filterNot { it.isDirectory }

        val folderCoverUrl = files.firstOrNull {
            it.name.lowercase(Locale.ROOT) in coverFileNames
        }?.absoluteUrl

        val lrcByBaseName = files
            .filter { it.name.lowercase(Locale.ROOT).endsWith(".lrc") }
            .associate { it.name.substringBeforeLast('.').lowercase(Locale.ROOT) to it.absoluteUrl }

        val folderLabel = decodeLastSegment(requestedNormPath).ifBlank { server.name }

        val tracks = files.mapNotNull { file ->
            val ext = file.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in audioExtensions) return@mapNotNull null

            val baseName = file.name.substringBeforeLast('.')
            val (artist, title) = splitArtistTitle(baseName)
            val lrcUrl = lrcByBaseName[baseName.lowercase(Locale.ROOT)]

            Track(
                id = "dav_${server.id}_${Track.shortHash(file.absoluteUrl)}",
                title = MojibakeRepair.fixGbkMojibake(title),
                artist = MojibakeRepair.fixGbkMojibake(artist),
                album = MojibakeRepair.fixGbkMojibake(folderLabel),
                uri = file.absoluteUrl,
                durationMs = 0L,
                artworkUri = folderCoverUrl,
                sourceType = TrackSourceType.WEBDAV,
                mimeType = file.contentType,
                fileSuffix = ext,
                folderName = folderLabel,
                sidecarLyricUri = lrcUrl,
                remoteServerId = server.id
            )
        }

        return WebDavDirectoryListing(subdirectories = dirs, tracks = tracks)
    }

    private fun splitArtistTitle(baseName: String): Pair<String, String> {
        val cleaned = baseName.replace(Regex("^\\d{1,3}\\s*[-._]\\s*"), "").trim()
        val dashIdx = cleaned.indexOf(" - ")
        return if (dashIdx > 0) {
            val artist = cleaned.substring(0, dashIdx).trim().ifEmpty { "未知艺术家" }
            val title = cleaned.substring(dashIdx + 3).trim().ifEmpty { cleaned }
            artist to title
        } else {
            "未知艺术家" to cleaned.ifEmpty { baseName }
        }
    }

    private fun normalizePath(path: String): String {
        val decoded = runCatching { URLDecoder.decode(path, "UTF-8") }.getOrDefault(path)
        return "/" + decoded.trim('/')
    }

    private fun decodeLastSegment(normPath: String): String {
        val trimmed = normPath.trim('/')
        if (trimmed.isEmpty()) return ""
        val seg = trimmed.substringAfterLast('/')
        return runCatching { URLDecoder.decode(seg, "UTF-8") }.getOrDefault(seg)
    }

    private fun firstChildTextNS(parent: Element, localName: String): String? {
        val list = parent.getElementsByTagNameNS("*", localName)
        if (list.length == 0) return null
        return list.item(0)?.textContent
    }

    private fun hasElementNS(parent: Element, localName: String): Boolean {
        return parent.getElementsByTagNameNS("*", localName).length > 0
    }
}
