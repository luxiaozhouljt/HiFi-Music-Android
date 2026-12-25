package com.starchord.app.data

import android.os.Build
import com.starchord.app.BuildConfig
import com.starchord.app.core.model.RemoteServerConfig
import com.starchord.app.core.model.Track
import com.starchord.app.core.remote.SubsonicProtocol
import com.starchord.app.player.AudioCacheHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.util.concurrent.TimeUnit

enum class FeedbackCategory(val wireValue: String, val label: String) {
    BUG("bug", "Bug 反馈"),
    MISSING_SONG("missing_song", "缺歌登记")
}

@Serializable
data class FeedbackPayload(
    val type: String,
    val title: String,
    val detail: String,
    val contact: String = "",
    val appVersion: String = BuildConfig.VERSION_NAME,
    val appVersionCode: Int = BuildConfig.VERSION_CODE,
    val androidVersion: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
    val currentTrackTitle: String? = null,
    val currentTrackArtist: String? = null,
    val currentTrackSource: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

data class FeedbackSubmitResult(
    val ok: Boolean,
    val message: String
)

object FeedbackClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val feedbackHttpClient by lazy {
        AudioCacheHolder.sharedOkHttpClient.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Resolves the active feedback endpoint in priority order:
     * 1. Explicit user override saved in settings
     * 2. Build-time configured fixed endpoint (`BuildConfig.DEFAULT_FEEDBACK_URL`)
     * 3. Derived from the first enabled remote server origin (`<scheme>://<host>[:port]/api/feedback`)
     */
    fun resolveDefaultEndpoint(
        savedOverride: String,
        servers: List<RemoteServerConfig>
    ): String {
        val custom = savedOverride.trim()
        if (custom.isNotEmpty()) return normalizeEndpointUrl(custom)

        val buildDefault = BuildConfig.DEFAULT_FEEDBACK_URL.trim()
        if (buildDefault.isNotEmpty()) return normalizeEndpointUrl(buildDefault)

        val primaryServer = servers.firstOrNull { it.enabled } ?: servers.firstOrNull()
        val serverBase = primaryServer?.baseUrl?.trim().orEmpty()
        if (serverBase.isNotEmpty()) {
            val normalized = SubsonicProtocol.normalizeBaseUrl(serverBase)
            val derived = runCatching {
                val uri = URI(normalized)
                val scheme = uri.scheme ?: "https"
                val host = uri.host ?: return@runCatching ""
                val portPart = when {
                    uri.port <= 0 -> ""
                    scheme == "https" && uri.port == 443 -> ""
                    scheme == "http" && uri.port == 80 -> ""
                    else -> ":${uri.port}"
                }
                "$scheme://$host$portPart/api/feedback"
            }.getOrDefault("")
            if (derived.isNotEmpty()) return derived
        }
        return ""
    }

    fun normalizeEndpointUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val withScheme = when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
        return if (withScheme.endsWith("/api/feedback", ignoreCase = true)) {
            withScheme
        } else if (withScheme.substringAfter("://").contains('/')) {
            withScheme.trimEnd('/')
        } else {
            "${withScheme.trimEnd('/')}/api/feedback"
        }
    }

    suspend fun submit(
        endpointUrl: String,
        category: FeedbackCategory,
        title: String,
        detail: String,
        contact: String,
        includeDeviceContext: Boolean,
        currentTrack: Track?
    ): FeedbackSubmitResult = withContext(Dispatchers.IO) {
        val target = normalizeEndpointUrl(endpointUrl)
        if (target.isEmpty()) {
            return@withContext FeedbackSubmitResult(
                ok = false,
                message = "请先填写反馈接口地址或配置远程服务器"
            )
        }

        val payload = FeedbackPayload(
            type = category.wireValue,
            title = title.trim().take(120),
            detail = detail.trim().take(2000),
            contact = contact.trim().take(80),
            androidVersion = if (includeDeviceContext) {
                "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
            } else {
                ""
            },
            deviceModel = if (includeDeviceContext) {
                "${Build.MANUFACTURER} ${Build.MODEL}".trim()
            } else {
                ""
            },
            currentTrackTitle = if (includeDeviceContext) currentTrack?.title else null,
            currentTrackArtist = if (includeDeviceContext) currentTrack?.artist else null,
            currentTrackSource = if (includeDeviceContext) currentTrack?.sourceLabel else null
        )

        val bodyText = json.encodeToString(payload)
        val request = Request.Builder()
            .url(target)
            .post(bodyText.toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .build()

        runCatching {
            feedbackHttpClient.newCall(request).execute().use { resp ->
                val rawResp = resp.body.string()
                val parsedObj = runCatching { json.parseToJsonElement(rawResp).jsonObject }.getOrNull()
                val serverMsg = parsedObj?.get("message")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }

                when {
                    resp.isSuccessful -> {
                        val serverOk = parsedObj?.get("ok")?.jsonPrimitive?.booleanOrNull ?: true
                        if (serverOk) {
                            FeedbackSubmitResult(ok = true, message = serverMsg ?: "反馈已收到，感谢支持！")
                        } else {
                            FeedbackSubmitResult(ok = false, message = serverMsg ?: "提交未通过校验")
                        }
                    }
                    resp.code == 429 -> FeedbackSubmitResult(
                        ok = false,
                        message = serverMsg ?: "提交过于频繁，请稍后再试"
                    )
                    resp.code == 404 -> FeedbackSubmitResult(
                        ok = false,
                        message = "服务器尚未部署反馈接口（HTTP 404）"
                    )
                    else -> FeedbackSubmitResult(
                        ok = false,
                        message = serverMsg ?: "提交失败（HTTP ${resp.code}）"
                    )
                }
            }
        }.getOrElse { err ->
            FeedbackSubmitResult(
                ok = false,
                message = "无法连接反馈服务：${err.localizedMessage ?: "网络异常"}"
            )
        }
    }
}
