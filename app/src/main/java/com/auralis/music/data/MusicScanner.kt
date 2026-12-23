package com.auralis.music.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Automatic full-device audio library scanner using MediaStore.
 * Supports Android 8–15 permissions, real-time ContentObserver updates when new
 * songs are downloaded or copied, and active folder rescanning via MediaScannerConnection.
 */
class MusicScanner(private val context: Context) {

    fun requiredAudioPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            requiredAudioPermission()
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Emits whenever the device's MediaStore audio database changes (e.g. a new song is downloaded).
     */
    fun observeMediaChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        try {
            context.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
        } catch (_: SecurityException) {
            // Permission not granted yet
        }
        awaitClose {
            try {
                context.contentResolver.unregisterContentObserver(observer)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Automatically finds all songs on the device.
     */
    suspend fun scanAllSongs(
        minDurationMs: Long = 10_000L,
        excludeRingtonesAndAlerts: Boolean = true
    ): List<Song> = withContext(Dispatchers.IO) {
        if (!hasAudioPermission()) return@withContext emptyList()

        val songs = ArrayList<Song>()
        val seenIds = HashSet<Long>()
        val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.IS_MUSIC,
            MediaStore.Audio.Media.IS_RINGTONE,
            MediaStore.Audio.Media.IS_ALARM,
            MediaStore.Audio.Media.IS_NOTIFICATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projectionList.add(MediaStore.Audio.Media.BITRATE)
        }

        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val selectionParts = mutableListOf("${MediaStore.Audio.Media.DURATION} >= ?")
        val selectionArgs = mutableListOf(minDurationMs.toString())

        if (excludeRingtonesAndAlerts) {
            selectionParts.add("${MediaStore.Audio.Media.IS_RINGTONE} = 0")
            selectionParts.add("${MediaStore.Audio.Media.IS_ALARM} = 0")
            selectionParts.add("${MediaStore.Audio.Media.IS_NOTIFICATION} = 0")
        }

        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        try {
            context.contentResolver.query(
                collectionUri,
                projectionList.toTypedArray(),
                selectionParts.joinToString(" AND "),
                selectionArgs.toTypedArray(),
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    if (!seenIds.add(id)) continue

                    val duration = cursor.getLong(durationCol)
                    if (duration < minDurationMs) continue

                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val lowerPath = filePath.lowercase()
                    if (excludeRingtonesAndAlerts && (
                            lowerPath.contains("/ringtones/") ||
                            lowerPath.contains("/notifications/") ||
                            lowerPath.contains("/alarms/") ||
                            lowerPath.contains("/whatsapp/media/whatsapp audio/sent/")
                        )
                    ) {
                        continue
                    }

                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    if (filePath.isNotEmpty() && sizeBytes == 0L) {
                        continue
                    }

                    val rawTitle = cursor.getString(titleCol)?.trim()
                    val title = if (rawTitle.isNullOrBlank() || rawTitle == "<unknown>") {
                        filePath.substringAfterLast('/').substringBeforeLast('.').ifBlank { "Untitled Track" }
                    } else rawTitle

                    val rawArtist = cursor.getString(artistCol)?.trim()
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") {
                        "Unknown Artist"
                    } else rawArtist

                    val rawAlbum = cursor.getString(albumCol)?.trim()
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") {
                        "Single / Unknown Album"
                    } else rawAlbum

                    val albumId = cursor.getLong(albumIdCol)
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""
                    val dateAdded = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    val year = if (yearCol >= 0) cursor.getInt(yearCol) else 0
                    val track = if (trackCol >= 0) cursor.getInt(trackCol) else 0
                    val bitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0

                    val folderPath = filePath.substringBeforeLast('/', missingDelimiterValue = "")
                    val folderName = folderPath.substringAfterLast('/', missingDelimiterValue = "Music").ifBlank { "Music" }

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val albumArtUri = ContentUris.withAppendedId(albumArtBaseUri, albumId)

                    songs.add(
                        Song(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            durationMs = duration,
                            contentUri = contentUri,
                            albumArtUri = albumArtUri,
                            filePath = filePath,
                            folderPath = folderPath,
                            folderName = folderName,
                            mimeType = mimeType,
                            sizeBytes = sizeBytes,
                            bitrateBps = bitrate,
                            dateAddedSec = dateAdded,
                            year = year,
                            trackNumber = track
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Gracefully return whatever was collected
        }

        songs
    }

    /**
     * Proactively triggers MediaScannerConnection across common storage folders so
     * newly copied audio files get indexed immediately by Android MediaStore.
     */
    suspend fun triggerDeviceMediaScan(): Int = withContext(Dispatchers.IO) {
        val audioExtensions = setOf(
            "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "alac", "wma", "aiff", "dsf", "dff", "amr"
        )
        val candidateDirs = listOfNotNull(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PODCASTS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_AUDIOBOOKS),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_RECORDINGS)
            } else null,
            File(Environment.getExternalStorageDirectory(), "Audio"),
            File(Environment.getExternalStorageDirectory(), "Songs")
        )

