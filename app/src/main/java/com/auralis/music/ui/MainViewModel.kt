package com.auralis.music.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.auralis.music.audio.AudioEngineBridge
import com.auralis.music.audio.BuiltInPresets
import com.auralis.music.audio.DspConfig
import com.auralis.music.audio.EqBands
import com.auralis.music.audio.EqPreset
import com.auralis.music.audio.HardwareSpatialInfo
import com.auralis.music.audio.MusicPlaybackService
import com.auralis.music.audio.SpatialMode
import com.auralis.music.audio.SpatializerHelper
import com.auralis.music.data.Album
import com.auralis.music.data.AppDestination
import com.auralis.music.data.Artist
import com.auralis.music.data.ArtworkAccentExtractor
import com.auralis.music.data.AudioMetaInspector
import com.auralis.music.data.AudioTechDetails
import com.auralis.music.data.LibraryTab
import com.auralis.music.data.MusicFolder
import com.auralis.music.data.MusicScanner
import com.auralis.music.data.Playlist
import com.auralis.music.data.RepeatMode
import com.auralis.music.data.Song
import com.auralis.music.data.SortOrder
import com.auralis.music.data.UserPrefsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

data class MainUiState(
    val hasPermission: Boolean = false,
    val isScanning: Boolean = false,
    val scanStatusMessage: String? = null,
    val allSongs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val folders: List<MusicFolder> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val recentlyPlayedIds: List<Long> = emptyList(),
    val playCounts: Map<Long, Int> = emptyMap(),

    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.DATE_ADDED,
    val selectedLibraryTab: LibraryTab = LibraryTab.SONGS,
    val activeDestination: AppDestination = AppDestination.HOME,
    val minDurationSec: Int = 10,
    val excludeAlerts: Boolean = true,

    // Collection drill-down
    val selectedAlbum: Album? = null,
    val selectedArtist: Artist? = null,
    val selectedFolder: MusicFolder? = null,
    val selectedPlaylist: Playlist? = null,

    // Playback state
    val queue: List<Song> = emptyList(),
    val currentQueueIndex: Int = -1,
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingSec: Int? = null,
    val sleepAtEndOfTrack: Boolean = false,

    // Dynamic Artwork Accents
    val accentPrimary: Color = ArtworkAccentExtractor.DEFAULT_ACCENT,
    val accentSecondary: Color = ArtworkAccentExtractor.DEFAULT_SECONDARY,

    // Pro Audio / DSP state
    val dspConfig: DspConfig = DspConfig(),
    val customPresets: List<EqPreset> = emptyList(),
    val hardwareSpatialInfo: HardwareSpatialInfo = HardwareSpatialInfo(
        supported = false, enabled = false, available = false, headTrackerAvailable = false,
        label = "Auralis 3D DSP Engine"
    ),

    // Sheets & Modals
    val isNowPlayingExpanded: Boolean = false,
    val inspectedSongDetails: AudioTechDetails? = null,
    val inspectedSong: Song? = null,
    val songForPlaylistSheet: Song? = null,
    val showCreatePlaylistDialog: Boolean = false,
    val showSavePresetDialog: Boolean = false,
    val showSleepTimerSheet: Boolean = false,
    val showSpeedSheet: Boolean = false
) {
    val filteredSongs: List<Song>
        get() {
            val q = searchQuery.trim().lowercase()
            val base = if (q.isEmpty()) allSongs else allSongs.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q) ||
                    it.folderName.lowercase().contains(q)
            }
            return MusicScanner.sortSongs(base, sortOrder)
        }

    val hiResSongs: List<Song>
        get() = allSongs.filter { it.isHiRes }

    val favoriteSongs: List<Song>
        get() = allSongs.filter { it.id in favoriteIds }

    val recentlyPlayedSongs: List<Song>
        get() {
            val map = allSongs.associateBy { it.id }
            return recentlyPlayedIds.mapNotNull { map[it] }
        }

    val mostPlayedSongs: List<Song>
        get() {
            val map = allSongs.associateBy { it.id }
            return playCounts.entries
                .sortedByDescending { it.value }
                .mapNotNull { map[it.key] }
                .take(20)
        }

    val allPresets: List<EqPreset>
        get() = BuiltInPresets.ALL + customPresets

    val activePresetName: String
        get() = allPresets.firstOrNull { it.id == dspConfig.activePresetId }?.name ?: "Custom"
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val scanner = MusicScanner(application)
    private val prefs = UserPrefsRepository(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var mediaController: MediaController? = null
    private var mediaObserverJob: Job? = null
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastSavedPosMs = 0L

    private val songMapById = HashMap<Long, Song>()

    init {
        val hwSpatial = SpatializerHelper.inspect(application)
        _uiState.update {
            it.copy(
                hasPermission = scanner.hasAudioPermission(),
                hardwareSpatialInfo = hwSpatial
            )
        }

        // Load persisted preferences immediately & sync DSP engine
        viewModelScope.launch {
            val saved = prefs.stateFlow.first()
            AudioEngineBridge.applyDspConfig(saved.dspConfig)
            _uiState.update {
                it.copy(
                    dspConfig = saved.dspConfig,
                    customPresets = saved.customPresets,
                    favoriteIds = saved.favoriteIds,
                    recentlyPlayedIds = saved.recentlyPlayedIds,
                    playCounts = saved.playCounts,
                    playlists = saved.playlists,
                    shuffleEnabled = saved.shuffleEnabled,
                    repeatMode = saved.repeatMode,
                    sortOrder = saved.sortOrder,
                    minDurationSec = saved.minDurationSec,
                    excludeAlerts = saved.excludeAlerts,
                    playbackSpeed = saved.playbackSpeed
                )
            }
            if (scanner.hasAudioPermission()) {
                scanLibrary(triggerSystemScan = false, restoreLastSongId = saved.lastSongId, restorePosMs = saved.lastPositionMs)
                startMediaObserver()
            }
        }

        connectMediaController()
        startPositionTicker()
    }

    private fun connectMediaController() {
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
                val controller = MediaController.Builder(context, token).buildAsync().await()
                mediaController = controller

                // Push saved flags into player
                val st = _uiState.value
                controller.shuffleModeEnabled = st.shuffleEnabled
                controller.repeatMode = st.repeatMode.toMedia3()
                controller.setPlaybackSpeed(st.playbackSpeed)

                controller.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _uiState.update { it.copy(isPlaying = isPlaying) }
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        if (_uiState.value.sleepAtEndOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                            controller.pause()
                            _uiState.update { it.copy(sleepAtEndOfTrack = false, sleepTimerRemainingSec = null) }
                        }
                        syncCurrentSongFromController(controller, recordHistory = true)
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        _uiState.update {
                            it.copy(
                                isPlaying = controller.isPlaying,
                                durationMs = controller.duration.coerceAtLeast(0L)
                            )
                        }
                    }

                    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                        _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
                    }

                    override fun onRepeatModeChanged(repeatMode: Int) {
                        _uiState.update { it.copy(repeatMode = repeatMode.toAppRepeatMode()) }
                    }
                })

                syncCurrentSongFromController(controller, recordHistory = false)
                _uiState.update {
                    it.copy(
                        isPlaying = controller.isPlaying,
                        positionMs = controller.currentPosition.coerceAtLeast(0L),
                        durationMs = controller.duration.coerceAtLeast(0L)
                    )
                }
            } catch (_: Exception) {
                // Service will connect on retry when playback is triggered
            }
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = viewModelScope.launch {
            while (isActive) {
                val c = mediaController
                if (c != null) {
                    val pos = c.currentPosition.coerceAtLeast(0L)
                    val dur = c.duration.coerceAtLeast(0L)
                    val curSong = _uiState.value.currentSong
                    if (c.isPlaying || kotlin.math.abs(pos - _uiState.value.positionMs) > 250L) {
                        _uiState.update {
                            it.copy(
                                positionMs = pos,
                                durationMs = if (dur > 0) dur else (curSong?.durationMs ?: 0L)
                            )
                        }
                    }
                    // Save playback position every ~5 seconds
                    if (curSong != null && kotlin.math.abs(pos - lastSavedPosMs) > 5000L) {
                        lastSavedPosMs = pos
                        prefs.saveLastPosition(curSong.id, pos)
                    }
                }
                delay(200)
            }
        }
    }

    private fun startMediaObserver() {
        mediaObserverJob?.cancel()
        mediaObserverJob = viewModelScope.launch {
            scanner.observeMediaChanges().collect {
                delay(800) // Debounce burst writes
                scanLibrary(triggerSystemScan = false)
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasPermission = granted) }
        if (granted) {
            scanLibrary(triggerSystemScan = true)
            startMediaObserver()
        }
    }

    fun requiredAudioPermission(): String = scanner.requiredAudioPermission()

    fun scanLibrary(
        triggerSystemScan: Boolean = true,
        restoreLastSongId: Long = -1L,
        restorePosMs: Long = 0L
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanning = true,
                    scanStatusMessage = if (triggerSystemScan) "Deep scanning device storage…" else "Indexing audio library…"
                )
            }
            if (triggerSystemScan) {
                scanner.triggerDeviceMediaScan()
                delay(350)
            }
            val st = _uiState.value
            val songs = scanner.scanAllSongs(
                minDurationMs = st.minDurationSec * 1000L,
                excludeRingtonesAndAlerts = st.excludeAlerts
            )
            songMapById.clear()
            songs.forEach { songMapById[it.id] = it }

            val albums = MusicScanner.buildAlbums(songs)
            val artists = MusicScanner.buildArtists(songs)
            val folders = MusicScanner.buildFolders(songs)

            _uiState.update { current ->
                val updatedSelectedAlbum = current.selectedAlbum?.let { sel -> albums.firstOrNull { it.id == sel.id } }
                val updatedSelectedArtist = current.selectedArtist?.let { sel -> artists.firstOrNull { it.name == sel.name } }
                val updatedSelectedFolder = current.selectedFolder?.let { sel -> folders.firstOrNull { it.path == sel.path } }

                val restoredSong = if (current.currentSong == null && restoreLastSongId > 0) {
                    songMapById[restoreLastSongId]
                } else current.currentSong

                current.copy(
                    isScanning = false,
                    scanStatusMessage = "Found ${songs.size} tracks automatically",
                    allSongs = songs,
                    albums = albums,
                    artists = artists,
                    folders = folders,
                    selectedAlbum = updatedSelectedAlbum,
                    selectedArtist = updatedSelectedArtist,
                    selectedFolder = updatedSelectedFolder,
                    currentSong = restoredSong,
                    positionMs = if (current.currentSong == null && restoredSong != null) restorePosMs else current.positionMs,
                    durationMs = if (current.currentSong == null && restoredSong != null) restoredSong.durationMs else current.durationMs
                )
            }

            // Extract accent color for restored song if any
            if (_uiState.value.currentSong != null) {
                refreshAccentForSong(_uiState.value.currentSong)
            }

            delay(2800)
            _uiState.update { it.copy(scanStatusMessage = null) }
        }
    }

    fun handleExternalAudioUri(uri: Uri) {
        viewModelScope.launch {
            val context = getApplication<Application>()
            val externalSong = Song(
                id = uri.hashCode().toLong(),
                title = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "External Track",
                artist = "Local File",
                album = "Opened Audio",
                albumId = -1L,
                durationMs = 0L,
                contentUri = uri,
                albumArtUri = Uri.EMPTY,
                filePath = uri.path ?: "",
                folderPath = "",
                folderName = "External",
                mimeType = context.contentResolver.getType(uri) ?: "audio/*",
                sizeBytes = 0L,
                bitrateBps = 0,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                year = 0,
                trackNumber = 0
            )
            playSong(externalSong, listOf(externalSong))
            _uiState.update { it.copy(isNowPlayingExpanded = true) }
        }
    }

    // ─── Playback Controls ────────────────────────────────────────────────────

    fun playSong(song: Song, queue: List<Song> = _uiState.value.filteredSongs.ifEmpty { _uiState.value.allSongs }) {
        val finalQueue = if (queue.any { it.id == song.id }) queue else listOf(song)
        val index = finalQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)

        viewModelScope.launch {
            val controller = mediaController ?: run {
                connectMediaController()
                delay(350)
                mediaController
            }

            _uiState.update {
                it.copy(
                    queue = finalQueue,
                    currentQueueIndex = index,
                    currentSong = song,
                    durationMs = song.durationMs,
                    positionMs = 0L,
                    isPlaying = true
                )
            }
            refreshAccentForSong(song)
            recordPlayed(song.id)

            if (controller != null) {
                val items = finalQueue.map { it.toMediaItem() }
                controller.setMediaItems(items, index, 0L)
                controller.prepare()
                controller.play()
            }
        }
    }

    fun shuffleAll(songs: List<Song> = _uiState.value.allSongs) {
        if (songs.isEmpty()) return
        val shuffled = songs.shuffled()
        toggleShuffle(forceValue = true)
        playSong(shuffled.first(), shuffled)
    }

    fun togglePlayPause() {
        val c = mediaController
        val curSong = _uiState.value.currentSong
        if (c == null) {
            if (curSong != null) playSong(curSong)
            return
        }
        if (c.mediaItemCount == 0 && curSong != null) {
            val q = _uiState.value.allSongs.ifEmpty { listOf(curSong) }
            val idx = q.indexOfFirst { it.id == curSong.id }.coerceAtLeast(0)
            c.setMediaItems(q.map { it.toMediaItem() }, idx, _uiState.value.positionMs)
            c.prepare()
            c.play()
            _uiState.update { it.copy(queue = q, currentQueueIndex = idx) }
            return
        }
        if (c.isPlaying) {
            c.pause()
        } else {
            c.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(0L))
        mediaController?.seekTo(target)
        _uiState.update { it.copy(positionMs = target) }
    }

    fun seekRelative(deltaMs: Long) {
        seekTo(_uiState.value.positionMs + deltaMs)
    }

    fun skipNext() {
        val c = mediaController ?: return
        if (c.hasNextMediaItem()) {
            c.seekToNextMediaItem()
        } else if (c.mediaItemCount > 0) {
            c.seekTo(0, 0L)
        }
    }

    fun skipPrevious() {
        val c = mediaController ?: return
        if (c.currentPosition > 3500L) {
            c.seekTo(0L)
        } else if (c.hasPreviousMediaItem()) {
            c.seekToPreviousMediaItem()
        } else if (c.mediaItemCount > 0) {
            c.seekTo(c.mediaItemCount - 1, 0L)
        }
    }

    fun toggleShuffle(forceValue: Boolean? = null) {
        val next = forceValue ?: !_uiState.value.shuffleEnabled
        mediaController?.shuffleModeEnabled = next
        _uiState.update { it.copy(shuffleEnabled = next) }
        viewModelScope.launch {
            prefs.savePlaybackFlags(next, _uiState.value.repeatMode, _uiState.value.playbackSpeed)
        }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        mediaController?.repeatMode = next.toMedia3()
        _uiState.update { it.copy(repeatMode = next) }
        viewModelScope.launch {
            prefs.savePlaybackFlags(_uiState.value.shuffleEnabled, next, _uiState.value.playbackSpeed)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
        viewModelScope.launch {
            prefs.savePlaybackFlags(_uiState.value.shuffleEnabled, _uiState.value.repeatMode, clamped)
        }
    }

    fun playFromQueue(index: Int) {
        val q = _uiState.value.queue
        if (index !in q.indices) return
        val c = mediaController
        if (c != null && index < c.mediaItemCount) {
            c.seekTo(index, 0L)
            c.play()
        } else {
            playSong(q[index], q)
        }
    }

    fun removeFromQueue(index: Int) {
        val q = _uiState.value.queue.toMutableList()
        if (index !in q.indices) return
        q.removeAt(index)
        mediaController?.removeMediaItem(index)
        _uiState.update {
            val newIdx = when {
                q.isEmpty() -> -1
                index < it.currentQueueIndex -> it.currentQueueIndex - 1
                index == it.currentQueueIndex -> it.currentQueueIndex.coerceAtMost(q.lastIndex)
                else -> it.currentQueueIndex
            }
            it.copy(queue = q, currentQueueIndex = newIdx)
        }
    }

    fun playNextInQueue(song: Song) {
        val c = mediaController
        val cur = _uiState.value
        if (cur.queue.isEmpty() || c == null) {
            playSong(song)
            return
        }
        val insertIdx = (cur.currentQueueIndex + 1).coerceIn(0, cur.queue.size)
        val nextQueue = cur.queue.toMutableList().apply { add(insertIdx, song) }
        c.addMediaItem(insertIdx, song.toMediaItem())
        _uiState.update { it.copy(queue = nextQueue) }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null) {
            _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepAtEndOfTrack = false) }
            return
        }
        if (minutes == -1) {
            _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepAtEndOfTrack = true) }
            return
        }
        val totalSec = minutes * 60
        _uiState.update { it.copy(sleepTimerRemainingSec = totalSec, sleepAtEndOfTrack = false) }
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSec
            while (remaining > 0 && isActive) {
                delay(1000)
                remaining--
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (remaining <= 0) {
                mediaController?.pause()
                _uiState.update { it.copy(sleepTimerRemainingSec = null) }
            }
        }
    }

    private fun syncCurrentSongFromController(controller: MediaController, recordHistory: Boolean) {
        val item = controller.currentMediaItem ?: return
        val id = item.mediaId.toLongOrNull()
        val matched = (id?.let { songMapById[it] })
            ?: _uiState.value.queue.firstOrNull { it.contentUri.toString() == item.mediaId || it.id == id }
        val idx = controller.currentMediaItemIndex
        if (matched != null) {
            val changed = matched.id != _uiState.value.currentSong?.id
            _uiState.update {
                it.copy(
                    currentSong = matched,
                    currentQueueIndex = idx,
                    durationMs = controller.duration.takeIf { d -> d > 0 } ?: matched.durationMs
                )
            }
            if (changed) {
                refreshAccentForSong(matched)
                if (recordHistory) recordPlayed(matched.id)
            }
        }
    }

    private fun refreshAccentForSong(song: Song?) {
        viewModelScope.launch {
            val pair = ArtworkAccentExtractor.extract(getApplication(), song?.albumArtUri)
            _uiState.update {
                it.copy(accentPrimary = pair.primary, accentSecondary = pair.secondary)
            }
        }
    }

    private fun recordPlayed(songId: Long) {
        viewModelScope.launch {
            val st = _uiState.value
            val nextRecents = (listOf(songId) + st.recentlyPlayedIds.filter { it != songId }).take(40)
            val nextCounts = st.playCounts.toMutableMap().apply { put(songId, (get(songId) ?: 0) + 1) }
            _uiState.update { it.copy(recentlyPlayedIds = nextRecents, playCounts = nextCounts) }
            prefs.recordSongPlayed(songId, st.recentlyPlayedIds, st.playCounts)
        }
    }

    // ─── Pro Audio / EQ / Spatial Controls ────────────────────────────────────

    private fun updateDsp(transform: (DspConfig) -> DspConfig) {
        val next = transform(_uiState.value.dspConfig).sanitized()
        AudioEngineBridge.applyDspConfig(next)
        _uiState.update { it.copy(dspConfig = next) }
        viewModelScope.launch { prefs.saveDspConfig(next) }
    }

    fun setDspEnabled(enabled: Boolean) = updateDsp { it.copy(enabled = enabled) }

    fun applyPreset(preset: EqPreset) = updateDsp {
        it.copy(
            enabled = true,
            activePresetId = preset.id,
            bandsDb = preset.bandsDb,
            spatialMode = preset.spatialMode,
            bassPunch = preset.bassPunch,
            stereoWidth = preset.stereoWidth,
            surroundDepth = preset.surroundDepth,
            vocalClarity = preset.vocalClarity
        )
    }

    fun setSpatialMode(mode: SpatialMode) = updateDsp {
        it.copy(
            enabled = true,
            spatialMode = mode,
            stereoWidth = mode.defaultWidth,
            surroundDepth = mode.defaultSurround,
            bassPunch = mode.defaultBassPunch,
            vocalClarity = mode.defaultVocalClarity,
            activePresetId = "custom"
        )
    }

    fun setEqBand(index: Int, gainDb: Float) = updateDsp { current ->
        if (index !in 0 until EqBands.BAND_COUNT) return@updateDsp current
        val nextBands = current.clampedBands().toMutableList()
        nextBands[index] = gainDb.coerceIn(EqBands.MIN_GAIN_DB, EqBands.MAX_GAIN_DB)
        current.copy(bandsDb = nextBands, activePresetId = "custom")
    }

    fun resetEqBands() = updateDsp {
        it.copy(
            bandsDb = List(EqBands.BAND_COUNT) { 0f },
            preampDb = 0f,
            activePresetId = BuiltInPresets.FLAT.id
        )
    }

    fun setPreampDb(db: Float) = updateDsp { it.copy(preampDb = db) }
    fun setBassPunch(v: Float) = updateDsp { it.copy(bassPunch = v, activePresetId = "custom") }
    fun setStereoWidth(v: Float) = updateDsp { it.copy(stereoWidth = v, activePresetId = "custom") }
    fun setSurroundDepth(v: Float) = updateDsp { it.copy(surroundDepth = v, activePresetId = "custom") }
    fun setVocalClarity(v: Float) = updateDsp { it.copy(vocalClarity = v, activePresetId = "custom") }
    fun setVolumeLeveler(enabled: Boolean) = updateDsp { it.copy(volumeLeveler = enabled) }
    fun setLimiterEnabled(enabled: Boolean) = updateDsp { it.copy(limiterEnabled = enabled) }
    fun setAutoHeadroom(enabled: Boolean) = updateDsp { it.copy(autoHeadroom = enabled) }
    fun setBassMonoCoherence(enabled: Boolean) = updateDsp { it.copy(bassMonoCoherence = enabled) }

    fun saveCustomPreset(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val cfg = _uiState.value.dspConfig
        val preset = EqPreset(
            id = "user_${UUID.randomUUID().toString().take(8)}",
            name = clean,
            bandsDb = cfg.clampedBands().toList(),
            spatialMode = cfg.spatialMode,
            bassPunch = cfg.bassPunch,
            stereoWidth = cfg.stereoWidth,
            surroundDepth = cfg.surroundDepth,
            vocalClarity = cfg.vocalClarity,
            isCustom = true
        )
        val nextList = _uiState.value.customPresets + preset
        _uiState.update {
            it.copy(
                customPresets = nextList,
                dspConfig = it.dspConfig.copy(activePresetId = preset.id),
                showSavePresetDialog = false
            )
        }
        viewModelScope.launch {
            prefs.saveCustomPresets(nextList)
            prefs.saveDspConfig(_uiState.value.dspConfig)
        }
    }

    fun deleteCustomPreset(presetId: String) {
        val nextList = _uiState.value.customPresets.filterNot { it.id == presetId }
        _uiState.update { it.copy(customPresets = nextList) }
        viewModelScope.launch { prefs.saveCustomPresets(nextList) }
    }

    // ─── Library, Favorites, Playlists, Navigation ────────────────────────────

    fun toggleFavorite(songId: Long) {
        val next = _uiState.value.favoriteIds.toMutableSet()
        if (!next.add(songId)) next.remove(songId)
        _uiState.update { it.copy(favoriteIds = next) }
        viewModelScope.launch { prefs.saveFavorites(next) }
    }

    fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val pl = Playlist(
            id = UUID.randomUUID().toString(),
            name = clean,
            songIds = emptyList(),
            createdAtMs = System.currentTimeMillis()
        )
        val next = _uiState.value.playlists + pl
        _uiState.update { it.copy(playlists = next, showCreatePlaylistDialog = false) }
        viewModelScope.launch { prefs.savePlaylists(next) }
    }

    fun deletePlaylist(playlistId: String) {
        val next = _uiState.value.playlists.filterNot { it.id == playlistId }
        _uiState.update {
            it.copy(
                playlists = next,
                selectedPlaylist = if (it.selectedPlaylist?.id == playlistId) null else it.selectedPlaylist
            )
        }
        viewModelScope.launch { prefs.savePlaylists(next) }
    }

    fun addSongToPlaylist(playlistId: String, songId: Long) {
        val next = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId && songId !in pl.songIds) {
                pl.copy(songIds = pl.songIds + songId)
            } else pl
        }
        _uiState.update { cur ->
            cur.copy(
                playlists = next,
                selectedPlaylist = cur.selectedPlaylist?.let { sel -> next.firstOrNull { it.id == sel.id } },
                songForPlaylistSheet = null
            )
        }
        viewModelScope.launch { prefs.savePlaylists(next) }
    }

    fun removeSongFromPlaylist(playlistId: String, songId: Long) {
        val next = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId) pl.copy(songIds = pl.songIds.filterNot { it == songId }) else pl
        }
        _uiState.update { cur ->
            cur.copy(
                playlists = next,
                selectedPlaylist = cur.selectedPlaylist?.let { sel -> next.firstOrNull { it.id == sel.id } }
            )
        }
        viewModelScope.launch { prefs.savePlaylists(next) }
    }

    fun songsForPlaylist(playlist: Playlist): List<Song> {
        return playlist.songIds.mapNotNull { songMapById[it] }
    }

    fun setSearchQuery(q: String) = _uiState.update { it.copy(searchQuery = q) }
    fun setLibraryTab(tab: LibraryTab) = _uiState.update {
        it.copy(
            selectedLibraryTab = tab,
            selectedAlbum = null,
            selectedArtist = null,
            selectedFolder = null,
            selectedPlaylist = null
        )
    }

    fun setDestination(dest: AppDestination) = _uiState.update { it.copy(activeDestination = dest) }
    fun setNowPlayingExpanded(expanded: Boolean) = _uiState.update { it.copy(isNowPlayingExpanded = expanded) }
    fun selectAlbum(album: Album?) = _uiState.update { it.copy(selectedAlbum = album) }
    fun selectArtist(artist: Artist?) = _uiState.update { it.copy(selectedArtist = artist) }
    fun selectFolder(folder: MusicFolder?) = _uiState.update { it.copy(selectedFolder = folder) }
    fun selectPlaylist(playlist: Playlist?) = _uiState.update { it.copy(selectedPlaylist = playlist) }

    fun setSortOrder(order: SortOrder) {
        _uiState.update { it.copy(sortOrder = order) }
        viewModelScope.launch {
            prefs.saveSortAndScanPrefs(order, _uiState.value.minDurationSec, _uiState.value.excludeAlerts)
        }
    }

    fun inspectSong(song: Song) {
        _uiState.update { it.copy(inspectedSong = song, inspectedSongDetails = null) }
        viewModelScope.launch {
            val details = AudioMetaInspector.inspect(getApplication(), song)
            _uiState.update { it.copy(inspectedSongDetails = details) }
        }
    }

    fun dismissInspectSong() = _uiState.update { it.copy(inspectedSong = null, inspectedSongDetails = null) }
    fun openAddToPlaylist(song: Song) = _uiState.update { it.copy(songForPlaylistSheet = song) }
    fun dismissAddToPlaylist() = _uiState.update { it.copy(songForPlaylistSheet = null) }
    fun setShowCreatePlaylistDialog(show: Boolean) = _uiState.update { it.copy(showCreatePlaylistDialog = show) }
    fun setShowSavePresetDialog(show: Boolean) = _uiState.update { it.copy(showSavePresetDialog = show) }
    fun setShowSleepTimerSheet(show: Boolean) = _uiState.update { it.copy(showSleepTimerSheet = show) }
    fun setShowSpeedSheet(show: Boolean) = _uiState.update { it.copy(showSpeedSheet = show) }

    private fun Song.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun RepeatMode.toMedia3(): Int = when (this) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun Int.toAppRepeatMode(): RepeatMode = when (this) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }

    override fun onCleared() {
        mediaObserverJob?.cancel()
        positionTickerJob?.cancel()
        sleepTimerJob?.cancel()
        mediaController?.release()
        mediaController = null
        super.onCleared()
    }
}
