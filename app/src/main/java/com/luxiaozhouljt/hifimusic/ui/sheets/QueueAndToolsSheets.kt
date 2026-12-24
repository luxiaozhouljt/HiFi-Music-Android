package com.luxiaozhouljt.hifimusic.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxiaozhouljt.hifimusic.core.model.PlaybackMode
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.UserPlaylist
import com.luxiaozhouljt.hifimusic.player.EqBandState
import com.luxiaozhouljt.hifimusic.player.SleepTimerMode
import com.luxiaozhouljt.hifimusic.ui.components.QualityBadgePill
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import java.util.Locale
import kotlin.math.roundToInt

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
    var draggedKey by remember { mutableStateOf<String?>(null) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }

    // Safe occurrence-disambiguated unique keys so duplicates can never crash LazyColumn
    val queueKeyedItems = remember(queue.tracks) {
        val counts = HashMap<String, Int>(queue.tracks.size)
        queue.tracks.map { track ->
            val occ = counts.getOrDefault(track.stableKey, 0)
            counts[track.stableKey] = occ + 1
            "q_${track.stableKey}_$occ" to track
        }
    }
    val currentQueueSize by rememberUpdatedState(queue.tracks.size)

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
                Text(
                    text = "播放队列 · ${queue.tracks.size}",
                    style = MaterialTheme.typography.titleLarge,
                    color = VinylColors.MistText,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onCycleMode) {
                    val modeName = when (queue.mode) {
                        PlaybackMode.SEQUENTIAL -> "顺序播放"
                        PlaybackMode.REPEAT_ALL -> "列表循环"
                        PlaybackMode.REPEAT_ONE -> "单曲循环"
                        PlaybackMode.SHUFFLE -> "随机播放"
                    }
                    Text(modeName, color = VinylColors.ChampagneGold)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(
                    items = queueKeyedItems,
                    key = { _, pair -> pair.first }
                ) { index, (itemKey, track) ->
                    val isCurrent = index == queue.currentIndex
                    val isDraggingThis = itemKey == draggedKey
                    val latestIndex by rememberUpdatedState(index)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isDraggingThis -> VinylColors.AmberContainer
                                    isCurrent -> VinylColors.AmberGold.copy(alpha = 0.14f)
                                    else -> Color.Transparent
                                }
                            )
                            .clickable { onPlayIndex(latestIndex) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .pointerInput(itemKey) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggedKey = itemKey
                                            dragAccumulatedY = 0f
                                        },
                                        onDragEnd = {
                                            draggedKey = null
                                            dragAccumulatedY = 0f
                                        },
                                        onDragCancel = {
                                            draggedKey = null
                                            dragAccumulatedY = 0f
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragAccumulatedY += dragAmount.y
                                            val curIdx = latestIndex
                                            val lastIdx = currentQueueSize - 1
                                            if (dragAccumulatedY > 110f && curIdx in 0 until lastIdx) {
                                                onMoveTrack(curIdx, curIdx + 1)
                                                dragAccumulatedY = 0f
                                            } else if (dragAccumulatedY < -110f && curIdx > 0) {
                                                onMoveTrack(curIdx, curIdx - 1)
                                                dragAccumulatedY = 0f
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.DragHandle, contentDescription = null, tint = VinylColors.DimText, modifier = Modifier.size(18.dp))
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 14.sp
                                ),
                                color = if (isCurrent) VinylColors.ChampagneGold else VinylColors.MistText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                            IconButton(onClick = { onMoveTrack(index, index - 1) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "上移", tint = VinylColors.DimText, modifier = Modifier.size(15.dp))
                            }
                        }
                        if (index < queue.tracks.lastIndex) {
                            IconButton(onClick = { onMoveTrack(index, index + 1) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "下移", tint = VinylColors.DimText, modifier = Modifier.size(15.dp))
                            }
                        }
                        IconButton(onClick = { onRemoveAt(index) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "移除", tint = VinylColors.MutedSlateText, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Midnight Echo EQ Studio — 1:1 vertical glowing faders, luminous preset pills,
 * and real hardware BassBoost control.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EqualizerBottomSheet(
    uiState: MusicUiState,
    onDismiss: () -> Unit,
    onSetEqEnabled: (Boolean) -> Unit,
    onSelectEqPreset: (Int) -> Unit,
    onSetEqBandLevel: (Int, Int) -> Unit,
    onSetBassBoostEnabled: (Boolean) -> Unit,
    onSetBassBoostStrength: (Int) -> Unit,
    onSetStereoBalance: (Float) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val eq = uiState.equalizer

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VinylColors.ObsidianBg,
        contentColor = VinylColors.MistText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "均衡器",
                        style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                        color = VinylColors.MistText
                    )
                    eq.unavailableReason?.let {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(it, style = MaterialTheme.typography.labelMedium, color = VinylColors.MutedSlateText)
                    }
                }
                Switch(
                    checked = eq.enabled,
                    onCheckedChange = onSetEqEnabled,
                    enabled = eq.isSupported,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VinylColors.OnAcidLime,
                        checkedTrackColor = VinylColors.AcidLime,
                        uncheckedThumbColor = VinylColors.MutedSlateText,
                        uncheckedTrackColor = VinylColors.ElevatedCard
                    )
                )
            }

            if (eq.isSupported && eq.bands.isNotEmpty()) {
                // Vertical Glowing Studio Faders
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = VinylColors.SlateCard,
                    border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        eq.bands.forEach { band ->
                            VerticalEqFaderColumn(
                                band = band,
                                minMb = eq.minLevelMb,
                                maxMb = eq.maxLevelMb,
                                enabled = eq.enabled,
                                onChangeLevel = { newMb -> onSetEqBandLevel(band.bandIndex, newMb) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Presets
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("预设", style = MaterialTheme.typography.titleMedium, color = VinylColors.MutedSlateText)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        eq.presets.forEachIndexed { idx, presetName ->
                            val selected = idx == eq.selectedPresetIndex
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) VinylColors.AmberContainer else VinylColors.SlateCard,
                                border = BorderStroke(
                                    0.9.dp,
                                    if (selected) VinylColors.AmberGold else VinylColors.HairlineBorder
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectEqPreset(idx) }
                            ) {
                                Text(
                                    text = presetName,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (selected) VinylColors.ChampagneGold else VinylColors.MutedSlateText,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Real Hardware Bass Boost Card
            if (eq.bassBoostSupported) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = VinylColors.SlateCard,
                    border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(VinylColors.AmberContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = VinylColors.ChampagneGold,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "低音增强",
                                style = MaterialTheme.typography.titleMedium,
                                color = VinylColors.MistText,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = eq.bassBoostEnabled,
                                onCheckedChange = onSetBassBoostEnabled,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = VinylColors.OnAcidLime,
                                    checkedTrackColor = VinylColors.AcidLime,
                                    uncheckedThumbColor = VinylColors.MutedSlateText,
                                    uncheckedTrackColor = VinylColors.ElevatedCard
                                )
                            )
                        }
                        if (eq.bassBoostEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Slider(
                                    value = eq.bassBoostStrength.toFloat(),
                                    onValueChange = { onSetBassBoostStrength(it.roundToInt()) },
                                    valueRange = 0f..1000f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = VinylColors.ChampagneGold,
                                        activeTrackColor = VinylColors.AmberGold,
                                        inactiveTrackColor = VinylColors.SurfaceHighlight
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${eq.bassBoostStrength / 10}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VinylColors.ChampagneGold,
                                    modifier = Modifier.width(36.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Real Stereo Balance Card (exact bottom card from Midnight Echo EQ Studio)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VinylColors.SlateCard,
                border = BorderStroke(0.8.dp, VinylColors.HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                StereoBalanceControl(
                    balance = uiState.stereoBalance,
                    onBalanceChange = onSetStereoBalance
                )
            }
        }
    }
}

@Composable
private fun StereoBalanceControl(
    balance: Float,
    onBalanceChange: (Float) -> Unit
) {
    val pct = (balance * 100f).roundToInt().coerceIn(-100, 100)
    val readout = when {
        pct == 0 -> "0"
        pct < 0 -> "L ${-pct}"
        else -> "R $pct"
    }

    fun mapXToBalance(xPx: Float, widthPx: Float): Float {
        val raw = ((xPx / widthPx.coerceAtLeast(1f)) * 2f - 1f).coerceIn(-1f, 1f)
        return if (kotlin.math.abs(raw) < 0.06f) 0f else raw
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "声道平衡",
            style = MaterialTheme.typography.titleMedium,
            color = VinylColors.MistText
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "L",
                style = MaterialTheme.typography.labelMedium,
                color = VinylColors.MutedSlateText,
                modifier = Modifier.width(18.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(28.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { onBalanceChange(0f) },
                            onTap = { offset -> onBalanceChange(mapXToBalance(offset.x, size.width.toFloat())) }
                        )
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            onBalanceChange(mapXToBalance(change.position.x, size.width.toFloat()))
                        }
                    }
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val cy = size.height / 2f
                    val frac = ((balance + 1f) / 2f).coerceIn(0f, 1f)
                    val thumbX = (size.width * frac).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx())

                    drawLine(
                        color = Color(0xFF28304B),
                        start = Offset(0f, cy),
                        end = Offset(size.width, cy),
                        strokeWidth = 2.dp.toPx()
                    )

                    val ticks = 12
                    for (t in 0..ticks) {
                        val tx = size.width * (t.toFloat() / ticks)
                        val tickH = if (t == ticks / 2) 10.dp.toPx() else 5.dp.toPx()
                        drawLine(
                            color = Color(0xFF343D5E),
                            start = Offset(tx, cy - tickH / 2f),
                            end = Offset(tx, cy + tickH / 2f),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val midX = size.width / 2f
                    if (kotlin.math.abs(thumbX - midX) > 2f) {
                        drawLine(
                            color = VinylColors.AmberGold,
                            start = Offset(midX, cy),
                            end = Offset(thumbX, cy),
                            strokeWidth = 2.6.dp.toPx()
                        )
                    }

                    drawCircle(
                        color = VinylColors.AmberGold.copy(alpha = 0.42f),
                        radius = 11.dp.toPx(),
                        center = Offset(thumbX, cy)
                    )
                    drawCircle(
                        color = VinylColors.ChampagneGold,
                        radius = 5.5.dp.toPx(),
                        center = Offset(thumbX, cy)
                    )
                }
            }
            Text(
                text = "R",
                style = MaterialTheme.typography.labelMedium,
                color = VinylColors.MutedSlateText,
                modifier = Modifier.width(18.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.End
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = readout,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = VinylColors.AcidLime
        )
    }
}

@Composable
private fun VerticalEqFaderColumn(
    band: EqBandState,
    minMb: Int,
    maxMb: Int,
    enabled: Boolean,
    onChangeLevel: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val span = (maxMb - minMb).coerceAtLeast(1)
    val fraction = ((band.levelMb - minMb).toFloat() / span.toFloat()).coerceIn(0f, 1f)

    fun mapYToMb(yPx: Float, heightPx: Float): Int {
        val pad = 16f
        val usable = (heightPx - pad * 2f).coerceAtLeast(1f)
        val norm = 1f - ((yPx - pad) / usable).coerceIn(0f, 1f)
        return (minMb + norm * span).roundToInt().coerceIn(minMb, maxMb)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = band.label,
            style = MaterialTheme.typography.labelSmall,
            color = VinylColors.MutedSlateText,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .width(46.dp)
                .height(168.dp)
                .pointerInput(enabled, minMb, maxMb, band.bandIndex) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        onChangeLevel(mapYToMb(offset.y, size.height.toFloat()))
                    }
                }
                .pointerInput(enabled, minMb, maxMb, band.bandIndex) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        onChangeLevel(mapYToMb(change.position.y, size.height.toFloat()))
                    }
                }
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val centerX = size.width / 2f
                val padY = 16.dp.toPx()
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                val trackW = 4.dp.toPx()
                val thumbY = padY + (1f - fraction) * usableH

                // Bilateral console tick marks flanking the fader track (exact EQ Studio detail)
                val tickCount = 9
                for (t in 0 until tickCount) {
                    val ty = padY + (t.toFloat() / (tickCount - 1)) * usableH
                    val tickLen = if (t == tickCount / 2) 6.dp.toPx() else 4.dp.toPx()
                    val tickGap = 9.dp.toPx()
                    val tickColor = Color(0xFF2B324E).copy(alpha = 0.85f)
                    drawLine(
                        color = tickColor,
                        start = Offset(centerX - tickGap - tickLen, ty),
                        end = Offset(centerX - tickGap, ty),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = tickColor,
                        start = Offset(centerX + tickGap, ty),
                        end = Offset(centerX + tickGap + tickLen, ty),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Background recessed fader track
                drawRoundRect(
                    color = Color(0xFF0E111B),
                    topLeft = Offset(centerX - trackW / 2f, padY),
                    size = Size(trackW, usableH),
                    cornerRadius = CornerRadius(trackW, trackW)
                )

                // Active glowing violet -> electric blue track from bottom to thumb
                val activeH = (padY + usableH - thumbY).coerceAtLeast(0f)
                if (enabled && activeH > 1f) {
                    drawRoundRect(
                        color = VinylColors.AmberGold.copy(alpha = 0.28f),
                        topLeft = Offset(centerX - trackW * 1.4f, thumbY),
                        size = Size(trackW * 2.8f, activeH),
                        cornerRadius = CornerRadius(trackW * 2f, trackW * 2f)
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(VinylColors.CyanSpark, VinylColors.AmberGold, VinylColors.IndigoDeep),
                            startY = thumbY,
                            endY = padY + usableH
                        ),
                        topLeft = Offset(centerX - trackW / 2f, thumbY),
                        size = Size(trackW, activeH),
                        cornerRadius = CornerRadius(trackW, trackW)
                    )
                }

                // Vertical matte console fader knob + centered glowing violet-blue LED bar (exact EQ Studio detail)
                val capW = 20.dp.toPx()
                val capH = 26.dp.toPx()
                if (enabled) {
                    drawCircle(
                        color = VinylColors.AmberGold.copy(alpha = 0.30f),
                        radius = 18.dp.toPx(),
                        center = Offset(centerX, thumbY)
                    )
                }
                drawRoundRect(
                    color = if (enabled) Color(0xFF22262C) else Color(0xFF1A1D22),
                    topLeft = Offset(centerX - capW / 2f, thumbY - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
                drawRoundRect(
                    color = if (enabled) VinylColors.AcidLime else VinylColors.DimText,
                    topLeft = Offset(centerX - capW * 0.28f, thumbY - 1.5.dp.toPx()),
                    size = Size(capW * 0.56f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = String.format(Locale.US, "%+.1f", band.levelMb / 100f),
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) VinylColors.ChampagneGold else VinylColors.DimText,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerBottomSheet(
    uiState: MusicUiState,
    onDismiss: () -> Unit,
    onSetSleepTimer: (SleepTimerMode, Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val statusText = when (uiState.sleepTimer.mode) {
        SleepTimerMode.OFF -> "未开启"
        SleepTimerMode.STOP_AFTER_TRACK -> "本首播完后停止"
        SleepTimerMode.COUNTDOWN -> {
            val m = uiState.sleepTimer.remainingSeconds / 60
            val s = uiState.sleepTimer.remainingSeconds % 60
            "剩余 ${String.format(Locale.US, "%02d:%02d", m, s)}"
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VinylColors.SlateCard,
        contentColor = VinylColors.MistText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("睡眠定时", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText, modifier = Modifier.weight(1f))
                Text(statusText, style = MaterialTheme.typography.labelMedium, color = VinylColors.ChampagneGold)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val chipColors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VinylColors.AmberContainer,
                    selectedLabelColor = VinylColors.ChampagneGold,
                    containerColor = VinylColors.ElevatedCard,
                    labelColor = VinylColors.MutedSlateText
                )
                FilterChip(
                    selected = uiState.sleepTimer.mode == SleepTimerMode.OFF,
                    onClick = { onSetSleepTimer(SleepTimerMode.OFF, 0) },
                    label = { Text("关闭") },
                    colors = chipColors,
                    border = null
                )
                listOf(15, 30, 45, 60, 90).forEach { min ->
                    FilterChip(
                        selected = uiState.sleepTimer.mode == SleepTimerMode.COUNTDOWN &&
                            (uiState.sleepTimer.remainingSeconds + 59) / 60 == min,
                        onClick = { onSetSleepTimer(SleepTimerMode.COUNTDOWN, min) },
                        label = { Text("${min} 分钟") },
                        colors = chipColors,
                        border = null
                    )
                }
                FilterChip(
                    selected = uiState.sleepTimer.mode == SleepTimerMode.STOP_AFTER_TRACK,
                    onClick = { onSetSleepTimer(SleepTimerMode.STOP_AFTER_TRACK, 0) },
                    label = { Text("播完本首停止") },
                    colors = chipColors,
                    border = null
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaybackSpeedBottomSheet(
    uiState: MusicUiState,
    onDismiss: () -> Unit,
    onSetSpeed: (Float) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("播放倍速", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText, modifier = Modifier.weight(1f))
                Text(
                    text = String.format(Locale.US, "%.2gx", uiState.playbackSpeed),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = VinylColors.ChampagneGold
                )
            }

            Surface(shape = RoundedCornerShape(16.dp), color = VinylColors.ElevatedCard) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Slider(
                        value = uiState.playbackSpeed,
                        onValueChange = { raw ->
                            val snapped = (kotlin.math.round(raw * 20f) / 20f).coerceIn(0.5f, 2.0f)
                            onSetSpeed(snapped)
                        },
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = VinylColors.ChampagneGold,
                            activeTrackColor = VinylColors.AmberGold,
                            inactiveTrackColor = VinylColors.SurfaceHighlight
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("0.5x", style = MaterialTheme.typography.labelSmall, color = VinylColors.DimText)
                        Text("1.0x", style = MaterialTheme.typography.labelSmall, color = VinylColors.DimText)
                        Text("2.0x", style = MaterialTheme.typography.labelSmall, color = VinylColors.DimText)
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                speeds.forEach { spd ->
                    FilterChip(
                        selected = kotlin.math.abs(uiState.playbackSpeed - spd) < 0.01f,
                        onClick = { onSetSpeed(spd) },
                        label = { Text("${spd}x") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VinylColors.AmberContainer,
                            selectedLabelColor = VinylColors.ChampagneGold,
                            containerColor = VinylColors.ElevatedCard,
                            labelColor = VinylColors.MutedSlateText
                        ),
                        border = null
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CacheManagementBottomSheet(
    uiState: MusicUiState,
    onDismiss: () -> Unit,
    onClearCaches: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VinylColors.SlateCard,
        contentColor = VinylColors.MistText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("缓存空间", style = MaterialTheme.typography.titleLarge, color = VinylColors.MistText, modifier = Modifier.weight(1f))
                Text(
                    text = formatMb(uiState.cacheStats.totalBytes),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = VinylColors.ChampagneGold
                )
            }

            Surface(shape = RoundedCornerShape(16.dp), color = VinylColors.ElevatedCard) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("离线音频缓存", style = MaterialTheme.typography.bodyLarge, color = VinylColors.MistText)
                            Text("已缓存 ${uiState.cachedTrackKeys.size} 首远程曲目", style = MaterialTheme.typography.labelMedium, color = VinylColors.MutedSlateText)
                        }
                        Text(formatMb(uiState.cacheStats.audioCacheBytes), style = MaterialTheme.typography.titleMedium, color = VinylColors.MistText)
                    }

                    HorizontalDivider(color = VinylColors.SubtleDivider)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("封面图片缓存", style = MaterialTheme.typography.bodyLarge, color = VinylColors.MistText)
                            Text("专辑与歌手缩略图", style = MaterialTheme.typography.labelMedium, color = VinylColors.MutedSlateText)
                        }
                        Text(formatMb(uiState.cacheStats.imageCacheBytes), style = MaterialTheme.typography.titleMedium, color = VinylColors.MistText)
                    }
                }
            }

            Button(
                onClick = onClearCaches,
                enabled = !uiState.isClearingCache && uiState.cacheStats.totalBytes > 0L,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VinylColors.AcidLime,
                    contentColor = VinylColors.OnAcidLime,
                    disabledContainerColor = VinylColors.ElevatedCard,
                    disabledContentColor = VinylColors.DimText
                ),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        uiState.isClearingCache -> "清理中…"
                        uiState.cacheStats.totalBytes <= 0L -> "暂无可清理缓存"
                        else -> "清理全部缓存"
                    },
                    fontWeight = FontWeight.SemiBold
                )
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
        title = { Text("导入歌单", color = VinylColors.MistText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onPickFile()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = VinylColors.ChampagneGold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("选择本地 M3U / JSON 文件", color = VinylColors.ChampagneGold)
                }
                HorizontalDivider(color = VinylColors.SubtleDivider)
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    singleLine = true,
                    placeholder = { Text("歌单名称", color = VinylColors.DimText) },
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
                    maxLines = 6,
                    placeholder = { Text("粘贴 M3U / JSON 或音频链接", color = VinylColors.DimText) },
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
                colors = ButtonDefaults.buttonColors(containerColor = VinylColors.AcidLime, contentColor = VinylColors.OnAcidLime)
            ) {
                Text("导入", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = VinylColors.MutedSlateText) }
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
        title = { Text("加入歌单", color = VinylColors.MistText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        placeholder = { Text("新建歌单", color = VinylColors.DimText) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VinylColors.AmberGold,
                            unfocusedBorderColor = VinylColors.HairlineBorder,
                            focusedTextColor = VinylColors.MistText,
                            unfocusedTextColor = VinylColors.MistText
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        enabled = newName.isNotBlank(),
                        onClick = {
                            onCreateAndAdd(newName.trim())
                            onDismiss()
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "创建", tint = VinylColors.ChampagneGold)
                    }
                }
                if (playlists.isNotEmpty()) {
                    HorizontalDivider(color = VinylColors.SubtleDivider)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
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
            TextButton(onClick = onDismiss) { Text("关闭", color = VinylColors.MutedSlateText) }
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
        title = { Text("扫描过滤", color = VinylColors.MistText) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("忽略短音频", style = MaterialTheme.typography.titleMedium, color = VinylColors.MistText)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0L to "关闭", 15_000L to "< 15秒", 30_000L to "< 30秒", 60_000L to "< 60秒").forEach { (ms, label) ->
                        FilterChip(
                            selected = minDurationMs == ms,
                            onClick = { onSelectMinDuration(ms) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VinylColors.AmberContainer,
                                selectedLabelColor = VinylColors.ChampagneGold
                            ),
                            border = null
                        )
                    }
                }
                if (discoveredFolders.isNotEmpty()) {
                    HorizontalDivider(color = VinylColors.SubtleDivider)
                    Text("屏蔽目录", style = MaterialTheme.typography.titleMedium, color = VinylColors.MistText)
                    discoveredFolders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleFolder(folder) }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = folder in excludedFolders,
                                onCheckedChange = { onToggleFolder(folder) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = VinylColors.AcidLime,
                                    checkmarkColor = VinylColors.OnAcidLime
                                )
                            )
                            Text(folder, color = VinylColors.MistText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = VinylColors.AcidLime, contentColor = VinylColors.OnAcidLime)
            ) {
                Text("完成", fontWeight = FontWeight.Bold)
            }
        }
    )
}

private fun formatMb(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}
