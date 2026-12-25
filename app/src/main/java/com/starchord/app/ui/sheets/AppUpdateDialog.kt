package com.starchord.app.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.starchord.app.BuildConfig
import com.starchord.app.ui.theme.VinylColors
import com.starchord.app.viewmodel.AppUpdateUiState
import java.io.File
import java.util.Locale

@Composable
fun AppUpdateDialog(
    updateState: AppUpdateUiState,
    onDismiss: () -> Unit,
    onSkipVersion: () -> Unit,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: (File) -> Unit
) {
    val release = updateState.availableRelease ?: return
    val readyFile = updateState.readyApkPath?.let(::File)?.takeIf { it.isFile }

    // Automatically launch system installer once download & SHA-256 verification succeed
    LaunchedEffect(updateState.readyApkPath) {
        val path = updateState.readyApkPath
        if (!path.isNullOrBlank()) {
            val file = File(path)
            if (file.isFile) onInstallApk(file)
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!updateState.isDownloading && !release.forceUpdate) onDismiss()
        },
        containerColor = VinylColors.ElevatedCard,
        shape = RoundedCornerShape(22.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "发现新版本 v${release.versionName}",
                    fontFamily = FontFamily.Serif,
                    style = MaterialTheme.typography.titleLarge,
                    color = VinylColors.Ink
                )
                Text(
                    text = "当前版本 v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    color = VinylColors.DimText
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = release.notes.ifBlank { "包含功能升级、问题修复与播放体验优化。" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.SecondaryInk
                    )
                }

                if (updateState.isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val fraction = updateState.progressFraction
                        if (fraction != null) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                                color = VinylColors.Accent,
                                trackColor = VinylColors.HairlineBorder
                            )
                            Text(
                                text = "正在下载 ${formatBytes(updateState.downloadedBytes)} / ${formatBytes(updateState.totalBytes)} (${(fraction * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = VinylColors.SecondaryInk
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = VinylColors.Accent,
                                trackColor = VinylColors.HairlineBorder
                            )
                            Text(
                                text = "正在下载 ${formatBytes(updateState.downloadedBytes)}…",
                                style = MaterialTheme.typography.labelMedium,
                                color = VinylColors.SecondaryInk
                            )
                        }
                    }
                } else if (readyFile != null) {
                    Text(
                        text = "安装包已就绪并通过完整性校验，覆盖升级将保留全部本地歌单与缓存。",
                        style = MaterialTheme.typography.labelMedium,
                        color = VinylColors.OnlineGreen
                    )
                }

                updateState.errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelMedium,
                        color = VinylColors.Rose
                    )
                }
            }
        },
        confirmButton = {
            when {
                updateState.isDownloading -> {
                    TextButton(onClick = onCancelDownload) {
                        Text("取消下载", color = VinylColors.SecondaryInk)
                    }
                }
                readyFile != null -> {
                    Button(
                        onClick = { onInstallApk(readyFile) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VinylColors.Accent,
                            contentColor = VinylColors.OnAccent
                        ),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text("立即安装", fontWeight = FontWeight.Bold)
                    }
                }
                else -> {
                    Button(
                        onClick = onStartDownload,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VinylColors.Accent,
                            contentColor = VinylColors.OnAccent
                        ),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(if (updateState.errorMessage != null) "重试下载" else "立即更新", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            if (!updateState.isDownloading) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!release.forceUpdate) {
                        TextButton(onClick = onSkipVersion) {
                            Text("忽略此版本", color = VinylColors.DimText)
                        }
                        TextButton(onClick = onDismiss) {
                            Text("暂不更新", color = VinylColors.SecondaryInk)
                        }
                    }
                }
            }
        }
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
