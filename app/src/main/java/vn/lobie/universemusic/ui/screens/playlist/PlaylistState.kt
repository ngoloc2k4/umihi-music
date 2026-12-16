package vn.lobie.universemusic.ui.screens.playlist

import vn.lobie.universemusic.models.Playlist
import vn.lobie.universemusic.models.PlaylistInfo


data class PlaylistState(
    val screenState: ScreenState,
    val isRefreshing: Boolean = false,
    val isDownloading: Boolean = false,
    val loadedSongsCount: Int = 0,
    val searchQuery: String = "",
    val showingSearch: Boolean = false,
    val isLoggedIn: Boolean = false,
    val optionsExtended: Boolean = false
)

sealed class ScreenState {
    data class Success(
        val playlist: Playlist
    ) : ScreenState()

    data class Loading(
        val playlistInfo: PlaylistInfo
    ) : ScreenState()

    data class Error(val exception: Exception) : ScreenState()
}