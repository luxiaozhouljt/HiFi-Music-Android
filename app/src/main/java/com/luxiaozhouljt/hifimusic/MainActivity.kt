package com.luxiaozhouljt.hifimusic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.data.LocalMusicScanner
import com.luxiaozhouljt.hifimusic.ui.components.MiniPlayerBar
import com.luxiaozhouljt.hifimusic.ui.screens.HomeScreen
import com.luxiaozhouljt.hifimusic.ui.screens.LibraryScreen
import com.luxiaozhouljt.hifimusic.ui.screens.NowPlayingScreen
import com.luxiaozhouljt.hifimusic.ui.screens.PlaylistsScreen
import com.luxiaozhouljt.hifimusic.ui.screens.SearchScreen
import com.luxiaozhouljt.hifimusic.ui.sheets.AddToPlaylistDialog
import com.luxiaozhouljt.hifimusic.ui.sheets.AudioToolsBottomSheet
import com.luxiaozhouljt.hifimusic.ui.sheets.ImportPlaylistDialog
import com.luxiaozhouljt.hifimusic.ui.sheets.LocalScanFilterDialog
import com.luxiaozhouljt.hifimusic.ui.sheets.QueueBottomSheet
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.ui.theme.VinylHiFiTheme
import com.luxiaozhouljt.hifimusic.viewmodel.MusicViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        val obsidianInt = 0xFF090B10.toInt()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(obsidianInt),
            navigationBarStyle = SystemBarStyle.dark(obsidianInt)
        )

        setContent {
            VinylHiFiTheme {
                VinylHiFiApp()
            }
        }
    }
}

private enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("发现", Icons.Rounded.Album),
    LIBRARY("曲库", Icons.Rounded.LibraryMusic),
    PLAYLISTS("歌单", Icons.AutoMirrored.Rounded.QueueMusic),
    SEARCH("搜索", Icons.Rounded.Search)
}

