package vn.lobie.universemusic.ui.screens.home

import vn.lobie.universemusic.models.PlaylistInfo
import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.enums.PlaylistDisplay


data class HomeShelf(
    val title: String,
    val songs: List<Song>,
)

data class HomeState(
    val screenState: ScreenState = ScreenState.Loading,
    val shelves: List<HomeShelf> = emptyList(),
    val shelvesLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val playlistDisplay: PlaylistDisplay = PlaylistDisplay.CARD,
)

sealed class ScreenState {
    data class LoggedIn(
        val playlistInfos: List<PlaylistInfo>,
        val isLoggedIn: Boolean = false
    ) : ScreenState()

    data object Loading : ScreenState()
    data class Error(val exception: Exception) : ScreenState()
}