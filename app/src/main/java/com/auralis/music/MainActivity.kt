package com.auralis.music

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.auralis.music.data.AppDestination
import com.auralis.music.ui.MainViewModel
import com.auralis.music.ui.components.AddToPlaylistDialog
import com.auralis.music.ui.components.FloatingNavBar
import com.auralis.music.ui.components.MiniPlayer
import com.auralis.music.ui.components.PlaybackSpeedDialog
import com.auralis.music.ui.components.SleepTimerDialog
import com.auralis.music.ui.components.TextInputDialog
import com.auralis.music.ui.components.TrackInfoDialog
import com.auralis.music.ui.screens.HomeScreen
import com.auralis.music.ui.screens.LibraryScreen
import com.auralis.music.ui.screens.NowPlayingScreen
import com.auralis.music.ui.screens.PermissionScreen
import com.auralis.music.ui.screens.QueueScreen
import com.auralis.music.ui.screens.SoundLabScreen
import com.auralis.music.ui.theme.AuralisColors
import com.auralis.music.ui.theme.AuralisTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        handleViewIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                val audioPerm = viewModel.requiredAudioPermission()
                val granted = results[audioPerm] == true
                viewModel.onPermissionResult(granted)
            }

            // Ask for notification permission politely on Android 13+ once audio access is granted
            LaunchedEffect(state.hasPermission) {
                if (state.hasPermission && state.allSongs.isEmpty() && !state.isScanning) {
                    viewModel.scanLibrary(triggerSystemScan = true)
                }
            }

            AuralisTheme(
                accentPrimary = state.accentPrimary,
                accentSecondary = state.accentSecondary
            ) {
                if (!state.hasPermission) {
                    PermissionScreen(
                        onGrantPermission = {
                            val perms = buildList {
                                add(viewModel.requiredAudioPermission())
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            permissionLauncher.launch(perms.toTypedArray())
                        }
                    )
                } else {
                    AuralisRootScaffold(
                        state = state,
                        viewModel = viewModel
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleViewIntent(intent)
    }

    private fun handleViewIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                viewModel.handleExternalAudioUri(uri)
            }
        }
    }
}

