package com.auralis.music.audio

import kotlin.math.max

/**
 * Standard 10-band ISO octave EQ center frequencies.
 */
object EqBands {
    val FREQUENCIES = floatArrayOf(
        31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
    )
    val LABELS = listOf(
        "31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K"
    )
    const val BAND_COUNT = 10
    const val MIN_GAIN_DB = -15f
    const val MAX_GAIN_DB = 15f
}

/**
 * Spatial surround room profiles inspired by Dolby Atmos listening modes.
 */
enum class SpatialMode(
    val displayName: String,
    val subtitle: String,
    val defaultWidth: Float,
    val defaultSurround: Float,
    val defaultBassPunch: Float,
    val defaultVocalClarity: Float,
    val delayMsLeft: FloatArray,
    val delayMsRight: FloatArray,
    val feedback: Float,
    val crossfeed: Float
) {
    OFF(
        displayName = "Off",
        subtitle = "Pure direct stereo",
        defaultWidth = 1.0f,
        defaultSurround = 0.0f,
        defaultBassPunch = 0.0f,
        defaultVocalClarity = 0.0f,
        delayMsLeft = floatArrayOf(11.3f, 19.7f, 29.3f),
        delayMsRight = floatArrayOf(13.1f, 23.3f, 33.7f),
        feedback = 0.0f,
        crossfeed = 0.0f
    ),
    MUSIC(
        displayName = "Music",
        subtitle = "Wide airy soundstage & warm punch",
        defaultWidth = 1.38f,
        defaultSurround = 0.42f,
        defaultBassPunch = 0.30f,
        defaultVocalClarity = 0.22f,
        delayMsLeft = floatArrayOf(11.3f, 21.1f, 34.7f),
        delayMsRight = floatArrayOf(14.9f, 25.7f, 39.3f),
        feedback = 0.16f,
        crossfeed = 0.18f
    ),
    CINEMA(
        displayName = "Cinema",
        subtitle = "Deep 3D theater immersion & sub-bass",
        defaultWidth = 1.62f,
        defaultSurround = 0.72f,
        defaultBassPunch = 0.55f,
        defaultVocalClarity = 0.35f,
        delayMsLeft = floatArrayOf(17.3f, 31.1f, 49.7f),
        delayMsRight = floatArrayOf(21.7f, 37.9f, 56.3f),
        feedback = 0.26f,
        crossfeed = 0.24f
    ),
    DYNAMIC(
        displayName = "Dynamic",
        subtitle = "Adaptive loudness & vibrant clarity",
        defaultWidth = 1.45f,
        defaultSurround = 0.50f,
        defaultBassPunch = 0.45f,
        defaultVocalClarity = 0.40f,
        delayMsLeft = floatArrayOf(12.7f, 23.9f, 37.3f),
        delayMsRight = floatArrayOf(15.3f, 28.1f, 42.1f),
        feedback = 0.19f,
        crossfeed = 0.15f
    ),
    VOICE(
        displayName = "Voice",
        subtitle = "Focused center vocals & crisp presence",
        defaultWidth = 1.12f,
        defaultSurround = 0.22f,
        defaultBassPunch = 0.10f,
        defaultVocalClarity = 0.65f,
        delayMsLeft = floatArrayOf(9.7f, 17.3f, 26.1f),
        delayMsRight = floatArrayOf(11.3f, 19.9f, 29.3f),
        feedback = 0.10f,
        crossfeed = 0.12f
    ),
    STUDIO(
        displayName = "Studio",
        subtitle = "Precision reference imaging & balance",
        defaultWidth = 1.24f,
        defaultSurround = 0.28f,
        defaultBassPunch = 0.15f,
        defaultVocalClarity = 0.18f,
        delayMsLeft = floatArrayOf(8.3f, 15.1f, 23.9f),
        delayMsRight = floatArrayOf(9.7f, 17.9f, 27.1f),
        feedback = 0.11f,
        crossfeed = 0.14f
    )
}

