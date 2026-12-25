package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.BuildConfig
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState

@Composable
fun SettingsScreen(
    uiState: MusicUiState,
    notificationsEnabled: Boolean,
    onBack: () -> Unit,
    onOpenRemoteServers: () -> Unit,
    onScanLocal: () -> Unit,
    onOpenScanFilters: () -> Unit,
    onConfigureNotifications: () -> Unit,
    onOpenAbout: () -> Unit
) {
    var showLocalScan by rememberSaveable { mutableStateOf(false) }

    SettingsPage(title = "设置", onBack = onBack) {
        item(key = "sources") {
            SettingsSection("音乐来源")
            SettingsMenuRow(
                icon = Icons.Outlined.Dns,
                title = "远程曲库",
                value = if (uiState.remoteServers.isEmpty()) "未配置" else "${uiState.remoteServers.size} 台服务器",
                onClick = onOpenRemoteServers
            )
            SettingsMenuRow(
                icon = Icons.Outlined.FolderOpen,
                title = "本机扫描",
                value = if (uiState.isScanningLocal) "扫描中…" else "${uiState.localTracks.size} 首",
                onClick = { showLocalScan = true }
            )
        }
        item(key = "system") {
            SettingsSection("系统")
            SettingsMenuRow(
                icon = Icons.Outlined.Notifications,
                title = "通知栏播控",
                value = if (notificationsEnabled) "已开启" else "未开启",
                onClick = onConfigureNotifications
            )
        }
        item(key = "about") {
            SettingsSection("关于")
            SettingsMenuRow(
                icon = Icons.Outlined.Album,
                title = "关于星弦",
                value = "v${BuildConfig.VERSION_NAME}",
                onClick = onOpenAbout
            )
        }
        item(key = "signature") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 64.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = VinylColors.SubtleDivider)
                Text(
                    "Xingxian",
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    color = VinylColors.SecondaryInk,
                    style = MaterialTheme.typography.bodyMedium
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = VinylColors.SubtleDivider)
            }
        }
    }

    if (showLocalScan) {
        LocalScanSheet(
            uiState = uiState,
            onDismiss = { showLocalScan = false },
            onScanLocal = onScanLocal,
            onOpenScanFilters = onOpenScanFilters
        )
    }
}

@Composable
internal fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = VinylColors.Background) {
        Column(
            modifier = Modifier.statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()
                    .padding(start = 14.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.background(VinylColors.Panel, CircleShape)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = VinylColors.Ink
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontFamily = FontFamily.Serif,
                    color = VinylColors.Ink,
                    modifier = Modifier.semantics { heading() }
                )
            }
            LazyColumn(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsSection(title: String) {
    Text(
        title,
        modifier = Modifier.padding(bottom = 6.dp).semantics { heading() },
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        color = VinylColors.Accent
    )
}

@Composable
internal fun SettingsMenuRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(20.dp))
            .background(VinylColors.Tile).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = VinylColors.TileAccent,
            modifier = Modifier.size(36.dp).background(VinylColors.Accent.copy(alpha = 0.37f), CircleShape).padding(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = VinylColors.TileInk,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
        )
        Text(
            value,
            modifier = Modifier.widthIn(max = 132.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = VinylColors.TileSecondary
        )
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = VinylColors.TileSecondary,
            modifier = Modifier.padding(start = 4.dp).size(18.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalScanSheet(
    uiState: MusicUiState,
    onDismiss: () -> Unit,
    onScanLocal: () -> Unit,
    onOpenScanFilters: () -> Unit
) {
    val filters = buildList {
        if (uiState.localMinDurationMs > 0) add("至少 ${uiState.localMinDurationMs / 1000} 秒")
        if (uiState.excludedFolders.isNotEmpty()) add("排除 ${uiState.excludedFolders.size} 个目录")
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VinylColors.Panel
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "本机扫描",
                fontFamily = FontFamily.Serif,
                style = MaterialTheme.typography.titleLarge,
                color = VinylColors.Ink
            )
            Text(
                if (uiState.hasLocalPermission) "已收录 ${uiState.localTracks.size} 首本机歌曲。"
                else "首次扫描需要允许星弦访问本机音频。",
                style = MaterialTheme.typography.bodyMedium,
                color = VinylColors.SecondaryInk
            )
            SettingsMenuRow(
                icon = Icons.Outlined.FilterList,
                title = "扫描过滤",
                value = filters.joinToString(" · ").ifEmpty { "不过滤" },
                onClick = {
                    onDismiss()
                    onOpenScanFilters()
                }
            )
            Button(
                onClick = {
                    onDismiss()
                    onScanLocal()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = !uiState.isScanningLocal
            ) {
                Text(if (uiState.isScanningLocal) "扫描中…" else "扫描本机音乐")
            }
        }
    }
}
