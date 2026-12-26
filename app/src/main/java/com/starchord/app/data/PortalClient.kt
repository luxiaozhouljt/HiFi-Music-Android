package com.starchord.app.data

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.starchord.app.BuildConfig
import com.starchord.app.core.portal.AppReleaseInfo
import com.starchord.app.core.portal.CloudPortalConfig
import com.starchord.app.core.portal.PortalProtocol
import com.starchord.app.player.AudioCacheHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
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
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

@Serializable
private data class RegisterRequestPayload(
    val username: String,
    val password: String,
    val inviteCode: String = ""
)

data class PortalConfigFetchResult(
    val ok: Boolean,
    val config: CloudPortalConfig? = null,
    val message: String = ""
)

data class CloudRegisterResult(
    val ok: Boolean,
    val message: String,
    val username: String = "",
    val libraryBaseUrl: String = "",
    val libraryName: String = CloudPortalConfig.DEFAULT_LIBRARY_NAME
)

data class AppReleaseCheckResult(
    val ok: Boolean,
    val release: AppReleaseInfo? = null,
    val message: String = ""
)

data class ApkDownloadResult(
    val ok: Boolean,
    val apkFile: File? = null,
    val message: String = ""
)

object PortalClient {

    private const val FALLBACK_PORTAL_BASE = "https://music.lumastar.top"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val apiHttpClient by lazy {
        AudioCacheHolder.sharedOkHttpClient.newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val downloadHttpClient by lazy {
        AudioCacheHolder.sharedOkHttpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun portalBaseUrl(): String {
        val raw = BuildConfig.PORTAL_BASE_URL.trim().ifEmpty { FALLBACK_PORTAL_BASE }
        return PortalProtocol.normalizePortalBaseUrl(raw)
    }

    suspend fun fetchClientConfig(): PortalConfigFetchResult = withContext(Dispatchers.IO) {
        val url = PortalProtocol.buildEndpoint(portalBaseUrl(), "/api/client-config")
        val req = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .build()
        runCatching {
            apiHttpClient.newCall(req).execute().use { resp ->
                val raw = resp.body.string()
                if (!resp.isSuccessful) {
                    return@withContext PortalConfigFetchResult(
                        ok = false,
                        message = if (resp.code == 404) {
                            "服务端尚未开启云曲库配置接口"
                        } else {
                            "获取云曲库配置失败（HTTP ${resp.code}）"
                        }
                    )
                }
                val cfg = PortalProtocol.parseClientConfig(raw)
                if (cfg != null) {
                    PortalConfigFetchResult(ok = true, config = cfg)
                } else {
                    PortalConfigFetchResult(ok = false, message = "云曲库配置格式异常")
                }
            }
        }.getOrElse { err ->
            PortalConfigFetchResult(
                ok = false,
                message = "无法连接服务：${err.localizedMessage ?: "网络异常"}"
            )
        }
    }

    suspend fun registerAccount(
        username: String,
        password: String,
        inviteCode: String
    ): CloudRegisterResult = withContext(Dispatchers.IO) {
        val url = PortalProtocol.buildEndpoint(portalBaseUrl(), "/api/register")
        val body = json.encodeToString(
            RegisterRequestPayload(
                username = username.trim(),
                password = password,
                inviteCode = inviteCode.trim()
            )
        )
        val req = Request.Builder()
            .url(url)
            .post(body.toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .build()

        runCatching {
            apiHttpClient.newCall(req).execute().use { resp ->
                val raw = resp.body.string()
                val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
                val msg = obj?.get("message")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                if (resp.isSuccessful) {
                    val serverOk = obj?.get("ok")?.jsonPrimitive?.booleanOrNull ?: true
                    if (serverOk) {
                        CloudRegisterResult(
                            ok = true,
                            message = msg ?: "注册成功，正在连接曲库…",
                            username = obj?.get("username")?.jsonPrimitive?.content?.trim().orEmpty()
                                .ifEmpty { username.trim() },
                            libraryBaseUrl = obj?.get("libraryBaseUrl")?.jsonPrimitive?.content?.trim().orEmpty(),
                            libraryName = obj?.get("libraryName")?.jsonPrimitive?.content?.trim().orEmpty()
                                .ifEmpty { CloudPortalConfig.DEFAULT_LIBRARY_NAME }
                        )
                    } else {
                        CloudRegisterResult(ok = false, message = msg ?: "注册失败")
                    }
                } else {
                    val fallback = when (resp.code) {
                        403 -> "邀请码无效或暂未开放注册"
                        404 -> "服务端尚未开启自助注册接口"
                        409 -> "该用户名已被注册"
                        429 -> "注册操作过于频繁，请稍后再试"
                        else -> "注册失败（HTTP ${resp.code}）"
                    }
                    CloudRegisterResult(ok = false, message = msg ?: fallback)
                }
            }
        }.getOrElse { err ->
            CloudRegisterResult(
                ok = false,
                message = "无法连接注册服务：${err.localizedMessage ?: "网络异常"}"
            )
        }
    }

    suspend fun checkLatestRelease(): AppReleaseCheckResult = withContext(Dispatchers.IO) {
        val url = PortalProtocol.buildEndpoint(portalBaseUrl(), "/api/app/latest")
        val req = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .build()

        runCatching {
            apiHttpClient.newCall(req).execute().use { resp ->
                val raw = resp.body.string()
                if (!resp.isSuccessful) {
                    return@withContext AppReleaseCheckResult(
                        ok = false,
                        message = if (resp.code == 404) {
                            "服务端暂未开启版本更新接口"
                        } else {
                            "检查更新失败（HTTP ${resp.code}）"
                        }
                    )
                }
                val release = PortalProtocol.parseLatestRelease(raw)
                if (release != null) {
                    AppReleaseCheckResult(ok = true, release = release)
                } else {
                    AppReleaseCheckResult(ok = false, message = "版本信息格式异常")
                }
            }
        }.getOrElse { err ->
            AppReleaseCheckResult(
                ok = false,
                message = "无法连接更新服务：${err.localizedMessage ?: "网络异常"}"
            )
        }
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        val safeName = release.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "StarChord-$safeName.apk")
        val partFile = File(updatesDir, "StarChord-$safeName.apk.part")

        // Reuse already downloaded and verified APK if present
        if (targetFile.isFile && targetFile.length() > 0L) {
            val cachedHash = computeFileSha256(targetFile)
            if (PortalProtocol.isSha256Match(release.sha256, cachedHash)) {
                val len = targetFile.length()
                onProgress(len, len)
                return@withContext ApkDownloadResult(ok = true, apkFile = targetFile, message = "安装包校验通过")
            } else {
                targetFile.delete()
            }
        }

        // Remove older APKs to keep cache tidy
        updatesDir.listFiles()?.forEach { f ->
            if (f.name != targetFile.name && f.name != partFile.name) {
                f.delete()
            }
        }

        val req = Request.Builder()
            .url(release.downloadUrl.trim())
            .get()
            .build()

        runCatching {
            downloadHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext ApkDownloadResult(
                        ok = false,
                        message = "下载安装包失败（HTTP ${resp.code}）"
                    )
                }
                val body = resp.body
                val totalBytes = body.contentLength()
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastReportTime = 0L

                partFile.delete()
                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportTime >= 120L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastReportTime = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }

                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                if (!PortalProtocol.isSha256Match(release.sha256, actualSha256)) {
                    partFile.delete()
                    return@withContext ApkDownloadResult(
                        ok = false,
                        message = "安装包 SHA-256 校验未通过，已终止安装"
                    )
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
                ApkDownloadResult(ok = true, apkFile = targetFile, message = "下载完成，校验通过")
            }
        }.getOrElse { err ->
            partFile.delete()
            if (err is kotlinx.coroutines.CancellationException) throw err
            ApkDownloadResult(
                ok = false,
                message = "下载中断：${err.localizedMessage ?: "网络异常"}"
            )
        }
    }

    fun clearStaleApkCache(context: Context) {
        val updatesDir = File(context.cacheDir, "updates")
        if (!updatesDir.isDirectory) return
        updatesDir.listFiles()?.forEach { file ->
            try {
                file.delete()
            } catch (_: Throwable) {
                // Best-effort cleanup of stale installer cache
            }
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun buildUnknownSourcesSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = "package:${context.packageName}".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildInstallApkIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
