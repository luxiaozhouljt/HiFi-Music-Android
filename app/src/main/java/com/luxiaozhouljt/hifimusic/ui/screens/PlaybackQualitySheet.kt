package com.luxiaozhouljt.hifimusic.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.luxiaozhouljt.hifimusic.core.model.AudioQualityResolver
import com.luxiaozhouljt.hifimusic.core.model.CellularBitratePolicy
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.player.OriginalQualityOffer
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.viewmodel.MusicUiState
import java.util.Locale

@Composable
internal fun OriginalQualityDialog(
    track: Track,
    offer: OriginalQualityOffer,
    onConfirmOnce: (OriginalQualityOffer) -> Unit,
    onConfirmAlways: (OriginalQualityOffer) -> Unit,
    onDismiss: (OriginalQualityOffer) -> Unit,
    onUnmeteredWifi: Boolean = false
) {
    val original = track.qualityInfo
    val size = track.originalSizeMb
    val requestedSize = track.durationMs.toDouble() * offer.requestedKbps / 8_000_000.0
    val dataUsage = when {
        onUnmeteredWifi -> null
        size == null -> "原始音质可能消耗更多流量，建议连接 Wi-Fi 后播放。"
        size < 0.1 -> "播放整首预计消耗不到 0.1 MB 流量。"
        else -> {
            val estimate = String.format(Locale.ROOT, "%.1f MB", size)
            val warning = if (requestedSize > 0 && size > requestedSize) "原始音质文件更大，" else ""
            "${warning}播放整首约需 $estimate 流量。"
        }
    }
    val alwaysLabel = if (onUnmeteredWifi) "Wi-Fi 始终用原始音质" else "移动网络始终用原始音质"
    AlertDialog(
        onDismissRequest = { onDismiss(offer) },
        containerColor = VinylColors.Panel,
        title = { Text("改用原始音质？", fontWeight = FontWeight.Bold, color = VinylColors.Ink) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("《${track.title}》暂时无法以 ${offer.requestedKbps} kbps 播放（服务端可能未启用转码）。", color = VinylColors.Ink)
                if (original.formatLabel != "AUDIO") {
                    Text(original.detailLabel, fontWeight = FontWeight.SemiBold, color = VinylColors.Accent)
                }
                dataUsage?.let { Text(it, color = VinylColors.Ink) }
                Text("可仅切换本首，或将该网络设为始终使用原始音质以避免反复提示。", color = VinylColors.SecondaryInk)
                TextButton(
                    onClick = { onConfirmAlways(offer) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(alwaysLabel, fontWeight = FontWeight.SemiBold, color = VinylColors.Accent)
                }
            }
        },
        confirmButton = { Button(onClick = { onConfirmOnce(offer) }) { Text("仅本首用原始音质") } },
        dismissButton = { TextButton(onClick = { onDismiss(offer) }) { Text("暂不播放") } }
    )
}

internal data class PlaybackAudioSpec(val summary: String, val detail: String)

/** Don't report the original file's FLAC bit depth or bitrate for a transcoded MP3. */
internal fun audioSpec(track: Track, state: MusicUiState, canChooseQuality: Boolean): PlaybackAudioSpec {
    val live = state.liveDecodedMeta
    val requestedRate = if (canChooseQuality) {
        state.playbackQualityKbps ?: if (state.isOnWifi) state.wifiQualityKbps else state.cellularQualityKbps
    } else 0
    val liveFormat = AudioQualityResolver.resolve(live.mimeType, uri = "").formatLabel
    val sourceFormat = track.qualityInfo.formatLabel
    if (liveFormat == "AUDIO" && requestedRate > 0) {
        val target = "最高 $requestedRate kbps"
        return PlaybackAudioSpec(target, target)
    }
    val format = if (liveFormat == "AUDIO") sourceFormat else liveFormat
    val sameSource = format == sourceFormat && requestedRate == 0
    val sampleRate = live.sampleRateHz.takeIf { it > 0 } ?: if (sameSource) track.sampleRateHz else 0
    val bitrate = live.bitrateKbps.takeIf { it > 0 } ?: if (sameSource) track.bitrateKbps else 0
    val isLossless = format == "FLAC" || format == "WAV"
    val detail = AudioQualityResolver.resolve(
        mimeType = null,
        uri = "",
        explicitSuffix = format,
        sampleRateHz = sampleRate,
        bitDepth = if (sameSource) track.bitDepth else 0,
        bitrateKbps = bitrate
    ).detailLabel
    val summary = when {
        !isLossless && bitrate > 0 -> "$format · $bitrate kbps"
        isLossless && sampleRate > 0 && bitrate > 0 -> detail.substringBeforeLast(" · ")
        else -> detail
    }
    if (detail == "AUDIO") return PlaybackAudioSpec("", "暂无音频格式信息")
    return PlaybackAudioSpec(summary, detail)
}

