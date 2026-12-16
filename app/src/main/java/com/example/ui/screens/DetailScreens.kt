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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.MusicFolder
import com.example.data.model.PlaylistWithSongs
import com.example.data.model.Song
import com.example.playback.PlaybackUiState
import com.example.ui.components.ArtworkImage
import com.example.ui.components.EmptyLibraryView
import com.example.ui.components.SongRow
import com.example.ui.components.formatDuration
import com.example.ui.theme.AnimatedEntrance
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.PulseMotion
import com.example.ui.theme.pressScale

/**
 * Draw-phase parallax & soft fade on hero headers while scrolling (zero recompositions).
 */
private fun Modifier.heroParallax(
    listState: LazyListState,
    reducedMotion: Boolean
): Modifier = if (reducedMotion) this else this.graphicsLayer {
    if (listState.firstVisibleItemIndex == 0) {
        val scroll = listState.firstVisibleItemScrollOffset.toFloat()
        translationY = scroll * 0.28f
        val fade = (1f - scroll / 580f).coerceIn(0.45f, 1f)
        alpha = fade
        val s = (1f - scroll / 2600f).coerceIn(0.91f, 1f)
        scaleX = s
        scaleY = s
    } else {
        alpha = 0.45f
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AlbumDetailScreen(
    album: Album?,
    playbackState: PlaybackUiState,
    bottomPadding: Dp,
    onBackClick: () -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaySongs: (List<Song>, Int, Boolean?) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    if (album == null) {
        EmptyLibraryView(
            title = stringResource(R.string.album_not_found),
            subtitle = stringResource(R.string.album_not_found_sub)
        )
        return
    }

    val reducedMotion = LocalReducedMotion.current
    val listState = rememberLazyListState()
    val sharedArtModifier = if (sharedTransitionScope != null && animatedVisibilityScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedElement(
                state = rememberSharedContentState(key = "album_art_${album.id}"),
                animatedVisibilityScope = animatedVisibilityScope,
                boundsTransform = { _, _ -> PulseMotion.quickSpring(reducedMotion) }
            )
        }
    } else Modifier

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 20.dp)
    ) {
        item {
            DetailTopBar(title = stringResource(R.string.detail_album), onBackClick = onBackClick)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.heroParallax(listState, reducedMotion)) {
                    ArtworkImage(
                        songUri = album.firstSongUri,
                        albumArtUri = album.artUri,
                        contentDescription = album.name,
                        shape = RoundedCornerShape(26.dp),
                        modifier = sharedArtModifier.size(210.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = album.name,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = album.artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { onArtistClick(album.artist) }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.album_duration_summary, album.songCount, formatDuration(album.totalDurationMs)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))
                AnimatedEntrance(delayMillis = 50) {
                    PlayShuffleRow(
                        onPlayAll = { onPlaySongs(album.songs, 0, false) },
                        onShuffle = { onPlaySongs(album.songs, 0, true) }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
        itemsIndexed(album.songs, key = { _, song -> song.id }) { index, song ->
            SongRow(
                song = song,
                isCurrentSong = playbackState.currentSong?.id == song.id,
                isPlaying = playbackState.isPlaying,
                trackNumberPrefix = if (song.trackNumber > 0) song.trackNumber else index + 1,
                onClick = { onPlaySongs(album.songs, index, false) },
                onMoreClick = { onSongMoreClick(song) }
            )
        }
    }
}

@Composable
fun ArtistDetailScreen(
    artist: Artist?,
    playbackState: PlaybackUiState,
    bottomPadding: Dp,
    onBackClick: () -> Unit,
    onAlbumClick: (Long) -> Unit,
    onPlaySongs: (List<Song>, Int, Boolean?) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    if (artist == null) {
        EmptyLibraryView(
            title = stringResource(R.string.artist_not_found),
            subtitle = stringResource(R.string.artist_not_found_sub)
        )
        return
    }

    val reducedMotion = LocalReducedMotion.current
    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 20.dp)
    ) {
        item {
            DetailTopBar(title = stringResource(R.string.detail_artist), onBackClick = onBackClick)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.heroParallax(listState, reducedMotion)) {
                    ArtworkImage(
                        songUri = artist.firstSongUri,
                        albumArtUri = artist.artUri,
                        contentDescription = artist.name,
                        shape = CircleShape,
                        modifier = Modifier.size(164.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.artist_summary, artist.albumCount, artist.songCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                AnimatedEntrance(delayMillis = 50) {
                    PlayShuffleRow(
                        onPlayAll = { onPlaySongs(artist.songs, 0, false) },
                        onShuffle = { onPlaySongs(artist.songs, 0, true) }
                    )
                }
            }
        }

        if (artist.albums.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.albums_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(artist.albums, key = { it.id }) { album ->
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .pressScale(pressed = pressed, targetScale = 0.96f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = androidx.compose.material3.ripple()
                                ) { onAlbumClick(album.id) }
                                .padding(4.dp)
                        ) {
                            ArtworkImage(
                                songUri = album.firstSongUri,
                                albumArtUri = album.artUri,
                                contentDescription = album.name,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.size(124.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = album.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.tracks_count_label, album.songCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.tracks_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp)
            )
        }

        itemsIndexed(artist.songs, key = { _, song -> song.id }) { index, song ->
            SongRow(
                song = song,
                isCurrentSong = playbackState.currentSong?.id == song.id,
                isPlaying = playbackState.isPlaying,
                onClick = { onPlaySongs(artist.songs, index, false) },
                onMoreClick = { onSongMoreClick(song) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistWithSongs?,
    pickerSongs: List<Song>,
    pickerQuery: String,
    onPickerQueryChange: (String) -> Unit,
    playbackState: PlaybackUiState,
    bottomPadding: Dp,
    onBackClick: () -> Unit,
    onAddSongs: (List<Song>) -> Unit,
    onPlaySongs: (List<Song>, Int, Boolean?) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    if (playlist == null) {
        EmptyLibraryView(
            title = stringResource(R.string.playlist_not_found),
            subtitle = stringResource(R.string.playlist_not_found_sub)
        )
        return
    }

    val reducedMotion = LocalReducedMotion.current
    val listState = rememberLazyListState()
    var showAddSongsSheet by remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 20.dp)
    ) {
        item {
            DetailTopBar(title = stringResource(R.string.detail_playlist), onBackClick = onBackClick)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val first = playlist.songs.firstOrNull()
                Box(modifier = Modifier.heroParallax(listState, reducedMotion)) {
                    ArtworkImage(
                        songUri = first?.contentUri,
                        albumArtUri = first?.albumArtUri,
                        filePath = first?.filePath,
                        contentDescription = playlist.name,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.size(180.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.tracks_count_label, playlist.songs.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (playlist.songs.isNotEmpty()) {
                    AnimatedEntrance(delayMillis = 50) {
                        PlayShuffleRow(
                            onPlayAll = { onPlaySongs(playlist.songs, 0, false) },
                            onShuffle = { onPlaySongs(playlist.songs, 0, true) }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
                OutlinedButton(
                    onClick = { showAddSongsSheet = true },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("playlist_add_songs_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_add_songs_to_playlist))
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        if (playlist.songs.isEmpty()) {
            item {
                EmptyLibraryView(
                    title = stringResource(R.string.playlist_empty_title),
                    subtitle = stringResource(R.string.playlist_empty_sub)
                )
            }
        } else {
            itemsIndexed(playlist.songs, key = { _, song -> song.id }) { index, song ->
                SongRow(
                    song = song,
                    isCurrentSong = playbackState.currentSong?.id == song.id,
                    isPlaying = playbackState.isPlaying,
                    onClick = { onPlaySongs(playlist.songs, index, false) },
                    onMoreClick = { onSongMoreClick(song) }
                )
            }
        }
    }

    if (showAddSongsSheet) {
        val existingIds = remember(playlist.songs) { playlist.songs.map { it.id }.toSet() }
        val selectedSongs = remember { mutableStateListOf<Song>() }

        ModalBottomSheet(
            onDismissRequest = { showAddSongsSheet = false },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.select_tracks_title), style = MaterialTheme.typography.titleLarge)
                    Button(
                        onClick = {
                            onAddSongs(selectedSongs.toList())
                            showAddSongsSheet = false
                        },
                        enabled = selectedSongs.isNotEmpty()
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_add_count, selectedSongs.size))
                    }
                }
                OutlinedTextField(
                    value = pickerQuery,
                    onValueChange = onPickerQueryChange,
                    placeholder = { Text(stringResource(R.string.tracks_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (pickerQuery.isNotEmpty()) {
                            IconButton(onClick = { onPickerQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                )
                LazyColumn(modifier = Modifier.height(380.dp)) {
                    items(pickerSongs, key = { it.id }) { song ->
                        val inPlaylist = song.id in existingIds
                        val isChecked = inPlaylist || selectedSongs.any { it.id == song.id }
                        ListItem(
                            headlineContent = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingContent = {
                                ArtworkImage(
                                    songUri = song.contentUri,
                                    albumArtUri = song.albumArtUri,
                                    filePath = song.filePath,
                                    contentDescription = song.title,
                                    modifier = Modifier.size(44.dp)
                                )
                            },
                            trailingContent = {
                                Checkbox(
                                    checked = isChecked,
                                    enabled = !inPlaylist,
                                    onCheckedChange = { checked ->
                                        if (checked) selectedSongs.add(song) else selectedSongs.remove(song)
                                    }
                                )
                            },
                            modifier = Modifier.clickable(enabled = !inPlaylist) {
                                if (selectedSongs.any { it.id == song.id }) {
                                    selectedSongs.removeAll { it.id == song.id }
                                } else {
                                    selectedSongs.add(song)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FolderDetailScreen(
    folder: MusicFolder?,
    playbackState: PlaybackUiState,
    bottomPadding: Dp,
    onBackClick: () -> Unit,
    onPlaySongs: (List<Song>, Int, Boolean?) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    if (folder == null) {
        EmptyLibraryView(
            title = stringResource(R.string.folder_not_found),
            subtitle = stringResource(R.string.folder_not_found_sub)
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding + 20.dp)
    ) {
        item {
            DetailTopBar(title = stringResource(R.string.detail_folder), onBackClick = onBackClick)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(folder.name, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = stringResource(R.string.folder_summary, folder.songCount, folder.path),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                PlayShuffleRow(
                    onPlayAll = { onPlaySongs(folder.songs, 0, false) },
                    onShuffle = { onPlaySongs(folder.songs, 0, true) }
                )
            }
        }

        itemsIndexed(folder.songs, key = { _, song -> song.id }) { index, song ->
            SongRow(
                song = song,
                isCurrentSong = playbackState.currentSong?.id == song.id,
                isPlaying = playbackState.isPlaying,
                onClick = { onPlaySongs(folder.songs, index, false) },
                onMoreClick = { onSongMoreClick(song) }
            )
        }
    }
}

@Composable
private fun DetailTopBar(title: String, onBackClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("detail_back_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun PlayShuffleRow(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit
) {
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val shuffleInteraction = remember { MutableInteractionSource() }
    val shufflePressed by shuffleInteraction.collectIsPressedAsState()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onPlayAll,
            interactionSource = playInteraction,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .pressScale(pressed = playPressed, targetScale = 0.96f)
                .testTag("detail_play_all")
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_play_all))
        }
        FilledTonalButton(
            onClick = onShuffle,
            interactionSource = shuffleInteraction,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .pressScale(pressed = shufflePressed, targetScale = 0.96f)
                .testTag("detail_shuffle_all")
        ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.action_shuffle))
        }
    }
}
