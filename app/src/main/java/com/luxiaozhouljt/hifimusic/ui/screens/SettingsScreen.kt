package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.BuildConfig
import com.luxiaozhouljt.hifimusic.player.SleepTimerMode
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: MusicUiState,
    notificationsEnabled: Boolean,
    onBack: () -> Unit,
    onOpenRemoteServers: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenPlaybackSpeed: () -> Unit,
    onOpenCacheManagement: () -> Unit,
    onScanLocal: () -> Unit,
    onOpenScanFilters: () -> Unit,
    onConfigureNotifications: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val sleepSubtitle = when (uiState.sleepTimer.mode) {
        SleepTimerMode.OFF -> "关闭"
        SleepTimerMode.STOP_AFTER_TRACK -> "本首播完停止"
        SleepTimerMode.COUNTDOWN -> {
            val m = uiState.sleepTimer.remainingSeconds / 60
            val s = uiState.sleepTimer.remainingSeconds % 60
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }
    val totalCacheMb = String.format(Locale.US, "%.1f MB", uiState.cacheStats.totalBytes / (1024.0 * 1024.0))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = VinylColors.MistText)
            }
            Text("设置", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "set_remote") {
                SettingsGroup(title = "音乐来源") {
                    SettingsRow(
                        icon = Icons.Rounded.Dns,
                        title = "远程曲库",
                        value = if (uiState.remoteServers.isEmpty()) "未配置" else "${uiState.remoteServers.size} 台服务器",
                        onClick = onOpenRemoteServers
                    )
                    HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.FolderOpen,
                        title = "扫描本地音乐",
                        value = "${uiState.localTracks.size} 首",
                        onClick = onScanLocal
                    )
                    HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.FilterList,
                        title = "扫描过滤",
                        value = if (uiState.localMinDurationMs > 0L) "过滤 < ${uiState.localMinDurationMs / 1000}s" else "不过滤",
                        onClick = onOpenScanFilters
                    )
                }
            }

            item(key = "set_audio") {
                SettingsGroup(title = "声音与播放") {
                    SettingsRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = "均衡器",
                        value = if (uiState.equalizer.enabled) "已开启" else "关闭",
                        onClick = onOpenEqualizer
                    )
                    HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Bedtime,
                        title = "睡眠定时",
                        value = sleepSubtitle,
                        onClick = onOpenSleepTimer
                    )
                    HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Speed,
                        title = "播放倍速",
                        value = String.format(Locale.US, "%.2gx", uiState.playbackSpeed),
                        onClick = onOpenPlaybackSpeed
                    )
                    HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Notifications,
                        title = "通知栏播控",
                        value = if (notificationsEnabled) "已开启" else "未开启",
                        onClick = onConfigureNotifications
                    )
                }
            }

            item(key = "set_storage") {
                SettingsGroup(title = "存储与关于") {
                    SettingsRow(
                        icon = Icons.Rounded.DeleteSweep,
                        title = "缓存空间",
                        value = if (uiState.isClearingCache) "清理中…" else totalCacheMb,
                        onClick = onOpenCacheManagement
                    )
                    HorizontalDivider(color = VinylColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Rounded.Info,
                        title = "关于星弦与开源协议",
                        value = "v${BuildConfig.VERSION_NAME}",
                        onClick = onOpenAbout
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = VinylColors.DimText,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = VinylColors.SlateCard,
            border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = VinylColors.AmberGold, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = VinylColors.MistText,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = VinylColors.MutedSlateText
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = VinylColors.DimText,
            modifier = Modifier.size(18.dp)
        )
    }
}
