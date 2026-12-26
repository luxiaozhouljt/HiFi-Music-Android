package com.starchord.app.core.portal

import com.starchord.app.core.model.RemoteServerConfig
import com.starchord.app.core.remote.SubsonicProtocol
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class CloudPortalConfig(
    val libraryBaseUrl: String = "",
    val libraryName: String = DEFAULT_LIBRARY_NAME,
    val registrationEnabled: Boolean = false,
    val inviteCodeRequired: Boolean = true
) {
    val hasLibraryEndpoint: Boolean get() = libraryBaseUrl.isNotBlank()

    companion object {
        const val DEFAULT_LIBRARY_NAME = "星弦云曲库"
    }
}

@Serializable
data class AppReleaseInfo(
    val versionCode: Int = 0,
    val versionName: String = "",
    val notes: String = "",
    val downloadUrl: String = "",
    val sha256: String = "",
    val forceUpdate: Boolean = false,
    val publishedAt: String = ""
)

object PortalProtocol {

    const val BUILTIN_CLOUD_SERVER_ID = "starchord_cloud_default"
    const val UPDATE_CHECK_COOLDOWN_MS = 12L * 60L * 60L * 1000L
    const val FOREGROUND_UPDATE_CHECK_COOLDOWN_MS = 30L * 60L * 1000L

    private val usernameRegex = Regex("^[A-Za-z0-9_.-]{3,32}$")
    private val reservedUsernames = setOf(
        "admin", "administrator", "root", "system", "starchord", "navidrome", "support", "null", "undefined"
    )
    private val sha256Regex = Regex("^[0-9a-fA-F]{64}$")
    private val json = Json { ignoreUnknownKeys = true }

