package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable
    data object Main : AppRoute

    @Serializable
    data object Home : AppRoute

    @Serializable
    data object Tracks : AppRoute

    @Serializable
    data object Albums : AppRoute

    @Serializable
    data object Artists : AppRoute

    @Serializable
    data object Playlists : AppRoute

    @Serializable
    data object Folders : AppRoute

    @Serializable
    data class AlbumDetail(val albumId: Long) : AppRoute

    @Serializable
    data class ArtistDetail(val artistName: String) : AppRoute

    @Serializable
    data class PlaylistDetail(val playlistId: Long) : AppRoute

    @Serializable
    data class FolderDetail(val folderPath: String) : AppRoute

    @Serializable
    data object Search : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data object Equalizer : AppRoute
}
