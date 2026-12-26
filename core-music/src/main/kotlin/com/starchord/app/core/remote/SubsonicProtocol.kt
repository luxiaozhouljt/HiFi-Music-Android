package com.starchord.app.core.remote

import com.starchord.app.core.lyrics.LrcParser
import com.starchord.app.core.model.CellularBitratePolicy
import com.starchord.app.core.model.LyricLine
import com.starchord.app.core.model.ParsedLyrics
import com.starchord.app.core.model.RemoteServerConfig
import com.starchord.app.core.model.Track
import com.starchord.app.core.model.TrackSourceType
import com.starchord.app.core.text.MojibakeRepair
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

data class SubsonicPingResult(
    val ok: Boolean,
    val serverType: String = "",
    val serverVersion: String = "",
    val openSubsonic: Boolean = false,
    val errorMessage: String? = null
)

data class SubsonicScanStatus(
    val scanning: Boolean,
    val count: Int,
    val folderCount: Int = 0,
    val lastScan: String = ""
) {
    /** Compact catalog version fingerprint that changes whenever songs are added, removed, or re-tagged. */
    val catalogVersionKey: String get() = "$count|$folderCount|$lastScan"
}

data class SubsonicAlbumHeader(
    val id: String,
    val name: String,
    val artist: String,
    val songCount: Int,
    val coverArtId: String?,
    val year: Int
)

/**
 * Pure Kotlin/JVM implementation of OpenSubsonic / Subsonic REST API v1.16.1
 * compatible with Navidrome, Gonic, Subsonic, and Airsonic servers.
 */
object SubsonicProtocol {

    private const val API_VERSION = "1.16.1"
    private const val CLIENT_NAME = "StarChord"
    const val FOREGROUND_POLL_IDLE_MS = 180_000L
    const val FOREGROUND_POLL_SCANNING_MS = 10_000L
    const val FOREGROUND_POLL_MAX_BACKOFF_MS = 600_000L
    private val secureRandom = SecureRandom()