    fun normalizePortalBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
    }

    fun buildEndpoint(portalBaseUrl: String, path: String): String {
        val base = normalizePortalBaseUrl(portalBaseUrl)
        if (base.isEmpty()) return ""
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        return "$base$cleanPath"
    }

    fun parseClientConfig(rawJson: String): CloudPortalConfig? {
        return runCatching {
            val obj = json.parseToJsonElement(rawJson).jsonObject
            val ok = obj["ok"]?.jsonPrimitive?.booleanOrNull ?: true
            if (!ok) return null
            val rawLibUrl = obj["libraryBaseUrl"]?.jsonPrimitive?.content?.trim().orEmpty()
            val normalizedLibUrl = if (rawLibUrl.isNotEmpty()) {
                SubsonicProtocol.normalizeBaseUrl(rawLibUrl).trimEnd('/')
            } else {
                ""
            }
            val libName = obj["libraryName"]?.jsonPrimitive?.content?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: CloudPortalConfig.DEFAULT_LIBRARY_NAME
            val regEnabled = obj["registrationEnabled"]?.jsonPrimitive?.booleanOrNull ?: false
            val inviteRequired = obj["inviteCodeRequired"]?.jsonPrimitive?.booleanOrNull ?: true
            CloudPortalConfig(
                libraryBaseUrl = normalizedLibUrl,
                libraryName = libName,
                registrationEnabled = regEnabled,
                inviteCodeRequired = inviteRequired
            )
        }.getOrNull()
    }

    fun parseLatestRelease(rawJson: String): AppReleaseInfo? {
        return runCatching {
            val obj = json.parseToJsonElement(rawJson).jsonObject
            val ok = obj["ok"]?.jsonPrimitive?.booleanOrNull ?: true
            if (!ok) return null
            val versionCode = obj["versionCode"]?.jsonPrimitive?.intOrNull ?: 0
            val versionName = obj["versionName"]?.jsonPrimitive?.content?.trim().orEmpty()
            val notes = obj["notes"]?.jsonPrimitive?.content?.trim().orEmpty()
            val downloadUrl = obj["downloadUrl"]?.jsonPrimitive?.content?.trim().orEmpty()
            val sha256 = obj["sha256"]?.jsonPrimitive?.content?.trim()?.lowercase().orEmpty()
            val forceUpdate = obj["forceUpdate"]?.jsonPrimitive?.booleanOrNull ?: false
            val publishedAt = obj["publishedAt"]?.jsonPrimitive?.content?.trim().orEmpty()
            AppReleaseInfo(
                versionCode = versionCode,
                versionName = versionName,
                notes = notes,
                downloadUrl = downloadUrl,
                sha256 = sha256,
                forceUpdate = forceUpdate,
                publishedAt = publishedAt
            )
        }.getOrNull()
    }

    fun isUpdateAvailable(release: AppReleaseInfo?, currentVersionCode: Int): Boolean {
        if (release == null) return false
        if (release.versionCode <= currentVersionCode) return false
        if (release.versionName.isBlank()) return false
        val url = release.downloadUrl.trim()
        return url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)
    }

    fun shouldPromptUpdate(
        release: AppReleaseInfo?,
        currentVersionCode: Int,
        skippedVersionCode: Int,
        manualCheck: Boolean,
        dismissedInSessionVersionCode: Int = 0
    ): Boolean {
        if (!isUpdateAvailable(release, currentVersionCode)) return false
        val rel = release!!
        if (manualCheck || rel.forceUpdate) return true
        return rel.versionCode > skippedVersionCode && rel.versionCode > dismissedInSessionVersionCode
    }

    fun shouldRunAutoUpdateCheck(
        lastCheckMs: Long,
        nowMs: Long,
        cooldownMs: Long = UPDATE_CHECK_COOLDOWN_MS
    ): Boolean {
        if (lastCheckMs <= 0L) return true
        return (nowMs - lastCheckMs) >= cooldownMs
    }

    fun isSha256Match(expectedHex: String, actualHex: String): Boolean {
        val expected = expectedHex.trim().lowercase()
        if (expected.isEmpty()) return true
        if (!sha256Regex.matches(expected)) return false
        return expected == actualHex.trim().lowercase()
    }

    /**
     * Converts Markdown release notes (headings, bold markers, inline code backticks, bullet prefixes)
     * into clean plain text suitable for native AlertDialog display.
     */
    fun formatReleaseNotesForDisplay(rawNotes: String): String {
        if (rawNotes.isBlank()) return ""
        val cleanedLines = rawNotes
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lineSequence()
            .map { rawLine ->
                var line = rawLine.trimEnd()
                line = line.replace(Regex("^\\s{0,3}#{1,6}\\s+"), "")
                line = when {
                    Regex("^\\s{2,}[-*+]\\s+").containsMatchIn(line) ->
                        line.replaceFirst(Regex("^\\s{2,}[-*+]\\s+"), "  · ")
                    Regex("^[-*+]\\s+").containsMatchIn(line) ->
                        line.replaceFirst(Regex("^[-*+]\\s+"), "• ")
                    else -> line
                }
                line = line
                    .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
                    .replace(Regex("__(.+?)__"), "$1")
                    .replace(Regex("`([^`]+)`"), "$1")
                line
            }
            .toList()
        return cleanedLines
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun validateRegistrationInput(
        username: String,
        password: String,
        confirmPassword: String,
        inviteCode: String,
        inviteCodeRequired: Boolean
    ): String? {
        val user = username.trim()
        if (user.isEmpty()) return "请输入用户名"
        if (!usernameRegex.matches(user) || user.lowercase() in reservedUsernames) {
            return "用户名须为 3–32 位字母、数字、下划线或连字符"
        }
        if (password.length < 6 || password.length > 64) {
            return "密码长度须在 6–64 位之间"
        }
        if (password != confirmPassword) {
            return "两次输入的密码不一致"
        }
        if (inviteCodeRequired && inviteCode.trim().isEmpty()) {
            return "请输入邀请码"
        }
        return null
    }

    /**
     * Automatically migrates any managed cloud server entry when the portal publishes a new libraryBaseUrl
     * (e.g. moving from temporary Shanghai VPS to Hong Kong HTTPS), preserving credentials and policies.
     */
    fun applyManagedCloudUrl(
        servers: List<RemoteServerConfig>,
        config: CloudPortalConfig
    ): Pair<List<RemoteServerConfig>, Boolean> {
        val nextUrl = config.libraryBaseUrl.trim().trimEnd('/')
        if (nextUrl.isEmpty()) return servers to false
        var changed = false
        val updated = servers.map { srv ->
            val managed = srv.isManagedCloud || srv.id == BUILTIN_CLOUD_SERVER_ID
            if (!managed) {
                srv
            } else {
                val curUrl = SubsonicProtocol.normalizeBaseUrl(srv.baseUrl).trimEnd('/')
                val needUrlUpdate = !curUrl.equals(nextUrl, ignoreCase = true)
                val needFlagUpdate = !srv.isManagedCloud
                if (needUrlUpdate || needFlagUpdate) {
                    changed = true
                    srv.copy(
                        baseUrl = nextUrl,
                        name = srv.name.ifBlank { config.libraryName },
                        isManagedCloud = true
                    )
                } else {
                    srv
                }
            }
        }
        return updated to changed
    }
}
