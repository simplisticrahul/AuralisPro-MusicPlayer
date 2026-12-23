package com.auralis.music.data

import android.net.Uri
import java.util.Locale

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: Uri,
    val albumArtUri: Uri,
    val filePath: String,
    val folderPath: String,
    val folderName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val bitrateBps: Int,
    val dateAddedSec: Long,
    val year: Int,
    val trackNumber: Int
) {
    val formatLabel: String
        get() {
            val lowerPath = filePath.lowercase(Locale.ROOT)
            val lowerMime = mimeType.lowercase(Locale.ROOT)
            return when {
                lowerMime.contains("flac") || lowerPath.endsWith(".flac") -> "FLAC"
                lowerMime.contains("wav") || lowerPath.endsWith(".wav") -> "WAV"
                lowerMime.contains("alac") || lowerPath.endsWith(".alac") -> "ALAC"
                lowerMime.contains("dsd") || lowerPath.endsWith(".dsf") || lowerPath.endsWith(".dff") -> "DSD"
                lowerMime.contains("aiff") || lowerPath.endsWith(".aiff") -> "AIFF"
                lowerMime.contains("opus") || lowerPath.endsWith(".opus") -> "OPUS"
                lowerMime.contains("ogg") || lowerMime.contains("vorbis") || lowerPath.endsWith(".ogg") -> "OGG"
                lowerMime.contains("mp4") || lowerMime.contains("aac") || lowerPath.endsWith(".m4a") || lowerPath.endsWith(".aac") -> "AAC"
                lowerMime.contains("mpeg") || lowerPath.endsWith(".mp3") -> "MP3"
                else -> "AUDIO"
            }
        }

    val isLossless: Boolean
        get() = formatLabel in setOf("FLAC", "WAV", "ALAC", "DSD", "AIFF")

    val isHiRes: Boolean
        get() = isLossless || bitrateBps >= 300_000

    val bitrateKbps: Int
        get() = when {
            bitrateBps > 0 -> (bitrateBps / 1000)
            durationMs > 1000 && sizeBytes > 0 -> ((sizeBytes * 8L) / durationMs).toInt()
            else -> 0
        }

    val qualityBadge: String
        get() {
            val kbps = bitrateKbps
            return when {
                isLossless && kbps > 0 -> "$formatLabel • LOSSLESS • ${kbps} kbps"
                isLossless -> "$formatLabel • LOSSLESS"
                kbps >= 300 -> "$formatLabel • HQ ${kbps} kbps"
                kbps > 0 -> "$formatLabel • ${kbps} kbps"
                else -> formatLabel
            }
        }

    val shortFormatBadge: String
        get() = if (isLossless) "$formatLabel HD" else if (bitrateKbps >= 256) "$formatLabel HQ" else formatLabel
}

data class Album(
    val id: Long,
    val name: String,
    val artist: String,
    val albumArtUri: Uri,
    val songCount: Int,
    val year: Int,
    val songs: List<Song>
)

data class Artist(
    val name: String,
    val songCount: Int,
    val albumCount: Int,
    val artworkUri: Uri?,
    val songs: List<Song>
)

data class MusicFolder(
    val path: String,
    val name: String,
    val songCount: Int,
    val songs: List<Song>
)

data class Playlist(
    val id: String,
    val name: String,
    val songIds: List<Long>,
    val createdAtMs: Long
)

data class AudioTechDetails(
    val codec: String,
    val sampleRateHz: Int,
    val bitrateBps: Int,
    val channels: Int,
    val bitDepthHint: String,
    val fileSizeBytes: Long,
    val filePath: String
) {
    val sampleRateFormatted: String
        get() = if (sampleRateHz > 0) {
            val khz = sampleRateHz / 1000.0
            if (khz % 1.0 == 0.0) "${khz.toInt()} kHz" else String.format(Locale.US, "%.1f kHz", khz)
        } else "48 kHz"

    val channelFormatted: String
        get() = when (channels) {
            1 -> "Mono (1.0)"
            2 -> "Stereo (2.0)"
            6 -> "Surround (5.1)"
            8 -> "Surround (7.1)"
            else -> if (channels > 0) "${channels}ch" else "Stereo (2.0)"
        }
}

enum class SortOrder(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    DATE_ADDED("Recently Added"),
    DURATION("Duration"),
    FILE_SIZE("File Size")
}

enum class LibraryTab(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    FOLDERS("Folders"),
    PLAYLISTS("Playlists")
}

enum class AppDestination(val label: String) {
    HOME("Discover"),
    LIBRARY("Library"),
    SOUND_LAB("Sound Lab"),
    QUEUE("Up Next")
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

fun formatDuration(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSec = safeMs / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        String.format(Locale.US, "%d KB", (bytes / 1024L).coerceAtLeast(1L))
    }
}
