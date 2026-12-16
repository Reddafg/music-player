package com.example.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val dateAddedSec: Long,
    val trackNumber: Int,
    val contentUri: Uri,
    val albumArtUri: Uri,
    val folderPath: String,
    val folderName: String,
    val filePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateModifiedSec: Long = 0L
)

@Immutable
data class SongArtModel(
    val songUri: Uri,
    val albumArtUri: Uri,
    val filePath: String? = null
)

@Immutable
data class Album(
    val id: Long,
    val name: String,
    val artist: String,
    val artUri: Uri,
    val firstSongUri: Uri,
    val songCount: Int,
    val totalDurationMs: Long,
    val songs: List<Song> = emptyList()
)

@Immutable
data class Artist(
    val name: String,
    val artUri: Uri?,
    val firstSongUri: Uri?,
    val songCount: Int,
    val albumCount: Int,
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList()
)

@Immutable
data class MusicFolder(
    val path: String,
    val name: String,
    val songCount: Int,
    val songs: List<Song> = emptyList()
)

@Immutable
data class PlaylistWithSongs(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val songs: List<Song>
)

enum class SortOrder(val label: String) {
    TITLE_ASC("Title (A–Z)"),
    ARTIST_ASC("Artist"),
    ALBUM_ASC("Album"),
    DATE_ADDED_DESC("Recently Added"),
    DURATION_DESC("Duration")
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light Mode"),
    DARK("Dark Mode")
}

enum class AccentPreset(val label: String, val primary: Color, val secondary: Color) {
    GALAXY_VIOLET("Galaxy Violet", Color(0xFF6D4AFF), Color(0xFF9C84FF)),
    ELECTRIC_BLUE("Electric Blue", Color(0xFF2D7BFF), Color(0xFF6BA6FF)),
    CRIMSON_PULSE("Crimson Pulse", Color(0xFFE93D6B), Color(0xFFFF7A9E)),
    EMERALD_WAVE("Emerald Wave", Color(0xFF10B981), Color(0xFF5EEAD4)),
    AMBER_GOLD("Amber Gold", Color(0xFFF59E0B), Color(0xFFFCD34D))
}

@Immutable
data class LyricLine(
    val timestampMs: Long?,
    val text: String
)

@Immutable
data class LyricsData(
    val songId: Long,
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val rawText: String,
    val sourceLabel: String
)
