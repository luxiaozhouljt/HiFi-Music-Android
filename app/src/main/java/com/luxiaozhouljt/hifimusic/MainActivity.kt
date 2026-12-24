package com.luxiaozhouljt.hifimusic

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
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
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.data.LocalMusicScanner
import com.luxiaozhouljt.hifimusic.player.PlaybackServiceBridge
import com.luxiaozhouljt.hifimusic.ui.components.GlassMiniPlayerBar
import com.luxiaozhouljt.hifimusic.ui.screens.AboutScreen
import com.luxiaozhouljt.hifimusic.ui.screens.AlbumDetailScreen
import com.luxiaozhouljt.hifimusic.ui.screens.HomeScreen
import com.luxiaozhouljt.hifimusic.ui.screens.LibraryScreen
import com.luxiaozhouljt.hifimusic.ui.screens.LibraryViewTab
import com.luxiaozhouljt.hifimusic.ui.screens.MineScreen
import com.luxiaozhouljt.hifimusic.ui.screens.NowPlayingScreen
import com.luxiaozhouljt.hifimusic.ui.screens.OfflineCacheScreen
import com.luxiaozhouljt.hifimusic.ui.screens.RemoteServersScreen
import com.luxiaozhouljt.hifimusic.ui.screens.SettingsScreen
import com.luxiaozhouljt.hifimusic.ui.screens.TrackCollectionScreen
import com.luxiaozhouljt.hifimusic.ui.sheets.AddToPlaylistDialog
import com.luxiaozhouljt.hifimusic.ui.sheets.CacheManagementBottomSheet
import com.luxiaozhouljt.hifimusic.ui.sheets.EqualizerBottomSheet
import com.luxiaozhouljt.hifimusic.ui.sheets.ImportPlaylistDialog
import com.luxiaozhouljt.hifimusic.ui.sheets.LocalScanFilterDialog
import com.luxiaozhouljt.hifimusic.ui.sheets.PlaybackSpeedBottomSheet
import com.luxiaozhouljt.hifimusic.ui.sheets.QueueBottomSheet
import com.luxiaozhouljt.hifimusic.ui.sheets.SleepTimerBottomSheet
import com.luxiaozhouljt.hifimusic.ui.theme.VinylColors
import com.luxiaozhouljt.hifimusic.ui.theme.VinylHiFiTheme
import com.luxiaozhouljt.hifimusic.viewmodel.MusicViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        val obsidianInt = 0xFF0B0C0D.toInt()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(obsidianInt),
            navigationBarStyle = SystemBarStyle.dark(obsidianInt)
        )

        setContent {
            VinylHiFiTheme {
                XingXianApp()
            }
        }
    }
}

