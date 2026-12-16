package com.example.data.repository

import android.util.LruCache
import androidx.compose.runtime.Immutable
import com.example.data.local.CustomLyricsEntity
import com.example.data.local.FavoriteSongEntity
import com.example.data.local.IncrementalLibraryDiff
import com.example.data.local.MediaStoreAudioScanner
import com.example.data.local.MusicDao
import com.example.data.local.PlaybackSnapshot
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSongCrossRef
import com.example.data.local.SongArtFetcher
import com.example.data.local.UserPreferencesDataStore
import com.example.data.local.UserSettings
import com.example.data.model.AccentPreset
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.LyricsData
import com.example.data.model.MusicFolder
import com.example.data.model.PlaylistWithSongs
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.data.model.SortOrder
import com.example.data.model.ThemeMode
import com.example.util.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Immutable
data class SearchResults(
    val query: String = "",
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val folders: List<MusicFolder> = emptyList(),
    val songs: List<Song> = emptyList()
) {
    val isEmpty: Boolean
        get() = artists.isEmpty() && albums.isEmpty() && folders.isEmpty() && songs.isEmpty()
}

@Immutable
data class TracksPageResult(
    val totalCount: Int,
    val songs: List<Song>
)

class MusicRepository(
    private val scanner: MediaStoreAudioScanner,
    private val dao: MusicDao,
    private val prefs: UserPreferencesDataStore
) {
    private val syncMutex = Mutex()
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _libraryRevision = MutableStateFlow(0L)
    val libraryRevision: StateFlow<Long> = _libraryRevision.asStateFlow()

    private val searchCache = object : LruCache<String, SearchResults>(40) {}

    val settings: Flow<UserSettings> = prefs.settingsFlow

    val songCount: Flow<Int> = dao.getSongCountFlow()

    val favoriteSongIds: Flow<Set<Long>> = dao.getFavoriteSongIds()
        .map { it.toSet() }
        .flowOn(Dispatchers.Default)

    val favoriteSongs: Flow<List<Song>> = dao.getFavoriteSongsJoinedFlow()
        .map { list -> list.map { it.toSong() } }
        .flowOn(Dispatchers.IO)

    val recentlyPlayedSongs: Flow<List<Song>> = dao.getRecentlyPlayedSongsFlow(20)
        .map { list -> list.map { it.toSong() } }
        .flowOn(Dispatchers.IO)

    val mostPlayedSongs: Flow<List<Song>> = dao.getMostPlayedSongsFlow(20)
        .map { list -> list.map { it.toSong() } }
        .flowOn(Dispatchers.IO)

    val recentlyAddedSongs: Flow<List<Song>> = dao.getRecentlyAddedSongsFlow(20)
        .map { list -> list.map { it.toSong() } }
        .flowOn(Dispatchers.IO)

    val recommendedAlbums: Flow<List<Album>> = dao.getRecommendedAlbumsFlow(12)
        .map { list -> list.map { it.toAlbum() } }
        .flowOn(Dispatchers.IO)

    val albums: Flow<List<Album>> = dao.getAlbumsFlow()
        .map { list -> list.map { it.toAlbum() } }
        .flowOn(Dispatchers.IO)

    val artists: Flow<List<Artist>> = dao.getArtistsFlow()
        .map { list -> list.map { it.toArtist() } }
        .flowOn(Dispatchers.IO)

    val folders: Flow<List<MusicFolder>> = dao.getFoldersFlow()
        .map { list -> list.map { it.toFolder() } }
        .flowOn(Dispatchers.IO)

    val playlists: Flow<List<PlaylistWithSongs>> = combine(
        dao.getAllPlaylists(),
        dao.getAllPlaylistSongRefs(),
        dao.getSongsInAnyPlaylistFlow()
    ) { playlistEntities, refs, playlistSongs ->
        val songMap = HashMap<Long, Song>(playlistSongs.size * 2)
        for (entity in playlistSongs) {
            songMap[entity.id] = entity.toSong()
        }
        val refsByPlaylist = refs.groupBy { it.playlistId }
        playlistEntities.map { playlist ->
            val songs = refsByPlaylist[playlist.id].orEmpty().mapNotNull { songMap[it.songId] }
            PlaylistWithSongs(
                id = playlist.id,
                name = playlist.name,
                createdAt = playlist.createdAt,
                songs = songs
            )
        }
    }.flowOn(Dispatchers.IO)

    fun observeMediaChanges(): Flow<Unit> = scanner.observeAudioChanges()

    suspend fun refreshLibrary(clearArtworkNegativeCache: Boolean = false) {
        if (syncMutex.isLocked) return
        syncMutex.withLock {
            _isScanning.value = true
            try {
                if (clearArtworkNegativeCache) {
                    SongArtFetcher.clearMissingArtworkCache()
                }
                withContext(Dispatchers.IO) {
                    val scanned = scanner.scanSongs()
                    val existing = dao.getSongFingerprints()
                    val plan = IncrementalLibraryDiff.computePlan(scanned, existing)
                    if (plan.hasChanges) {
                        dao.syncIncremental(plan.toUpsert, plan.toDeleteIds)
                        synchronized(searchCache) { searchCache.evictAll() }
                        _libraryRevision.value = _libraryRevision.value + 1L
                    }
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    suspend fun getTracksPage(
        query: String,
        sortOrder: SortOrder,
        limit: Int,
        offset: Int,
        knownTotal: Int? = null
    ): TracksPageResult = withContext(Dispatchers.IO) {
        val pattern = toLikePattern(query)
        coroutineScope {
            val totalDeferred = if (knownTotal == null) {
                async { dao.countMatchingSongs(pattern) }
            } else null

            val entities = when (sortOrder) {
                SortOrder.TITLE_ASC -> dao.getSongsPageTitleAsc(pattern, limit, offset)
                SortOrder.ARTIST_ASC -> dao.getSongsPageArtistAsc(pattern, limit, offset)
                SortOrder.ALBUM_ASC -> dao.getSongsPageAlbumAsc(pattern, limit, offset)
                SortOrder.DATE_ADDED_DESC -> dao.getSongsPageDateAddedDesc(pattern, limit, offset)
                SortOrder.DURATION_DESC -> dao.getSongsPageDurationDesc(pattern, limit, offset)
            }
            val total = knownTotal ?: totalDeferred!!.await()
            TracksPageResult(totalCount = total, songs = entities.map { it.toSong() })
        }
    }

    suspend fun getAllTracksSorted(
        query: String,
        sortOrder: SortOrder
    ): List<Song> = withContext(Dispatchers.IO) {
        val pattern = toLikePattern(query)
        val entities = when (sortOrder) {
            SortOrder.TITLE_ASC -> dao.getAllSongsSortedTitleAsc(pattern)
            SortOrder.ARTIST_ASC -> dao.getAllSongsSortedArtistAsc(pattern)
            SortOrder.ALBUM_ASC -> dao.getAllSongsSortedAlbumAsc(pattern)
            SortOrder.DATE_ADDED_DESC -> dao.getAllSongsSortedDateAddedDesc(pattern)
            SortOrder.DURATION_DESC -> dao.getAllSongsSortedDurationDesc(pattern)
        }
        entities.map { it.toSong() }
    }

    suspend fun searchLibrary(rawQuery: String): SearchResults {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return SearchResults(query = rawQuery)

        val normalized = trimmed.lowercase()
        val cacheKey = "${_libraryRevision.value}|$normalized"
        synchronized(searchCache) {
            searchCache.get(cacheKey)
        }?.let { cached ->
            return cached.copy(query = rawQuery)
        }

        val pattern = "%$normalized%"
        val result = withContext(Dispatchers.IO) {
            coroutineScope {
                val artistsDeferred = async { dao.searchArtists(pattern, 24).map { it.toArtist() } }
                val albumsDeferred = async { dao.searchAlbums(pattern, 24).map { it.toAlbum() } }
                val foldersDeferred = async { dao.searchFolders(pattern, 24).map { it.toFolder() } }
                val songsDeferred = async { dao.searchSongs(pattern, 150).map { it.toSong() } }
                SearchResults(
                    query = rawQuery,
                    artists = artistsDeferred.await(),
                    albums = albumsDeferred.await(),
                    folders = foldersDeferred.await(),
                    songs = songsDeferred.await()
                )
            }
        }

        synchronized(searchCache) {
            searchCache.put(cacheKey, result)
        }
        return result
    }

    fun observeAlbumDetail(albumId: Long): Flow<Album?> = combine(
        dao.getAlbumSummaryFlow(albumId),
        dao.getSongsForAlbumFlow(albumId)
    ) { summary, songEntities ->
        summary?.toAlbum()?.copy(songs = songEntities.map { it.toSong() })
    }.flowOn(Dispatchers.IO)

    fun observeArtistDetail(artistName: String): Flow<Artist?> = combine(
        dao.getArtistSummaryFlow(artistName),
        dao.getAlbumsForArtistFlow(artistName),
        dao.getSongsForArtistFlow(artistName)
    ) { summary, albumTuples, songEntities ->
        summary?.toArtist()?.copy(
            albums = albumTuples.map { it.toAlbum() },
            songs = songEntities.map { it.toSong() }
        )
    }.flowOn(Dispatchers.IO)

    fun observeFolderDetail(folderPath: String): Flow<MusicFolder?> = combine(
        dao.getFolderSummaryFlow(folderPath),
        dao.getSongsForFolderFlow(folderPath)
    ) { summary, songEntities ->
        summary?.toFolder()?.copy(songs = songEntities.map { it.toSong() })
    }.flowOn(Dispatchers.IO)

    suspend fun getSongsForAlbum(albumId: Long): List<Song> = withContext(Dispatchers.IO) {
        dao.getSongsForAlbumOnce(albumId).map { it.toSong() }
    }

    suspend fun getSongsForFolder(folderPath: String): List<Song> = withContext(Dispatchers.IO) {
        dao.getSongsForFolderOnce(folderPath).map { it.toSong() }
    }

    suspend fun getSongsByIds(ids: List<Long>): Map<Long, Song> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext emptyMap()
        val result = HashMap<Long, Song>(ids.size * 2)
        ids.distinct().chunked(500).forEach { chunk ->
            dao.getSongsByIdsBatch(chunk).forEach { entity ->
                result[entity.id] = entity.toSong()
            }
        }
        result
    }

    suspend fun toggleFavorite(songId: Long): Boolean {
        val currentlyFav = dao.isFavorite(songId)
        if (currentlyFav) {
            dao.removeFavorite(songId)
        } else {
            dao.addFavorite(FavoriteSongEntity(songId = songId))
        }
        return !currentlyFav
    }

    suspend fun recordPlayback(songId: Long) {
        dao.recordPlayback(songId)
    }

    suspend fun createPlaylist(name: String, initialSongIds: List<Long> = emptyList()): Long {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return -1L
        val id = dao.insertPlaylist(PlaylistEntity(name = trimmed))
        initialSongIds.forEachIndexed { index, songId ->
            dao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = id, songId = songId, position = index))
        }
        return id
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylist(playlistId)
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        dao.addSongToPlaylist(PlaylistSongCrossRef(playlistId = playlistId, songId = songId))
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        dao.removeSongFromPlaylist(playlistId, songId)
    }

    suspend fun getLyrics(song: Song, savedLabel: String = "Saved lyrics"): LyricsData? {
        val custom = dao.getCustomLyrics(song.id)
        if (custom != null && custom.rawLyrics.isNotBlank()) {
            return MediaStoreAudioScanner.parseLyricsText(song.id, custom.rawLyrics, savedLabel)
        }
        return scanner.loadLyricsFromFile(song)
    }

    suspend fun saveCustomLyrics(songId: Long, rawLyrics: String) {
        if (rawLyrics.isBlank()) {
            dao.deleteCustomLyrics(songId)
        } else {
            dao.saveCustomLyrics(CustomLyricsEntity(songId = songId, rawLyrics = rawLyrics.trim()))
        }
    }

    suspend fun getPlaybackSnapshot(): PlaybackSnapshot = prefs.getPlaybackSnapshot()

    suspend fun savePlaybackSnapshot(songId: Long, positionMs: Long, queueIds: List<Long>) {
        prefs.savePlaybackSnapshot(songId, positionMs, queueIds)
    }

    suspend fun saveThemeMode(mode: ThemeMode) = prefs.saveThemeMode(mode)
    suspend fun saveAccentPreset(preset: AccentPreset) = prefs.saveAccentPreset(preset)
    suspend fun saveDynamicAlbumColor(enabled: Boolean) = prefs.saveDynamicAlbumColor(enabled)
    suspend fun saveSortOrder(order: SortOrder) = prefs.saveSortOrder(order)
    suspend fun saveShuffleEnabled(enabled: Boolean) = prefs.saveShuffleEnabled(enabled)
    suspend fun saveRepeatMode(mode: RepeatMode) = prefs.saveRepeatMode(mode)
    suspend fun saveEqualizerSettings(
        enabled: Boolean,
        presetName: String,
        bandLevels: List<Int>,
        bassBoost: Int,
        virtualizer: Int
    ) = prefs.saveEqualizerSettings(enabled, presetName, bandLevels, bassBoost, virtualizer)

    suspend fun saveAppLanguage(language: AppLanguage) = prefs.saveAppLanguage(language)

    companion object {
        fun toLikePattern(query: String): String {
            val trimmed = query.trim().lowercase()
            return if (trimmed.isEmpty()) "" else "%$trimmed%"
        }
    }
}
