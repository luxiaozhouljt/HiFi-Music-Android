package com.starchord.app.core.library

import com.starchord.app.core.model.AlbumGroup
import com.starchord.app.core.model.ArtistGroup
import com.starchord.app.core.model.QueueState
import com.starchord.app.core.model.Track
import com.starchord.app.core.model.TrackSourceType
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
     * Combines personal taste signals (favorites, playlists, recent listening decay, Navidrome play counts,
     * artist/genre/album/decade affinity) with freshness cooldown, distinct-artist diversity, and a dedicated
     * exploration slot when the library is large enough.
     */
    fun dailyRecommendations(
        library: List<Track>,
        recentKeys: List<String>,
        daySeed: Long,
        batchOffset: Int = 0,
        limit: Int = 3,
        favoriteKeys: Set<String> = emptySet(),
        playlistTrackKeys: Set<String> = emptySet(),
        excludeKeys: Set<String> = emptySet()
    ): List<Track> {
        if (library.isEmpty() || limit <= 0) return emptyList()
        val recentlyPlayed = recentKeys.toHashSet()
        val blocked = recentlyPlayed + excludeKeys

        val pool = when {
            library.count { it.stableKey !in blocked } >= limit ->
                library.filterNot { it.stableKey in blocked }
            library.count { it.stableKey !in recentlyPlayed } >= limit ->
                library.filterNot { it.stableKey in recentlyPlayed }
            library.count { it.stableKey !in excludeKeys } >= limit ->
                library.filterNot { it.stableKey in excludeKeys }
            else -> library
        }

        val rng = kotlin.random.Random(daySeed * 31L + batchOffset.toLong() * 7919L + 17L)

        // Build personal taste profile from favorites, playlists, recent history, and server play counts
        val artistAffinity = HashMap<String, Double>()
        val genreAffinity = HashMap<String, Double>()
        val albumAffinity = HashMap<String, Double>()
        val decadeAffinity = HashMap<Int, Double>()

        fun addWeight(track: Track, artistW: Double, genreW: Double, albumW: Double, decadeW: Double) {
            val art = normalizeText(track.artist)
            if (art.isNotEmpty() && art != "未知艺术家") {
                artistAffinity[art] = (artistAffinity[art] ?: 0.0) + artistW
            }
            val gen = normalizeText(track.genre)
            if (gen.isNotEmpty()) {
                genreAffinity[gen] = (genreAffinity[gen] ?: 0.0) + genreW
            }
            val alb = normalizeText(track.album)
            if (alb.isNotEmpty() && alb != "未知专辑") {
                albumAffinity[alb] = (albumAffinity[alb] ?: 0.0) + albumW
            }
            if (track.year in 1900..2100) {
                val decade = (track.year / 10) * 10
                decadeAffinity[decade] = (decadeAffinity[decade] ?: 0.0) + decadeW
            }
        }

        val recentIndexByKey = recentKeys.withIndex().associate { (idx, key) -> key to idx }
        for (track in library) {
            val key = track.stableKey
            if (key in favoriteKeys) {
                addWeight(track, artistW = 3.5, genreW = 2.2, albumW = 1.5, decadeW = 0.7)
            }
            if (key in playlistTrackKeys) {
                addWeight(track, artistW = 2.0, genreW = 1.2, albumW = 0.8, decadeW = 0.4)
            }
            recentIndexByKey[key]?.let { recIdx ->
                val decay = (1.0 - (recIdx.toDouble() / 32.0)).coerceIn(0.25, 1.0)
                addWeight(track, artistW = 2.0 * decay, genreW = 1.0 * decay, albumW = 0.6 * decay, decadeW = 0.35 * decay)
            }
            if (track.playCount > 0) {
                val capped = track.playCount.coerceAtMost(20).toDouble()
                addWeight(track, artistW = capped * 0.16, genreW = capped * 0.08, albumW = capped * 0.06, decadeW = capped * 0.03)
            }
        }

        val hasTasteProfile = artistAffinity.isNotEmpty() || genreAffinity.isNotEmpty() || albumAffinity.isNotEmpty()
        if (!hasTasteProfile) {
            val shuffled = pool.toMutableList().apply { shuffle(rng) }
            return pickDistinctArtists(shuffled, limit)
        }

        // Normalize profile peaks so no single prolific artist completely overwhelms genres/albums
        val maxArtist = artistAffinity.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val maxGenre = genreAffinity.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val maxAlbum = albumAffinity.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val maxDecade = decadeAffinity.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0

        data class RankedCandidate(val track: Track, val tasteScore: Double, val exploreScore: Double)

        val ranked = pool.map { track ->
            val artKey = normalizeText(track.artist)
            val genKey = normalizeText(track.genre)
            val albKey = normalizeText(track.album)
            val decade = if (track.year in 1900..2100) (track.year / 10) * 10 else 0

            val artNorm = (artistAffinity[artKey] ?: 0.0) / maxArtist
            val genNorm = (genreAffinity[genKey] ?: 0.0) / maxGenre
            val albNorm = (albumAffinity[albKey] ?: 0.0) / maxAlbum
            val decNorm = (decadeAffinity[decade] ?: 0.0) / maxDecade

            // Hidden-gem boost: unplayed / lightly played tracks by artists or genres you like
            val gemBoost = when {
                (artNorm > 0.15 || genNorm > 0.15) && track.playCount == 0 -> 0.55
                (artNorm > 0.15 || genNorm > 0.15) && track.playCount in 1..3 -> 0.25
                track.playCount > 15 -> -0.35
                else -> 0.0
            }
            // Slight damping on already-starred exact tracks so daily picks surface fresh discoveries
            val favDamp = if (track.stableKey in favoriteKeys) -0.45 else 0.0
            val jitter = rng.nextDouble(0.0, 1.15)

            val tasteScore = artNorm * 3.0 + genNorm * 1.6 + albNorm * 1.1 + decNorm * 0.5 + gemBoost + favDamp + jitter
            // Exploration favors artists outside the user's top-played circle while loosely respecting genre/era
            val exploreNovelty = (1.0 - artNorm).coerceIn(0.0, 1.0) * 1.8
            val exploreScore = exploreNovelty + genNorm * 0.9 + decNorm * 0.4 + rng.nextDouble(0.0, 1.6)
            RankedCandidate(track, tasteScore, exploreScore)
        }

        val picked = ArrayList<Track>(limit)
        val usedArtists = HashSet<String>(limit)
        val usedAlbums = HashSet<String>(limit)

        val exploitSlots = if (limit >= 3 && pool.size >= 8) limit - 1 else limit
        val byTaste = ranked.sortedByDescending { it.tasteScore }
        for (c in byTaste) {
            if (picked.size >= exploitSlots) break
            val artKey = normalizeText(c.track.artist.ifBlank { "未知艺术家" })
            val albKey = normalizeText(c.track.album)
            if (artKey !in usedArtists && (albKey.isEmpty() || albKey !in usedAlbums)) {
                picked.add(c.track)
                usedArtists.add(artKey)
                if (albKey.isNotEmpty()) usedAlbums.add(albKey)
            }
        }
        // Relax album uniqueness if needed to fill exploit slots
        if (picked.size < exploitSlots) {
            for (c in byTaste) {
                if (picked.size >= exploitSlots) break
                val artKey = normalizeText(c.track.artist.ifBlank { "未知艺术家" })
                if (c.track !in picked && artKey !in usedArtists) {
                    picked.add(c.track)
                    usedArtists.add(artKey)
                }
            }
        }

        // Fill remaining slot(s) with exploration picks from fresh artists
        if (picked.size < limit) {
            val byExplore = ranked.sortedByDescending { it.exploreScore }
            for (c in byExplore) {
                if (picked.size >= limit) break
                val artKey = normalizeText(c.track.artist.ifBlank { "未知艺术家" })
                if (c.track !in picked && artKey !in usedArtists) {
                    picked.add(c.track)
                    usedArtists.add(artKey)
                }
            }
        }

        // Final fallback if the library has fewer distinct artists than limit
        if (picked.size < limit) {
            for (c in byTaste) {
                if (picked.size >= limit) break
                if (c.track !in picked) picked.add(c.track)
            }
        }
        return picked
    }

    private fun pickDistinctArtists(ordered: List<Track>, limit: Int): List<Track> {
        val picked = ArrayList<Track>(limit)
        val usedArtists = HashSet<String>(limit)
        for (track in ordered) {
            if (picked.size >= limit) break
            val artistKey = normalizeText(track.artist.ifBlank { "未知艺术家" })
            if (usedArtists.add(artistKey)) picked.add(track)
        }
        if (picked.size < limit) {
            for (track in ordered) {
                if (picked.size >= limit) break
                if (track !in picked) picked.add(track)
            }
        }
        return picked
    }

    /**
     * Reconciles a Navidrome server's authoritative starred song IDs with local [currentFavorites],
     * preserving all local, WebDAV, external, and other-server favorites untouched.
     */
    fun mergeServerStarredFavorites(
        currentFavorites: Set<String>,
        serverId: String,
        serverStarredSongIds: Set<String>
    ): Set<String> {
        val prefix = "${TrackSourceType.NAVIDROME_SUBSONIC.name}:$serverId:"
        val merged = LinkedHashSet<String>(currentFavorites.size + serverStarredSongIds.size)
        for (key in currentFavorites) {
            if (!key.startsWith(prefix)) {
                merged += key
            }
        }
        for (songId in serverStarredSongIds) {
            if (songId.isNotBlank()) {
                merged += "$prefix$songId"
            }
        }
        return merged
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
     * Pre-indexed O(1) migrator for cold startup so migrating thousands of queue/playlist/favorite
     * keys never performs O(K * N) linear scans across the track catalog.
     */
    class LegacyTrackKeyMigrator(tracks: List<Track>) {
        private val existingKeys = HashSet<String>(tracks.size * 2)
        private val navidromeLegacyPrefixToStable = HashMap<String, String>()

        init {
            val prefix = "${TrackSourceType.NAVIDROME_SUBSONIC.name}:"
            for (track in tracks) {
                existingKeys += track.stableKey
                if (track.sourceType == TrackSourceType.NAVIDROME_SUBSONIC) {
                    navidromeLegacyPrefixToStable.putIfAbsent("$prefix${track.id}:", track.stableKey)
                }
            }
        }

        fun migrate(rawKey: String): String {
            if (rawKey in existingKeys) return rawKey
            val legacyPrefix = "${TrackSourceType.NAVIDROME_SUBSONIC.name}:sub_"
            if (!rawKey.startsWith(legacyPrefix)) return rawKey
            val lastColon = rawKey.lastIndexOf(':')
            if (lastColon <= legacyPrefix.length) return rawKey
            val candidatePrefix = rawKey.substring(0, lastColon + 1)
            return navidromeLegacyPrefixToStable[candidatePrefix] ?: rawKey
        }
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

    /**
     * Removes all local favorite keys belonging to [serverId] (both Navidrome key-prefix matches
     * and any WebDAV/remote track keys from [serverTracks]) while preserving local and other-server hearts.
     */
    fun removeServerFavorites(
        currentFavorites: Set<String>,
        serverId: String,
        serverTracks: List<Track>
    ): Set<String> {
        val navidromePrefix = "${TrackSourceType.NAVIDROME_SUBSONIC.name}:$serverId:"
        val serverTrackKeys = serverTracks
            .asSequence()
            .filter { it.remoteServerId == serverId }
            .map { it.stableKey }
            .toSet()
        return currentFavorites.filterNot { key ->
            key.startsWith(navidromePrefix) || key in serverTrackKeys
        }.toSet()
    }

    /**
     * Compares two snapshots of a remote server's catalog while ignoring volatile per-sync
     * Subsonic stream auth salts (`s=`/`t=`) in [Track.uri], preventing redundant disk writes
     * and UI rebuilds when nothing in the library actually changed.
     */
    fun hasServerCatalogChanged(previous: List<Track>, fetched: List<Track>): Boolean {
        if (previous.size != fetched.size) return true
        val prevMap = HashMap<String, TrackCatalogFingerprint>(previous.size)
        for (track in previous) {
            prevMap[track.stableKey] = track.catalogFingerprint()
        }
        if (prevMap.size != fetched.size) return true
        for (track in fetched) {
            val prevFp = prevMap[track.stableKey] ?: return true
            if (prevFp != track.catalogFingerprint()) return true
        }
        return false
    }

    /**
     * Refreshes metadata of tracks currently inside [queue] from the latest [trackMap] without
     * mutating indices, shuffle order, or interrupting playback. Returns the original [queue]
     * instance unchanged when no track metadata actually differs.
     */
    fun refreshQueueMetadata(queue: QueueState, trackMap: Map<String, Track>): QueueState {
        if (queue.tracks.isEmpty() || trackMap.isEmpty()) return queue
        var changed = false
        val refreshed = queue.tracks.map { existing ->
            val latest = trackMap[existing.stableKey]
            if (latest != null && existing.catalogFingerprint() != latest.catalogFingerprint()) {
                changed = true
                latest
            } else {
                existing
            }
        }
        return if (changed) queue.copy(tracks = refreshed) else queue
    }

    private fun Track.catalogFingerprint(): TrackCatalogFingerprint = TrackCatalogFingerprint(
        stableKey = stableKey,
        title = title,
        artist = artist,
        album = album,
        // Navidrome stream URIs carry a fresh random Subsonic salt on every sync; exclude only that.
        uri = if (sourceType == TrackSourceType.NAVIDROME_SUBSONIC) "" else uri,
        durationMs = durationMs,
        artworkUri = artworkUri,
        mimeType = mimeType,
        fileSuffix = fileSuffix,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        bitrateKbps = bitrateKbps,
        folderName = folderName,
        remoteAlbumId = remoteAlbumId,
        trackNumber = trackNumber,
        year = year,
        sourceSizeBytes = sourceSizeBytes,
        genre = genre,
        playCount = playCount,
        sidecarLyricUri = sidecarLyricUri
    )

    private data class TrackCatalogFingerprint(
        val stableKey: String,
        val title: String,
        val artist: String,
        val album: String,
        val uri: String,
        val durationMs: Long,
        val artworkUri: String?,
        val mimeType: String?,
        val fileSuffix: String?,
        val sampleRateHz: Int,
        val bitDepth: Int,
        val bitrateKbps: Int,
        val folderName: String,
        val remoteAlbumId: String?,
        val trackNumber: Int,
        val year: Int,
        val sourceSizeBytes: Long,
        val genre: String,
        val playCount: Int,
        val sidecarLyricUri: String?
    )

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
