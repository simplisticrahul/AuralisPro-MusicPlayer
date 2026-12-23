package com.auralis.music.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.auralis.music.audio.BuiltInPresets
import com.auralis.music.audio.DspConfig
import com.auralis.music.audio.EqBands
import com.auralis.music.audio.EqPreset
import com.auralis.music.audio.SpatialMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.auralisDataStore by preferencesDataStore(name = "auralis_prefs")

data class PersistedAppState(
    val dspConfig: DspConfig = DspConfig(),
    val customPresets: List<EqPreset> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val recentlyPlayedIds: List<Long> = emptyList(),
    val playCounts: Map<Long, Int> = emptyMap(),
    val playlists: List<Playlist> = emptyList(),
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val sortOrder: SortOrder = SortOrder.DATE_ADDED,
    val minDurationSec: Int = 10,
    val excludeAlerts: Boolean = true,
    val lastSongId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f
)

/**
 * Persists EQ profiles, custom DSP presets, playlists, favorites, listening history,
 * and playback preferences using Jetpack DataStore Preferences + org.json (zero kapt overhead).
 */
class UserPrefsRepository(private val context: Context) {

    private object Keys {
        val DSP_JSON = stringPreferencesKey("dsp_config_json")
        val CUSTOM_PRESETS_JSON = stringPreferencesKey("custom_presets_json")
        val FAVORITES = stringSetPreferencesKey("favorite_song_ids")
        val RECENT_IDS_JSON = stringPreferencesKey("recent_song_ids_json")
        val PLAY_COUNTS_JSON = stringPreferencesKey("play_counts_json")
        val PLAYLISTS_JSON = stringPreferencesKey("playlists_json")
        val SHUFFLE = booleanPreferencesKey("shuffle_enabled")
        val REPEAT = stringPreferencesKey("repeat_mode")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val MIN_DURATION_SEC = longPreferencesKey("min_duration_sec")
        val EXCLUDE_ALERTS = booleanPreferencesKey("exclude_alerts")
        val LAST_SONG_ID = longPreferencesKey("last_song_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    }

    val stateFlow: Flow<PersistedAppState> = context.auralisDataStore.data.map { prefs ->
        val dsp = prefs[Keys.DSP_JSON]?.let(::decodeDspConfig) ?: DspConfig()
        val customPresets = prefs[Keys.CUSTOM_PRESETS_JSON]?.let(::decodePresets) ?: emptyList()
        val favorites = prefs[Keys.FAVORITES]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
        val recents = prefs[Keys.RECENT_IDS_JSON]?.let(::decodeLongList) ?: emptyList()
        val counts = prefs[Keys.PLAY_COUNTS_JSON]?.let(::decodePlayCounts) ?: emptyMap()
        val playlists = prefs[Keys.PLAYLISTS_JSON]?.let(::decodePlaylists) ?: emptyList()
        val repeat = prefs[Keys.REPEAT]?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() } ?: RepeatMode.OFF
        val sort = prefs[Keys.SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() } ?: SortOrder.DATE_ADDED

        PersistedAppState(
            dspConfig = dsp,
            customPresets = customPresets,
            favoriteIds = favorites,
            recentlyPlayedIds = recents,
            playCounts = counts,
            playlists = playlists,
            shuffleEnabled = prefs[Keys.SHUFFLE] ?: false,
            repeatMode = repeat,
            sortOrder = sort,
            minDurationSec = (prefs[Keys.MIN_DURATION_SEC] ?: 10L).toInt().coerceIn(0, 120),
            excludeAlerts = prefs[Keys.EXCLUDE_ALERTS] ?: true,
            lastSongId = prefs[Keys.LAST_SONG_ID] ?: -1L,
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f)
        )
    }

    suspend fun saveDspConfig(config: DspConfig) {
        context.auralisDataStore.edit { it[Keys.DSP_JSON] = encodeDspConfig(config.sanitized()) }
    }