data class EqPreset(
    val id: String,
    val name: String,
    val bandsDb: List<Float>,
    val spatialMode: SpatialMode = SpatialMode.MUSIC,
    val bassPunch: Float = 0.25f,
    val stereoWidth: Float = 1.25f,
    val surroundDepth: Float = 0.35f,
    val vocalClarity: Float = 0.2f,
    val isCustom: Boolean = false
)

object BuiltInPresets {
    val FLAT = EqPreset(
        id = "flat",
        name = "Flat",
        bandsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        spatialMode = SpatialMode.OFF,
        bassPunch = 0f,
        stereoWidth = 1.0f,
        surroundDepth = 0f,
        vocalClarity = 0f
    )
    val ATMOS_MUSIC = EqPreset(
        id = "spatial_music",
        name = "Spatial Hi-Fi",
        bandsDb = listOf(3.5f, 3.0f, 1.5f, 0.0f, -0.5f, 0.5f, 1.8f, 2.8f, 3.5f, 4.0f),
        spatialMode = SpatialMode.MUSIC,
        bassPunch = 0.35f,
        stereoWidth = 1.42f,
        surroundDepth = 0.48f,
        vocalClarity = 0.25f
    )
    val BASS_EXTREME = EqPreset(
        id = "bass_boost",
        name = "Deep Bass",
        bandsDb = listOf(7.5f, 6.5f, 4.5f, 2.0f, -0.5f, -0.5f, 0.5f, 1.5f, 2.0f, 1.5f),
        spatialMode = SpatialMode.DYNAMIC,
        bassPunch = 0.72f,
        stereoWidth = 1.32f,
        surroundDepth = 0.35f,
        vocalClarity = 0.15f
    )
    val CINEMA_3D = EqPreset(
        id = "cinema_3d",
        name = "Cinema 3D",
        bandsDb = listOf(6.0f, 4.5f, 2.0f, -0.5f, -1.0f, 1.0f, 3.0f, 3.5f, 2.5f, 3.0f),
        spatialMode = SpatialMode.CINEMA,
        bassPunch = 0.58f,
        stereoWidth = 1.65f,
        surroundDepth = 0.74f,
        vocalClarity = 0.38f
    )
    val VOCAL_AIR = EqPreset(
        id = "vocal_air",
        name = "Crystal Vocal",
        bandsDb = listOf(-1.5f, -0.5f, 0.0f, 1.5f, 3.0f, 4.5f, 4.0f, 2.5f, 1.5f, 2.0f),
        spatialMode = SpatialMode.VOICE,
        bassPunch = 0.12f,
        stereoWidth = 1.15f,
        surroundDepth = 0.22f,
        vocalClarity = 0.65f
    )
    val CONCERT_HALL = EqPreset(
        id = "concert_hall",
        name = "Concert Hall",
        bandsDb = listOf(3.0f, 2.5f, 1.0f, 0.5f, 0.0f, 0.5f, 1.5f, 3.0f, 4.0f, 4.5f),
        spatialMode = SpatialMode.CINEMA,
        bassPunch = 0.32f,
        stereoWidth = 1.75f,
        surroundDepth = 0.80f,
        vocalClarity = 0.20f
    )
    val ELECTRONIC = EqPreset(
        id = "electronic",
        name = "EDM / Club",
        bandsDb = listOf(6.5f, 5.5f, 3.0f, 0.0f, -1.5f, 0.0f, 2.0f, 3.5f, 5.0f, 4.5f),
        spatialMode = SpatialMode.DYNAMIC,
        bassPunch = 0.65f,
        stereoWidth = 1.50f,
        surroundDepth = 0.45f,
        vocalClarity = 0.18f
    )
    val STUDIO_REF = EqPreset(
        id = "studio_ref",
        name = "Studio Ref",
        bandsDb = listOf(1.0f, 0.5f, 0.0f, 0.0f, 0.0f, 0.5f, 0.5f, 1.0f, 1.5f, 1.5f),
        spatialMode = SpatialMode.STUDIO,
        bassPunch = 0.12f,
        stereoWidth = 1.22f,
        surroundDepth = 0.26f,
        vocalClarity = 0.18f
    )
    val ACOUSTIC = EqPreset(
        id = "acoustic",
        name = "Acoustic",
        bandsDb = listOf(2.5f, 2.0f, 1.5f, 0.5f, 1.0f, 1.5f, 2.5f, 3.5f, 3.0f, 2.5f),
        spatialMode = SpatialMode.MUSIC,
        bassPunch = 0.20f,
        stereoWidth = 1.35f,
        surroundDepth = 0.42f,
        vocalClarity = 0.32f
    )
    val NIGHT_LOUNGE = EqPreset(
        id = "night_lounge",
        name = "Night Calm",
        bandsDb = listOf(3.0f, 2.5f, 1.0f, 0.5f, 0.0f, -0.5f, -1.0f, -1.5f, -2.0f, -2.5f),
        spatialMode = SpatialMode.MUSIC,
        bassPunch = 0.28f,
        stereoWidth = 1.28f,
        surroundDepth = 0.38f,
        vocalClarity = 0.15f
    )

