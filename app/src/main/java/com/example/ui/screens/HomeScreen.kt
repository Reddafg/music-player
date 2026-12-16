package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Album
import com.example.data.model.Song
import com.example.playback.PlaybackUiState
import com.example.ui.components.ArtworkImage
import com.example.ui.components.EmptyLibraryView
import com.example.ui.components.PermissionRequestView
import com.example.ui.components.SectionHeader
import com.example.ui.components.SongRow
import com.example.ui.components.formatDuration
import com.example.ui.theme.AnimatedEntrance
import com.example.ui.theme.HomeLoadingSkeleton
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.PulseMotion
import com.example.ui.theme.pressScale
import com.example.ui.viewmodel.LibraryUiState

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
    libraryState: LibraryUiState,
    playbackState: PlaybackUiState,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onRequestPermission: () -> Unit,
    onRescanClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onEqualizerClick: () -> Unit,
    onFoldersClick: () -> Unit,
    onSleepTimerClick: () -> Unit,
    onNavigateToTracks: () -> Unit,
    onNavigateToAlbums: () -> Unit,
    onNavigateToPlaylists: () -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onPlayAlbum: (Long) -> Unit,
    onShuffleAll: () -> Unit,
    onPlaySongs: (List<Song>, Int, Boolean?) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 16.dp)
    ) {
        // Samsung One UI Inspired Top Header
        item {
            AnimatedEntrance(delayMillis = 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 10.dp, top = 16.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.home_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.testTag("home_title")
                        )
                        if (libraryState.hasAudioPermission && libraryState.totalSongCount > 0) {
                            Text(
                                text = stringResource(
                                    R.string.home_summary,
                                    libraryState.totalSongCount,
                                    libraryState.albums.size
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onSearchClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.cd_search_music)
                            )
                        }
                        IconButton(
                            onClick = onEqualizerClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_equalizer_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = stringResource(R.string.cd_equalizer)
                            )
                        }
                        IconButton(
                            onClick = onSettingsClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("home_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.cd_settings)
                            )
                        }
                    }
                }
            }
        }

        if (!libraryState.hasAudioPermission) {
            item {
                PermissionRequestView(onRequestPermission = onRequestPermission)
            }
            return@LazyColumn
        }

        if (libraryState.isScanning && libraryState.totalSongCount == 0) {
            item {
                HomeLoadingSkeleton(modifier = Modifier.padding(top = 8.dp))
            }
            return@LazyColumn
        }

        if (libraryState.totalSongCount == 0) {
            item {
                EmptyLibraryView(
                    title = stringResource(R.string.empty_library_title),
                    subtitle = stringResource(R.string.empty_library_subtitle),
                    actionLabel = stringResource(R.string.action_rescan_library),
                    onAction = onRescanClick
                )
            }
            return@LazyColumn
        }

        // Quick Actions Carousel
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.Shuffle,
                        label = stringResource(R.string.action_shuffle_all),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = onShuffleAll,
                        testTag = "home_shuffle_all"
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.FolderOpen,
                        label = stringResource(R.string.folders_chip, libraryState.folders.size),
                        onClick = onFoldersClick,
                        testTag = "home_folders_chip"
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.Favorite,
                        label = stringResource(R.string.favorites_chip, libraryState.favoriteSongs.size),
                        onClick = onNavigateToPlaylists,
                        testTag = "home_favorites_chip"
                    )
                }
                item {
                    val sleepLabel = when {
                        playbackState.sleepTimerRemainingMs != null ->
                            stringResource(R.string.sleep_timer_active, formatDuration(playbackState.sleepTimerRemainingMs))
                        playbackState.sleepTimerEndOfTrack -> stringResource(R.string.sleep_timer_track_end_chip)
                        else -> stringResource(R.string.sleep_timer_chip)
                    }
                    QuickActionPill(
                        icon = Icons.Rounded.Bedtime,
                        label = sleepLabel,
                        onClick = onSleepTimerClick,
                        testTag = "home_sleep_timer_chip"
                    )
                }
                item {
                    QuickActionPill(
                        icon = Icons.Rounded.Refresh,
                        label = stringResource(R.string.action_rescan),
                        onClick = onRescanClick,
                        testTag = "home_rescan_chip"
                    )
                }
            }
        }

        // Recently Played Section
        if (libraryState.recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(
                    title = stringResource(R.string.section_recently_played),
                    subtitle = stringResource(R.string.section_recently_played_sub),
                    onActionClick = { onPlaySongs(libraryState.recentlyPlayed, 0, false) },
                    actionLabel = stringResource(R.string.action_play_all)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(
                        items = libraryState.recentlyPlayed.take(15),
                        key = { _, song -> "recent_${song.id}" }
                    ) { index, song ->
                        LargeTrackTile(
                            song = song,
                            isCurrent = playbackState.currentSong?.id == song.id,
                            onClick = { onPlaySongs(libraryState.recentlyPlayed, index, false) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        // Recommended Albums Section
        if (libraryState.recommendedAlbums.isNotEmpty()) {
            item {
                SectionHeader(
                    title = stringResource(R.string.section_recommended_albums),
                    subtitle = stringResource(R.string.section_recommended_albums_sub),
                    onActionClick = onNavigateToAlbums
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(
                        items = libraryState.recommendedAlbums,
                        key = { "rec_album_${it.id}" }
                    ) { album ->
                        LargeAlbumTile(
                            album = album,
                            onClick = { onOpenAlbum(album.id) },
                            onPlayClick = { onPlayAlbum(album.id) },
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        // Favorite Songs Section
        if (libraryState.favoriteSongs.isNotEmpty()) {
            item {
                SectionHeader(
                    title = stringResource(R.string.section_favorite_songs),
                    subtitle = stringResource(R.string.section_favorite_songs_sub, libraryState.favoriteSongs.size),
                    onActionClick = { onPlaySongs(libraryState.favoriteSongs, 0, false) },
                    actionLabel = stringResource(R.string.action_play_all)
                )
            }
            itemsIndexed(
                items = libraryState.favoriteSongs.take(5),
                key = { _, song -> "fav_${song.id}" }
            ) { index, song ->
                SongRow(
                    song = song,
                    isCurrentSong = playbackState.currentSong?.id == song.id,
                    isPlaying = playbackState.isPlaying,
                    onClick = { onPlaySongs(libraryState.favoriteSongs, index, false) },
                    onMoreClick = { onSongMoreClick(song) }
                )
            }
        }

        // Recently Added Songs Section
        if (libraryState.recentlyAdded.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SectionHeader(
                    title = stringResource(R.string.section_recently_added),
                    subtitle = stringResource(R.string.section_recently_added_sub),
                    onActionClick = onNavigateToTracks
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(
                        items = libraryState.recentlyAdded.take(15),
                        key = { _, song -> "added_${song.id}" }
                    ) { index, song ->
                        LargeTrackTile(
                            song = song,
                            isCurrent = playbackState.currentSong?.id == song.id,
                            onClick = { onPlaySongs(libraryState.recentlyAdded, index, false) }
                        )
                    }
                }
            }
        }

        // Most Played Section
        if (libraryState.mostPlayed.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(12.dp))
                SectionHeader(
                    title = stringResource(R.string.section_most_played),
                    subtitle = stringResource(R.string.section_most_played_sub),
                    onActionClick = { onPlaySongs(libraryState.mostPlayed, 0, false) },
                    actionLabel = stringResource(R.string.action_play_all)
                )
            }
            itemsIndexed(
                items = libraryState.mostPlayed.take(5),
                key = { _, song -> "most_${song.id}" }
            ) { index, song ->
                SongRow(
                    song = song,
                    isCurrentSong = playbackState.currentSong?.id == song.id,
                    isPlaying = playbackState.isPlaying,
                    onClick = { onPlaySongs(libraryState.mostPlayed, index, false) },
                    onMoreClick = { onSongMoreClick(song) }
                )
            }
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier
            .height(44.dp)
            .pressScale(pressed = pressed, targetScale = 0.95f)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun LargeTrackTile(
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Column(
        modifier = Modifier
            .width(146.dp)
            .pressScale(pressed = pressed, targetScale = 0.96f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple()
            ) { onClick() }
            .padding(4.dp)
    ) {
        Box(modifier = Modifier.size(138.dp)) {
            ArtworkImage(
                songUri = song.contentUri,
                albumArtUri = song.albumArtUri,
                filePath = song.filePath,
                contentDescription = song.title,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrent) MaterialTheme.colorScheme.primary
                        else Color.Black.copy(alpha = 0.6f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = song.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = song.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun LargeAlbumTile(
    album: Album,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val sharedArtModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                state = rememberSharedContentState(key = "album_art_${album.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> PulseMotion.quickSpring(reducedMotion) }
            )
        }
    } else Modifier

    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier
            .width(168.dp)
            .pressScale(pressed = pressed, targetScale = 0.96f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                ArtworkImage(
                    songUri = album.firstSongUri,
                    albumArtUri = album.artUri,
                    contentDescription = album.name,
                    shape = RoundedCornerShape(18.dp),
                    modifier = sharedArtModifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                            )
                        )
                )
                Surface(
                    onClick = onPlayClick,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.album_tracks_subtitle, album.artist, album.songCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
