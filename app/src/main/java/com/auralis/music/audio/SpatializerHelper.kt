package com.auralis.music.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.Spatializer
import android.os.Build

data class HardwareSpatialInfo(
    val supported: Boolean,
    val enabled: Boolean,
    val available: Boolean,
    val headTrackerAvailable: Boolean,
    val label: String
)

/**
 * Queries Android 12L+ (API 32+) native Spatializer hardware capability so users
 * can see whether their device supports system-level Dolby/Spatial head-tracking
 * alongside Auralis's built-in 3D DSP engine.
 */
object SpatializerHelper {

    fun inspect(context: Context): HardwareSpatialInfo {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S_V2) {
            return HardwareSpatialInfo(
                supported = false,
                enabled = false,
                available = false,
                headTrackerAvailable = false,
                label = "Software 3D DSP Active"
            )
        }
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return fallback()
            val spatializer = audioManager.spatializer
            val level = spatializer.immersiveAudioLevel
            val isSupported = level != Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE
            val isEnabled = spatializer.isEnabled
            val isAvailable = spatializer.isAvailable
            val headTracker = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                spatializer.isHeadTrackerAvailable
            } else {
                false
            }
            val canSpatializeStereo = spatializer.canBeSpatialized(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setSampleRate(48000)
                    .build()
            )
            val label = when {
                isSupported && isEnabled && headTracker -> "Hardware Spatial + Head Tracking"
                isSupported && isEnabled && isAvailable -> "Hardware Spatial Audio Ready"
                isSupported && canSpatializeStereo -> "Hardware Spatial Capable"
                else -> "Auralis 3D DSP Engine"
            }
            HardwareSpatialInfo(
                supported = isSupported,
                enabled = isEnabled,
                available = isAvailable,
                headTrackerAvailable = headTracker,
                label = label
            )
        } catch (_: Throwable) {
            fallback()
        }
    }

    private fun fallback() = HardwareSpatialInfo(
        supported = false,
        enabled = false,
        available = false,
        headTrackerAvailable = false,
        label = "Auralis 3D DSP Engine"
    )
}
