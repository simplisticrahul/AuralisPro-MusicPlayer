package com.auralis.music.data

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts high-precision technical audio stream info (sample rate, codec, bit depth hint,
 * channel count, bitrate) for the audiophile Track Info inspector sheet.
 */
object AudioMetaInspector {

    suspend fun inspect(context: Context, song: Song): AudioTechDetails = withContext(Dispatchers.IO) {
        var sampleRate = 0
        var bitrate = song.bitrateBps
        var channels = 2
        var bitDepthHint = if (song.isLossless) "24-bit / 16-bit PCM" else "32-bit float decoded"
        var codec = song.formatLabel

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, song.contentUri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                        val extractedBr = format.getInteger(MediaFormat.KEY_BIT_RATE)
                        if (extractedBr > 0) bitrate = extractedBr
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        val enc = format.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        bitDepthHint = when (enc) {
                            android.media.AudioFormat.ENCODING_PCM_FLOAT -> "32-bit Float Hi-Res"
                            android.media.AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24-bit Studio Master"
                            android.media.AudioFormat.ENCODING_PCM_32BIT -> "32-bit Master PCM"
                            else -> "16-bit CD Quality"
                        }
                    }
                    codec = when {
                        mime.contains("flac") -> "FLAC Lossless"
                        mime.contains("alac") -> "ALAC Lossless"
                        mime.contains("raw") -> "Uncompressed PCM / WAV"
                        mime.contains("opus") -> "Opus Audio"
                        mime.contains("vorbis") -> "Ogg Vorbis"
                        mime.contains("mp4a") -> "AAC-LC / M4A"
                        mime.contains("mpeg") -> "MPEG-1 Layer III (MP3)"
                        else -> song.formatLabel
                    }
                    break
                }
            }
        } catch (_: Exception) {
        } finally {
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }

        if (sampleRate == 0 || bitrate == 0) {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(context, song.contentUri)
                if (bitrate == 0) {
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.let {
                        bitrate = it
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && sampleRate == 0) {
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()?.let {
                        sampleRate = it
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    mmr.release()
                } catch (_: Exception) {
                }
            }
        }

        AudioTechDetails(
            codec = codec,
            sampleRateHz = if (sampleRate > 0) sampleRate else 44100,
            bitrateBps = if (bitrate > 0) bitrate else song.bitrateKbps * 1000,
            channels = channels.coerceAtLeast(1),
            bitDepthHint = bitDepthHint,
            fileSizeBytes = song.sizeBytes,
            filePath = song.filePath.ifBlank { song.contentUri.toString() }
        )
    }
}
