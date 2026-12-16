package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.R
import com.example.data.local.UserSettings
import com.example.data.model.AccentPreset
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.LyricsData
import com.example.data.model.MusicFolder
import com.example.data.model.PlaylistWithSongs
import com.example.data.model.Song
import com.example.data.model.SortOrder
import com.example.data.model.ThemeMode
import com.example.data.repository.SearchResults
import com.example.playback.EqualizerUiState
import com.example.playback.PlaybackUiState
import com.example.ui.theme.ArtworkPalette
import com.example.ui.theme.PaletteExtractor
import com.example.util.AppLanguage
import com.example.util.LocaleHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Immutable
data class LibraryUiState(
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val totalSongCount: Int = 0,
    val recommendedAlbums: List<Album> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val folders: List<MusicFolder> = emptyList(),
    val playlists: List<PlaylistWithSongs> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val favoriteSongs: List<Song> = emptyList(),
    val recentlyPlayed: List<Song> = emptyList(),
    val mostPlayed: List<Song> = emptyList(),
    val recentlyAdded: List<Song> = emptyList(),
    val sortOrder: SortOrder = SortOrder.TITLE_ASC
)

@Immutable
data class TracksPagingUiState(
    val query: String = "",
    val sortOrder: SortOrder = SortOrder.TITLE_ASC,
    val totalCount: Int = 0,
    val items: List<Song> = emptyList(),
    val isInitialLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MusicViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {

    private val repository = container.repository
    val playbackController = container.playbackController
    val equalizerController = container.equalizerController

    private val _hasPermission = MutableStateFlow(checkAudioPermission(application))

    private val _tracksQuery = MutableStateFlow("")
    val tracksQuery: StateFlow<String> = _tracksQuery.asStateFlow()

    private val _tracksState = MutableStateFlow(TracksPagingUiState())
    val tracksState: StateFlow<TracksPagingUiState> = _tracksState.asStateFlow()
    private val tracksPageMutex = Mutex()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _pickerQuery = MutableStateFlow("")
    val pickerQuery: StateFlow<String> = _pickerQuery.asStateFlow()

    private val _currentLyrics = MutableStateFlow<LyricsData?>(null)
    val currentLyrics: StateFlow<LyricsData?> = _currentLyrics.asStateFlow()

    private val _artworkPalette = MutableStateFlow<ArtworkPalette?>(null)
    val artworkPalette: StateFlow<ArtworkPalette?> = _artworkPalette.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val settings: StateFlow<UserSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    val playbackState: StateFlow<PlaybackUiState> = playbackController.uiState
    val playbackPositionMs: StateFlow<Long> = playbackController.positionMs
    val spectrum: StateFlow<List<Float>> = playbackController.spectrumFlow
    val equalizerState: StateFlow<EqualizerUiState> = equalizerController.state

    private val baseListsFlow = combine(
        repository.songCount,
        repository.recommendedAlbums,
        repository.albums,
        repository.artists,
        repository.folders
    ) { count, recommended, albums, artists, folders ->
        LibraryAggregates(count, recommended, albums, artists, folders)
    }

    private val curatedFlow = combine(
        repository.favoriteSongIds,
        repository.favoriteSongs,
        repository.recentlyPlayedSongs,
        repository.mostPlayedSongs,
        repository.recentlyAddedSongs
    ) { favIds, favSongs, recentPlayed, mostPlayed, recentAdded ->
        LibraryCurated(favIds, favSongs, recentPlayed, mostPlayed, recentAdded)
    }

    val libraryState: StateFlow<LibraryUiState> = combine(
        _hasPermission,
        repository.isScanning,
        baseListsFlow,
        curatedFlow,
        combine(repository.playlists, settings.map { it.sortOrder }.distinctUntilChanged()) { playlists, sortOrder ->
            playlists to sortOrder
        }
    ) { hasPerm, scanning, base, curated, (playlists, sortOrder) ->
        LibraryUiState(
            hasAudioPermission = hasPerm,
            isScanning = scanning,
            totalSongCount = base.songCount,
            recommendedAlbums = base.recommendedAlbums,
            albums = base.albums,
            artists = base.artists,
            folders = base.folders,
            playlists = playlists,
            favoriteIds = curated.favIds,
            favoriteSongs = curated.favSongs,
            recentlyPlayed = curated.recentPlayed,
            mostPlayed = curated.mostPlayed,
            recentlyAdded = curated.recentAdded,
            sortOrder = sortOrder
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LibraryUiState(hasAudioPermission = _hasPermission.value)
    )

    val searchResults: StateFlow<SearchResults> = combine(
        _searchQuery
            .debounce { q -> if (q.isBlank()) 0L else SEARCH_DEBOUNCE_MS }
            .distinctUntilChanged(),
        repository.libraryRevision
    ) { query, _ -> query }
        .map { q -> repository.searchLibrary(q) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SearchResults()
        )

    val pickerSongs: StateFlow<List<Song>> = combine(
        _pickerQuery
            .debounce { q -> if (q.isBlank()) 0L else SEARCH_DEBOUNCE_MS }
            .distinctUntilChanged(),
        repository.libraryRevision
    ) { query, _ -> query }
        .map { q ->
            repository.getTracksPage(
                query = q,
                sortOrder = SortOrder.TITLE_ASC,
                limit = TRACKS_PAGE_SIZE,
                offset = 0
            ).songs
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        playbackController.connect()

        // Deferred background incremental scan so Room cached UI paints first (< 150ms)
        if (_hasPermission.value) {
            viewModelScope.launch {
                delay(150L)
                repository.refreshLibrary(clearArtworkNegativeCache = false)
            }
        }

        // Restore previous playback session automatically once cached songs exist
        viewModelScope.launch {
            repository.songCount
                .distinctUntilChanged()
                .collect { count ->
                    if (count > 0) {
                        playbackController.restoreLastSessionIfIdle()
                    }
                }
        }

        // Paged Tracks loader reacting to debounced query, sort order, and library revisions
        viewModelScope.launch {
            combine(
                _tracksQuery
                    .debounce { q -> if (q.isBlank()) 0L else SEARCH_DEBOUNCE_MS }
                    .distinctUntilChanged(),
                settings.map { it.sortOrder }.distinctUntilChanged(),
                repository.libraryRevision
            ) { query, sortOrder, _ -> query to sortOrder }
                .collect { (query, sortOrder) ->
                    loadFirstTracksPage(query, sortOrder)
                }
        }

        // Watch MediaStore audio changes when permission is granted (incremental sync)
        viewModelScope.launch {
            repository.observeMediaChanges()
                .debounce(1000L)
                .collect {
                    if (_hasPermission.value) {
                        repository.refreshLibrary(clearArtworkNegativeCache = false)
                    }
                }
        }

        // Extract palette & load lyrics when active song or language changes
        viewModelScope.launch {
            combine(
                playbackController.uiState.map { it.currentSong }.distinctUntilChanged(),
                settings.map { it.accentPreset }.distinctUntilChanged(),
                settings.map { it.appLanguage }.distinctUntilChanged()
            ) { song, accent, lang -> Triple(song, accent, lang) }
                .collect { (song, accent, lang) ->
                    _artworkPalette.value = PaletteExtractor.extract(
                        getApplication(),
                        song,
                        accent.primary
                    )
                    val savedLabel = LocaleHelper.applyLocaleToContext(getApplication(), lang)
                        .getString(R.string.lyrics_source_saved)
                    _currentLyrics.value = if (song != null) repository.getLyrics(song, savedLabel) else null
                }
        }
    }

    private suspend fun loadFirstTracksPage(query: String, sortOrder: SortOrder) {
        tracksPageMutex.withLock {
            _tracksState.update {
                it.copy(
                    query = query,
                    sortOrder = sortOrder,
                    isInitialLoading = it.items.isEmpty()
                )
            }
            val result = repository.getTracksPage(
                query = query,
                sortOrder = sortOrder,
                limit = TRACKS_PAGE_SIZE,
                offset = 0
            )
            _tracksState.value = TracksPagingUiState(
                query = query,
                sortOrder = sortOrder,
                totalCount = result.totalCount,
                items = result.songs,
                isInitialLoading = false,
                isLoadingMore = false,
                hasMore = result.songs.size < result.totalCount
            )
        }
    }

    fun loadMoreTracks() {
        val current = _tracksState.value
        if (current.isLoadingMore || !current.hasMore) return
        viewModelScope.launch {
            tracksPageMutex.withLock {
                val latest = _tracksState.value
                if (latest.isLoadingMore || !latest.hasMore) return@withLock
                _tracksState.value = latest.copy(isLoadingMore = true)
                val offset = latest.items.size
                val nextPage = repository.getTracksPage(
                    query = latest.query,
                    sortOrder = latest.sortOrder,
                    limit = TRACKS_PAGE_SIZE,
                    offset = offset,
                    knownTotal = latest.totalCount
                )
                val combined = ArrayList<Song>(latest.items.size + nextPage.songs.size).apply {
                    addAll(latest.items)
                    addAll(nextPage.songs)
                }
                _tracksState.value = latest.copy(
                    totalCount = nextPage.totalCount,
                    items = combined,
                    isLoadingMore = false,
                    hasMore = combined.size < nextPage.totalCount && nextPage.songs.isNotEmpty()
                )
            }
        }
    }

    fun observeAlbum(albumId: Long): Flow<Album?> = repository.observeAlbumDetail(albumId)

    fun observeArtist(artistName: String): Flow<Artist?> = repository.observeArtistDetail(artistName)

    fun observeFolder(folderPath: String): Flow<MusicFolder?> = repository.observeFolderDetail(folderPath)

    fun onPermissionResult(granted: Boolean) {
        val current = granted || checkAudioPermission(getApplication())
        _hasPermission.value = current
        if (current) {
            scanLibrary(manual = false)
        }
    }

    fun refreshPermissionCheck() {
        val granted = checkAudioPermission(getApplication())
        if (granted && !_hasPermission.value) {
            _hasPermission.value = true
            scanLibrary(manual = false)
        } else {
            _hasPermission.value = granted
        }
    }

    fun scanLibrary(manual: Boolean = true) {
        viewModelScope.launch {
            repository.refreshLibrary(clearArtworkNegativeCache = manual)
        }
    }

    fun setTracksFilterQuery(query: String) {
        _tracksQuery.value = query
    }

    fun setGlobalSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setPickerQuery(query: String) {
        _pickerQuery.value = query
    }

    fun setSortOrder(order: SortOrder) {
        viewModelScope.launch { repository.saveSortOrder(order) }
    }

    fun toggleFavorite(songId: Long) {
        viewModelScope.launch {
            val nowFav = repository.toggleFavorite(songId)
            showMessage(
                str(if (nowFav) R.string.msg_added_favorites else R.string.msg_removed_favorites)
            )
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean? = null) {
        playbackController.playSongs(songs, startIndex, shuffle)
    }

    fun playTracksPageSong(clickedSong: Song, clickedIndex: Int) {
        viewModelScope.launch {
            val query = _tracksQuery.value
            val sortOrder = settings.value.sortOrder
            val allMatching = repository.getAllTracksSorted(query, sortOrder)
            if (allMatching.isEmpty()) return@launch
            val resolvedIndex = if (allMatching.getOrNull(clickedIndex)?.id == clickedSong.id) {
                clickedIndex
            } else {
                allMatching.indexOfFirst { it.id == clickedSong.id }.coerceAtLeast(0)
            }
            playbackController.playSongs(allMatching, resolvedIndex, false)
        }
    }

    fun playAllTracks(shuffle: Boolean) {
        viewModelScope.launch {
            val allMatching = repository.getAllTracksSorted(
                query = _tracksQuery.value,
                sortOrder = settings.value.sortOrder
            )
            if (allMatching.isNotEmpty()) {
                playbackController.playSongs(allMatching, 0, shuffle)
            }
        }
    }

    fun shuffleAllLibrary() {
        viewModelScope.launch {
            val all = repository.getAllTracksSorted("", SortOrder.TITLE_ASC)
            if (all.isNotEmpty()) {
                playbackController.playSongs(all, 0, true)
            }
        }
    }

    fun playAlbum(albumId: Long) {
        viewModelScope.launch {
            val songs = repository.getSongsForAlbum(albumId)
            if (songs.isNotEmpty()) {
                playbackController.playSongs(songs, 0, false)
            }
        }
    }

    fun playFolder(folderPath: String) {
        viewModelScope.launch {
            val songs = repository.getSongsForFolder(folderPath)
            if (songs.isNotEmpty()) {
                playbackController.playSongs(songs, 0, false)
            }
        }
    }

    fun playNext(song: Song) {
        playbackController.playNext(song)
        showMessage(str(R.string.msg_playing_next, song.title))
    }

    fun addToQueue(song: Song) {
        playbackController.addToQueue(song)
        showMessage(str(R.string.msg_added_to_queue, song.title))
    }

    fun createPlaylist(name: String, initialSongs: List<Song> = emptyList()) {
        viewModelScope.launch {
            val id = repository.createPlaylist(name, initialSongs.map { it.id })
            if (id > 0) showMessage(str(R.string.msg_playlist_created, name))
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newName)
            showMessage(str(R.string.msg_playlist_renamed))
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            showMessage(str(R.string.msg_playlist_deleted))
        }
    }

    fun addSongToPlaylist(playlistId: Long, song: Song) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, song.id)
            showMessage(str(R.string.msg_added_to_playlist, song.title))
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
            showMessage(str(R.string.msg_removed_from_playlist))
        }
    }

    fun saveCustomLyrics(song: Song, rawLyrics: String) {
        viewModelScope.launch {
            repository.saveCustomLyrics(song.id, rawLyrics)
            _currentLyrics.value = repository.getLyrics(song, str(R.string.lyrics_source_saved))
            showMessage(
                str(if (rawLyrics.isBlank()) R.string.msg_cleared_lyrics else R.string.msg_saved_lyrics)
            )
        }
    }

    // Settings
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.saveThemeMode(mode) }
    }

    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch { repository.saveAccentPreset(preset) }
    }

    fun setDynamicAlbumColor(enabled: Boolean) {
        viewModelScope.launch { repository.saveDynamicAlbumColor(enabled) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            repository.saveAppLanguage(language)
            playbackController.refreshFallbackLabels()
            val localized = LocaleHelper.applyLocaleToContext(getApplication(), language)
            showMessage(localized.getString(R.string.msg_language_updated, language.nativeName))
            if (_hasPermission.value) {
                repository.refreshLibrary(clearArtworkNegativeCache = false)
            }
        }
    }

    private fun str(resId: Int, vararg args: Any): String {
        val localized = LocaleHelper.applyLocaleToContext(getApplication(), settings.value.appLanguage)
        return if (args.isEmpty()) localized.getString(resId) else localized.getString(resId, *args)
    }

    // Equalizer
    fun setEqEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val s = settings.value
            val levels = if (s.eqBandLevels.isEmpty()) {
                equalizerState.value.bands.map { it.levelMb }
            } else s.eqBandLevels
            repository.saveEqualizerSettings(
                enabled = enabled,
                presetName = s.eqPresetName,
                bandLevels = levels,
                bassBoost = s.bassBoostStrength,
                virtualizer = s.virtualizerStrength
            )
        }
    }

    fun selectEqPreset(presetName: String) {
        viewModelScope.launch {
            val s = settings.value
            val levels = equalizerController.getPresetBandLevels(presetName)
            repository.saveEqualizerSettings(
                enabled = true,
                presetName = presetName,
                bandLevels = levels,
                bassBoost = s.bassBoostStrength,
                virtualizer = s.virtualizerStrength
            )
        }
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        viewModelScope.launch {
            val s = settings.value
            val currentLevels = (if (s.eqBandLevels.size == equalizerState.value.bands.size) {
                s.eqBandLevels
            } else {
                equalizerState.value.bands.map { it.levelMb }
            }).toMutableList()
            if (bandIndex in currentLevels.indices) {
                currentLevels[bandIndex] = levelMb
            }
            repository.saveEqualizerSettings(
                enabled = true,
                presetName = "Custom",
                bandLevels = currentLevels,
                bassBoost = s.bassBoostStrength,
                virtualizer = s.virtualizerStrength
            )
        }
    }

    fun setBassBoost(strength: Int) {
        viewModelScope.launch {
            val s = settings.value
            repository.saveEqualizerSettings(
                enabled = true,
                presetName = s.eqPresetName,
                bandLevels = s.eqBandLevels,
                bassBoost = strength,
                virtualizer = s.virtualizerStrength
            )
        }
    }

    fun setVirtualizer(strength: Int) {
        viewModelScope.launch {
            val s = settings.value
            repository.saveEqualizerSettings(
                enabled = true,
                presetName = s.eqPresetName,
                bandLevels = s.eqBandLevels,
                bassBoost = s.bassBoostStrength,
                virtualizer = strength
            )
        }
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearMessage() {
        _snackbarMessage.value = null
    }

    private data class LibraryAggregates(
        val songCount: Int,
        val recommendedAlbums: List<Album>,
        val albums: List<Album>,
        val artists: List<Artist>,
        val folders: List<MusicFolder>
    )

    private data class LibraryCurated(
        val favIds: Set<Long>,
        val favSongs: List<Song>,
        val recentPlayed: List<Song>,
        val mostPlayed: List<Song>,
        val recentAdded: List<Song>
    )

    companion object {
        private const val TRACKS_PAGE_SIZE = 120
        private const val SEARCH_DEBOUNCE_MS = 120L

        fun requiredAudioPermission(): String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                android.Manifest.permission.READ_MEDIA_AUDIO
            } else {
                android.Manifest.permission.READ_EXTERNAL_STORAGE
            }

        fun checkAudioPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                requiredAudioPermission()
            ) == PackageManager.PERMISSION_GRANTED
        }

        fun factory(application: Application, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MusicViewModel(application, container) as T
                }
            }
    }
}
