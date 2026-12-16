package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Song
import com.example.data.model.SortOrder
import com.example.playback.PlaybackUiState
import com.example.ui.components.EmptyLibraryView
import com.example.ui.components.PermissionRequestView
import com.example.ui.components.SongRow
import com.example.ui.theme.pressScale
import com.example.ui.viewmodel.LibraryUiState
import com.example.ui.viewmodel.TracksPagingUiState
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun TracksScreen(
    libraryState: LibraryUiState,
    tracksState: TracksPagingUiState,
    tracksQuery: String,
    playbackState: PlaybackUiState,
    bottomPadding: Dp,
    onRequestPermission: () -> Unit,
    onRescanClick: () -> Unit,
    onFilterQueryChange: (String) -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onLoadMore: () -> Unit,
    onPlayTrackAt: (Song, Int) -> Unit,
    onPlayAll: (Boolean) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Trigger incremental Room page fetch ahead of scroll end for seamless 10,000+ track scrolling
    LaunchedEffect(listState, tracksState.items.size, tracksState.hasMore) {
        if (!tracksState.hasMore) return@LaunchedEffect
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && lastVisible >= total - 25
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd) {
                    onLoadMore()
                }
            }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = stringResource(R.string.tracks_title),
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.testTag("tracks_title")
                )
                Text(
                    text = stringResource(R.string.songs_count, tracksState.totalCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                FilterChip(
                    selected = false,
                    onClick = { sortMenuExpanded = true },
                    label = { Text(libraryState.sortOrder.localizedLabel()) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = stringResource(R.string.cd_sort_tracks)
                        )
                    },
                    modifier = Modifier.testTag("tracks_sort_button")
                )
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    SortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(order.localizedLabel()) },
                            onClick = {
                                onSortOrderChange(order)
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        if (!libraryState.hasAudioPermission) {
            PermissionRequestView(onRequestPermission = onRequestPermission)
            return
        }

        if (libraryState.totalSongCount == 0 && !libraryState.isScanning) {
            EmptyLibraryView(
                title = stringResource(R.string.empty_tracks_title),
                subtitle = stringResource(R.string.empty_tracks_subtitle),
                actionLabel = stringResource(R.string.action_rescan),
                onAction = onRescanClick
            )
            return
        }

        OutlinedTextField(
            value = tracksQuery,
            onValueChange = onFilterQueryChange,
            placeholder = { Text(stringResource(R.string.tracks_search_placeholder)) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (tracksQuery.isNotEmpty()) {
                    IconButton(onClick = { onFilterQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .testTag("tracks_search_input")
        )

        val playInteraction = remember { MutableInteractionSource() }
        val playPressed by playInteraction.collectIsPressedAsState()
        val shuffleInteraction = remember { MutableInteractionSource() }
        val shufflePressed by shuffleInteraction.collectIsPressedAsState()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { onPlayAll(false) },
                enabled = tracksState.totalCount > 0,
                interactionSource = playInteraction,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .pressScale(pressed = playPressed, targetScale = 0.96f)
                    .testTag("tracks_play_all")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_play_all))
            }
            FilledTonalButton(
                onClick = { onPlayAll(true) },
                enabled = tracksState.totalCount > 0,
                interactionSource = shuffleInteraction,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .pressScale(pressed = shufflePressed, targetScale = 0.96f)
                    .testTag("tracks_shuffle_all")
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_shuffle))
            }
        }

        if (tracksState.items.isEmpty() && !tracksState.isInitialLoading && !libraryState.isScanning) {
            EmptyLibraryView(
                title = stringResource(R.string.no_matching_tracks_title),
                subtitle = stringResource(R.string.no_matching_tracks_subtitle)
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomPadding + 16.dp)
            ) {
                itemsIndexed(
                    items = tracksState.items,
                    key = { _, song -> song.id }
                ) { index, song ->
                    SongRow(
                        song = song,
                        isCurrentSong = playbackState.currentSong?.id == song.id,
                        isPlaying = playbackState.isPlaying,
                        onClick = { onPlayTrackAt(song, index) },
                        onMoreClick = { onSongMoreClick(song) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SortOrder.localizedLabel(): String = when (this) {
    SortOrder.TITLE_ASC -> stringResource(R.string.sort_title_asc)
    SortOrder.ARTIST_ASC -> stringResource(R.string.sort_artist_asc)
    SortOrder.ALBUM_ASC -> stringResource(R.string.sort_album_asc)
    SortOrder.DATE_ADDED_DESC -> stringResource(R.string.sort_date_added_desc)
    SortOrder.DURATION_DESC -> stringResource(R.string.sort_duration_desc)
}
