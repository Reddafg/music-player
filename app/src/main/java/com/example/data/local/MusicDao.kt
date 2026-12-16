package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    // Songs Cache & Incremental Sync
    @Query("SELECT COUNT(*) FROM songs")
    fun getSongCountFlow(): Flow<Int>

    @Query("SELECT id, dateModifiedSec, sizeBytes, title, artist, album FROM songs")
    suspend fun getSongFingerprints(): List<SongFingerprint>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongsBatch(songs: List<SongEntity>)

    @Query("DELETE FROM songs WHERE id IN (:ids)")
    suspend fun deleteSongsByIdsBatch(ids: List<Long>)

    @Transaction
    suspend fun syncIncremental(toUpsert: List<SongEntity>, toDeleteIds: List<Long>) {
        toDeleteIds.chunked(500).forEach { chunk ->
            deleteSongsByIdsBatch(chunk)
        }
        toUpsert.chunked(500).forEach { chunk ->
            upsertSongsBatch(chunk)
        }
    }

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    suspend fun getSongsByIdsBatch(ids: List<Long>): List<SongEntity>

    // Paged & Indexed Tracks Queries (Never loads 10,000+ songs into UI state at once)
    @Query("SELECT COUNT(*) FROM songs WHERE (:pattern = '' OR searchText LIKE :pattern)")
    suspend fun countMatchingSongs(pattern: String): Int

    @Query("SELECT * FROM songs WHERE (:pattern = '' OR searchText LIKE :pattern) ORDER BY titleSort ASC LIMIT :limit OFFSET :offset")
    suspend fun getSongsPageTitleAsc(pattern: String, limit: Int, offset: Int): List<SongEntity>

    @Query("SELECT * FROM songs WHERE (:pattern = '' OR searchText LIKE :pattern) ORDER BY artistSort ASC, titleSort ASC LIMIT :limit OFFSET :offset")
    suspend fun getSongsPageArtistAsc(pattern: String, limit: Int, offset: Int): List<SongEntity>

    @Query("SELECT * FROM songs WHERE (:pattern = '' OR searchText LIKE :pattern) ORDER BY albumSort ASC, trackNumber ASC, titleSort ASC LIMIT :limit OFFSET :offset")
    suspend fun getSongsPageAlbumAsc(pattern: String, limit: Int, offset: Int): List<SongEntity>

    @Query("SELECT * FROM songs WHERE (:pattern = '' OR searchText LIKE :pattern) ORDER BY dateAddedSec DESC, titleSort ASC LIMIT :limit OFFSET :offset")
    suspend fun getSongsPageDateAddedDesc(pattern: String, limit: Int, offset: Int): List<SongEntity>

    @Query("SELECT * FROM songs WHERE (:pattern = '' OR searchText LIKE :pattern) ORDER BY durationMs DESC, titleSort ASC LIMIT :limit OFFSET :offset")
    suspend fun getSongsPageDurationDesc(pattern: String, limit: Int, offset: Int): List<SongEntity>

    // Full sorted queries (executed off UI thread only when user initiates Play All / Shuffle All)
    @Query("SELECT * FROM songs WHERE (:pattern = '' OR searchText LIKE :pattern) ORDER BY titleSort ASC")
    suspend fun getAllSongsSortedTitleAsc(pattern: String): List<SongEntity>

    @Query("SELECT * FROM songs WHERE (:pattern = '' OR searchText LIKE :pattern) ORDER BY artistSort ASC, titleSort ASC")
    suspend fun getAllSongsSortedArtistAsc(pattern: String): List<SongEntity>

    @Query("SELECT * FROM songs WHERE (:pattern = '' OR searchText LIKE :pattern) ORDER BY albumSort ASC, trackNumber ASC, titleSort ASC")
    suspend fun getAllSongsSortedAlbumAsc(pattern: String): List<SongEntity>

    @Query("SELECT * FROM songs WHERE (:pattern = '' OR searchText LIKE :pattern) ORDER BY dateAddedSec DESC, titleSort ASC")
    suspend fun getAllSongsSortedDateAddedDesc(pattern: String): List<SongEntity>

    @Query("SELECT * FROM songs WHERE (:pattern = '' OR searchText LIKE :pattern) ORDER BY durationMs DESC, titleSort ASC")
    suspend fun getAllSongsSortedDurationDesc(pattern: String): List<SongEntity>

    // Fast SQLite Aggregations for Albums, Artists, Folders
    @Query(
        """
        SELECT
            albumId AS id,
            MAX(album) AS name,
            MAX(artist) AS artist,
            MAX(albumArtUri) AS artUri,
            MIN(contentUri) AS firstSongUri,
            COUNT(*) AS songCount,
            SUM(durationMs) AS totalDurationMs
        FROM songs
        GROUP BY albumId
        ORDER BY MAX(albumSort) ASC
        """
    )
    fun getAlbumsFlow(): Flow<List<AlbumTuple>>

    @Query(
        """
        SELECT
            albumId AS id,
            MAX(album) AS name,
            MAX(artist) AS artist,
            MAX(albumArtUri) AS artUri,
            MIN(contentUri) AS firstSongUri,
            COUNT(*) AS songCount,
            SUM(durationMs) AS totalDurationMs
        FROM songs
        GROUP BY albumId
        ORDER BY MAX(dateAddedSec) DESC
        LIMIT :limit
        """
    )
    fun getRecommendedAlbumsFlow(limit: Int = 12): Flow<List<AlbumTuple>>

    @Query(
        """
        SELECT
            artist AS name,
            MAX(albumArtUri) AS artUri,
            MIN(contentUri) AS firstSongUri,
            COUNT(*) AS songCount,
            COUNT(DISTINCT albumId) AS albumCount
        FROM songs
        GROUP BY artist
        ORDER BY MAX(artistSort) ASC
        """
    )
    fun getArtistsFlow(): Flow<List<ArtistTuple>>

    @Query(
        """
        SELECT
            folderPath AS path,
            MAX(folderName) AS name,
            COUNT(*) AS songCount
        FROM songs
        GROUP BY folderPath
        ORDER BY LOWER(MAX(folderName)) ASC
        """
    )
    fun getFoldersFlow(): Flow<List<FolderTuple>>

    // Detail Queries (Indexed lookups)
    @Query(
        """
        SELECT
            albumId AS id,
            MAX(album) AS name,
            MAX(artist) AS artist,
            MAX(albumArtUri) AS artUri,
            MIN(contentUri) AS firstSongUri,
            COUNT(*) AS songCount,
            SUM(durationMs) AS totalDurationMs
        FROM songs
        WHERE albumId = :albumId
        GROUP BY albumId
        LIMIT 1
        """
    )
    fun getAlbumSummaryFlow(albumId: Long): Flow<AlbumTuple?>

    @Query("SELECT * FROM songs WHERE albumId = :albumId ORDER BY trackNumber ASC, titleSort ASC")
    fun getSongsForAlbumFlow(albumId: Long): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE albumId = :albumId ORDER BY trackNumber ASC, titleSort ASC")
    suspend fun getSongsForAlbumOnce(albumId: Long): List<SongEntity>

    @Query(
        """
        SELECT
            artist AS name,
            MAX(albumArtUri) AS artUri,
            MIN(contentUri) AS firstSongUri,
            COUNT(*) AS songCount,
            COUNT(DISTINCT albumId) AS albumCount
        FROM songs
        WHERE artist = :artistName
        GROUP BY artist
        LIMIT 1
        """
    )
    fun getArtistSummaryFlow(artistName: String): Flow<ArtistTuple?>

    @Query(
        """
        SELECT
            albumId AS id,
            MAX(album) AS name,
            MAX(artist) AS artist,
            MAX(albumArtUri) AS artUri,
            MIN(contentUri) AS firstSongUri,
            COUNT(*) AS songCount,
            SUM(durationMs) AS totalDurationMs
        FROM songs
        WHERE artist = :artistName
        GROUP BY albumId
        ORDER BY MAX(albumSort) ASC
        """
    )
    fun getAlbumsForArtistFlow(artistName: String): Flow<List<AlbumTuple>>

    @Query("SELECT * FROM songs WHERE artist = :artistName ORDER BY titleSort ASC")
    fun getSongsForArtistFlow(artistName: String): Flow<List<SongEntity>>

    @Query(
        """
        SELECT
            folderPath AS path,
            MAX(folderName) AS name,
            COUNT(*) AS songCount
        FROM songs
        WHERE folderPath = :folderPath
        GROUP BY folderPath
        LIMIT 1
        """
    )
    fun getFolderSummaryFlow(folderPath: String): Flow<FolderTuple?>

    @Query("SELECT * FROM songs WHERE folderPath = :folderPath ORDER BY titleSort ASC")
    fun getSongsForFolderFlow(folderPath: String): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE folderPath = :folderPath ORDER BY titleSort ASC")
    suspend fun getSongsForFolderOnce(folderPath: String): List<SongEntity>

    // Indexed Search Queries
    @Query("SELECT * FROM songs WHERE searchText LIKE :pattern ORDER BY titleSort ASC LIMIT :limit")
    suspend fun searchSongs(pattern: String, limit: Int = 150): List<SongEntity>

    @Query(
        """
        SELECT
            albumId AS id,
            MAX(album) AS name,
            MAX(artist) AS artist,
            MAX(albumArtUri) AS artUri,
            MIN(contentUri) AS firstSongUri,
            COUNT(*) AS songCount,
            SUM(durationMs) AS totalDurationMs
        FROM songs
        WHERE albumSort LIKE :pattern OR artistSort LIKE :pattern
        GROUP BY albumId
        ORDER BY MAX(albumSort) ASC
        LIMIT :limit
        """
    )
    suspend fun searchAlbums(pattern: String, limit: Int = 24): List<AlbumTuple>

    @Query(
        """
        SELECT
            artist AS name,
            MAX(albumArtUri) AS artUri,
            MIN(contentUri) AS firstSongUri,
            COUNT(*) AS songCount,
            COUNT(DISTINCT albumId) AS albumCount
        FROM songs
        WHERE artistSort LIKE :pattern
        GROUP BY artist
        ORDER BY MAX(artistSort) ASC
        LIMIT :limit
        """
    )
    suspend fun searchArtists(pattern: String, limit: Int = 24): List<ArtistTuple>

    @Query(
        """
        SELECT
            folderPath AS path,
            MAX(folderName) AS name,
            COUNT(*) AS songCount
        FROM songs
        WHERE LOWER(folderName) LIKE :pattern OR LOWER(folderPath) LIKE :pattern
        GROUP BY folderPath
        ORDER BY LOWER(MAX(folderName)) ASC
        LIMIT :limit
        """
    )
    suspend fun searchFolders(pattern: String, limit: Int = 24): List<FolderTuple>

    // Home Curated Queries (Joined directly in SQLite)
    @Query("SELECT s.* FROM songs s INNER JOIN favorite_songs f ON s.id = f.songId ORDER BY f.addedAt DESC")
    fun getFavoriteSongsJoinedFlow(): Flow<List<SongEntity>>

    @Query("SELECT s.* FROM songs s INNER JOIN track_stats t ON s.id = t.songId WHERE t.lastPlayedAt > 0 ORDER BY t.lastPlayedAt DESC LIMIT :limit")
    fun getRecentlyPlayedSongsFlow(limit: Int = 25): Flow<List<SongEntity>>

    @Query("SELECT s.* FROM songs s INNER JOIN track_stats t ON s.id = t.songId WHERE t.playCount > 0 ORDER BY t.playCount DESC, t.lastPlayedAt DESC LIMIT :limit")
    fun getMostPlayedSongsFlow(limit: Int = 25): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY dateAddedSec DESC LIMIT :limit")
    fun getRecentlyAddedSongsFlow(limit: Int = 25): Flow<List<SongEntity>>

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun getAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_songs ORDER BY position ASC, addedAt ASC")
    fun getAllPlaylistSongRefs(): Flow<List<PlaylistSongCrossRef>>

    @Query("SELECT DISTINCT s.* FROM songs s INNER JOIN playlist_songs ps ON s.id = ps.songId")
    fun getSongsInAnyPlaylistFlow(): Flow<List<SongEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addSongToPlaylist(ref: PlaylistSongCrossRef)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)

    // Favorites
    @Query("SELECT songId FROM favorite_songs ORDER BY addedAt DESC")
    fun getFavoriteSongIds(): Flow<List<Long>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_songs WHERE songId = :songId)")
    suspend fun isFavorite(songId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: FavoriteSongEntity)

    @Query("DELETE FROM favorite_songs WHERE songId = :songId")
    suspend fun removeFavorite(songId: Long)

    // Play Stats & History
    @Query("SELECT * FROM track_stats WHERE songId = :songId")
    suspend fun getTrackStats(songId: Long): TrackStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackStats(stats: TrackStatsEntity)

    @Transaction
    suspend fun recordPlayback(songId: Long) {
        val current = getTrackStats(songId)
        val now = System.currentTimeMillis()
        upsertTrackStats(
            TrackStatsEntity(
                songId = songId,
                playCount = (current?.playCount ?: 0) + 1,
                lastPlayedAt = now
            )
        )
    }

    // Custom Lyrics
    @Query("SELECT * FROM custom_lyrics WHERE songId = :songId")
    suspend fun getCustomLyrics(songId: Long): CustomLyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCustomLyrics(entity: CustomLyricsEntity)

    @Query("DELETE FROM custom_lyrics WHERE songId = :songId")
    suspend fun deleteCustomLyrics(songId: Long)
}