    /**
     * Adaptive foreground poll cadence for Navidrome `getScanStatus.view`:
     * - While Navidrome is actively scanning new files, poll every 10s to pick up completion quickly.
     * - Otherwise idle at 3 minutes, backing off exponentially (6m -> 10m) on consecutive probe failures.
     */
    fun nextForegroundPollDelayMs(anyScanning: Boolean, consecutiveFailures: Int): Long {
        if (anyScanning) return FOREGROUND_POLL_SCANNING_MS
        if (consecutiveFailures <= 0) return FOREGROUND_POLL_IDLE_MS
        val shift = (consecutiveFailures - 1).coerceIn(0, 4)
        val backedOff = FOREGROUND_POLL_IDLE_MS * (2L shl shift)
        return backedOff.coerceAtMost(FOREGROUND_POLL_MAX_BACKOFF_MS)
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.isEmpty() -> ""
            else -> "http://$trimmed"
        }
    }

    fun generateSalt(length: Int = 12): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        return buildString(length) {
            repeat(length) {
                append(chars[secureRandom.nextInt(chars.length)])
            }
        }
    }

    fun md5Hex(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun buildEndpointUrl(
        server: RemoteServerConfig,
        endpoint: String,
        extraParams: Map<String, String> = emptyMap(),
        saltOverride: String? = null
    ): String {
        val base = normalizeBaseUrl(server.baseUrl)
        val salt = saltOverride ?: generateSalt()
        val token = md5Hex(server.password + salt)

        val params = LinkedHashMap<String, String>()
        params["u"] = server.username
        params["t"] = token
        params["s"] = salt
        params["v"] = API_VERSION
        params["c"] = CLIENT_NAME
        params["f"] = "json"
        params.putAll(extraParams)

        val query = params.entries.joinToString("&") { (k, v) ->
            "${urlEncode(k)}=${urlEncode(v)}"
        }
        return "$base/rest/$endpoint?$query"
    }

    fun buildStreamUrl(
        server: RemoteServerConfig,
        songId: String,
        isOnWifi: Boolean,
        saltOverride: String? = null,
        timeOffsetSeconds: Int = 0
    ): String {
        return buildStreamUrlForPolicy(
            server = server,
            songId = songId,
            policy = server.streamPolicy(isOnWifi),
            saltOverride = saltOverride,
            timeOffsetSeconds = timeOffsetSeconds
        )
    }

    fun buildStreamUrlForPolicy(
        server: RemoteServerConfig,
        songId: String,
        policy: CellularBitratePolicy,
        saltOverride: String? = null,
        timeOffsetSeconds: Int = 0
    ): String {
        val params = LinkedHashMap<String, String>()
        params["id"] = songId
        if (policy == CellularBitratePolicy.RAW_LOSSLESS) {
            params["format"] = "raw"
        } else {
            params["format"] = "mp3"
            params["maxBitRate"] = policy.bitrateKbps.toString()
            if (timeOffsetSeconds > 0) {
                params["timeOffset"] = timeOffsetSeconds.toString()
            }
        }
        return buildEndpointUrl(server, "stream.view", params, saltOverride)
    }

    fun deterministicSalt(seed: String, length: Int = 12): String {
        val hex = md5Hex("starchord-salt:$seed")
        return hex.take(length.coerceIn(6, 32))
    }

    fun buildStreamVariantKey(server: RemoteServerConfig, isOnWifi: Boolean): String {
        return buildVariantKeyForPolicy(server.streamPolicy(isOnWifi))
    }

    fun buildVariantKeyForPolicy(policy: CellularBitratePolicy): String {
        return if (policy == CellularBitratePolicy.RAW_LOSSLESS) "raw" else "mp3_${policy.bitrateKbps}"
    }

    fun stableKeyForNavidromeSong(serverId: String, songId: String): String {
        return "${TrackSourceType.NAVIDROME_SUBSONIC.name}:$serverId:$songId"
    }

    /**
     * Parses `getScanStatus.view` into Navidrome/OpenSubsonic's lightweight scan snapshot
     * (`scanning`, `count`, `folderCount`, `lastScan`). Returns `null` on error or malformed JSON.
     */
    fun parseScanStatus(rawJson: String): SubsonicScanStatus? {
        val root = extractEnvelope(rawJson) ?: return null
        if (root["status"]?.jsonPrimitive?.content != "ok") return null
        val obj = root["scanStatus"]?.jsonObject ?: return null
        return SubsonicScanStatus(
            scanning = obj["scanning"]?.jsonPrimitive?.booleanOrNull == true,
            count = obj.intVal("count").coerceAtLeast(0),
            folderCount = obj.intVal("folderCount").coerceAtLeast(0),
            lastScan = obj.str("lastScan").orEmpty()
        )
    }

    /**
     * Parses `getStarred2.view` (with `starred` fallback) into the server's starred song IDs.
     * Returns `null` when the envelope is malformed or the server reports an error so callers
     * never wipe local favorites on transient network failures.
     */
    fun parseStarredSongIds(rawJson: String): Set<String>? {
        val root = extractEnvelope(rawJson) ?: return null
        if (root["status"]?.jsonPrimitive?.content != "ok") return null
        val container = root["starred2"]?.jsonObject ?: root["starred"]?.jsonObject ?: return emptySet()
        val songs = container["song"] as? JsonArray ?: return emptySet()
        val ids = LinkedHashSet<String>(songs.size)
        for (elem in songs) {
            val id = (elem as? JsonObject)?.str("id")
            if (!id.isNullOrBlank()) ids += id
        }
        return ids
    }

    fun resolvePlaybackUri(
        track: Track,
        servers: List<RemoteServerConfig>,
        isOnWifi: Boolean,
        saltOverride: String? = null,
        timeOffsetSeconds: Int = 0
    ): String {
        if (track.sourceType == TrackSourceType.NAVIDROME_SUBSONIC &&
            !track.remoteServerId.isNullOrBlank() &&
            !track.remoteSongId.isNullOrBlank()
        ) {
            val server = servers.firstOrNull { it.id == track.remoteServerId }
            if (server != null) {
                return buildStreamUrl(server, track.remoteSongId, isOnWifi, saltOverride, timeOffsetSeconds)
            }
        }
        return track.uri
    }

    fun resolveUriForPolicy(
        track: Track,
        servers: List<RemoteServerConfig>,
        policy: CellularBitratePolicy,
        saltOverride: String? = null,
        timeOffsetSeconds: Int = 0
    ): String {
        if (track.sourceType == TrackSourceType.NAVIDROME_SUBSONIC &&
            !track.remoteServerId.isNullOrBlank() &&
            !track.remoteSongId.isNullOrBlank()
        ) {
            val server = servers.firstOrNull { it.id == track.remoteServerId }
            if (server != null) {
                return buildStreamUrlForPolicy(server, track.remoteSongId, policy, saltOverride, timeOffsetSeconds)
            }
        }
        return track.uri
    }

    fun buildCoverArtUrl(
        server: RemoteServerConfig,
        coverArtId: String,
        sizePx: Int = 600,
        saltOverride: String? = null
    ): String {
        val stableSalt = saltOverride ?: deterministicSalt("cover:${server.id}:$coverArtId:$sizePx")
        return buildEndpointUrl(
            server = server,
            endpoint = "getCoverArt.view",
            extraParams = mapOf("id" to coverArtId, "size" to sizePx.toString()),
            saltOverride = stableSalt
        )
    }

    fun parsePing(rawJson: String): SubsonicPingResult {
        val root = extractEnvelope(rawJson) ?: return SubsonicPingResult(ok = false, errorMessage = "服务器返回了非 Subsonic JSON 响应")
        val status = root["status"]?.jsonPrimitive?.content
        if (status != "ok") {
            val errObj = root["error"]?.jsonObject
            val msg = errObj?.get("message")?.jsonPrimitive?.content ?: "鉴权失败或服务端拒绝连接"
            return SubsonicPingResult(ok = false, errorMessage = msg)
        }
        return SubsonicPingResult(
            ok = true,
            serverType = root["type"]?.jsonPrimitive?.content.orEmpty(),
            serverVersion = root["serverVersion"]?.jsonPrimitive?.content
                ?: root["version"]?.jsonPrimitive?.content.orEmpty(),
            openSubsonic = root["openSubsonic"]?.jsonPrimitive?.booleanOrNull == true
        )
    }

    fun parseAlbumList(rawJson: String): List<SubsonicAlbumHeader> {
        val root = extractEnvelope(rawJson) ?: return emptyList()
        val albums = root["albumList2"]?.jsonObject?.get("album") as? JsonArray ?: return emptyList()
        return albums.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id") ?: return@mapNotNull null
            SubsonicAlbumHeader(
                id = id,
                name = MojibakeRepair.fixGbkMojibake(obj.str("name") ?: obj.str("title") ?: "未知专辑"),
                artist = MojibakeRepair.fixGbkMojibake(obj.str("artist") ?: "未知艺术家"),
                songCount = obj.intVal("songCount"),
                coverArtId = obj.str("coverArt"),
                year = obj.intVal("year")
            )
        }
    }

    fun parseAlbumTracks(
        rawJson: String,
        server: RemoteServerConfig,
        isOnWifi: Boolean,
        saltOverride: String? = null
    ): List<Track> {
        val root = extractEnvelope(rawJson) ?: return emptyList()
        val albumObj = root["album"]?.jsonObject ?: return emptyList()
        val albumId = albumObj.str("id")
        val albumName = MojibakeRepair.fixGbkMojibake(albumObj.str("name") ?: "未知专辑")
        val albumCover = albumObj.str("coverArt")
        val songs = albumObj["song"] as? JsonArray ?: return emptyList()
        return songs.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            parseSongObject(obj, server, isOnWifi, fallbackAlbum = albumName, fallbackAlbumId = albumId, fallbackCoverId = albumCover, saltOverride = saltOverride)
        }
    }

    fun parseSearchSongs(
        rawJson: String,
        server: RemoteServerConfig,
        isOnWifi: Boolean,
        saltOverride: String? = null
    ): List<Track> {
        val root = extractEnvelope(rawJson) ?: return emptyList()
        val songs = root["searchResult3"]?.jsonObject?.get("song") as? JsonArray ?: return emptyList()
        return songs.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            parseSongObject(obj, server, isOnWifi, saltOverride = saltOverride)
        }
    }

    /**
     * Parses OpenSubsonic `getLyricsBySongId.view` (structured synced lyrics) OR
     * falls back to plain LRC text if unsynced / classic `getLyrics.view`.
     */
    fun parseLyricsResponse(rawJson: String): ParsedLyrics {
        val root = extractEnvelope(rawJson) ?: return ParsedLyrics()

        // 1. OpenSubsonic structuredLyrics
        val lyricsList = root["lyricsList"]?.jsonObject?.get("structuredLyrics") as? JsonArray
        if (lyricsList != null && lyricsList.isNotEmpty()) {
            val preferred = lyricsList.mapNotNull { it as? JsonObject }
                .sortedByDescending { it["synced"]?.jsonPrimitive?.booleanOrNull == true }
                .firstOrNull()
            if (preferred != null) {
                val synced = preferred["synced"]?.jsonPrimitive?.booleanOrNull == true
                val offsetMs = preferred["offset"]?.jsonPrimitive?.longOrNull ?: 0L
                val lineArr = preferred["line"] as? JsonArray
                if (lineArr != null && lineArr.isNotEmpty()) {
                    if (synced) {
                        val timedLines = lineArr.mapNotNull { el ->
                            val o = el as? JsonObject ?: return@mapNotNull null
                            val rawText = o.str("value")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                            val text = MojibakeRepair.fixGbkMojibake(rawText)
                            val start = (o["start"]?.jsonPrimitive?.longOrNull ?: 0L) + offsetMs
                            LyricLine(timeMs = start.coerceAtLeast(0L), primaryText = text)
                        }.sortedBy { it.timeMs }

                        // Merge same-timestamp bilingual lines
                        val merged = mergeSameTimestampLines(timedLines)
                        if (merged.isNotEmpty()) {
                            return ParsedLyrics(
                                title = preferred.str("displayTitle")?.let(MojibakeRepair::fixGbkMojibake),
                                artist = preferred.str("displayArtist")?.let(MojibakeRepair::fixGbkMojibake),
                                offsetMs = offsetMs,
                                lines = merged
                            )
                        }
                    } else {
                        val rawJoined = lineArr.mapNotNull { (it as? JsonObject)?.str("value") }
                            .joinToString("\n") { MojibakeRepair.fixGbkMojibake(it) }
                        val parsedLrc = LrcParser.parse(rawJoined)
                        if (!parsedLrc.isEmpty) return parsedLrc
                    }
                }
            }
        }

        // 2. Classic Subsonic `lyrics` field
        val classicContent = root["lyrics"]?.jsonObject?.str("value")
        if (!classicContent.isNullOrBlank()) {
            val repaired = classicContent.lineSequence().joinToString("\n") { MojibakeRepair.fixGbkMojibake(it) }
            val parsed = LrcParser.parse(repaired)
            if (!parsed.isEmpty) return parsed
        }
        return ParsedLyrics()
    }

    private fun parseSongObject(
        obj: JsonObject,
        server: RemoteServerConfig,
        isOnWifi: Boolean,
        fallbackAlbum: String = "未知专辑",
        fallbackAlbumId: String? = null,
        fallbackCoverId: String? = null,
        saltOverride: String? = null
    ): Track? {
        val songId = obj.str("id") ?: return null
        val title = MojibakeRepair.fixGbkMojibake(obj.str("title") ?: "未知曲目")
        val artist = MojibakeRepair.fixGbkMojibake(obj.str("artist") ?: "未知艺术家")
        val album = MojibakeRepair.fixGbkMojibake(obj.str("album") ?: fallbackAlbum)
        val durationSec = obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
        val coverId = obj.str("coverArt") ?: fallbackCoverId
        val suffix = obj.str("suffix")
        val contentType = obj.str("contentType")
        val bitRate = obj.intVal("bitRate")
        val samplingRate = obj.intVal("samplingRate")
        val bitDepth = obj.intVal("bitDepth")
        val trackNum = obj.intVal("track")
        val year = obj.intVal("year")

        val streamUrl = buildStreamUrl(server, songId, isOnWifi, saltOverride)
        val artworkUrl = coverId?.let { buildCoverArtUrl(server, it, sizePx = 600, saltOverride = saltOverride) }

        return Track(
            id = "sub_${server.id}_$songId",
            title = title,
            artist = artist,
            album = album,
            uri = streamUrl,
            durationMs = (durationSec * 1000L).coerceAtLeast(0L),
            artworkUri = artworkUrl,
            sourceType = TrackSourceType.NAVIDROME_SUBSONIC,
            mimeType = contentType,
            fileSuffix = suffix,
            sampleRateHz = samplingRate,
            bitDepth = bitDepth,
            bitrateKbps = bitRate,
            folderName = server.name,
            remoteServerId = server.id,
            remoteSongId = songId,
            remoteAlbumId = obj.str("albumId") ?: fallbackAlbumId,
            trackNumber = trackNum,
            year = year,
            sourceSizeBytes = obj["size"]?.jsonPrimitive?.longOrNull?.coerceAtLeast(0L) ?: 0L,
            genre = MojibakeRepair.fixGbkMojibake(obj.str("genre").orEmpty()),
            playCount = obj.intVal("playCount").coerceAtLeast(0)
        )
    }

    private fun mergeSameTimestampLines(sorted: List<LyricLine>): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        var i = 0
        while (i < sorted.size) {
            val t = sorted[i].timeMs
            val texts = mutableListOf<String>()
            while (i < sorted.size && sorted[i].timeMs == t) {
                val txt = sorted[i].primaryText
                if (texts.none { it == txt }) texts += txt
                i++
            }
            if (texts.isNotEmpty()) {
                result += LyricLine(
                    timeMs = t,
                    primaryText = texts.first(),
                    secondaryText = if (texts.size > 1) texts.drop(1).joinToString(" / ") else null
                )
            }
        }
        return result
    }

    private fun extractEnvelope(rawJson: String): JsonObject? {
        return runCatching {
            val parsed = json.parseToJsonElement(rawJson).jsonObject
            parsed["subsonic-response"]?.jsonObject
        }.getOrNull()
    }

    private fun JsonObject.str(key: String): String? =
        this[key]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.intVal(key: String): Int =
        this[key]?.jsonPrimitive?.intOrNull ?: 0

    private fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
