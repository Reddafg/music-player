package com.example.data.local

import android.net.Uri
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.MusicFolder
import com.example.data.model.Song

@Entity(
    tableName = "songs",
    indices = [
        Index(value = ["titleSort"]),
        Index(value = ["artistSort"]),
        Index(value = ["albumId"]),
        Index(value = ["albumSort", "trackNumber", "titleSort"]),
        Index(value = ["dateAddedSec"]),
        Index(value = ["durationMs"]),
        Index(value = ["folderPath"]),
        Index(value = ["artist"]),
        Index(value = ["searchText"])
    ]
)
data class SongEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val titleSort: String,
    val artist: String,
    val artistSort: String,
    val album: String,
    val albumSort: String,
    val albumId: Long,
    val durationMs: Long,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val trackNumber: Int,
    val contentUri: String,
    val albumArtUri: String,
    val folderPath: String,
    val folderName: String,
    val filePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val searchText: String
) {
    fun toSong(): Song = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        dateAddedSec = dateAddedSec,
        trackNumber = trackNumber,
        contentUri = Uri.parse(contentUri),
        albumArtUri = Uri.parse(albumArtUri),
        folderPath = folderPath,
        folderName = folderName,
        filePath = filePath,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        dateModifiedSec = dateModifiedSec
    )

    companion object {
        fun fromSong(song: Song): SongEntity {
            val titleLower = song.title.lowercase()
            val artistLower = song.artist.lowercase()
            val albumLower = song.album.lowercase()
            val folderLower = song.folderName.lowercase()
            return SongEntity(
                id = song.id,
                title = song.title,
                titleSort = titleLower,
                artist = song.artist,
                artistSort = artistLower,
                album = song.album,
                albumSort = albumLower,
                albumId = song.albumId,
                durationMs = song.durationMs,
                dateAddedSec = song.dateAddedSec,
                dateModifiedSec = song.dateModifiedSec,
                trackNumber = song.trackNumber,
                contentUri = song.contentUri.toString(),
                albumArtUri = song.albumArtUri.toString(),
                folderPath = song.folderPath,
                folderName = song.folderName,
                filePath = song.filePath,
                mimeType = song.mimeType,
                sizeBytes = song.sizeBytes,
                searchText = "$titleLower $artistLower $albumLower $folderLower"
            )
        }
    }
}

data class SongFingerprint(
    val id: Long,
    val dateModifiedSec: Long,
    val sizeBytes: Long,
    val title: String,
    val artist: String,
    val album: String
)

data class AlbumTuple(
    val id: Long,
    val name: String,
    val artist: String,
    val artUri: String,
    val firstSongUri: String,
    val songCount: Int,
    val totalDurationMs: Long
) {
    fun toAlbum(): Album = Album(
        id = id,
        name = name,
        artist = artist,
        artUri = Uri.parse(artUri),
        firstSongUri = Uri.parse(firstSongUri),
        songCount = songCount,
        totalDurationMs = totalDurationMs
    )
}

data class ArtistTuple(
    val name: String,
    val artUri: String,
    val firstSongUri: String,
    val songCount: Int,
    val albumCount: Int
) {
    fun toArtist(): Artist = Artist(
        name = name,
        artUri = Uri.parse(artUri),
        firstSongUri = Uri.parse(firstSongUri),
        songCount = songCount,
        albumCount = albumCount
    )
}

data class FolderTuple(
    val path: String,
    val name: String,
    val songCount: Int
) {
    fun toFolder(): MusicFolder = MusicFolder(
        path = path,
        name = name,
        songCount = songCount
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("songId")]
)
data class PlaylistSongCrossRef(
    val playlistId: Long,
    val songId: Long,
    val addedAt: Long = System.currentTimeMillis(),
    val position: Int = 0
)

@Entity(tableName = "favorite_songs")
data class FavoriteSongEntity(
    @PrimaryKey val songId: Long,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "track_stats")
data class TrackStatsEntity(
    @PrimaryKey val songId: Long,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L
)

@Entity(tableName = "custom_lyrics")
data class CustomLyricsEntity(
    @PrimaryKey val songId: Long,
    val rawLyrics: String,
    val updatedAt: Long = System.currentTimeMillis()
)
