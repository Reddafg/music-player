package com.example

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.model.Song
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.MiniPlayer
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.SongDetailsDialog
import com.example.ui.components.TrackOptionsSheet
import com.example.ui.navigation.AppRoute
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.ArtistDetailScreen
import com.example.ui.screens.ArtistsScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.FolderDetailScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TracksScreen
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.ProvideMotionPreferences
import com.example.ui.theme.PulseMotion
import com.example.ui.theme.PulseMusicTheme
import com.example.ui.viewmodel.MusicViewModel
import com.example.util.LocaleHelper

private data class TopTab(
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_TABS = listOf(
    TopTab(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    TopTab(R.string.nav_tracks, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_tracks"),
    TopTab(R.string.nav_albums, Icons.Rounded.Album, Icons.Outlined.Album, "nav_albums"),
    TopTab(R.string.nav_artists, Icons.Rounded.Person, Icons.Outlined.Person, "nav_artists"),
    TopTab(R.string.nav_playlists, Icons.AutoMirrored.Rounded.QueueMusic, Icons.AutoMirrored.Outlined.QueueMusic, "nav_playlists")
)

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val lang = LocaleHelper.getSavedLanguageSync(newBase)
        super.attachBaseContext(LocaleHelper.applyLocaleToContext(newBase, lang))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MusicApplication

        setContent {
            val viewModel: MusicViewModel = viewModel(
                factory = MusicViewModel.factory(app, app.container)
            )
            PulseMusicApp(viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PulseMusicApp(viewModel: MusicViewModel) {
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val tracksState by viewModel.tracksState.collectAsStateWithLifecycle()
    val tracksQuery by viewModel.tracksQuery.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val artworkPalette by viewModel.artworkPalette.collectAsStateWithLifecycle()
    val currentLyrics by viewModel.currentLyrics.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val pickerQuery by viewModel.pickerQuery.collectAsStateWithLifecycle()
    val pickerSongs by viewModel.pickerSongs.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    LaunchedEffect(playbackState.playbackError) {
        playbackState.playbackError?.let { err ->
            snackbarHostState.showSnackbar(err)
            viewModel.playbackController.clearPlaybackError()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioPerm = MusicViewModel.requiredAudioPermission()
        viewModel.onPermissionResult(results[audioPerm] == true)
    }

    val requestAudioPermissions: () -> Unit = {
        val perms = buildList {
            add(MusicViewModel.requiredAudioPermission())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    LaunchedEffect(Unit) {
        if (!libraryState.hasAudioPermission) {
            requestAudioPermissions()
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshPermissionCheck()
        onPauseOrDispose { }
    }

    val dynamicOverride = if (settings.dynamicAlbumColor && playbackState.currentSong != null) {
        artworkPalette?.accent
    } else null

    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val localizedContext = remember(settings.appLanguage, baseContext) {
        LocaleHelper.applyLocaleToContext(baseContext, settings.appLanguage)
    }
    val localizedConfig = remember(settings.appLanguage, baseConfig) {
        LocaleHelper.localizedConfiguration(baseConfig, settings.appLanguage)
    }
    LaunchedEffect(settings.appLanguage) {
        LocaleHelper.updateResourcesLocale(baseContext, settings.appLanguage)
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalLayoutDirection provides settings.appLanguage.layoutDirection
    ) {
        ProvideMotionPreferences {
            PulseMusicTheme(
                themeMode = settings.themeMode,
                accentPreset = settings.accentPreset,
                dynamicAccentOverride = dynamicOverride
            ) {
                val reducedMotion = LocalReducedMotion.current
                val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = backStackEntry?.destination

                var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
                val visitedTabs = remember { mutableStateListOf(selectedTabIndex) }
                val selectTopTab: (Int) -> Unit = { index ->
                    val target = index.coerceIn(0, TOP_TABS.lastIndex)
                    if (target !in visitedTabs) {
                        visitedTabs.add(target)
                    }
                    selectedTabIndex = target
                    if (currentDestination?.hasRoute(AppRoute.Main::class) == false) {
                        navController.popBackStack(AppRoute.Main, inclusive = false)
                    }
                }

                var isNowPlayingOpen by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(isNowPlayingOpen) {
                    if (isNowPlayingOpen) {
                        viewModel.playbackController.syncSystemVolume()
                    }
                }
                var trackMenuTarget by remember { mutableStateOf<Song?>(null) }
                var trackMenuPlaylistId by remember { mutableStateOf<Long?>(null) }
                var addToPlaylistTarget by remember { mutableStateOf<Song?>(null) }
                var songDetailsTarget by remember { mutableStateOf<Song?>(null) }
                var showSleepTimerSheet by remember { mutableStateOf(false) }

                val showBottomNav = currentDestination == null || currentDestination.hasRoute(AppRoute.Main::class)
                val miniPlayerVisible = playbackState.currentSong != null && !isNowPlayingOpen
                val contentBottomPadding = if (miniPlayerVisible) 88.dp else 12.dp

                SharedTransitionLayout {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useNavRail = maxWidth >= 680.dp

                        Scaffold(
                            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                            containerColor = MaterialTheme.colorScheme.background,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            bottomBar = {
                                if (!useNavRail) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .windowInsetsPadding(WindowInsets.navigationBars)
                                    ) {
                                        AnimatedVisibility(
                                            visible = miniPlayerVisible,
                                            enter = if (reducedMotion) fadeIn(snap()) else slideInVertically { it / 2 } + fadeIn(PulseMotion.fastTween(false, 200)),
                                            exit = if (reducedMotion) fadeOut(snap()) else slideOutVertically { it / 2 } + fadeOut(PulseMotion.fastTween(false, 160))
                                        ) {
                                            MiniPlayer(
                                                playbackState = playbackState,
                                                positionMsFlow = viewModel.playbackPositionMs,
                                                onExpandClick = { isNowPlayingOpen = true },
                                                onPlayPauseClick = { viewModel.playbackController.togglePlayPause() },
                                                onNextClick = { viewModel.playbackController.skipNext() },
                                                sharedTransitionScope = this@SharedTransitionLayout,
                                                animatedVisibilityScope = this
                                            )
                                        }
                                        AnimatedVisibility(
                                            visible = showBottomNav,
                                            enter = if (reducedMotion) fadeIn(snap()) else expandVertically(PulseMotion.fastTween(false, 200)) + fadeIn(PulseMotion.fastTween(false, 180)),
                                            exit = if (reducedMotion) fadeOut(snap()) else shrinkVertically(PulseMotion.fastTween(false, 180)) + fadeOut(PulseMotion.fastTween(false, 150))
                                        ) {
                                            PulseSlidingBottomBar(
                                                selectedIndex = selectedTabIndex,
                                                onTabClick = selectTopTab
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .windowInsetsPadding(WindowInsets.statusBars)
                            ) {
                                if (useNavRail) {
                                    NavigationRail(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .windowInsetsPadding(WindowInsets.navigationBars)
                                    ) {
                                        Spacer(modifier = Modifier.weight(0.2f))
                                        TOP_TABS.forEachIndexed { idx, tab ->
                                            val selected = showBottomNav && selectedTabIndex == idx
                                            val tabLabel = stringResource(tab.labelRes)
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { selectTopTab(idx) },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tabLabel
                                                    )
                                                },
                                                label = { Text(tabLabel) },
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .widthIn(max = 960.dp)
                                    ) {
                                        NavHost(
                                            navController = navController,
                                            startDestination = AppRoute.Main,
                                            modifier = Modifier.fillMaxSize(),
                                            enterTransition = {
                                                if (reducedMotion) {
                                                    androidx.compose.animation.EnterTransition.None
                                                } else {
                                                    slideInHorizontally(tween(240, easing = PulseMotion.EmphasizedEasing)) {
                                                        if (isRtl) -it / 4 else it / 4
                                                    } + fadeIn(tween(200))
                                                }
                                            },
                                            exitTransition = {
                                                if (reducedMotion) {
                                                    androidx.compose.animation.ExitTransition.None
                                                } else {
                                                    slideOutHorizontally(tween(240, easing = PulseMotion.EmphasizedEasing)) {
                                                        if (isRtl) it / 8 else -it / 8
                                                    } + fadeOut(tween(170))
                                                }
                                            },
                                            popEnterTransition = {
                                                if (reducedMotion) {
                                                    androidx.compose.animation.EnterTransition.None
                                                } else {
                                                    slideInHorizontally(tween(230, easing = PulseMotion.EmphasizedEasing)) {
                                                        if (isRtl) it / 8 else -it / 8
                                                    } + fadeIn(tween(190))
                                                }
                                            },
                                            popExitTransition = {
                                                if (reducedMotion) {
                                                    androidx.compose.animation.ExitTransition.None
                                                } else {
                                                    slideOutHorizontally(tween(220, easing = PulseMotion.EmphasizedEasing)) {
                                                        if (isRtl) -it / 4 else it / 4
                                                    } + fadeOut(tween(180))
                                                }
                                            }
                                        ) {
                                            // Keep visited tabs alive in memory with zero recreation and preserved scroll positions
                                            composable<AppRoute.Main> {
                                                BackHandler(enabled = selectedTabIndex != 0 && !isNowPlayingOpen) {
                                                    selectTopTab(0)
                                                }
                                                Box(modifier = Modifier.fillMaxSize()) {
                                                    TOP_TABS.forEachIndexed { idx, _ ->
                                                        if (idx in visitedTabs) {
                                                            val isSelected = selectedTabIndex == idx
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .layout { measurable, constraints ->
                                                                        if (!isSelected) {
                                                                            layout(0, 0) {}
                                                                        } else {
                                                                            val placeable = measurable.measure(constraints)
                                                                            layout(placeable.width, placeable.height) {
                                                                                placeable.place(0, 0)
                                                                            }
                                                                        }
                                                                    }
                                                            ) {
                                                                when (idx) {
                                                                    0 -> HomeScreen(
                                                                        libraryState = libraryState,
                                                                        playbackState = playbackState,
                                                                        bottomPadding = contentBottomPadding,
                                                                        onRequestPermission = requestAudioPermissions,
                                                                        onRescanClick = { viewModel.scanLibrary(manual = true) },
                                                                        onSearchClick = { navController.navigate(AppRoute.Search) },
                                                                        onSettingsClick = { navController.navigate(AppRoute.Settings) },
                                                                        onEqualizerClick = { navController.navigate(AppRoute.Equalizer) },
                                                                        onFoldersClick = { navController.navigate(AppRoute.Folders) },
                                                                        onSleepTimerClick = { showSleepTimerSheet = true },
                                                                        onNavigateToTracks = { selectTopTab(1) },
                                                                        onNavigateToAlbums = { selectTopTab(2) },
                                                                        onNavigateToPlaylists = { selectTopTab(4) },
                                                                        onOpenAlbum = { albumId -> navController.navigate(AppRoute.AlbumDetail(albumId)) },
                                                                        onPlayAlbum = { albumId -> viewModel.playAlbum(albumId) },
                                                                        onShuffleAll = { viewModel.shuffleAllLibrary() },
                                                                        onPlaySongs = { songs, songIdx, shuffle ->
                                                                            viewModel.playSongs(songs, songIdx, shuffle)
                                                                        },
                                                                        onSongMoreClick = { song ->
                                                                            trackMenuPlaylistId = null
                                                                            trackMenuTarget = song
                                                                        },
                                                                        sharedTransitionScope = this@SharedTransitionLayout,
                                                                        animatedVisibilityScope = this@composable
                                                                    )
                                                                    1 -> TracksScreen(
                                                                        libraryState = libraryState,
                                                                        tracksState = tracksState,
                                                                        tracksQuery = tracksQuery,
                                                                        playbackState = playbackState,
                                                                        bottomPadding = contentBottomPadding,
                                                                        onRequestPermission = requestAudioPermissions,
                                                                        onRescanClick = { viewModel.scanLibrary(manual = true) },
                                                                        onFilterQueryChange = viewModel::setTracksFilterQuery,
                                                                        onSortOrderChange = viewModel::setSortOrder,
                                                                        onLoadMore = viewModel::loadMoreTracks,
                                                                        onPlayTrackAt = viewModel::playTracksPageSong,
                                                                        onPlayAll = viewModel::playAllTracks,
                                                                        onSongMoreClick = { song ->
                                                                            trackMenuPlaylistId = null
                                                                            trackMenuTarget = song
                                                                        }
                                                                    )
                                                                    2 -> AlbumsScreen(
                                                                        libraryState = libraryState,
                                                                        bottomPadding = contentBottomPadding,
                                                                        onRequestPermission = requestAudioPermissions,
                                                                        onRescanClick = { viewModel.scanLibrary(manual = true) },
                                                                        onAlbumClick = { albumId -> navController.navigate(AppRoute.AlbumDetail(albumId)) },
                                                                        onPlayAlbum = { albumId -> viewModel.playAlbum(albumId) },
                                                                        sharedTransitionScope = this@SharedTransitionLayout,
                                                                        animatedVisibilityScope = this@composable
                                                                    )
                                                                    3 -> ArtistsScreen(
                                                                        libraryState = libraryState,
                                                                        bottomPadding = contentBottomPadding,
                                                                        onRequestPermission = requestAudioPermissions,
                                                                        onRescanClick = { viewModel.scanLibrary(manual = true) },
                                                                        onArtistClick = { artistName -> navController.navigate(AppRoute.ArtistDetail(artistName)) }
                                                                    )
                                                                    4 -> PlaylistsScreen(
                                                                        libraryState = libraryState,
                                                                        bottomPadding = contentBottomPadding,
                                                                        onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                                                                        onRenamePlaylist = viewModel::renamePlaylist,
                                                                        onDeletePlaylist = viewModel::deletePlaylist,
                                                                        onOpenPlaylist = { playlistId -> navController.navigate(AppRoute.PlaylistDetail(playlistId)) },
                                                                        onPlaySongs = { songs, songIdx, shuffle ->
                                                                            viewModel.playSongs(songs, songIdx, shuffle)
                                                                        }
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            composable<AppRoute.Folders> {
                                                FoldersScreen(
                                                    libraryState = libraryState,
                                                    bottomPadding = contentBottomPadding,
                                                    onBackClick = { navController.popBackStack() },
                                                    onRequestPermission = requestAudioPermissions,
                                                    onRescanClick = { viewModel.scanLibrary(manual = true) },
                                                    onFolderClick = { path -> navController.navigate(AppRoute.FolderDetail(path)) },
                                                    onPlayFolder = { folderPath -> viewModel.playFolder(folderPath) }
                                                )
                                            }

                                            composable<AppRoute.AlbumDetail> { entry ->
                                                val args = entry.toRoute<AppRoute.AlbumDetail>()
                                                val initialAlbum = remember(args.albumId) {
                                                    libraryState.albums.find { it.id == args.albumId }
                                                }
                                                val album by remember(args.albumId) {
                                                    viewModel.observeAlbum(args.albumId)
                                                }.collectAsStateWithLifecycle(initialValue = initialAlbum)
                                                AlbumDetailScreen(
                                                    album = album,
                                                    playbackState = playbackState,
                                                    bottomPadding = contentBottomPadding,
                                                    onBackClick = { navController.popBackStack() },
                                                    onArtistClick = { artistName ->
                                                        navController.navigate(AppRoute.ArtistDetail(artistName))
                                                    },
                                                    onPlaySongs = { songs, idx, shuffle ->
                                                        viewModel.playSongs(songs, idx, shuffle)
                                                    },
                                                    onSongMoreClick = { song ->
                                                        trackMenuPlaylistId = null
                                                        trackMenuTarget = song
                                                    },
                                                    sharedTransitionScope = this@SharedTransitionLayout,
                                                    animatedVisibilityScope = this
                                                )
                                            }

                                            composable<AppRoute.ArtistDetail> { entry ->
                                                val args = entry.toRoute<AppRoute.ArtistDetail>()
                                                val initialArtist = remember(args.artistName) {
                                                    libraryState.artists.find { it.name == args.artistName }
                                                }
                                                val artist by remember(args.artistName) {
                                                    viewModel.observeArtist(args.artistName)
                                                }.collectAsStateWithLifecycle(initialValue = initialArtist)
                                                ArtistDetailScreen(
                                                    artist = artist,
                                                    playbackState = playbackState,
                                                    bottomPadding = contentBottomPadding,
                                                    onBackClick = { navController.popBackStack() },
                                                    onAlbumClick = { albumId ->
                                                        navController.navigate(AppRoute.AlbumDetail(albumId))
                                                    },
                                                    onPlaySongs = { songs, idx, shuffle ->
                                                        viewModel.playSongs(songs, idx, shuffle)
                                                    },
                                                    onSongMoreClick = { song ->
                                                        trackMenuPlaylistId = null
                                                        trackMenuTarget = song
                                                    }
                                                )
                                            }

                                            composable<AppRoute.PlaylistDetail> { entry ->
                                                val args = entry.toRoute<AppRoute.PlaylistDetail>()
                                                val playlist = libraryState.playlists.find { it.id == args.playlistId }
                                                PlaylistDetailScreen(
                                                    playlist = playlist,
                                                    pickerSongs = pickerSongs,
                                                    pickerQuery = pickerQuery,
                                                    onPickerQueryChange = viewModel::setPickerQuery,
                                                    playbackState = playbackState,
                                                    bottomPadding = contentBottomPadding,
                                                    onBackClick = { navController.popBackStack() },
                                                    onAddSongs = { songsToAdd ->
                                                        songsToAdd.forEach { s ->
                                                            viewModel.addSongToPlaylist(args.playlistId, s)
                                                        }
                                                    },
                                                    onPlaySongs = { songs, idx, shuffle ->
                                                        viewModel.playSongs(songs, idx, shuffle)
                                                    },
                                                    onSongMoreClick = { song ->
                                                        trackMenuPlaylistId = args.playlistId
                                                        trackMenuTarget = song
                                                    }
                                                )
                                            }

                                            composable<AppRoute.FolderDetail> { entry ->
                                                val args = entry.toRoute<AppRoute.FolderDetail>()
                                                val initialFolder = remember(args.folderPath) {
                                                    libraryState.folders.find { it.path == args.folderPath }
                                                }
                                                val folder by remember(args.folderPath) {
                                                    viewModel.observeFolder(args.folderPath)
                                                }.collectAsStateWithLifecycle(initialValue = initialFolder)
                                                FolderDetailScreen(
                                                    folder = folder,
                                                    playbackState = playbackState,
                                                    bottomPadding = contentBottomPadding,
                                                    onBackClick = { navController.popBackStack() },
                                                    onPlaySongs = { songs, idx, shuffle ->
                                                        viewModel.playSongs(songs, idx, shuffle)
                                                    },
                                                    onSongMoreClick = { song ->
                                                        trackMenuPlaylistId = null
                                                        trackMenuTarget = song
                                                    }
                                                )
                                            }

                                            composable<AppRoute.Search> {
                                                SearchScreen(
                                                    query = searchQuery,
                                                    searchResults = searchResults,
                                                    playbackState = playbackState,
                                                    bottomPadding = contentBottomPadding,
                                                    onQueryChange = viewModel::setGlobalSearchQuery,
                                                    onBackClick = { navController.popBackStack() },
                                                    onOpenAlbum = { albumId -> navController.navigate(AppRoute.AlbumDetail(albumId)) },
                                                    onOpenArtist = { artistName -> navController.navigate(AppRoute.ArtistDetail(artistName)) },
                                                    onOpenFolder = { folderPath -> navController.navigate(AppRoute.FolderDetail(folderPath)) },
                                                    onPlaySongs = { songs, idx, shuffle ->
                                                        viewModel.playSongs(songs, idx, shuffle)
                                                    },
                                                    onSongMoreClick = { song ->
                                                        trackMenuPlaylistId = null
                                                        trackMenuTarget = song
                                                    }
                                                )
                                            }

                                            composable<AppRoute.Settings> {
                                                SettingsScreen(
                                                    settings = settings,
                                                    bottomPadding = contentBottomPadding,
                                                    onBackClick = { navController.popBackStack() },
                                                    onThemeModeChange = viewModel::setThemeMode,
                                                    onAccentPresetChange = viewModel::setAccentPreset,
                                                    onDynamicAlbumColorChange = viewModel::setDynamicAlbumColor,
                                                    onLanguageChange = viewModel::setAppLanguage,
                                                    onOpenEqualizer = { navController.navigate(AppRoute.Equalizer) },
                                                    onOpenSleepTimer = { showSleepTimerSheet = true },
                                                    onRescanLibrary = {
                                                        viewModel.scanLibrary(manual = true)
                                                        viewModel.showMessage(localizedContext.getString(R.string.msg_rescanning))
                                                    }
                                                )
                                            }

                                            composable<AppRoute.Equalizer> {
                                                EqualizerScreen(
                                                    eqState = equalizerState,
                                                    bottomPadding = contentBottomPadding,
                                                    onBackClick = { navController.popBackStack() },
                                                    onToggleEnabled = viewModel::setEqEnabled,
                                                    onSelectPreset = viewModel::selectEqPreset,
                                                    onBandLevelChange = viewModel::setEqBandLevel,
                                                    onBassBoostChange = viewModel::setBassBoost,
                                                    onVirtualizerChange = viewModel::setVirtualizer
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .widthIn(max = 560.dp)
                                                .windowInsetsPadding(WindowInsets.navigationBars)
                                                .padding(bottom = 8.dp)
                                        ) {
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = useNavRail && miniPlayerVisible,
                                                enter = if (reducedMotion) fadeIn(snap()) else slideInVertically { it / 2 } + fadeIn(PulseMotion.fastTween(false, 200)),
                                                exit = if (reducedMotion) fadeOut(snap()) else slideOutVertically { it / 2 } + fadeOut(PulseMotion.fastTween(false, 160))
                                            ) {
                                                MiniPlayer(
                                                    playbackState = playbackState,
                                                    positionMsFlow = viewModel.playbackPositionMs,
                                                    onExpandClick = { isNowPlayingOpen = true },
                                                    onPlayPauseClick = { viewModel.playbackController.togglePlayPause() },
                                                    onNextClick = { viewModel.playbackController.skipNext() },
                                                    sharedTransitionScope = this@SharedTransitionLayout,
                                                    animatedVisibilityScope = this
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Full-Screen Now Playing Overlay with Shared Elements
                        AnimatedVisibility(
                            visible = isNowPlayingOpen && playbackState.currentSong != null,
                            enter = if (reducedMotion) fadeIn(snap()) else slideInVertically(
                                animationSpec = tween(280, easing = PulseMotion.EmphasizedEasing)
                            ) { it / 3 } + fadeIn(tween(240)),
                            exit = if (reducedMotion) fadeOut(snap()) else slideOutVertically(
                                animationSpec = tween(240, easing = PulseMotion.EmphasizedEasing)
                            ) { it / 3 } + fadeOut(tween(200))
                        ) {
                            val activeSong = playbackState.currentSong
                            NowPlayingScreen(
                                playbackState = playbackState,
                                positionMsFlow = viewModel.playbackPositionMs,
                                spectrumFlow = viewModel.spectrum,
                                isFavorite = activeSong != null && activeSong.id in libraryState.favoriteIds,
                                lyrics = currentLyrics,
                                artworkPalette = artworkPalette,
                                onCollapse = { isNowPlayingOpen = false },
                                onPlayPause = { viewModel.playbackController.togglePlayPause() },
                                onNext = { viewModel.playbackController.skipNext() },
                                onPrevious = { viewModel.playbackController.skipPrevious() },
                                onSeekTo = { viewModel.playbackController.seekTo(it) },
                                onToggleShuffle = { viewModel.playbackController.toggleShuffle() },
                                onCycleRepeat = { viewModel.playbackController.cycleRepeatMode() },
                                onToggleFavorite = { activeSong?.let { viewModel.toggleFavorite(it.id) } },
                                onVolumeChange = { viewModel.playbackController.setVolume(it) },
                                onJumpToQueueIndex = { viewModel.playbackController.jumpToQueueIndex(it) },
                                onRemoveFromQueue = { viewModel.playbackController.removeFromQueue(it) },
                                onClearQueue = { viewModel.playbackController.clearQueueExceptCurrent() },
                                onSaveLyrics = viewModel::saveCustomLyrics,
                                onOpenEqualizer = {
                                    isNowPlayingOpen = false
                                    navController.navigate(AppRoute.Equalizer)
                                },
                                onOpenSleepTimer = { showSleepTimerSheet = true },
                                onAddToPlaylist = { addToPlaylistTarget = it },
                                onGoToAlbum = { albumId ->
                                    isNowPlayingOpen = false
                                    navController.navigate(AppRoute.AlbumDetail(albumId))
                                },
                                onGoToArtist = { artistName ->
                                    isNowPlayingOpen = false
                                    navController.navigate(AppRoute.ArtistDetail(artistName))
                                },
                                onShowDetails = { songDetailsTarget = it },
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = this
                            )
                        }
                    }
                }

                // Global Sheets & Dialogs
                trackMenuTarget?.let { song ->
                    val currentPlaylistId = trackMenuPlaylistId
                    TrackOptionsSheet(
                        song = song,
                        isFavorite = song.id in libraryState.favoriteIds,
                        onDismiss = {
                            trackMenuTarget = null
                            trackMenuPlaylistId = null
                        },
                        onPlayNext = { viewModel.playNext(song) },
                        onAddToQueue = { viewModel.addToQueue(song) },
                        onToggleFavorite = { viewModel.toggleFavorite(song.id) },
                        onAddToPlaylist = { addToPlaylistTarget = song },
                        onGoToAlbum = { navController.navigate(AppRoute.AlbumDetail(song.albumId)) },
                        onGoToArtist = { navController.navigate(AppRoute.ArtistDetail(song.artist)) },
                        onShowDetails = { songDetailsTarget = song },
                        extraRemoveFromPlaylistLabel = if (currentPlaylistId != null) {
                            stringResource(R.string.option_remove_from_playlist)
                        } else null,
                        onRemoveFromPlaylist = if (currentPlaylistId != null) {
                            { viewModel.removeSongFromPlaylist(currentPlaylistId, song.id) }
                        } else null
                    )
                }

                addToPlaylistTarget?.let { song ->
                    AddToPlaylistSheet(
                        playlists = libraryState.playlists,
                        song = song,
                        onDismiss = { addToPlaylistTarget = null },
                        onSelectPlaylist = { playlistId -> viewModel.addSongToPlaylist(playlistId, song) },
                        onCreateNewPlaylist = { name -> viewModel.createPlaylist(name, listOf(song)) }
                    )
                }

                songDetailsTarget?.let { song ->
                    SongDetailsDialog(
                        song = song,
                        onDismiss = { songDetailsTarget = null }
                    )
                }

                if (showSleepTimerSheet) {
                    SleepTimerSheet(
                        remainingMs = playbackState.sleepTimerRemainingMs,
                        endOfTrack = playbackState.sleepTimerEndOfTrack,
                        onSelectMinutes = { mins ->
                            viewModel.playbackController.startSleepTimer(mins)
                            viewModel.showMessage(localizedContext.getString(R.string.msg_sleep_timer_set, mins))
                        },
                        onSelectEndOfTrack = {
                            viewModel.playbackController.startSleepTimerEndOfTrack()
                            viewModel.showMessage(localizedContext.getString(R.string.msg_sleep_timer_track_end))
                        },
                        onCancelTimer = {
                            viewModel.playbackController.cancelSleepTimer()
                            viewModel.showMessage(localizedContext.getString(R.string.msg_sleep_timer_off))
                        },
                        onDismiss = { showSleepTimerSheet = false }
                    )
                }
            }
        }
    }
}

/**
 * Samsung One UI-inspired bottom navigation bar with a smooth Draw-phase sliding indicator pill.
 * Supports LTR and Arabic RTL seamlessly.
 */
@Composable
private fun PulseSlidingBottomBar(
    selectedIndex: Int,
    onTabClick: (Int) -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .padding(horizontal = 6.dp)
        ) {
            val slotWidth = maxWidth / TOP_TABS.size
            val pillWidth = (slotWidth - 12.dp).coerceAtLeast(44.dp)
            val targetOffset = slotWidth * selectedIndex + (slotWidth - pillWidth) / 2f
            val animatedOffset by animateDpAsState(
                targetValue = targetOffset,
                animationSpec = PulseMotion.quickSpring(reducedMotion),
                label = "bottom_nav_indicator_x"
            )

            // Sliding Indicator Pill (Draw-phase translationX -> zero relayouts)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 8.dp)
                    .graphicsLayer {
                        val px = with(density) { animatedOffset.toPx() }
                        translationX = if (isRtl) -px else px
                    }
                    .width(pillWidth)
                    .height(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TOP_TABS.forEachIndexed { idx, tab ->
                    val isSelected = idx == selectedIndex
                    val tabLabel = stringResource(tab.labelRes)
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected && !reducedMotion) 1.08f else 1f,
                        animationSpec = PulseMotion.bouncySpring(reducedMotion),
                        label = "nav_icon_scale_$idx"
                    )
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = PulseMotion.fastTween(reducedMotion, 180),
                        label = "nav_tint_$idx"
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = { onTabClick(idx) }
                            )
                            .semantics(mergeDescendants = true) {
                                selected = isSelected
                            }
                            .testTag(tab.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier.height(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tabLabel,
                                tint = tint,
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tabLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
