package com.luxiaozhouljt.hifimusic.core.model

import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.util.Locale

@Serializable
enum class TrackSourceType {
    BUILT_IN_OFFLINE,
    BUILT_IN_STREAM,
    LOCAL_MEDIA_STORE,
    EXTERNAL_STREAM
}

@Serializable
enum class AudioQualityTier(val priority: Int) {
    HI_RES(5),
    LOSSLESS_FLAC(4),
    LOSSLESS_WAV(3),
    HQ_320(2),
    STANDARD_LOSSY(1),
    UNKNOWN(0)
}

@Serializable
data class AudioQualityInfo(
    val tier: AudioQualityTier,
    val badgeText: String,
    val formatLabel: String,
    val detailLabel: String
)

object AudioQualityResolver {
    fun resolve(
        mimeType: String?,
        uri: String,
        sampleRateHz: Int = 0,
        bitDepth: Int = 0,
        bitrateKbps: Int = 0
    ): AudioQualityInfo {
        val ext = uri.substringBefore('?').substringBefore('#')
            .substringAfterLast('.', "")
            .lowercase(Locale.ROOT)
        val mime = mimeType.orEmpty().lowercase(Locale.ROOT)

        val format = when {
            mime.contains("flac") || ext == "flac" -> "FLAC"
            mime.contains("wav") || mime.contains("x-wav") || ext == "wav" -> "WAV"
            mime.contains("mpeg") || mime.contains("mp3") || ext == "mp3" -> "MP3"
            mime.contains("mp4") || mime.contains("aac") || ext == "m4a" || ext == "aac" -> "AAC"
            mime.contains("opus") || ext == "opus" -> "OPUS"
            mime.contains("ogg") || mime.contains("vorbis") || ext == "ogg" -> "OGG"
            else -> ext.uppercase(Locale.ROOT).ifBlank { "AUDIO" }
        }

        val isLosslessFormat = format == "FLAC" || format == "WAV"
        val isTrueHiRes = isLosslessFormat && (sampleRateHz > 48_000 || bitDepth >= 24)

        val tier = when {
            isTrueHiRes -> AudioQualityTier.HI_RES
            format == "FLAC" -> AudioQualityTier.LOSSLESS_FLAC
            format == "WAV" -> AudioQualityTier.LOSSLESS_WAV
            bitrateKbps >= 310 -> AudioQualityTier.HQ_320
            format in setOf("MP3", "AAC", "OGG", "OPUS") -> AudioQualityTier.STANDARD_LOSSY
            else -> AudioQualityTier.UNKNOWN
        }

        val badgeText = when (tier) {
            AudioQualityTier.HI_RES -> "Hi-Res"
            AudioQualityTier.LOSSLESS_FLAC -> "FLAC"
            AudioQualityTier.LOSSLESS_WAV -> "WAV"
            AudioQualityTier.HQ_320 -> "320kbps"
            AudioQualityTier.STANDARD_LOSSY -> if (bitrateKbps > 0) "$format · ${bitrateKbps}k" else format
            AudioQualityTier.UNKNOWN -> format
        }

        val detailParts = buildList {
            add(format)
            if (bitDepth > 0 && isLosslessFormat) add("${bitDepth}-bit")
            if (sampleRateHz > 0) {
                val khz = if (sampleRateHz % 1000 == 0) {
                    "${sampleRateHz / 1000} kHz"
                } else {
                    String.format(Locale.US, "%.1f kHz", sampleRateHz / 1000.0)
                }
                add(khz)
            }
            if (bitrateKbps > 0) add("${bitrateKbps} kbps")
        }

        return AudioQualityInfo(
            tier = tier,
            badgeText = badgeText,
            formatLabel = format,
            detailLabel = detailParts.joinToString(" · ")
        )
    }
}

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val uri: String,
    val durationMs: Long = 0L,
    val artworkUri: String? = null,
    val sourceType: TrackSourceType = TrackSourceType.LOCAL_MEDIA_STORE,
    val mimeType: String? = null,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val bitrateKbps: Int = 0,
    val folderName: String = "",
    val embeddedLyrics: String? = null,
    val mediaStoreId: Long? = null,
    val licenseNote: String = ""
) {
    /**
     * Composite stable key safe for Compose LazyColumn/LazyRow keys.
     * Never relies solely on a potentially duplicate external or MediaStore field.
     */
    val stableKey: String
        get() = "${sourceType.name}:${id}:${shortHash(uri)}"

    val qualityInfo: AudioQualityInfo
        get() = AudioQualityResolver.resolve(
            mimeType = mimeType,
            uri = uri,
            sampleRateHz = sampleRateHz,
            bitDepth = bitDepth,
            bitrateKbps = bitrateKbps
        )

    val sourceLabel: String
        get() = when (sourceType) {
            TrackSourceType.BUILT_IN_OFFLINE -> "内置离线"
            TrackSourceType.BUILT_IN_STREAM -> "内置臻选"
            TrackSourceType.LOCAL_MEDIA_STORE -> "本地音乐"
            TrackSourceType.EXTERNAL_STREAM -> "外部歌单"
        }

    companion object {
        fun shortHash(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.take(6).joinToString("") { "%02x".format(it) }
        }

        fun formatDuration(ms: Long): String {
            if (ms <= 0L) return "00:00"
            val totalSeconds = ms / 1000L
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}

@Serializable
data class UserPlaylist(
    val id: String,
    val name: String,
    val trackKeys: List<String> = emptyList(),
    val importedTracks: List<Track> = emptyList(),
    val sourceFormat: String = "CUSTOM",
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

@Serializable
enum class PlaybackMode {
    SEQUENTIAL,
    REPEAT_ALL,
    REPEAT_ONE,
    SHUFFLE
}

data class QueueState(
    val tracks: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val mode: PlaybackMode = PlaybackMode.REPEAT_ALL,
    val shuffleOrder: List<Int> = emptyList(),
    val shufflePosition: Int = -1
) {
    val currentTrack: Track?
        get() = tracks.getOrNull(currentIndex)

    val isEmpty: Boolean
        get() = tracks.isEmpty() || currentIndex !in tracks.indices
}

data class LyricLine(
    val timeMs: Long,
    val primaryText: String,
    val secondaryText: String? = null
)

data class ParsedLyrics(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val offsetMs: Long = 0L,
    val lines: List<LyricLine> = emptyList()
) {
    val isEmpty: Boolean get() = lines.isEmpty()
}
