package com.luxiaozhouljt.hifimusic.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.model.PlaybackMode
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.UserPlaylist
import com.luxiaozhouljt.hifimusic.player.SleepTimerMode
import com.luxiaozhouljt.hifimusic.ui.components.QualityBadgePill
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    uiState: MusicUiState,
    onDismiss: () -> Unit,
    onPlayIndex: (Int) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onCycleMode: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val queue = uiState.queueState
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VinylColors.SlateCard,
        contentColor = VinylColors.MistText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "当前播放队列（${queue.tracks.size}）",
                        style = MaterialTheme.typography.titleLarge,
                        color = VinylColors.MistText
                    )
                    Text(
                        text = "长按左侧手柄可拖拽排序，或点击上下箭头微调",
                        style = MaterialTheme.typography.labelMedium,
                        color = VinylColors.MutedSlateText
                    )
                }
                OutlinedButton(
                    onClick = onCycleMode,
                    border = BorderStroke(0.8.dp, VinylColors.AmberGold.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    val modeName = when (queue.mode) {
                        PlaybackMode.SEQUENTIAL -> "顺序播放"
                        PlaybackMode.REPEAT_ALL -> "列表循环"
                        PlaybackMode.REPEAT_ONE -> "单曲循环"
                        PlaybackMode.SHUFFLE -> "无重复随机"
                    }
                    Text(modeName, color = VinylColors.ChampagneGold, style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(
                    items = queue.tracks,
                    key = { _, track -> "q_${track.stableKey}" }
                ) { index, track ->
                    val isCurrent = index == queue.currentIndex
                    val isDraggingThis = index == draggedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isDraggingThis -> VinylColors.AmberContainer
                                    isCurrent -> VinylColors.AmberGold.copy(alpha = 0.12f)
                                    else -> Color.Transparent
                                }
                            )
                            .clickable { onPlayIndex(index) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .pointerInput(index, queue.tracks.size) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggedIndex = index
                                            dragAccumulatedY = 0f
                                        },
                                        onDragEnd = {
                                            draggedIndex = -1
                                            dragAccumulatedY = 0f
                                        },
                                        onDragCancel = {
                                            draggedIndex = -1
                                            dragAccumulatedY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragAccumulatedY += dragAmount.y
                                            val thresholdPx = 110f
                                            if (dragAccumulatedY > thresholdPx && draggedIndex in 0 until queue.tracks.lastIndex) {
                                                val target = draggedIndex + 1
                                                onMoveTrack(draggedIndex, target)
                                                draggedIndex = target
                                                dragAccumulatedY = 0f
                                            } else if (dragAccumulatedY < -thresholdPx && draggedIndex > 0) {
                                                val target = draggedIndex - 1
                                                onMoveTrack(draggedIndex, target)
                                                draggedIndex = target
                                                dragAccumulatedY = 0f
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = "长按拖拽排序",
                                tint = VinylColors.DimText,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 14.sp
                                ),
                                color = if (isCurrent) VinylColors.AmberGold else VinylColors.MistText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QualityBadgePill(quality = track.qualityInfo)
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VinylColors.MutedSlateText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (index > 0) {
                            IconButton(
                                onClick = { onMoveTrack(index, index - 1) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    contentDescription = "上移",
                                    tint = VinylColors.DimText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (index < queue.tracks.lastIndex) {
                            IconButton(
                                onClick = { onMoveTrack(index, index + 1) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowDownward,
                                    contentDescription = "下移",
                                    tint = VinylColors.DimText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onRemoveAt(index) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "移出队列",
                                tint = VinylColors.MutedSlateText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AudioToolsBottomSheet(
    uiState: MusicUiState,
    onDismiss: () -> Unit,
    onSetEqEnabled: (Boolean) -> Unit,
    onSelectEqPreset: (Int) -> Unit,
    onSetEqBandLevel: (Int, Int) -> Unit,
    onSetSleepTimer: (SleepTimerMode, Int) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onClearCaches: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val eq = uiState.equalizer
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VinylColors.SlateCard,
        contentColor = VinylColors.MistText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "声学引擎与实用工具",
                style = MaterialTheme.typography.titleLarge,
                color = VinylColors.MistText
            )

            // 1. Hardware Equalizer
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VinylColors.ElevatedCard,
                border = BorderStroke(0.75.dp, VinylColors.HairlineBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "硬件多频段均衡器 (AudioFX)",
                                style = MaterialTheme.typography.titleMedium,
                                color = VinylColors.MistText
                            )
                            Text(
                                text = eq.unavailableReason ?: "直接绑定 ExoPlayer 音频会话实时生效",
                                style = MaterialTheme.typography.labelMedium,
                                color = VinylColors.MutedSlateText
                            )
                        }
                        Switch(
                            checked = eq.enabled,
                            onCheckedChange = onSetEqEnabled,
                            enabled = eq.isSupported,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VinylColors.ObsidianBg,
                                checkedTrackColor = VinylColors.AmberGold
                            )
                        )
                    }

                    if (eq.isSupported) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            eq.presets.forEachIndexed { idx, presetName ->
                                val selected = idx == eq.selectedPresetIndex
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectEqPreset(idx) },
                                    label = { Text(presetName, style = MaterialTheme.typography.labelMedium) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VinylColors.AmberContainer,
                                        selectedLabelColor = VinylColors.ChampagneGold,
                                        containerColor = VinylColors.SlateCard,
                                        labelColor = VinylColors.MutedSlateText
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        eq.bands.forEach { band ->
                            val dbValue = band.levelMb / 100f
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = band.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VinylColors.MutedSlateText,
                                    modifier = Modifier.width(50.dp)
                                )
                                Slider(
                                    value = band.levelMb.toFloat(),
                                    onValueChange = { onSetEqBandLevel(band.bandIndex, it.toInt()) },
                                    valueRange = eq.minLevelMb.toFloat()..eq.maxLevelMb.toFloat(),
                                    enabled = eq.enabled,
                                    colors = SliderDefaults.colors(
                                        thumbColor = VinylColors.ChampagneGold,
                                        activeTrackColor = VinylColors.AmberGold,
                                        inactiveTrackColor = VinylColors.HairlineBorder
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = String.format(Locale.US, "%+.1fdB", dbValue),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (eq.enabled) VinylColors.ChampagneGold else VinylColors.DimText,
                                    modifier = Modifier.width(50.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Sleep Timer
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VinylColors.ElevatedCard,
                border = BorderStroke(0.75.dp, VinylColors.HairlineBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    val statusText = when (uiState.sleepTimer.mode) {
                        SleepTimerMode.OFF -> "未开启"
                        SleepTimerMode.STOP_AFTER_TRACK -> "播完本首曲目后自动停止"
                        SleepTimerMode.COUNTDOWN -> {
                            val m = uiState.sleepTimer.remainingSeconds / 60
                            val s = uiState.sleepTimer.remainingSeconds % 60
                            String.format(Locale.US, "剩余 %02d:%02d 后停止", m, s)
                        }
                    }
                    Text("睡眠定时关闭", style = MaterialTheme.typography.titleMedium, color = VinylColors.MistText)
                    Text(statusText, style = MaterialTheme.typography.labelMedium, color = VinylColors.AmberGold)
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = uiState.sleepTimer.mode == SleepTimerMode.OFF,
                            onClick = { onSetSleepTimer(SleepTimerMode.OFF, 0) },
                            label = { Text("关闭") }
                        )
                        listOf(15, 30, 45, 60).forEach { min ->
                            FilterChip(
                                selected = uiState.sleepTimer.mode == SleepTimerMode.COUNTDOWN &&
                                    (uiState.sleepTimer.remainingSeconds + 59) / 60 == min,
                                onClick = { onSetSleepTimer(SleepTimerMode.COUNTDOWN, min) },
                                label = { Text("${min} 分钟") }
                            )
                        }
                        FilterChip(
                            selected = uiState.sleepTimer.mode == SleepTimerMode.STOP_AFTER_TRACK,
                            onClick = { onSetSleepTimer(SleepTimerMode.STOP_AFTER_TRACK, 0) },
                            label = { Text("播完本首停止") }
                        )
                    }
                }
            }

            // 3. Playback Speed
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VinylColors.ElevatedCard,
                border = BorderStroke(0.75.dp, VinylColors.HairlineBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "倍速播放（${String.format(Locale.US, "%.2gx", uiState.playbackSpeed)}）",
                        style = MaterialTheme.typography.titleMedium,
                        color = VinylColors.MistText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        speeds.forEach { spd ->
                            val selected = kotlin.math.abs(uiState.playbackSpeed - spd) < 0.01f
                            FilterChip(
                                selected = selected,
                                onClick = { onSetSpeed(spd) },
                                label = { Text("${spd}x") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VinylColors.AmberContainer,
                                    selectedLabelColor = VinylColors.ChampagneGold
                                )
                            )
                        }
                    }
                }
            }

            // 4. Real Disk Cache Stats & Clean
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VinylColors.ElevatedCard,
                border = BorderStroke(0.75.dp, VinylColors.HairlineBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("离线缓存管理", style = MaterialTheme.typography.titleMedium, color = VinylColors.MistText)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "音频缓存 ${formatMb(uiState.cacheStats.audioCacheBytes)} · 封面 ${formatMb(uiState.cacheStats.imageCacheBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = VinylColors.MutedSlateText
                        )
                    }
                    OutlinedButton(
                        onClick = onClearCaches,
                        enabled = !uiState.isClearingCache,
                        border = BorderStroke(0.8.dp, VinylColors.AmberGold.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = VinylColors.AmberGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (uiState.isClearingCache) "清理中…" else "清理缓存",
                            color = VinylColors.ChampagneGold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ImportPlaylistDialog(
    onDismiss: () -> Unit,
    onPickFile: () -> Unit,
    onImportText: (rawContent: String, name: String) -> Unit
) {
    var playlistName by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VinylColors.ElevatedCard,
        title = { Text("导入外部歌单或流媒体", color = VinylColors.MistText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onPickFile()
                    },
                    border = BorderStroke(0.9.dp, VinylColors.AmberGold.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = VinylColors.AmberGold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("从手机文件选择 .m3u / .m3u8 / .json", color = VinylColors.ChampagneGold)
                }
                HorizontalDivider(color = VinylColors.HairlineBorder)
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    singleLine = true,
                    placeholder = { Text("歌单名称（选填）", color = VinylColors.DimText) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VinylColors.AmberGold,
                        unfocusedBorderColor = VinylColors.HairlineBorder,
                        focusedTextColor = VinylColors.MistText,
                        unfocusedTextColor = VinylColors.MistText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    minLines = 4,
                    maxLines = 7,
                    placeholder = {
                        Text(
                            "粘贴 M3U8 内容、JSON 歌单或每行一个音频直链 (https://...)",
                            color = VinylColors.DimText,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VinylColors.AmberGold,
                        unfocusedBorderColor = VinylColors.HairlineBorder,
                        focusedTextColor = VinylColors.MistText,
                        unfocusedTextColor = VinylColors.MistText
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onImportText(rawText, playlistName.ifBlank { "导入歌单" })
                    onDismiss()
                },
                enabled = rawText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VinylColors.AmberGold,
                    contentColor = VinylColors.ObsidianBg
                )
            ) {
                Text("立即导入", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = VinylColors.MutedSlateText)
            }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    track: Track,
    playlists: List<UserPlaylist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (String) -> Unit,
    onCreateAndAdd: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VinylColors.ElevatedCard,
        title = {
            Text(
                text = "加入歌单",
                color = VinylColors.MistText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VinylColors.AmberGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        placeholder = { Text("新建歌单并加入", color = VinylColors.DimText) },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        enabled = newName.isNotBlank(),
                        onClick = {
                            onCreateAndAdd(newName.trim())
                            onDismiss()
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "创建", tint = VinylColors.AmberGold)
                    }
                }
                if (playlists.isNotEmpty()) {
                    HorizontalDivider(color = VinylColors.HairlineBorder)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        playlists.forEach { pl ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = VinylColors.SlateCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        onSelectPlaylist(pl.id)
                                        onDismiss()
                                    }
                            ) {
                                Text(
                                    text = pl.name,
                                    color = VinylColors.MistText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = VinylColors.MutedSlateText)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LocalScanFilterDialog(
    minDurationMs: Long,
    discoveredFolders: List<String>,
    excludedFolders: Set<String>,
    onDismiss: () -> Unit,
    onSelectMinDuration: (Long) -> Unit,
    onToggleFolder: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VinylColors.ElevatedCard,
        title = { Text("本地扫库过滤规则", color = VinylColors.MistText) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("过滤短音频 / 提示音", style = MaterialTheme.typography.titleMedium, color = VinylColors.MistText)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0L to "不过滤", 15_000L to "< 15 秒", 30_000L to "< 30 秒", 60_000L to "< 60 秒").forEach { (ms, label) ->
                        FilterChip(
                            selected = minDurationMs == ms,
                            onClick = { onSelectMinDuration(ms) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VinylColors.AmberContainer,
                                selectedLabelColor = VinylColors.ChampagneGold
                            )
                        )
                    }
                }
                HorizontalDivider(color = VinylColors.HairlineBorder)
                Text("屏蔽指定文件夹", style = MaterialTheme.typography.titleMedium, color = VinylColors.MistText)
                if (discoveredFolders.isEmpty()) {
                    Text("扫描本地音频后可在此勾选需要屏蔽的目录。", style = MaterialTheme.typography.bodyMedium, color = VinylColors.MutedSlateText)
                } else {
                    discoveredFolders.forEach { folder ->
                        val isExcluded = folder in excludedFolders
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleFolder(folder) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isExcluded,
                                onCheckedChange = { onToggleFolder(folder) },
                                colors = CheckboxDefaults.colors(checkedColor = VinylColors.AmberGold)
                            )
                            Text(
                                text = folder,
                                color = VinylColors.MistText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VinylColors.AmberGold,
                    contentColor = VinylColors.ObsidianBg
                )
            ) {
                Text("完成", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

private fun formatMb(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
