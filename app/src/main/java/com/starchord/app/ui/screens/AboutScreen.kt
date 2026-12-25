package com.starchord.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.starchord.app.BuildConfig
import com.starchord.app.R
import com.starchord.app.ui.theme.VinylColors

private const val SOURCE_REPOSITORY = "https://github.com/luxiaozhouljt/StarChord"

private data class Upstream(val name: String, val contribution: String, val url: String)

private val appComponents = listOf(
    Upstream("AndroidX Media3 · ExoPlayer", "音频播放、媒体会话与离线缓存", "https://github.com/androidx/media"),
    Upstream("AndroidX · Jetpack Compose", "界面、Material 3 组件与生命周期管理", "https://github.com/androidx/androidx"),
    Upstream("Coil", "专辑封面加载与缓存", "https://github.com/coil-kt/coil"),
    Upstream("OkHttp", "远程曲库请求与音频传输", "https://github.com/square/okhttp"),
    Upstream("Kotlin", "编程语言与标准库", "https://github.com/JetBrains/kotlin"),
    Upstream("kotlinx.coroutines", "异步任务与播放状态更新", "https://github.com/Kotlin/kotlinx.coroutines"),
    Upstream("kotlinx.serialization", "曲库数据与歌单的读写", "https://github.com/Kotlin/kotlinx.serialization")
)

// These are server and protocol integrations, not libraries bundled with the app.
private val serviceIntegrations = listOf(
    Upstream("Navidrome", "自托管音乐服务器", "https://github.com/navidrome/navidrome"),
    Upstream("OpenSubsonic", "开放的音乐服务接口规范", "https://opensubsonic.github.io/")
)

@Composable
fun AboutScreen(
    updateLabel: String? = null,
    isCheckingUpdate: Boolean = false,
    onCheckUpdate: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val openLink: (String) -> Unit = { url ->
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, "未找到可打开链接的应用", Toast.LENGTH_SHORT).show()
        }
    }

    SettingsPage(title = "关于星弦", onBack = onBack) {
        item(key = "brand") {
            AboutCard {
                AppIdentity(
                    updateLabel = updateLabel,
                    isCheckingUpdate = isCheckingUpdate,
                    onCheckUpdate = onCheckUpdate
                )
            }
        }
        item(key = "license") {
            AboutCard {
                CardTitle("简介与开源许可")
                AboutText(
                    "星弦是一款免费、无广告的 Android 音乐播放器。你可以播放本机音乐，" +
                        "连接 Navidrome、OpenSubsonic 或 WebDAV 曲库，也可以将歌曲和专辑缓存到手机，离线收听。"
                )
                AboutText("星弦采用 MIT 许可开源。第三方组件保留各自的开源许可。")
                LicenseAndSource(onOpenSource = { openLink(SOURCE_REPOSITORY) })
            }
        }
        item(key = "credits") {
            AboutCard {
                CardTitle("上游项目致谢")
                AboutText("感谢这些开源项目的维护者和贡献者。以下组件均采用 Apache-2.0 许可。")
                ProjectLinks(appComponents, openLink)
                Text(
                    "远程曲库与协议",
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    color = VinylColors.Accent
                )
                ProjectLinks(serviceIntegrations, openLink)
            }
        }
    }
}

@Composable
private fun AboutCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, VinylColors.HairlineBorder),
        color = VinylColors.Panel
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun AppIdentity(
    updateLabel: String?,
    isCheckingUpdate: Boolean,
    onCheckUpdate: () -> Unit
) {
    val context = LocalContext.current
    val icon = remember(context) {
        context.applicationInfo.loadIcon(context.packageManager).toBitmap(192, 192).asImageBitmap()
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Image(
            bitmap = icon,
            contentDescription = null,
            modifier = Modifier.size(76.dp).clip(RoundedCornerShape(20.dp))
        )
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            fontFamily = FontFamily.Serif,
            color = VinylColors.Ink
        )
        Surface(
            color = VinylColors.AccentContainer,
            border = BorderStroke(1.dp, VinylColors.Accent.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                color = VinylColors.Accent
            )
        }
        TextButton(
            onClick = onCheckUpdate,
            enabled = !isCheckingUpdate
        ) {
            Text(
                text = when {
                    isCheckingUpdate -> "正在检查更新…"
                    !updateLabel.isNullOrBlank() -> "发现新版本 $updateLabel"
                    else -> "检查更新"
                },
                color = VinylColors.Accent
            )
        }
    }
}

@Composable
private fun CardTitle(text: String) {
    Text(
        text,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
        fontFamily = FontFamily.Serif,
        color = VinylColors.Ink
    )
}

@Composable
private fun AboutText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        lineHeight = 24.sp,
        color = VinylColors.SecondaryInk
    )
}

@Composable
private fun LicenseAndSource(onOpenSource: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    HorizontalDivider(color = VinylColors.SubtleDivider)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.weight(1f)) {
            Text(if (expanded) "收起许可" else "MIT 许可原文", color = VinylColors.Accent)
        }
        TextButton(onClick = onOpenSource, modifier = Modifier.weight(1f)) {
            Text("项目源码", color = VinylColors.Accent)
            Icon(
                Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = null,
                modifier = Modifier.padding(start = 4.dp).size(16.dp),
                tint = VinylColors.Accent
            )
        }
    }
    if (expanded) {
        val resources = LocalResources.current
        val license = remember(resources) {
            resources.openRawResource(R.raw.starchord_license).bufferedReader().use { it.readText() }
        }
        SelectionContainer {
            Text(
                text = license.trimEnd(),
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = 20.sp,
                color = VinylColors.Ink
            )
        }
    }
}

@Composable
private fun ProjectLinks(projects: List<Upstream>, openLink: (String) -> Unit) {
    Column {
        projects.forEachIndexed { index, project ->
            if (index > 0) HorizontalDivider(color = VinylColors.SubtleDivider)
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "打开项目主页") { openLink(project.url) }
                    .heightIn(min = 60.dp).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        project.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = VinylColors.Ink
                    )
                    Text(
                        project.contribution,
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.SecondaryInk
                    )
                }
                Icon(
                    Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = VinylColors.Accent
                )
            }
        }
    }
}