private enum class QualityPage(val title: String) {
    PLAYBACK("播放音质"),
    WIFI("自动音质 · Wi-Fi"),
    CELLULAR("自动音质 · 移动网络")
}

private fun qualityName(kbps: Int?): String = when (kbps) {
    null -> "自动"
    0 -> "原始音质"
    else -> "$kbps kbps"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AudioSpecBottomSheet(
    track: Track,
    uiState: MusicUiState,
    spec: PlaybackAudioSpec,
    canChooseQuality: Boolean,
    isCached: Boolean,
    onQualityChange: (Int?, Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var page by rememberSaveable(canChooseQuality) { mutableStateOf(QualityPage.PLAYBACK) }
    val wifi = uiState.wifiQualityKbps
    val cellular = uiState.cellularQualityKbps
    val selected = when (page) {
        QualityPage.PLAYBACK -> uiState.playbackQualityKbps
        QualityPage.WIFI -> wifi
        QualityPage.CELLULAR -> cellular
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VinylColors.Panel,
        contentColor = VinylColors.Ink
    ) {
        key(page) {
            Column(
                Modifier.verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp).padding(bottom = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (page != QualityPage.PLAYBACK) {
                        IconButton(onClick = { page = QualityPage.PLAYBACK }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回播放音质")
                        }
                    }
                    Text(
                        if (canChooseQuality) page.title else "音频信息",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭")
                    }
                }
                if (page == QualityPage.PLAYBACK) {
                    val source = when {
                        isCached -> "${track.sourceLabel} · 已离线缓存"
                        track.isRemoteStream -> "${track.sourceLabel} · 在线流式"
                        else -> track.sourceLabel
                    }
                    val eq = uiState.equalizer
                    val preset = if (eq.enabled) eq.presets.getOrElse(eq.selectedPresetIndex) { "自定义" } else "关闭"
                    Text(spec.detail, style = MaterialTheme.typography.bodyLarge)
                    if (uiState.usingOriginalOnce) {
                        Text("本首临时使用原始音质", color = VinylColors.Accent)
                    }
                    Text(
                        "$source　·　均衡器 $preset",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VinylColors.SecondaryInk,
                        modifier = Modifier.padding(top = 5.dp, bottom = 12.dp)
                    )
                }
                if (canChooseQuality) {
                    val rates = buildList<Int?> {
                        if (page == QualityPage.PLAYBACK) add(null)
                        CellularBitratePolicy.entries.forEach { add(it.bitrateKbps) }
                    }
                    Column(Modifier.selectableGroup()) {
                        rates.forEach { rate ->
                            QualityOption(rate, selected == rate) {
                                when (page) {
                                    QualityPage.PLAYBACK -> {
                                        onQualityChange(rate, wifi, cellular)
                                        onDismiss()
                                    }
                                    QualityPage.WIFI -> onQualityChange(null, rate ?: wifi, cellular)
                                    QualityPage.CELLULAR -> onQualityChange(null, wifi, rate ?: cellular)
                                }
                                page = QualityPage.PLAYBACK
                            }
                        }
                    }
                    if (page == QualityPage.PLAYBACK) {
                        Text(
                            "自动模式",
                            color = VinylColors.Accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 18.dp, bottom = 4.dp)
                        )
                        if (selected != null) {
                            Text(
                                "更改网络偏好后将切换为自动模式。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VinylColors.SecondaryInk
                            )
                        }
                        NetworkOption(true, wifi) { page = QualityPage.WIFI }
                        NetworkOption(false, cellular) { page = QualityPage.CELLULAR }
                    }
                }
            }
        }
    }
}

@Composable
private fun QualityOption(rate: Int?, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 50.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            qualityName(rate),
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) VinylColors.Accent else VinylColors.Ink,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
    HorizontalDivider(color = VinylColors.HairlineBorder)
}

@Composable
private fun NetworkOption(wifi: Boolean, rate: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (wifi) Icons.Rounded.Wifi else Icons.Rounded.SignalCellularAlt,
            contentDescription = null,
            tint = VinylColors.Accent
        )
        Text(if (wifi) "Wi-Fi" else "移动网络", modifier = Modifier.weight(1f))
        Text(qualityName(rate), color = VinylColors.SecondaryInk)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
    }
    HorizontalDivider(color = VinylColors.HairlineBorder)
}