private enum class RootTab(val label: String, val icon: ImageVector) {
    DISCOVER("发现", Icons.Rounded.Home),
    MINE("我的", Icons.Rounded.Person)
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
private fun XingXianApp(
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
    var activePlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedAlbumKey by rememberSaveable { mutableStateOf<String?>(null) }

    fun openSubPage(target: SubPage, returnTo: SubPage = SubPage.NONE) {
        parentSubPage = returnTo
        subPage = target
    }

    fun navigateBackSubPage() {
        subPage = parentSubPage
        parentSubPage = SubPage.NONE
    }

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showPlaybackSpeedSheet by remember { mutableStateOf(false) }
    var showCacheSheet by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showScanFilterDialog by remember { mutableStateOf(false) }
    var trackToAddToPlaylist by remember { mutableStateOf<Track?>(null) }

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

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsEnabled && !askedNotificationOnce) {
            askedNotificationOnce = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowEnabled = hasNotificationPermission(context)
                notificationsEnabled = nowEnabled
                if (nowEnabled) {
                    PlaybackServiceBridge.requestNotificationRefresh()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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

    BackHandler(enabled = showNowPlaying || selectedAlbum != null || subPage != SubPage.NONE) {
        when {
            showNowPlaying -> showNowPlaying = false
            selectedAlbum != null -> selectedAlbumKey = null
            subPage != SubPage.NONE -> navigateBackSubPage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VinylColors.ObsidianBg)
    ) {
        Scaffold(
            containerColor = VinylColors.ObsidianBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                Column(modifier = Modifier.background(VinylColors.ObsidianBg)) {
                    uiState.currentTrack?.let { currentTrack ->
                        GlassMiniPlayerBar(
                            track = currentTrack,
                            isPlaying = uiState.isPlaying,
                            isBuffering = uiState.isBuffering,
                            positionMs = uiState.positionMs,
                            durationMs = uiState.durationMs.coerceAtLeast(currentTrack.durationMs),
                            onExpand = { showNowPlaying = true },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipNext,
                            onSkipPrevious = viewModel::skipPrevious
                        )
                    }

                    // Exact KIP Bottom Navigation Bar:
                    // Active tab = bold Acid-Lime (#D8F86A) circular icon pill; inactive = crisp muted text label
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0E1012))
                            .navigationBarsPadding()
                    ) {
                        HorizontalDivider(color = VinylColors.SubtleDivider, thickness = 0.6.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(62.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            RootTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) {
                                            activeTab = tab
                                            subPage = SubPage.NONE
                                            parentSubPage = SubPage.NONE
                                            selectedAlbumKey = null
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(VinylColors.AcidLime),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = tab.label,
                                                tint = VinylColors.OnAcidLime,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = VinylColors.MutedSlateText
                                        )
                                    }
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
                        onQueryChange = viewModel::updateSearchQuery,
                        onPlayTracks = viewModel::playTracks,
                        onEnqueueNext = viewModel::enqueueNext,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onAddToPlaylist = { trackToAddToPlaylist = it },
                        onCacheTracksOffline = viewModel::preCacheTracksOffline,
                        onShuffleRadio = viewModel::startShuffleRadio,
                        onOpenAlbum = { selectedAlbumKey = it.key },
                        onOpenFavorites = { openSubPage(SubPage.FAVORITES) },
                        onOpenAllAlbums = {
                            libraryInitialTab = LibraryViewTab.ALBUMS
                            openSubPage(SubPage.LIBRARY)
                        },
                        onOpenAllSongs = {
                            libraryInitialTab = LibraryViewTab.SONGS
                            openSubPage(SubPage.LIBRARY)
                        },
                        onOpenAllArtists = {
                            libraryInitialTab = LibraryViewTab.ARTISTS
                            openSubPage(SubPage.LIBRARY)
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
                        onOpenLibrary = {
                            libraryInitialTab = LibraryViewTab.SONGS
                            openSubPage(SubPage.LIBRARY)
                        },
                        onOpenLibraryAlbums = {
                            libraryInitialTab = LibraryViewTab.ALBUMS
                            openSubPage(SubPage.LIBRARY)
                        },
                        onOpenLibraryArtists = {
                            libraryInitialTab = LibraryViewTab.ARTISTS
                            openSubPage(SubPage.LIBRARY)
                        },
                        onOpenFavorites = { openSubPage(SubPage.FAVORITES) },
                        onOpenRecents = { openSubPage(SubPage.RECENTS) },
                        onOpenOfflineCached = {
                            viewModel.refreshCacheStats()
                            openSubPage(SubPage.OFFLINE_CACHED)
                        },
                        onPlayTracks = viewModel::playTracks,
                        onOpenPlaylist = { pl ->
                            activePlaylistId = pl.id
                            openSubPage(SubPage.PLAYLIST_DETAIL)
                        },
                        onCreatePlaylist = viewModel::createPlaylist,
                        onRenamePlaylist = viewModel::renamePlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onOpenImportDialog = { showImportDialog = true },
                        onOpenSettings = {
                            viewModel.refreshCacheStats()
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
                            onBack = ::navigateBackSubPage,
                            onPlayTracks = viewModel::playTracks,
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
                            onOpenScanFilters = { showScanFilterDialog = true },
                            onGoRemoteServers = { openSubPage(SubPage.REMOTE_SERVERS, returnTo = SubPage.LIBRARY) }
                        )

                        SubPage.FAVORITES -> TrackCollectionScreen(
                            title = "我喜欢的",
                            tracks = uiState.favoriteTracks,
                            uiState = uiState,
                            onBack = ::navigateBackSubPage,
                            onPlayTracks = viewModel::playTracks,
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
                            onPlayTracks = viewModel::playTracks,
                            onEnqueueNext = viewModel::enqueueNext,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { trackToAddToPlaylist = it },
                            onCacheTracksOffline = viewModel::preCacheTracksOffline
                        )

                        SubPage.OFFLINE_CACHED -> OfflineCacheScreen(
                            uiState = uiState,
                            onBack = ::navigateBackSubPage,
                            onPlayTracks = viewModel::playTracks,
                            onEnqueueNext = viewModel::enqueueNext,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { trackToAddToPlaylist = it },
                            onCacheTracksOffline = viewModel::preCacheTracksOffline,
                            onCancelPreCache = viewModel::cancelPreCache,
                            onRemoveCachedTrack = viewModel::removeOfflineCacheTrack,
                            onClearAllCaches = viewModel::clearAllCaches
                        )

                        SubPage.PLAYLIST_DETAIL -> {
                            val pl = activePlaylist
                            if (pl != null) {
                                TrackCollectionScreen(
                                    title = pl.name,
                                    tracks = viewModel.resolvePlaylistTracks(pl),
                                    uiState = uiState,
                                    onBack = ::navigateBackSubPage,
                                    onPlayTracks = viewModel::playTracks,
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
                            onOpenEqualizer = { showEqualizerSheet = true },
                            onOpenSleepTimer = { showSleepTimerSheet = true },
                            onOpenPlaybackSpeed = { showPlaybackSpeedSheet = true },
                            onOpenCacheManagement = {
                                viewModel.refreshCacheStats()
                                showCacheSheet = true
                            },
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
                            onOpenAbout = { openSubPage(SubPage.ABOUT, returnTo = SubPage.SETTINGS) }
                        )

                        SubPage.REMOTE_SERVERS -> RemoteServersScreen(
                            uiState = uiState,
                            onBack = ::navigateBackSubPage,
                            onSaveServer = viewModel::saveRemoteServer,
                            onDeleteServer = viewModel::deleteRemoteServer,
                            onSyncServer = viewModel::syncRemoteServer,
                            onTestServer = viewModel::testRemoteServer
                        )

                        SubPage.ABOUT -> AboutScreen(onBack = ::navigateBackSubPage)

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
                            onPlayTracks = viewModel::playTracks,
                            onEnqueueNext = viewModel::enqueueNext,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToPlaylist = { trackToAddToPlaylist = it },
                            onCacheTracksOffline = viewModel::preCacheTracksOffline
                        )
                    }
                }
            }
        }

        // Full-Screen Now Playing Overlay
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
                onAddToPlaylist = { trackToAddToPlaylist = it },
                onOpenQueue = { showQueueSheet = true },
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
        val toastModifier = if (isNowPlayingVisible) {
            Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp, start = 24.dp, end = 24.dp)
        } else {
            val bottomOffset = if (uiState.currentTrack != null) 142.dp else 74.dp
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
                    color = Color(0xF2171A1E),
                    border = BorderStroke(0.9.dp, VinylColors.AcidLime.copy(alpha = 0.65f)),
                    shadowElevation = 14.dp,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { activeToastText = null }
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = VinylColors.MistText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                    )
                }
            }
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

    if (showCacheSheet) {
        CacheManagementBottomSheet(
            uiState = uiState,
            onDismiss = { showCacheSheet = false },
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
        val ch = nm?.getNotificationChannel(com.luxiaozhouljt.hifimusic.player.VinylPlaybackService.PLAYBACK_CHANNEL_ID)
        if (ch != null && ch.importance == android.app.NotificationManager.IMPORTANCE_NONE) {
            return false
        }
    }
    return true
}