    val ALL: List<EqPreset> = listOf(
        ATMOS_MUSIC,
        BASS_EXTREME,
        CINEMA_3D,
        VOCAL_AIR,
        CONCERT_HALL,
        ELECTRONIC,
        STUDIO_REF,
        ACOUSTIC,
        NIGHT_LOUNGE,
        FLAT
    )
}

data class DspConfig(
    val enabled: Boolean = true,
    val activePresetId: String = BuiltInPresets.ATMOS_MUSIC.id,
    val bandsDb: List<Float> = BuiltInPresets.ATMOS_MUSIC.bandsDb,
    val preampDb: Float = 0f,
    val spatialMode: SpatialMode = BuiltInPresets.ATMOS_MUSIC.spatialMode,
    val bassPunch: Float = BuiltInPresets.ATMOS_MUSIC.bassPunch,          // 0f..1f
    val stereoWidth: Float = BuiltInPresets.ATMOS_MUSIC.stereoWidth,      // 0f..2f (1f = normal)
    val surroundDepth: Float = BuiltInPresets.ATMOS_MUSIC.surroundDepth,  // 0f..1f
    val vocalClarity: Float = BuiltInPresets.ATMOS_MUSIC.vocalClarity,    // 0f..1f
    val volumeLeveler: Boolean = true,
    val limiterEnabled: Boolean = true,
    val autoHeadroom: Boolean = true,
    val bassMonoCoherence: Boolean = true
) {
    /**
     * Normalized 10-band array clamped safely to [-15, +15] dB.
     */
    fun clampedBands(): FloatArray {
        val out = FloatArray(EqBands.BAND_COUNT)
        for (i in 0 until EqBands.BAND_COUNT) {
            val raw = bandsDb.getOrElse(i) { 0f }
            out[i] = raw.coerceIn(EqBands.MIN_GAIN_DB, EqBands.MAX_GAIN_DB)
        }
        return out
    }

    /**
     * Computes recommended automatic headroom attenuation in dB so positive EQ
     * boosts and bass punch never clip or pump the limiter harshly.
     */
    fun effectivePreampDb(): Float {
        val base = preampDb.coerceIn(-12f, 12f)
        if (!autoHeadroom) return base
        val maxBoost = max(0f, clampedBands().maxOrNull() ?: 0f)
        val bassBoostDb = bassPunch.coerceIn(0f, 1f) * 3.5f
        val vocalBoostDb = vocalClarity.coerceIn(0f, 1f) * 2.0f
        val compensation = (maxBoost * 0.55f) + (bassBoostDb * 0.35f) + (vocalBoostDb * 0.2f)
        return (base - compensation).coerceIn(-18f, 12f)
    }

    fun sanitized(): DspConfig = copy(
        bandsDb = clampedBands().toList(),
        preampDb = preampDb.coerceIn(-12f, 12f),
        bassPunch = bassPunch.coerceIn(0f, 1f),
        stereoWidth = stereoWidth.coerceIn(0f, 2f),
        surroundDepth = surroundDepth.coerceIn(0f, 1f),
        vocalClarity = vocalClarity.coerceIn(0f, 1f)
    )
}
