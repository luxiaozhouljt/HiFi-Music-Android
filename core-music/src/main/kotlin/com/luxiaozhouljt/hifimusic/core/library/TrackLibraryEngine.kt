package com.luxiaozhouljt.hifimusic.core.library

import com.luxiaozhouljt.hifimusic.core.model.AlbumGroup
import com.luxiaozhouljt.hifimusic.core.model.ArtistGroup
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.TrackSourceType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

object TrackLibraryEngine {

    /**
     * Deduplicates tracks by normalized URI first, then by normalized (title, artist, durationBucket).
     * When duplicates exist, keeps the higher-quality audio version (e.g. Hi-Res/FLAC over MP3).
     * Guarantees every returned track has a distinct [Track.stableKey] safe for Compose LazyColumn keys.
     */
    fun deduplicate(tracks: List<Track>): List<Track> {
        if (tracks.isEmpty()) return emptyList()

        val byUri = LinkedHashMap<String, Track>()
        for (track in tracks) {
            val uriKey = track.uri.trim().lowercase(Locale.ROOT)
            val existing = byUri[uriKey]
            if (existing == null || isBetterDuplicate(track, existing)) {
                byUri[uriKey] = track
            }
        }

        val bySignature = LinkedHashMap<String, Track>()
        for (track in byUri.values) {
            val sig = buildCanonicalSignature(track)
            val existing = bySignature[sig]
            if (existing == null || isBetterDuplicate(track, existing)) {
                bySignature[sig] = track
            }
        }

        // Defensive pass to ensure unique stableKey even if upstream provided colliding IDs
        val usedKeys = HashSet<String>()
        return bySignature.values.mapIndexed { idx, track ->
            if (usedKeys.add(track.stableKey)) {
                track
            } else {
                val disambiguated = track.copy(id = "${track.id}_$idx")
                usedKeys.add(disambiguated.stableKey)
                disambiguated
            }
        }
    }

    fun filterLocalTracks(
        tracks: List<Track>,
        minDurationMs: Long = 15_000L,
        excludedFolders: Set<String> = emptySet()
    ): List<Track> {
        val normalizedExcluded = excludedFolders
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()

        return tracks.filter { track ->
            if (track.sourceType != TrackSourceType.LOCAL_MEDIA_STORE) return@filter true
            if (minDurationMs > 0L && track.durationMs in 1 until minDurationMs) return@filter false
            val folderLower = track.folderName.trim().lowercase(Locale.ROOT)
            if (folderLower.isNotEmpty() && folderLower in normalizedExcluded) return@filter false
            true
        }
    }

    /**
     * Multi-field, multi-token case-insensitive search across:
     * title, artist, album, quality badge/format, folder name, and source label.
     */
    fun search(tracks: List<Track>, query: String): List<Track> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return tracks

        val tokens = trimmed.lowercase(Locale.ROOT)
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return tracks