@Composable
private fun AuralisRootScaffold(
    state: com.auralis.music.ui.MainUiState,
    viewModel: MainViewModel
) {
    val hasMiniPlayer = state.currentSong != null
    val bottomOverlayPadding = PaddingValues(bottom = if (hasMiniPlayer) 168.dp else 94.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        state.accentPrimary.copy(alpha = 0.08f),
                        AuralisColors.Background,
                        Color(0xFF070910)
                    )
                )
            )
    ) {
        // Main tab content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            AnimatedContent(
                targetState = state.activeDestination,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "tabSwitch"
            ) { dest ->
                when (dest) {
                    AppDestination.HOME -> HomeScreen(
                        state = state,
                        bottomPadding = bottomOverlayPadding,
                        onSongClick = { song, list -> viewModel.playSong(song, list) },
                        onShuffleAll = { viewModel.shuffleAll() },
                        onOpenSoundLab = { viewModel.setDestination(AppDestination.SOUND_LAB) },
                        onOpenLibrary = { viewModel.setDestination(AppDestination.LIBRARY) },
                        onRescan = { viewModel.scanLibrary(triggerSystemScan = true) },
                        onPlayMood = { songs -> viewModel.shuffleAll(songs) },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onInspectSong = viewModel::inspectSong,
                        onAddToPlaylist = viewModel::openAddToPlaylist,
                        onPlayNext = viewModel::playNextInQueue
                    )

                    AppDestination.LIBRARY -> LibraryScreen(
                        state = state,
                        bottomPadding = bottomOverlayPadding,
                        songsForPlaylist = viewModel::songsForPlaylist,
                        onTabChange = viewModel::setLibraryTab,
                        onSearchChange = viewModel::setSearchQuery,
                        onSortChange = viewModel::setSortOrder,
                        onRescan = { viewModel.scanLibrary(triggerSystemScan = true) },
                        onSongClick = { song, list -> viewModel.playSong(song, list) },
                        onShuffleList = { list -> viewModel.shuffleAll(list) },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onInspectSong = viewModel::inspectSong,
                        onAddToPlaylist = viewModel::openAddToPlaylist,
                        onPlayNext = viewModel::playNextInQueue,
                        onSelectAlbum = viewModel::selectAlbum,
                        onSelectArtist = viewModel::selectArtist,
                        onSelectFolder = viewModel::selectFolder,
                        onSelectPlaylist = viewModel::selectPlaylist,
                        onCreatePlaylist = { viewModel.setShowCreatePlaylistDialog(true) },
                        onDeletePlaylist = viewModel::deletePlaylist
                    )

                    AppDestination.SOUND_LAB -> SoundLabScreen(
                        state = state,
                        bottomPadding = bottomOverlayPadding,
                        onToggleEnabled = viewModel::setDspEnabled,
                        onSelectPreset = viewModel::applyPreset,
                        onDeleteCustomPreset = viewModel::deleteCustomPreset,
                        onSaveCustomPresetClick = { viewModel.setShowSavePresetDialog(true) },
                        onSelectSpatialMode = viewModel::setSpatialMode,
                        onBandChange = viewModel::setEqBand,
                        onResetBands = viewModel::resetEqBands,
                        onPreampChange = viewModel::setPreampDb,
                        onBassPunchChange = viewModel::setBassPunch,
                        onStereoWidthChange = viewModel::setStereoWidth,
                        onSurroundDepthChange = viewModel::setSurroundDepth,
                        onVocalClarityChange = viewModel::setVocalClarity,
                        onToggleVolumeLeveler = viewModel::setVolumeLeveler,
                        onToggleLimiter = viewModel::setLimiterEnabled,
                        onToggleAutoHeadroom = viewModel::setAutoHeadroom,
                        onToggleBassMono = viewModel::setBassMonoCoherence
                    )

                    AppDestination.QUEUE -> QueueScreen(
                        state = state,
                        bottomPadding = bottomOverlayPadding,
                        onPlayIndex = viewModel::playFromQueue,
                        onRemoveIndex = viewModel::removeFromQueue
                    )
                }
            }
        }

        // Bottom overlay: Mini Player + Floating Nav Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        ) {
            state.currentSong?.let { song ->
                MiniPlayer(
                    song = song,
                    isPlaying = state.isPlaying,
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    dspActiveLabel = if (state.dspConfig.enabled) "Spatial ${state.dspConfig.spatialMode.displayName}" else "Bypass",
                    onExpand = { viewModel.setNowPlayingExpanded(true) },
                    onTogglePlay = viewModel::togglePlayPause,
                    onNext = viewModel::skipNext,
                    onPrevious = viewModel::skipPrevious
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            FloatingNavBar(
                active = state.activeDestination,
                onSelect = viewModel::setDestination
            )
        }

        // Full-Screen Immersive Now Playing Overlay
        AnimatedVisibility(
            visible = state.isNowPlayingExpanded && state.currentSong != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            state.currentSong?.let { song ->
                NowPlayingScreen(
                    song = song,
                    state = state,
                    onCollapse = { viewModel.setNowPlayingExpanded(false) },
                    onTogglePlay = viewModel::togglePlayPause,
                    onSeek = viewModel::seekTo,
                    onNext = viewModel::skipNext,
                    onPrevious = viewModel::skipPrevious,
                    onToggleShuffle = { viewModel.toggleShuffle() },
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleFavorite = { viewModel.toggleFavorite(song.id) },
                    onOpenSoundLab = {
                        viewModel.setNowPlayingExpanded(false)
                        viewModel.setDestination(AppDestination.SOUND_LAB)
                    },
                    onOpenQueue = {
                        viewModel.setNowPlayingExpanded(false)
                        viewModel.setDestination(AppDestination.QUEUE)
                    },
                    onInspectSong = { viewModel.inspectSong(song) },
                    onAddToPlaylist = { viewModel.openAddToPlaylist(song) },
                    onOpenSleepTimer = { viewModel.setShowSleepTimerSheet(true) },
                    onOpenSpeed = { viewModel.setShowSpeedSheet(true) }
                )
            }
        }

        // Modals & Dialogs
        state.inspectedSong?.let { song ->
            TrackInfoDialog(
                song = song,
                details = state.inspectedSongDetails,
                onDismiss = viewModel::dismissInspectSong
            )
        }
        state.songForPlaylistSheet?.let { song ->
            AddToPlaylistDialog(
                song = song,
                playlists = state.playlists,
                onAdd = { plId -> viewModel.addSongToPlaylist(plId, song.id) },
                onCreateNew = {
                    viewModel.dismissAddToPlaylist()
                    viewModel.setShowCreatePlaylistDialog(true)
                },
                onDismiss = viewModel::dismissAddToPlaylist
            )
        }
        if (state.showCreatePlaylistDialog) {
            TextInputDialog(
                title = "New Playlist",
                placeholder = "e.g. Late Night Hi-Fi",
                confirmText = "Create",
                onConfirm = viewModel::createPlaylist,
                onDismiss = { viewModel.setShowCreatePlaylistDialog(false) }
            )
        }
        if (state.showSavePresetDialog) {
            TextInputDialog(
                title = "Save Custom EQ Preset",
                placeholder = "e.g. My Sony XM5 Spatial",
                confirmText = "Save",
                onConfirm = viewModel::saveCustomPreset,
                onDismiss = { viewModel.setShowSavePresetDialog(false) }
            )
        }
        if (state.showSleepTimerSheet) {
            SleepTimerDialog(
                activeRemainingSec = state.sleepTimerRemainingSec,
                endOfTrack = state.sleepAtEndOfTrack,
                onSelectMinutes = viewModel::setSleepTimerMinutes,
                onDismiss = { viewModel.setShowSleepTimerSheet(false) }
            )
        }
        if (state.showSpeedSheet) {
            PlaybackSpeedDialog(
                currentSpeed = state.playbackSpeed,
                onSelectSpeed = viewModel::setPlaybackSpeed,
                onDismiss = { viewModel.setShowSpeedSheet(false) }
            )
        }
    }
}