@Composable
private fun VinylHiFiApp(
    viewModel: MusicViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showAudioToolsSheet by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showScanFilterDialog by remember { mutableStateOf(false) }
    var trackToAddToPlaylist by remember { mutableStateOf<Track?>(null) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    val playlistFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importPlaylistFromUri(uri)
        }
    }

    val lyricsFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLyricsFileForCurrentTrack(uri)
        }
    }

    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeBannerMessage()
        }
    }

    BackHandler(enabled = showNowPlaying) {
        showNowPlaying = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
    ) {
        Scaffold(
            containerColor = VinylColors.ObsidianBg,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                Column(modifier = Modifier.background(VinylColors.ObsidianBg)) {
                    uiState.currentTrack?.let { currentTrack ->
                        MiniPlayerBar(
                            track = currentTrack,
                            isPlaying = uiState.isPlaying,
                            isBuffering = uiState.isBuffering,
                            positionMs = uiState.positionMs,
                            durationMs = uiState.durationMs.coerceAtLeast(currentTrack.durationMs),
                            onExpand = { showNowPlaying = true },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext
                        )
                    }

                    NavigationBar(
                        containerColor = VinylColors.SlateCard,
                        contentColor = VinylColors.MistText
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = VinylColors.AmberGold,
                                    selectedTextColor = VinylColors.AmberGold,
                                    indicatorColor = VinylColors.AmberContainer,
                                    unselectedIconColor = VinylColors.MutedSlateText,
                                    unselectedTextColor = VinylColors.MutedSlateText
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (activeTab) {
                    MainTab.HOME -> HomeScreen(
                        uiState = uiState,
                        onPlayTracks = viewModel::playTracks,
                        onEnqueueNext = viewModel::enqueueNext,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onAddToPlaylist = { trackToAddToPlaylist = it },
                        onOpenNowPlaying = { showNowPlaying = true },
                        onOpenAudioTools = {
                            viewModel.refreshCacheStats()
                            showAudioToolsSheet = true
                        },
                        onGoScanLocal = {
                            activeTab = MainTab.LIBRARY
                            if (uiState.hasLocalPermission) {
                                viewModel.scanLocalLibrary(showFeedback = true)
                            } else {
                                audioPermissionLauncher.launch(LocalMusicScanner.requiredAudioPermission())
                            }
                        },
                        onOpenImportPlaylist = { showImportDialog = true }
                    )

                    MainTab.LIBRARY -> LibraryScreen(
                        uiState = uiState,
                        onPlayTracks = viewModel::playTracks,
                        onEnqueueNext = viewModel::enqueueNext,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onAddToPlaylist = { trackToAddToPlaylist = it },
                        onRequestLocalPermission = {
                            audioPermissionLauncher.launch(LocalMusicScanner.requiredAudioPermission())
                        },
                        onScanLocal = { viewModel.scanLocalLibrary(showFeedback = true) },
                        onOpenScanFilters = { showScanFilterDialog = true }
                    )

                    MainTab.PLAYLISTS -> PlaylistsScreen(
                        uiState = uiState,
                        resolvePlaylistTracks = viewModel::resolvePlaylistTracks,
                        onPlayTracks = viewModel::playTracks,
                        onEnqueueNext = viewModel::enqueueNext,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onAddToPlaylist = { trackToAddToPlaylist = it },
                        onCreatePlaylist = viewModel::createPlaylist,
                        onRenamePlaylist = viewModel::renamePlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                        onOpenImportDialog = { showImportDialog = true }
                    )

                    MainTab.SEARCH -> SearchScreen(
                        uiState = uiState,
                        onQueryChange = viewModel::updateSearchQuery,
                        onPlayTracks = viewModel::playTracks,
                        onEnqueueNext = viewModel::enqueueNext,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onAddToPlaylist = { trackToAddToPlaylist = it }
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showNowPlaying && uiState.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            NowPlayingScreen(
                uiState = uiState,
                onCollapse = { showNowPlaying = false },
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipNext = viewModel::skipNext,
                onSkipPrevious = viewModel::skipPrevious,
                onSeekTo = viewModel::seekTo,
                onCycleMode = viewModel::cyclePlaybackMode,
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenQueue = { showQueueSheet = true },
                onOpenAudioTools = {
                    viewModel.refreshCacheStats()
                    showAudioToolsSheet = true
                },
                onImportLyrics = {
                    lyricsFileLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
                },
                onRetryError = viewModel::retryCurrentTrack
            )
        }
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            uiState = uiState,
            onDismiss = { showQueueSheet = false },
            onPlayIndex = viewModel::playQueueIndex,
            onMoveTrack = viewModel::moveQueueTrack,
            onRemoveAt = viewModel::removeQueueTrackAt,
            onCycleMode = viewModel::cyclePlaybackMode
        )
    }

    if (showAudioToolsSheet) {
        AudioToolsBottomSheet(
            uiState = uiState,
            onDismiss = { showAudioToolsSheet = false },
            onSetEqEnabled = viewModel::setEqualizerEnabled,
            onSelectEqPreset = viewModel::selectEqualizerPreset,
            onSetEqBandLevel = viewModel::setEqualizerBandLevel,
            onSetSleepTimer = viewModel::setSleepTimer,
            onSetSpeed = viewModel::setPlaybackSpeed,
            onClearCaches = viewModel::clearAllCaches
        )
    }

    if (showImportDialog) {
        ImportPlaylistDialog(
            onDismiss = { showImportDialog = false },
            onPickFile = {
                playlistFileLauncher.launch(arrayOf("audio/x-mpegurl", "application/json", "text/*", "*/*"))
            },
            onImportText = viewModel::importPlaylistFromText
        )
    }

    trackToAddToPlaylist?.let { target ->
        AddToPlaylistDialog(
            track = target,
            playlists = uiState.playlists,
            onDismiss = { trackToAddToPlaylist = null },
            onSelectPlaylist = { plId -> viewModel.addTrackToPlaylist(plId, target) },
            onCreateAndAdd = { name ->
                viewModel.createPlaylistWithTrack(name, target)
            }
        )
    }

    if (showScanFilterDialog) {
        LocalScanFilterDialog(
            minDurationMs = uiState.localMinDurationMs,
            discoveredFolders = uiState.allDiscoveredFolders,
            excludedFolders = uiState.excludedFolders,
            onDismiss = { showScanFilterDialog = false },
            onSelectMinDuration = viewModel::updateLocalMinDuration,
            onToggleFolder = viewModel::toggleExcludedFolder
        )
    }
}