        return tracks.mapNotNull { track ->
            val titleLower = track.title.lowercase(Locale.ROOT)
            val artistLower = track.artist.lowercase(Locale.ROOT)
            val albumLower = track.album.lowercase(Locale.ROOT)
            val folderLower = track.folderName.lowercase(Locale.ROOT)
            val badgeLower = track.qualityInfo.badgeText.lowercase(Locale.ROOT)
            val formatLower = track.qualityInfo.formatLabel.lowercase(Locale.ROOT)
            val detailLower = track.qualityInfo.detailLabel.lowercase(Locale.ROOT)
            val sourceLower = track.sourceLabel.lowercase(Locale.ROOT)

            var score = 0
            for (token in tokens) {
                val tokenScore = when {
                    titleLower == token -> 100
                    titleLower.startsWith(token) -> 80
                    titleLower.contains(token) -> 60
                    artistLower.startsWith(token) -> 50
                    artistLower.contains(token) -> 40
                    albumLower.contains(token) -> 30
                    badgeLower.contains(token) || formatLower.contains(token) || detailLower.contains(token) -> 25
                    folderLower.contains(token) || sourceLower.contains(token) -> 15
                    else -> 0
                }
                if (tokenScore == 0) return@mapNotNull null
                score += tokenScore
            }
            ScoredTrack(track, score)
        }.sortedWith(
            compareByDescending<ScoredTrack> { it.score }
                .thenByDescending { it.track.qualityInfo.tier.priority }
                .thenBy { it.track.title.lowercase(Locale.ROOT) }
        ).map { it.track }
    }

    private fun buildCanonicalSignature(track: Track): String {
        val normTitle = normalizeText(track.title)
        val normArtist = normalizeText(track.artist)
        // Remote server tracks with distinct song IDs on the same server are distinct catalog entries
        // (e.g. studio vs live album releases with same name) and must not be silently collapsed.
        if (!track.remoteServerId.isNullOrBlank() && !track.remoteSongId.isNullOrBlank()) {
            return "remote:${track.remoteServerId}|${track.remoteSongId}"
        }
        // Only merge across URIs if title+artist are meaningful and durations are within 2 seconds
        if (normTitle.isEmpty() || normArtist.isEmpty() || normArtist == "未知艺术家" || track.durationMs <= 0L) {
            return "uri:${track.uri.trim().lowercase(Locale.ROOT)}"
        }
        val durationBucket = track.durationMs / 2_000L
        return "sig:$normTitle|$normArtist|$durationBucket"
    }

    private fun isBetterDuplicate(candidate: Track, existing: Track): Boolean {
        val tierDiff = candidate.qualityInfo.tier.priority - existing.qualityInfo.tier.priority
        if (tierDiff != 0) return tierDiff > 0
        if (candidate.bitrateKbps != existing.bitrateKbps) return candidate.bitrateKbps > existing.bitrateKbps
        if (candidate.embeddedLyrics != null && existing.embeddedLyrics == null) return true
        return candidate.artworkUri != null && existing.artworkUri == null
    }

    private fun normalizeText(value: String): String =
        value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    /** Pick up to 30 tracks outside listening history. A fully played library stays usable. */
    fun discoveryMix(library: List<Track>, recentKeys: List<String>): List<Track> {
        val recentlyPlayed = recentKeys.toHashSet()
        val pool = library.filterNotTo(ArrayList()) { recentlyPlayed.isNotEmpty() && it.stableKey in recentlyPlayed }
        if (pool.isEmpty()) pool.addAll(library)
        pool.shuffle()
        return pool.take(30)
    }

    /**
     * Picks up to [limit] daily recommended tracks from [library] seeded by [daySeed] and [batchOffset].
     * Prioritizes tracks outside [recentKeys] and prefers distinct artists so each batch feels varied.
     */
    fun dailyRecommendations(
        library: List<Track>,
        recentKeys: List<String>,
        daySeed: Long,
        batchOffset: Int = 0,
        limit: Int = 3
    ): List<Track> {
        if (library.isEmpty() || limit <= 0) return emptyList()
        val recentlyPlayed = recentKeys.toHashSet()
        val primary = library.filterNot { recentlyPlayed.isNotEmpty() && it.stableKey in recentlyPlayed }
        val pool = (if (primary.size >= limit) primary else library).toMutableList()
        val rng = kotlin.random.Random(daySeed * 31L + batchOffset.toLong() * 7919L + 17L)
        pool.shuffle(rng)

        val picked = ArrayList<Track>(limit)
        val usedArtists = HashSet<String>(limit)
        for (track in pool) {
            if (picked.size >= limit) break
            val artistKey = normalizeText(track.artist.ifBlank { "未知艺术家" })
            if (usedArtists.add(artistKey)) {
                picked.add(track)
            }
        }
        if (picked.size < limit) {
            for (track in pool) {
                if (picked.size >= limit) break
                if (track !in picked) picked.add(track)
            }
        }
        return picked
    }

    fun groupAlbums(tracks: List<Track>): List<AlbumGroup> {
        if (tracks.isEmpty()) return emptyList()
        return tracks.groupBy { track ->
            val albumKey = normalizeText(track.album.ifBlank { "未知专辑" })
            val serverKey = track.remoteServerId ?: track.sourceType.name
            "$serverKey|$albumKey"
        }.map { (key, list) ->
            val sorted = list.sortedWith(
                compareBy<Track> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                    .thenBy { it.title.lowercase(Locale.ROOT) }
            )
            val rep = sorted.first()
            AlbumGroup(
                key = "alb_${Track.shortHash(key)}",
                name = rep.album.ifBlank { "未知专辑" },
                artist = rep.artist.ifBlank { "未知艺术家" },
                artworkUri = sorted.firstNotNullOfOrNull { it.artworkUri },
                year = sorted.maxOfOrNull { it.year } ?: 0,
                tracks = sorted,
                sourceLabel = rep.sourceLabel
            )
        }.sortedWith(
            compareByDescending<AlbumGroup> { it.artworkUri != null }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )
    }

    fun groupArtists(tracks: List<Track>): List<ArtistGroup> {
        if (tracks.isEmpty()) return emptyList()
        return tracks.groupBy { normalizeText(it.artist.ifBlank { "未知艺术家" }) }
            .map { (key, list) ->
                val rep = list.first()
                ArtistGroup(
                    key = "art_${Track.shortHash(key)}",
                    name = rep.artist.ifBlank { "未知艺术家" },
                    artworkUri = list.firstNotNullOfOrNull { it.artworkUri },
                    tracks = list,
                    albumCount = list.map { normalizeText(it.album) }.toSet().size
                )
            }
            .sortedByDescending { it.tracks.size }
    }

    /** Matches the exact normalization used by [groupArtists] so blank/multi-space artists never drill down empty. */
    fun filterByArtist(tracks: List<Track>, artistName: String): List<Track> {
        val target = normalizeText(artistName.ifBlank { "未知艺术家" })
        return tracks.filter { normalizeText(it.artist.ifBlank { "未知艺术家" }) == target }
    }

    /** Matches folder grouping consistently regardless of extra whitespace or case. */
    fun filterByFolder(tracks: List<Track>, folderName: String): List<Track> {
        val target = normalizeText(folderName.ifBlank { "默认目录" })
        return tracks.filter { normalizeText(it.folderName.ifBlank { "默认目录" }) == target }
    }

    /**
     * Migrates pre-v4.0.2 salted Navidrome track keys (`NAVIDROME_SUBSONIC:sub_<srv>_<song>:<hash>`)
     * to the new deterministic `NAVIDROME_SUBSONIC:<srv>:<song>` key while preserving all other keys.
     */
    fun migrateLegacyTrackKey(rawKey: String, tracks: List<Track>): String {
        if (tracks.any { it.stableKey == rawKey }) return rawKey
        if (!rawKey.startsWith("${TrackSourceType.NAVIDROME_SUBSONIC.name}:sub_")) return rawKey
        val matched = tracks.firstOrNull { track ->
            track.sourceType == TrackSourceType.NAVIDROME_SUBSONIC &&
                rawKey.startsWith("${TrackSourceType.NAVIDROME_SUBSONIC.name}:${track.id}:")
        }
        return matched?.stableKey ?: rawKey
    }

    private data class ScoredTrack(val track: Track, val score: Int)
}