        val filesToScan = mutableListOf<String>()
        for (dir in candidateDirs) {
            if (dir.exists() && dir.isDirectory && dir.canRead()) {
                collectAudioFiles(dir, audioExtensions, filesToScan, depth = 0, maxDepth = 4, limit = 1500)
            }
        }

        if (filesToScan.isNotEmpty()) {
            try {
                MediaScannerConnection.scanFile(
                    context,
                    filesToScan.toTypedArray(),
                    null,
                    null
                )
            } catch (_: Exception) {
            }
        }
        filesToScan.size
    }

    private fun collectAudioFiles(
        dir: File,
        extensions: Set<String>,
        out: MutableList<String>,
        depth: Int,
        maxDepth: Int,
        limit: Int
    ) {
        if (depth > maxDepth || out.size >= limit) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (out.size >= limit) return
            if (child.isDirectory) {
                if (!child.name.startsWith(".")) {
                    collectAudioFiles(child, extensions, out, depth + 1, maxDepth, limit)
                }
            } else if (child.isFile) {
                val ext = child.extension.lowercase()
                if (ext in extensions) {
                    out.add(child.absolutePath)
                }
            }
        }
    }

    companion object {
        fun buildAlbums(songs: List<Song>): List<Album> {
            return songs
                .groupBy { it.albumId to it.album }
                .map { (key, list) ->
                    val first = list.first()
                    Album(
                        id = key.first,
                        name = key.second,
                        artist = first.artist,
                        albumArtUri = first.albumArtUri,
                        songCount = list.size,
                        year = list.maxOfOrNull { it.year } ?: 0,
                        songs = list.sortedBy { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                    )
                }
                .sortedBy { it.name.lowercase() }
        }

        fun buildArtists(songs: List<Song>): List<Artist> {
            return songs
                .groupBy { it.artist }
                .map { (name, list) ->
                    Artist(
                        name = name,
                        songCount = list.size,
                        albumCount = list.map { it.albumId }.distinct().size,
                        artworkUri = list.firstOrNull()?.albumArtUri,
                        songs = list.sortedBy { it.title.lowercase() }
                    )
                }
                .sortedBy { it.name.lowercase() }
        }

        fun buildFolders(songs: List<Song>): List<MusicFolder> {
            return songs
                .groupBy { it.folderPath.ifBlank { "/Music" } }
                .map { (path, list) ->
                    MusicFolder(
                        path = path,
                        name = path.substringAfterLast('/').ifBlank { "Internal Music" },
                        songCount = list.size,
                        songs = list.sortedBy { it.title.lowercase() }
                    )
                }
                .sortedByDescending { it.songCount }
        }

        fun sortSongs(songs: List<Song>, order: SortOrder): List<Song> = when (order) {
            SortOrder.TITLE -> songs.sortedBy { it.title.lowercase() }
            SortOrder.ARTIST -> songs.sortedBy { it.artist.lowercase() }
            SortOrder.ALBUM -> songs.sortedBy { it.album.lowercase() }
            SortOrder.DATE_ADDED -> songs.sortedByDescending { it.dateAddedSec }
            SortOrder.DURATION -> songs.sortedByDescending { it.durationMs }
            SortOrder.FILE_SIZE -> songs.sortedByDescending { it.sizeBytes }
        }
    }
}