    suspend fun saveCustomPresets(presets: List<EqPreset>) {
        context.auralisDataStore.edit { it[Keys.CUSTOM_PRESETS_JSON] = encodePresets(presets) }
    }

    suspend fun saveFavorites(ids: Set<Long>) {
        context.auralisDataStore.edit { it[Keys.FAVORITES] = ids.map { id -> id.toString() }.toSet() }
    }

    suspend fun recordSongPlayed(songId: Long, currentRecents: List<Long>, currentCounts: Map<Long, Int>) {
        val nextRecents = (listOf(songId) + currentRecents.filter { it != songId }).take(40)
        val nextCounts = currentCounts.toMutableMap().apply {
            put(songId, (get(songId) ?: 0) + 1)
        }
        context.auralisDataStore.edit {
            it[Keys.RECENT_IDS_JSON] = encodeLongList(nextRecents)
            it[Keys.PLAY_COUNTS_JSON] = encodePlayCounts(nextCounts)
            it[Keys.LAST_SONG_ID] = songId
        }
    }

    suspend fun savePlaylists(playlists: List<Playlist>) {
        context.auralisDataStore.edit { it[Keys.PLAYLISTS_JSON] = encodePlaylists(playlists) }
    }

    suspend fun savePlaybackFlags(shuffle: Boolean, repeat: RepeatMode, speed: Float) {
        context.auralisDataStore.edit {
            it[Keys.SHUFFLE] = shuffle
            it[Keys.REPEAT] = repeat.name
            it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun saveSortAndScanPrefs(sortOrder: SortOrder, minDurationSec: Int, excludeAlerts: Boolean) {
        context.auralisDataStore.edit {
            it[Keys.SORT_ORDER] = sortOrder.name
            it[Keys.MIN_DURATION_SEC] = minDurationSec.toLong()
            it[Keys.EXCLUDE_ALERTS] = excludeAlerts
        }
    }

    suspend fun saveLastPosition(songId: Long, positionMs: Long) {
        context.auralisDataStore.edit {
            it[Keys.LAST_SONG_ID] = songId
            it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    companion object {
        fun encodeDspConfig(c: DspConfig): String {
            val obj = JSONObject()
            obj.put("enabled", c.enabled)
            obj.put("activePresetId", c.activePresetId)
            val bands = JSONArray()
            c.clampedBands().forEach { bands.put(it.toDouble()) }
            obj.put("bandsDb", bands)
            obj.put("preampDb", c.preampDb.toDouble())
            obj.put("spatialMode", c.spatialMode.name)
            obj.put("bassPunch", c.bassPunch.toDouble())
            obj.put("stereoWidth", c.stereoWidth.toDouble())
            obj.put("surroundDepth", c.surroundDepth.toDouble())
            obj.put("vocalClarity", c.vocalClarity.toDouble())
            obj.put("volumeLeveler", c.volumeLeveler)
            obj.put("limiterEnabled", c.limiterEnabled)
            obj.put("autoHeadroom", c.autoHeadroom)
            obj.put("bassMonoCoherence", c.bassMonoCoherence)
            return obj.toString()
        }

        fun decodeDspConfig(raw: String): DspConfig = runCatching {
            val obj = JSONObject(raw)
            val bandsArr = obj.optJSONArray("bandsDb")
            val bands = MutableList(EqBands.BAND_COUNT) { idx ->
                if (bandsArr != null && idx < bandsArr.length()) {
                    bandsArr.optDouble(idx, 0.0).toFloat()
                } else 0f
            }
            val spatial = obj.optString("spatialMode", SpatialMode.MUSIC.name)
                .let { runCatching { SpatialMode.valueOf(it) }.getOrDefault(SpatialMode.MUSIC) }
            DspConfig(
                enabled = obj.optBoolean("enabled", true),
                activePresetId = obj.optString("activePresetId", BuiltInPresets.ATMOS_MUSIC.id),
                bandsDb = bands,
                preampDb = obj.optDouble("preampDb", 0.0).toFloat(),
                spatialMode = spatial,
                bassPunch = obj.optDouble("bassPunch", 0.35).toFloat(),
                stereoWidth = obj.optDouble("stereoWidth", 1.42).toFloat(),
                surroundDepth = obj.optDouble("surroundDepth", 0.48).toFloat(),
                vocalClarity = obj.optDouble("vocalClarity", 0.25).toFloat(),
                volumeLeveler = obj.optBoolean("volumeLeveler", true),
                limiterEnabled = obj.optBoolean("limiterEnabled", true),
                autoHeadroom = obj.optBoolean("autoHeadroom", true),
                bassMonoCoherence = obj.optBoolean("bassMonoCoherence", true)
            ).sanitized()
        }.getOrDefault(DspConfig())

        private fun encodePresets(presets: List<EqPreset>): String {
            val arr = JSONArray()
            presets.forEach { p ->
                val obj = JSONObject()
                obj.put("id", p.id)
                obj.put("name", p.name)
                val b = JSONArray()
                p.bandsDb.forEach { b.put(it.toDouble()) }
                obj.put("bandsDb", b)
                obj.put("spatialMode", p.spatialMode.name)
                obj.put("bassPunch", p.bassPunch.toDouble())
                obj.put("stereoWidth", p.stereoWidth.toDouble())
                obj.put("surroundDepth", p.surroundDepth.toDouble())
                obj.put("vocalClarity", p.vocalClarity.toDouble())
                arr.put(obj)
            }
            return arr.toString()
        }

        private fun decodePresets(raw: String): List<EqPreset> = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val bArr = obj.optJSONArray("bandsDb")
                    val bands = List(EqBands.BAND_COUNT) { idx ->
                        if (bArr != null && idx < bArr.length()) bArr.optDouble(idx, 0.0).toFloat() else 0f
                    }
                    val mode = runCatching {
                        SpatialMode.valueOf(obj.optString("spatialMode", SpatialMode.MUSIC.name))
                    }.getOrDefault(SpatialMode.MUSIC)
                    add(
                        EqPreset(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            bandsDb = bands,
                            spatialMode = mode,
                            bassPunch = obj.optDouble("bassPunch", 0.25).toFloat(),
                            stereoWidth = obj.optDouble("stereoWidth", 1.25).toFloat(),
                            surroundDepth = obj.optDouble("surroundDepth", 0.35).toFloat(),
                            vocalClarity = obj.optDouble("vocalClarity", 0.20).toFloat(),
                            isCustom = true
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())

        private fun encodeLongList(ids: List<Long>): String {
            val arr = JSONArray()
            ids.forEach { arr.put(it) }
            return arr.toString()
        }

        private fun decodeLongList(raw: String): List<Long> = runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getLong(it) }
        }.getOrDefault(emptyList())

        private fun encodePlayCounts(map: Map<Long, Int>): String {
            val obj = JSONObject()
            map.forEach { (k, v) -> obj.put(k.toString(), v) }
            return obj.toString()
        }

        private fun decodePlayCounts(raw: String): Map<Long, Int> = runCatching {
            val obj = JSONObject(raw)
            val map = HashMap<Long, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                k.toLongOrNull()?.let { id -> map[id] = obj.optInt(k, 0) }
            }
            map
        }.getOrDefault(emptyMap())

        private fun encodePlaylists(list: List<Playlist>): String {
            val arr = JSONArray()
            list.forEach { pl ->
                val obj = JSONObject()
                obj.put("id", pl.id)
                obj.put("name", pl.name)
                obj.put("createdAtMs", pl.createdAtMs)
                val ids = JSONArray()
                pl.songIds.forEach { ids.put(it) }
                obj.put("songIds", ids)
                arr.put(obj)
            }
            return arr.toString()
        }

        private fun decodePlaylists(raw: String): List<Playlist> = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val idsArr = obj.optJSONArray("songIds")
                    val ids = if (idsArr != null) {
                        List(idsArr.length()) { idx -> idsArr.getLong(idx) }
                    } else emptyList()
                    add(
                        Playlist(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            songIds = ids,
                            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