/**
 * Monotonic request sequence guard preventing stale async responses from overwriting
 * newer tab/playlist/search state.
 */
class RequestSequenceGuard {
    private val seq = AtomicLong(0L)

    fun nextToken(): Long = seq.incrementAndGet()

    fun isCurrent(token: Long): Boolean = seq.get() == token

    fun invalidate() {
        seq.incrementAndGet()
    }
}

/**
 * Cancels the prior in-flight coroutine job, verifies monotonic sequence tokens,
 * and guarantees loading state resets cleanly on completion, cancellation, or error.
 */
class LatestTaskRunner<T>(
    private val scope: CoroutineScope
) {
    private val guard = RequestSequenceGuard()
    private var activeJob: Job? = null

    fun submit(
        onLoadingChanged: (Boolean) -> Unit,
        block: suspend () -> T,
        onSuccess: (T) -> Unit,
        onError: (Throwable) -> Unit = {}
    ): Long {
        activeJob?.cancel()
        val token = guard.nextToken()
        onLoadingChanged(true)
        activeJob = scope.launch {
            try {
                val result = block()
                if (guard.isCurrent(token)) {
                    onSuccess(result)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (guard.isCurrent(token)) {
                    onError(t)
                }
            } finally {
                if (guard.isCurrent(token)) {
                    onLoadingChanged(false)
                }
            }
        }
        return token
    }

    fun cancel(onLoadingChanged: (Boolean) -> Unit) {
        activeJob?.cancel()
        activeJob = null
        guard.invalidate()
        onLoadingChanged(false)
    }
}
