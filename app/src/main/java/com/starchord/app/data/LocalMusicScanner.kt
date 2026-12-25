package com.starchord.app.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.starchord.app.core.library.TrackLibraryEngine
import com.starchord.app.core.lyrics.LrcParser
import com.starchord.app.core.model.ParsedLyrics
import com.starchord.app.core.model.Track
import com.starchord.app.core.model.TrackSourceType
import com.starchord.app.core.text.MojibakeRepair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object LocalMusicScanner {

    fun requiredAudioPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun hasAudioPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            requiredAudioPermission()
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun scanLocalAudio(
        context: Context,
        minDurationMs: Long,
        excludedFolders: Set<String>
    ): ScanLocalResult = withContext(Dispatchers.IO) {
        if (!hasAudioPermission(context)) {
            return@withContext ScanLocalResult(tracks = emptyList(), allDiscoveredFolders = emptyList(), permissionMissing = true)
        }

        val discovered = mutableListOf<Track>()
        val folders = LinkedHashSet<String>()

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(minDurationMs.coerceAtLeast(1000L).toString())
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                }
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val displayName = cursor.getString(displayNameCol).orEmpty()
                    val rawTitle = cursor.getString(titleCol)?.trim()
                        ?.takeIf { it.isNotEmpty() && !it.equals("<unknown>", ignoreCase = true) }
                        ?: displayName.substringBeforeLast('.').ifBlank { "未知曲目" }
                    val rawArtist = cursor.getString(artistCol)?.trim()
                        ?.takeIf { it.isNotEmpty() && !it.equals("<unknown>", ignoreCase = true) }
                        ?: "未知艺术家"
                    val rawAlbum = cursor.getString(albumCol)?.trim()
                        ?.takeIf { it.isNotEmpty() && !it.equals("<unknown>", ignoreCase = true) }
                        ?: "未知专辑"
                    val title = MojibakeRepair.fixGbkMojibake(rawTitle)
                    val artist = MojibakeRepair.fixGbkMojibake(rawArtist)
                    val album = MojibakeRepair.fixGbkMojibake(rawAlbum)
                    val albumId = cursor.getLong(albumIdCol)
                    val mimeType = cursor.getString(mimeCol)

                    val rawPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""
                    val folderName = extractFolderName(rawPath)
                    if (folderName.isNotEmpty()) folders += folderName

                    val bitrateBps = if (bitrateCol >= 0 && !cursor.isNull(bitrateCol)) {
                        cursor.getInt(bitrateCol).coerceAtLeast(0)
                    } else {
                        0
                    }
                    val bitrateKbps = if (bitrateBps >= 1000) bitrateBps / 1000 else bitrateBps

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        mediaId
                    ).toString()

                    // Routed via LocalAudioArtFetcher (API 29+ loadThumbnail -> MediaMetadataRetriever -> albumart fallback)
                    val artworkUri = "local-audio-art://$mediaId/$albumId"

                    discovered += Track(
                        id = "ms_$mediaId",
                        title = title,
                        artist = artist,
                        album = album,
                        uri = contentUri,
                        durationMs = durationMs,
                        artworkUri = artworkUri,
                        sourceType = TrackSourceType.LOCAL_MEDIA_STORE,
                        mimeType = mimeType,
                        bitrateKbps = bitrateKbps,
                        folderName = folderName.ifEmpty { "本地音频" },
                        mediaStoreId = mediaId
                    )
                }
            }
        }

        val filtered = TrackLibraryEngine.filterLocalTracks(
            tracks = discovered,
            minDurationMs = minDurationMs,
            excludedFolders = excludedFolders
        )
        val deduped = TrackLibraryEngine.deduplicate(filtered)

        ScanLocalResult(
            tracks = deduped,
            allDiscoveredFolders = folders.sorted(),
            permissionMissing = false
        )
    }

    /**
     * Resolves lyrics in priority order:
     * 1. User-imported custom LRC for this track (SAF)
     * 2. Track embedded/built-in LRC text
     * 3. Same-folder sidecar .lrc file lookup (best-effort under Scoped Storage)
     */
    suspend fun loadLyricsForTrack(
        context: Context,
        track: Track,
        customLyricsByTrackKey: Map<String, String>
    ): ParsedLyrics = withContext(Dispatchers.IO) {
        customLyricsByTrackKey[track.stableKey]?.let { custom ->
            val parsed = LrcParser.parse(custom)
            if (!parsed.isEmpty) return@withContext parsed
        }

        track.embeddedLyrics?.let { embedded ->
            val parsed = LrcParser.parse(embedded)
            if (!parsed.isEmpty) return@withContext parsed
        }

        if (track.sourceType == TrackSourceType.LOCAL_MEDIA_STORE && track.mediaStoreId != null) {
            tryReadSidecarLrc(context, track.mediaStoreId!!)?.let { rawBytes ->
                val text = LrcParser.decodeBytes(rawBytes)
                val parsed = LrcParser.parse(text)
                if (!parsed.isEmpty) return@withContext parsed
            }
        }

        ParsedLyrics()
    }

    private fun tryReadSidecarLrc(context: Context, mediaStoreId: Long): ByteArray? = runCatching {
        @Suppress("DEPRECATION")
        val projection = arrayOf(MediaStore.Audio.Media.DATA)
        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaStoreId)
        val path = context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: return@runCatching null

        val audioFile = File(path)
        val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
        if (lrcFile.exists() && lrcFile.canRead() && lrcFile.length() in 1..2_000_000) {
            lrcFile.readBytes()
        } else {
            null
        }
    }.getOrNull()

    private fun extractFolderName(rawPath: String): String {
        val cleaned = rawPath.trim().trimEnd('/', '\\')
        if (cleaned.isEmpty()) return ""
        return if (cleaned.contains('.')) {
            // Legacy DATA column includes filename
            File(cleaned).parentFile?.name.orEmpty()
        } else {
            cleaned.substringAfterLast('/').substringAfterLast('\\')
        }
    }
}

data class ScanLocalResult(
    val tracks: List<Track>,
    val allDiscoveredFolders: List<String>,
    val permissionMissing: Boolean
)
