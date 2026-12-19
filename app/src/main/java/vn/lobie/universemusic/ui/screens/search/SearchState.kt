package vn.lobie.universemusic.ui.screens.search

import vn.lobie.universemusic.models.Song


enum class SearchFilter { ALL, MUSIC, YOUTUBE }

data class SearchState(
    val search: String = String(),
    val filter: SearchFilter = SearchFilter.ALL,
    val history: List<String> = listOf(),
    val suggestions: List<String> = listOf(),
    val screenState: ScreenState = ScreenState.Success(),
    val isLoggedIn: Boolean = false
)


sealed class ScreenState {
    data class Success(
        val results: List<Song> = listOf()
    ) : ScreenState()

    data object Loading : ScreenState()
    data class Error(val exception: Exception) : ScreenState()
}