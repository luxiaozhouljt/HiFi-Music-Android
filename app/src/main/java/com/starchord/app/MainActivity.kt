package com.starchord.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.starchord.app.core.model.Track
import com.starchord.app.data.LocalMusicScanner
import com.starchord.app.data.PortalClient
import com.starchord.app.player.PlaybackServiceBridge
import com.starchord.app.ui.components.LaunchSplashOverlay
import com.starchord.app.ui.components.MiniPlayerBar
import com.starchord.app.ui.screens.AboutScreen
import com.starchord.app.ui.screens.AlbumDetailScreen
import com.starchord.app.ui.screens.CloudAccountSheet
import com.starchord.app.ui.screens.CloudAuthTab
import com.starchord.app.ui.screens.HomeScreen
import com.starchord.app.ui.screens.LibraryScreen
import com.starchord.app.ui.screens.LibraryViewTab
import com.starchord.app.ui.screens.MineScreen
import com.starchord.app.ui.sheets.AppUpdateDialog
import com.starchord.app.ui.screens.NowPlayingScreen
import com.starchord.app.ui.screens.OfflineCacheScreen
import com.starchord.app.ui.screens.OriginalQualityDialog
import com.starchord.app.ui.screens.RemoteServersScreen
import com.starchord.app.ui.screens.SettingsScreen
import com.starchord.app.ui.screens.TrackCollectionScreen
import com.starchord.app.ui.sheets.AddToPlaylistSheet
import com.starchord.app.ui.sheets.EqualizerBottomSheet
import com.starchord.app.ui.sheets.ImportPlaylistDialog
import com.starchord.app.ui.sheets.LocalScanFilterDialog
import com.starchord.app.ui.sheets.PlaybackSpeedBottomSheet
import com.starchord.app.ui.sheets.QueueBottomSheet
import com.starchord.app.ui.sheets.SleepTimerBottomSheet
import com.starchord.app.ui.theme.StarChordTheme
import com.starchord.app.ui.theme.VinylColors
import com.starchord.app.viewmodel.MusicViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val musicViewModel: MusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            StarChordTheme {
                StarChordApp(viewModel = musicViewModel)
            }
        }
    }
}

private enum class RootTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DISCOVER("发现", Icons.Rounded.Album, Icons.Outlined.Album),
    MINE("我的", Icons.Rounded.Person, Icons.Outlined.PersonOutline)
}

private enum class SubPage {
    NONE,
    LIBRARY,
    FAVORITES,
    RECENTS,
    OFFLINE_CACHED,
    PLAYLIST_DETAIL,
    SETTINGS,
    REMOTE_SERVERS,
    ABOUT
}

