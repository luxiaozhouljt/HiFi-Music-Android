package com.starchord.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starchord.app.BuildConfig
import com.starchord.app.data.FeedbackCategory
import com.starchord.app.data.FeedbackSubmitResult
import com.starchord.app.ui.theme.VinylColors
import com.starchord.app.viewmodel.MusicUiState

@Composable
fun SettingsScreen(
    uiState: MusicUiState,
    notificationsEnabled: Boolean,
    defaultFeedbackEndpoint: String,
    onBack: () -> Unit,
    onOpenRemoteServers: () -> Unit,
    onScanLocal: () -> Unit,
    onOpenScanFilters: () -> Unit,
    onConfigureNotifications: () -> Unit,
    onSubmitFeedback: (
        endpointUrl: String,
        category: FeedbackCategory,
        title: String,
        detail: String,
        contact: String,
        includeDeviceContext: Boolean,
        onResult: (FeedbackSubmitResult) -> Unit
    ) -> Unit,
    onOpenAbout: () -> Unit
) {
    var showLocalScan by rememberSaveable { mutableStateOf(false) }
    var showFeedback by rememberSaveable { mutableStateOf(false) }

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
                title = "通知",
                value = if (notificationsEnabled) "已开启" else "未开启",
                onClick = onConfigureNotifications
            )
        }
        item(key = "about") {
            SettingsSection("关于")
            SettingsMenuRow(
                icon = Icons.Outlined.Feedback,
                title = "反馈与建议",
                value = "Bug / 缺歌",
                onClick = { showFeedback = true }
            )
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
                    "StarChord",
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

    if (showFeedback) {
        FeedbackSheet(
            defaultEndpoint = defaultFeedbackEndpoint,
            isSubmitting = uiState.isSubmittingFeedback,
            onDismiss = { showFeedback = false },
            onSubmit = { endpoint, category, title, detail, contact, includeCtx ->
                onSubmitFeedback(endpoint, category, title, detail, contact, includeCtx) { res ->
                    if (res.ok) showFeedback = false
                }
            }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedbackSheet(
    defaultEndpoint: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        endpointUrl: String,
        category: FeedbackCategory,
        title: String,
        detail: String,
        contact: String,
        includeDeviceContext: Boolean
    ) -> Unit
) {
    var category by rememberSaveable { mutableStateOf(FeedbackCategory.BUG) }
    var bugDetail by rememberSaveable { mutableStateOf("") }
    var songTitle by rememberSaveable { mutableStateOf("") }
    var songArtist by rememberSaveable { mutableStateOf("") }
    var songNote by rememberSaveable { mutableStateOf("") }
    var contact by rememberSaveable { mutableStateOf("") }
    var includeContext by rememberSaveable { mutableStateOf(true) }
    var endpointUrl by rememberSaveable(defaultEndpoint) { mutableStateOf(defaultEndpoint) }
    var showEndpointEditor by rememberSaveable { mutableStateOf(defaultEndpoint.isBlank()) }

    val canSubmit = !isSubmitting && endpointUrl.isNotBlank() && when (category) {
        FeedbackCategory.BUG -> bugDetail.trim().length >= 3
        FeedbackCategory.MISSING_SONG -> songTitle.trim().isNotEmpty()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VinylColors.Panel
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "反馈与建议",
                fontFamily = FontFamily.Serif,
                style = MaterialTheme.typography.titleLarge,
                color = VinylColors.Ink
            )

            // Two-tab category switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(VinylColors.ElevatedCard)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FeedbackCategory.entries.forEach { cat ->
                    val selected = cat == category
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) VinylColors.Accent else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable(role = Role.Tab) { category = cat }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) VinylColors.OnAccent else VinylColors.SecondaryInk
                        )
                    }
                }
            }

            if (category == FeedbackCategory.BUG) {
                OutlinedTextField(
                    value = bugDetail,
                    onValueChange = { bugDetail = it },
                    label = { Text("遇到的问题或复现步骤") },
                    placeholder = { Text("例如：在播放页切换 192k 音质后无法拖动进度条…") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it },
                    label = { Text("称呼或联系方式（选填）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { includeContext = !includeContext }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = includeContext, onCheckedChange = { includeContext = it })
                    Text(
                        text = "附带版本、机型与当前曲目信息（不含账号密码）",
                        style = MaterialTheme.typography.bodySmall,
                        color = VinylColors.SecondaryInk,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                OutlinedTextField(
                    value = songTitle,
                    onValueChange = { songTitle = it },
                    label = { Text("歌曲名称") },
                    placeholder = { Text("例如：晴天") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = songArtist,
                    onValueChange = { songArtist = it },
                    label = { Text("歌手名（选填）") },
                    placeholder = { Text("例如：周杰伦") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = songNote,
                    onValueChange = { songNote = it },
                    label = { Text("备注：专辑 / Live 版本（选填）") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Collapsible feedback endpoint bar (auto-derived from server domain, editable for custom VPS)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VinylColors.ElevatedCard)
                    .clickable { showEndpointEditor = !showEndpointEditor }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "接收接口",
                        style = MaterialTheme.typography.labelSmall,
                        color = VinylColors.SecondaryInk
                    )
                    Text(
                        text = endpointUrl.ifBlank { "尚未设置，点击填写反馈接口地址" },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (endpointUrl.isBlank()) VinylColors.Rose else VinylColors.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = { showEndpointEditor = !showEndpointEditor },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text(if (showEndpointEditor) "收起" else "修改")
                }
            }

            if (showEndpointEditor) {
                OutlinedTextField(
                    value = endpointUrl,
                    onValueChange = { endpointUrl = it },
                    label = { Text("VPS 反馈接口地址") },
                    placeholder = { Text("https://music.你的域名.com/api/feedback") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = {
                    val titleText = when (category) {
                        FeedbackCategory.BUG -> bugDetail.trim().lineSequence().firstOrNull().orEmpty().take(60)
                        FeedbackCategory.MISSING_SONG -> listOf(songTitle.trim(), songArtist.trim())
                            .filter { it.isNotEmpty() }
                            .joinToString(" - ")
                    }
                    val detailText = when (category) {
                        FeedbackCategory.BUG -> bugDetail.trim()
                        FeedbackCategory.MISSING_SONG -> buildString {
                            append("歌名：").append(songTitle.trim())
                            if (songArtist.isNotBlank()) append("\n歌手：").append(songArtist.trim())
                            if (songNote.isNotBlank()) append("\n备注：").append(songNote.trim())
                        }
                    }
                    onSubmit(
                        endpointUrl.trim(),
                        category,
                        titleText,
                        detailText,
                        contact.trim(),
                        category == FeedbackCategory.BUG && includeContext
                    )
                },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = VinylColors.OnAccent
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("提交中…")
                } else {
                    Text(if (category == FeedbackCategory.BUG) "提交 Bug 反馈" else "提交缺歌登记")
                }
            }
        }
    }
}