@Composable
private fun StarChordApp(
    viewModel: MusicViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var activeToastText by remember { mutableStateOf<String?>(null) }
    var toastSeq by remember { mutableIntStateOf(0) }

    var notificationsEnabled by remember { mutableStateOf(hasNotificationPermission(context)) }
    var askedNotificationOnce by rememberSaveable { mutableStateOf(false) }

    var activeTab by rememberSaveable { mutableStateOf(RootTab.DISCOVER) }
    var subPage by rememberSaveable { mutableStateOf(SubPage.NONE) }
    var parentSubPage by rememberSaveable { mutableStateOf(SubPage.NONE) }
    var libraryInitialTab by rememberSaveable { mutableStateOf(LibraryViewTab.SONGS) }
    var libraryInitialArtist by rememberSaveable { mutableStateOf<String?>(null) }

    var activePlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedAlbumKey by rememberSaveable { mutableStateOf<String?>(null) }

    fun openSubPage(target: SubPage, returnTo: SubPage = SubPage.NONE) {
        parentSubPage = returnTo
        subPage = target
    }

    fun navigateBackSubPage() {
        if (subPage == SubPage.LIBRARY) {
            libraryInitialArtist = null
        }
        subPage = parentSubPage
        parentSubPage = SubPage.NONE
    }

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var homeCloudAuthTab by remember { mutableStateOf<CloudAuthTab?>(null) }
    var showPlaybackSpeedSheet by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showScanFilterDialog by remember { mutableStateOf(false) }
    var trackToAddToPlaylist by remember { mutableStateOf<Track?>(null) }

    fun selectTrack(tracks: List<Track>, index: Int, openPlayer: Boolean = false) {
        val target = tracks.getOrNull(index) ?: return
        if (viewModel.resumeIfCurrent(target)) {
            showNowPlaying = true
        } else {
            viewModel.playTracks(tracks, index)
            if (openPlayer) {
                showNowPlaying = true
            }
        }
    }

    val selectedAlbum = remember(uiState.albums, selectedAlbumKey) {
        uiState.albums.firstOrNull { it.key == selectedAlbumKey }
    }
    val activePlaylist = remember(uiState.playlists, activePlaylistId) {
        uiState.playlists.firstOrNull { it.id == activePlaylistId }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = granted || hasNotificationPermission(context)
        if (notificationsEnabled) {
            PlaybackServiceBridge.requestNotificationRefresh()
        }
    }

    LaunchedEffect(uiState.showLaunchSplash) {
        if (!uiState.showLaunchSplash &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !notificationsEnabled &&
            !askedNotificationOnce
        ) {
            askedNotificationOnce = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val nowEnabled = hasNotificationPermission(context)
                    notificationsEnabled = nowEnabled
                    if (nowEnabled) {
                        PlaybackServiceBridge.requestNotificationRefresh()
                    }
                    viewModel.ensureDailyPicksForToday()
                    viewModel.onAppForegroundChanged(true)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.onAppForegroundChanged(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            viewModel.onAppForegroundChanged(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun openNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
            }
        }
        runCatching { context.startActivity(intent) }
    }

    val playlistFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importPlaylistFromUri(uri)
    }

    val lyricsFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importLyricsFileForCurrentTrack(uri)
    }

    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage
        if (!msg.isNullOrBlank()) {
            activeToastText = msg
            toastSeq++
            viewModel.consumeBannerMessage()
        }
    }

    LaunchedEffect(toastSeq) {
        if (toastSeq > 0 && activeToastText != null) {
            delay(1_800L)
            activeToastText = null
        }
    }

    LaunchedEffect(uiState.currentTrack == null) {
        if (uiState.currentTrack == null && showNowPlaying) {
            showNowPlaying = false
        }
    }

    BackHandler(enabled = subPage != SubPage.NONE) { navigateBackSubPage() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.Background)
    ) {
        Scaffold(
            containerColor = VinylColors.Background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = dock@{
                if (subPage == SubPage.SETTINGS || subPage == SubPage.ABOUT || subPage == SubPage.REMOTE_SERVERS) {
                    Box(Modifier.fillMaxWidth().navigationBarsPadding())
                    return@dock
                }
                Column(modifier = Modifier.background(VinylColors.Background)) {
                    uiState.currentTrack?.let { currentTrack ->
                        MiniPlayerSlot(
                            track = currentTrack,
                            isPlaying = uiState.isPlaying,
                            isBuffering = uiState.isBuffering,
                            playbackProgress = viewModel.playbackProgress,
                            onExpand = { showNowPlaying = true },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext,
                            onSkipPrevious = viewModel::skipPrevious
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF232227))
                            .navigationBarsPadding()
                    ) {
                        HorizontalDivider(color = VinylColors.SubtleDivider, thickness = 0.6.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RootTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                val ink = if (selected) VinylColors.Accent else Color(0xFF9C99A6)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .selectable(
                                            selected = selected,
                                            role = Role.Tab,
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            if (tab != activeTab && uiState.searchQuery.isNotEmpty()) {
                                                viewModel.updateSearchQuery("")
                                            }
                                            activeTab = tab
                                            subPage = SubPage.NONE
                                            parentSubPage = SubPage.NONE
                                            libraryInitialArtist = null
                                            selectedAlbumKey = null
                                        }
                                        .heightIn(min = 44.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                                ) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = null,
                                        tint = ink,
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = ink
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                when (activeTab) {
                    RootTab.DISCOVER -> HomeScreen(
                        uiState = uiState,
                        allowSearchBackHandler = !showNowPlaying && subPage == SubPage.NONE && selectedAlbum == null,
                        onQueryChange = viewModel::updateSearchQuery,
                        onSelectTrack = ::selectTrack,
                        onSelectSearchTrack = { tracks, index -> selectTrack(tracks, index, openPlayer = true) },
                        onEnqueueNext = viewModel::enqueueNext,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onAddToPlaylist = { trackToAddToPlaylist = it },
                        onCacheTracksOffline = viewModel::preCacheTracksOffline,
                        onOpenAlbum = { selectedAlbumKey = it.key },
                        onOpenArtist = { artistName ->
                            libraryInitialTab = LibraryViewTab.ARTISTS
                            libraryInitialArtist = artistName
                            openSubPage(SubPage.LIBRARY)
                        },
                        onOpenAllArtists = {
                            libraryInitialTab = LibraryViewTab.ARTISTS
                            libraryInitialArtist = null
                            openSubPage(SubPage.LIBRARY)
                        },
                        onRefreshDailyPicks = viewModel::refreshDailyPicks,
                        onOpenCloudAuth = {
                            viewModel.refreshCloudPortalConfig(silent = true)
                            homeCloudAuthTab = CloudAuthTab.LOGIN
                        },
                        onGoScanLocal = {
                            if (uiState.hasLocalPermission) {
                                viewModel.scanLocalLibrary(showFeedback = true)
                            } else {
                                audioPermissionLauncher.launch(LocalMusicScanner.requiredAudioPermission())
                            }
                        },
                        onGoRemoteServers = { openSubPage(SubPage.REMOTE_SERVERS) }
                    )

                    RootTab.MINE -> MineScreen(
                        uiState = uiState,
                        resolvePlaylistTracks = viewModel::resolvePlaylistTracks,
                        onOpenLibraryTab = { tab ->
                            libraryInitialTab = tab
                            libraryInitialArtist = null
                            openSubPage(SubPage.LIBRARY)
                        },
                        onOpenFavorites = { openSubPage(SubPage.FAVORITES) },
                        onOpenOfflineCached = {
                            viewModel.refreshCacheStats()
                            openSubPage(SubPage.OFFLINE_CACHED)
                        },
                        onOpenRecents = { openSubPage(SubPage.RECENTS) },
                        onOpenPlaylist = { pl ->
                            activePlaylistId = pl.id
                            openSubPage(SubPage.PLAYLIST_DETAIL)
                        },
                        onCreatePlaylist = viewModel::createPlaylist,
                        onRenamePlaylist = viewModel::renamePlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onOpenImportDialog = { showImportDialog = true },
                        onOpenSettings = {
                            notificationsEnabled = hasNotificationPermission(context)
                            openSubPage(SubPage.SETTINGS)
                        }
                    )
                }

                // Sub-pages rendered inside Scaffold so mini-player & bottom tabs stay accessible
                AnimatedVisibility(
                    visible = subPage != SubPage.NONE,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 12 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 12 })
                ) {
                    when (subPage) {
                        SubPage.LIBRARY -> LibraryScreen(
                            uiState = uiState,
                            initialTab = libraryInitialTab,
                            initialArtistDrill = libraryInitialArtist,
                            onBack = ::navigateBackSubPage,
                            onSelectTrack = ::selectTrack,
                            onPlayAll = { viewModel.playTracks(it) },
                            onEnqueueNext = viewModel::enqueueNext,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { trackToAddToPlaylist = it },
                            onCacheTracksOffline = viewModel::preCacheTracksOffline,
                            onOpenAlbum = { selectedAlbumKey = it.key },
                            onRequestLocalPermission = {
                                audioPermissionLauncher.launch(LocalMusicScanner.requiredAudioPermission())
                            },
                            onScanLocal = { viewModel.scanLocalLibrary(showFeedback = true) },
                            onSyncRemote = viewModel::syncAllRemoteServers,
                            onGoRemoteServers = { openSubPage(SubPage.REMOTE_SERVERS, returnTo = SubPage.LIBRARY) }
                        )

                        SubPage.FAVORITES -> TrackCollectionScreen(
                            title = "我喜欢的",
                            tracks = uiState.favoriteTracks,
                            uiState = uiState,
                            onBack = ::navigateBackSubPage,
                            onSelectTrack = ::selectTrack,
                            onPlayAll = { viewModel.playTracks(it) },
                            onEnqueueNext = viewModel::enqueueNext,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { trackToAddToPlaylist = it },
                            onCacheTracksOffline = viewModel::preCacheTracksOffline
                        )

                        SubPage.RECENTS -> TrackCollectionScreen(
                            title = "最近播放",
                            tracks = uiState.recentTracks,
                            uiState = uiState,
                            onBack = ::navigateBackSubPage,
                            onSelectTrack = ::selectTrack,
                            onPlayAll = { viewModel.playTracks(it) },
                            onEnqueueNext = viewModel::enqueueNext,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { trackToAddToPlaylist = it },
                            onCacheTracksOffline = viewModel::preCacheTracksOffline
                        )

                        SubPage.OFFLINE_CACHED -> OfflineCacheScreen(
                            uiState = uiState,
                            onBack = ::navigateBackSubPage,
                            onSelectTrack = ::selectTrack,
                            onPlayAll = { viewModel.playTracks(it) },
                            onEnqueueNext = viewModel::enqueueNext,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { trackToAddToPlaylist = it },
                            onSelectOfflineQuality = viewModel::setOfflineCacheQuality,
                            onSelectOfflineLimit = viewModel::setOfflineCacheLimit,
                            onClearCovers = viewModel::clearCoverCache,
                            onCancelPreCache = viewModel::cancelPreCache,
                            onRemoveCachedTrack = viewModel::removeOfflineCacheTrack,
                            onClearAllCaches = viewModel::clearAllCaches
                        )

                        SubPage.PLAYLIST_DETAIL -> {
                            val pl = activePlaylist
                            if (pl != null) {
                                val resolved = remember(pl, uiState.trackByKey) { viewModel.resolvePlaylistTracks(pl) }
                                TrackCollectionScreen(
                                    title = pl.name,
                                    tracks = resolved,
                                    uiState = uiState,
                                    onBack = ::navigateBackSubPage,
                                    onSelectTrack = ::selectTrack,
                                    onPlayAll = { viewModel.playTracks(it) },
                                    onEnqueueNext = viewModel::enqueueNext,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onAddToPlaylist = { trackToAddToPlaylist = it },
                                    onCacheTracksOffline = viewModel::preCacheTracksOffline,
                                    extraActionLabel = "从歌单移除",
                                    onExtraAction = { t -> viewModel.removeTrackFromPlaylist(pl.id, t.stableKey) }
                                )
                            } else {
                                LaunchedEffect(Unit) { navigateBackSubPage() }
                            }
                        }

                        SubPage.SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            notificationsEnabled = notificationsEnabled,
                            onBack = ::navigateBackSubPage,
                            onOpenRemoteServers = { openSubPage(SubPage.REMOTE_SERVERS, returnTo = SubPage.SETTINGS) },
                            onScanLocal = {
                                if (uiState.hasLocalPermission) {
                                    viewModel.scanLocalLibrary(showFeedback = true)
                                } else {
                                    audioPermissionLauncher.launch(LocalMusicScanner.requiredAudioPermission())
                                }
                            },
                            onOpenScanFilters = { showScanFilterDialog = true },
                            onConfigureNotifications = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsEnabled && !askedNotificationOnce) {
                                    askedNotificationOnce = true
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    openNotificationSettings()
                                }
                            },
                            onSubmitFeedback = viewModel::submitFeedback,
                            onCheckUpdate = viewModel::openUpdatePrompt,
                            onOpenAbout = { openSubPage(SubPage.ABOUT, returnTo = SubPage.SETTINGS) }
                        )

                        SubPage.REMOTE_SERVERS -> RemoteServersScreen(
                            uiState = uiState,
                            onBack = ::navigateBackSubPage,
                            onRefreshCloudConfig = { viewModel.refreshCloudPortalConfig(silent = true) },
                            onLoginBuiltInCloud = viewModel::loginBuiltInCloud,
                            onRegisterBuiltInCloud = viewModel::registerBuiltInCloud,
                            onSaveServer = { cfg, autoSync -> viewModel.saveRemoteServer(cfg, autoSync) },
                            onDeleteServer = viewModel::deleteRemoteServer,
                            onSyncServer = { serverId -> viewModel.syncRemoteServer(serverId) },
                            onTestServer = viewModel::testRemoteServer
                        )

                        SubPage.ABOUT -> AboutScreen(
                            updateLabel = uiState.appUpdate.availableRelease?.let { "v${it.versionName}" },
                            isCheckingUpdate = uiState.appUpdate.isChecking,
                            onCheckUpdate = viewModel::openUpdatePrompt,
                            onBack = ::navigateBackSubPage
                        )

                        SubPage.NONE -> Unit
                    }
                }

                // Full-Bleed Blurred Album Detail Overlay (keeps mini-player accessible below)
                AnimatedVisibility(
                    visible = selectedAlbum != null,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 10 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 10 })
                ) {
                    selectedAlbum?.let { album ->
                        AlbumDetailScreen(
                            album = album,
                            uiState = uiState,
                            onBack = { selectedAlbumKey = null },
                            onSelectTrack = ::selectTrack,
                            onPlayAll = { viewModel.playTracks(it) },
                            onEnqueueNext = viewModel::enqueueNext,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { trackToAddToPlaylist = it },
                            onCacheTracksOffline = viewModel::preCacheTracksOffline
                        )
                    }
                }
            }
        }

        BackHandler(enabled = showNowPlaying || selectedAlbum != null) {
            if (showNowPlaying) showNowPlaying = false else selectedAlbumKey = null
        }
        // Full-Screen Now Playing Overlay
        AnimatedVisibility(
            visible = showNowPlaying && uiState.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            NowPlayingScreen(
                uiState = uiState,
                playbackProgress = viewModel.playbackProgress,
                onCollapse = { showNowPlaying = false },
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipNext = viewModel::skipNext,
                onSkipPrevious = viewModel::skipPrevious,
                onSeekTo = viewModel::seekTo,
                onCycleMode = viewModel::cyclePlaybackMode,
                onToggleFavorite = viewModel::toggleFavorite,
                onAddToPlaylist = { trackToAddToPlaylist = it },
                onOpenQueue = { showQueueSheet = true },
                onQualityChange = viewModel::setPlaybackQuality,
                onOpenEqualizer = { showEqualizerSheet = true },
                onOpenSleepTimer = { showSleepTimerSheet = true },
                onOpenPlaybackSpeed = { showPlaybackSpeedSheet = true },
                onImportLyrics = {
                    lyricsFileLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
                },
                onCacheCurrentTrack = { t -> viewModel.preCacheTracksOffline(t.title, listOf(t)) },
                onRetryError = viewModel::retryCurrentTrack
            )
        }

        // Floating Glass Pill Toast — sits cleanly above mini-player on main pages (never blocking headers),
        // and beneath the top chevron when Now Playing is expanded. Auto-dismisses after 1.8s.
        val isNowPlayingVisible = showNowPlaying && uiState.currentTrack != null
        val isDockHidden = subPage == SubPage.SETTINGS || subPage == SubPage.ABOUT || subPage == SubPage.REMOTE_SERVERS
        val toastModifier = if (isNowPlayingVisible) {
            Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp, start = 24.dp, end = 24.dp)
        } else {
            val bottomOffset = when {
                isDockHidden -> 24.dp
                uiState.currentTrack != null -> 132.dp
                else -> 64.dp
            }
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = bottomOffset, start = 24.dp, end = 24.dp)
        }
        AnimatedVisibility(
            visible = activeToastText != null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { if (isNowPlayingVisible) -it / 2 else it / 2 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { if (isNowPlayingVisible) -it / 2 else it / 2 }),
            modifier = toastModifier
        ) {
            activeToastText?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = VinylColors.Panel,
                    border = BorderStroke(0.9.dp, VinylColors.Accent.copy(alpha = 0.65f)),
                    shadowElevation = 14.dp,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { activeToastText = null }
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = VinylColors.Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = uiState.showLaunchSplash,
            enter = fadeIn(tween(0)),
            exit = fadeOut(tween(340)) + scaleOut(targetScale = 1.03f, animationSpec = tween(340))
        ) {
            LaunchSplashOverlay(
                isInitializing = uiState.isInitializing,
                onFinished = viewModel::dismissLaunchSplash
            )
        }
    }

    if (showQueueSheet) {
        QueueBottomSheet(
            uiState = uiState,
            onDismiss = { showQueueSheet = false },
            onPlayIndex = { index ->
                if (index == uiState.queueState.currentIndex) {
                    uiState.currentTrack?.let { viewModel.resumeIfCurrent(it) }
                    showQueueSheet = false
                } else {
                    viewModel.playQueueIndex(index)
                }
            },
            onMoveTrack = viewModel::moveQueueTrack,
            onRemoveAt = viewModel::removeQueueTrackAt
        )
    }

    if (showEqualizerSheet) {
        EqualizerBottomSheet(
            uiState = uiState,
            onDismiss = { showEqualizerSheet = false },
            onSetEqEnabled = viewModel::setEqualizerEnabled,
            onSelectEqPreset = viewModel::selectEqualizerPreset,
            onSetEqBandLevel = viewModel::setEqualizerBandLevel,
            onSetBassBoostEnabled = viewModel::setBassBoostEnabled,
            onSetBassBoostStrength = viewModel::setBassBoostStrength,
            onSetStereoBalance = viewModel::setStereoBalance
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerBottomSheet(
            uiState = uiState,
            onDismiss = { showSleepTimerSheet = false },
            onSetSleepTimer = viewModel::setSleepTimer
        )
    }

    if (showPlaybackSpeedSheet) {
        PlaybackSpeedBottomSheet(
            uiState = uiState,
            onDismiss = { showPlaybackSpeedSheet = false },
            onSetSpeed = viewModel::setPlaybackSpeed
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
        AddToPlaylistSheet(
            track = target,
            playlists = uiState.playlists,
            resolvePlaylistArtwork = viewModel::resolvePlaylistArtwork,
            onDismiss = { trackToAddToPlaylist = null },
            onSelectPlaylist = { plId -> viewModel.addTrackToPlaylist(plId, target) },
            onCreateAndAdd = { name -> viewModel.createPlaylistWithTrack(name, target) }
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

    // Also handle failures that occur after collapsing the player or advancing in the queue.
    uiState.originalOffer?.let { offer ->
        uiState.currentTrack?.let { track ->
            OriginalQualityDialog(
                track = track,
                offer = offer,
                onConfirmOnce = viewModel::playOriginalOnce,
                onConfirmAlways = viewModel::useOriginalQualityAlways,
                onDismiss = viewModel::dismissOriginal,
                onUnmeteredWifi = uiState.isOnWifi
            )
        }
    }

    homeCloudAuthTab?.let { initialTab ->
        CloudAccountSheet(
            initialTab = initialTab,
            config = uiState.cloudPortalConfig,
            initialUsername = uiState.managedCloudServer?.username.orEmpty(),
            isSubmitting = uiState.isAuthenticatingCloud,
            onDismiss = { homeCloudAuthTab = null },
            onLogin = { user, pass, onDone ->
                viewModel.loginBuiltInCloud(user, pass) { ok, msg ->
                    if (ok) homeCloudAuthTab = null
                    onDone(ok, msg)
                }
            },
            onRegister = { user, pass, confirm, invite, onDone ->
                viewModel.registerBuiltInCloud(user, pass, confirm, invite) { ok, msg ->
                    if (ok) homeCloudAuthTab = null
                    onDone(ok, msg)
                }
            }
        )
    }

    if (!uiState.showLaunchSplash && uiState.appUpdate.showPrompt && uiState.appUpdate.availableRelease != null) {
        AppUpdateDialog(
            updateState = uiState.appUpdate,
            onDismiss = viewModel::dismissUpdatePrompt,
            onSkipVersion = viewModel::skipAvailableUpdate,
            onStartDownload = viewModel::startUpdateDownload,
            onCancelDownload = viewModel::cancelUpdateDownload,
            onConsumePendingAutoInstall = viewModel::consumePendingAutoInstall,
            onInstallApk = { apkFile ->
                if (!PortalClient.canRequestPackageInstalls(context)) {
                    Toast.makeText(context, "请允许星弦安装应用，授权后返回点击立即安装", Toast.LENGTH_LONG).show()
                    runCatching {
                        context.startActivity(PortalClient.buildUnknownSourcesSettingsIntent(context))
                    }
                } else {
                    runCatching {
                        context.startActivity(PortalClient.buildInstallApkIntent(context, apkFile))
                    }.onFailure {
                        Toast.makeText(context, "无法拉起系统安装器", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }
}

/** Isolates 250ms playback progress collection so the root Scaffold never recomposes during playback. */
@Composable
private fun MiniPlayerSlot(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    playbackProgress: kotlinx.coroutines.flow.StateFlow<com.starchord.app.viewmodel.PlaybackProgressState>,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit
) {
    val progress by playbackProgress.collectAsStateWithLifecycle()
    MiniPlayerBar(
        track = track,
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        positionMs = progress.positionMs,
        durationMs = progress.durationMs.coerceAtLeast(track.durationMs),
        onExpand = onExpand,
        onTogglePlayPause = onTogglePlayPause,
        onSkipNext = onSkipNext,
        onSkipPrevious = onSkipPrevious
    )
}

private fun hasNotificationPermission(context: Context): Boolean {
    val systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    if (!systemEnabled) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val nm = context.getSystemService(android.app.NotificationManager::class.java)
        val ch = nm?.getNotificationChannel(com.starchord.app.player.VinylPlaybackService.PLAYBACK_CHANNEL_ID)
        if (ch != null && ch.importance == android.app.NotificationManager.IMPORTANCE_NONE) {
            return false
        }
    }
    return true
}
