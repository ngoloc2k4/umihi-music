package vn.lobie.universemusic.ui.screens.home


import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import vn.lobie.universemusic.R
import vn.lobie.universemusic.core.ApiResult
import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.core.helpers.LogHelper.printe
import vn.lobie.universemusic.core.managers.PlayerManager
import vn.lobie.universemusic.data.repositories.DatastoreRepository
import vn.lobie.universemusic.data.datasources.SongDataSource
import vn.lobie.universemusic.data.repositories.PlaylistRepository
import vn.lobie.universemusic.models.Playlist
import vn.lobie.universemusic.models.PlaylistDownloadState
import vn.lobie.universemusic.models.PlaylistInfo
import vn.lobie.universemusic.models.UniverseSettings
import vn.lobie.universemusic.models.enums.Privacy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(private val application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(HomeState())
    val uiState = _uiState.asStateFlow()

    private val playlistRepository = PlaylistRepository(application)
    private val datastoreRepository = DatastoreRepository(application)


    init {
        viewModelScope.launch {
            val playlistDisplay = datastoreRepository.getSettings().playlistDisplay
            _uiState.update { currentState -> currentState.copy(playlistDisplay = playlistDisplay) }
        }
        getPlaylists()
        loadShelves()
    }

    /**
     * Dashboard shelves from localized theme/trending searches
     * (LiteMusic-style mood queries, country from system locale).
     * Each shelf fails independently; the page never blanks.
     */
    fun loadShelves() {
        viewModelScope.launch {
            val locale = java.util.Locale.getDefault()
            // Country from timezone when locale has none useful:
            // a phone in Vietnam with English UI still wants VN.
            val tzCountry = when (java.util.TimeZone.getDefault().id) {
                "Asia/Ho_Chi_Minh", "Asia/Saigon" -> "VN"
                else -> ""
            }
            val countryCode = tzCountry.ifBlank { locale.country }
            val vi = locale.language == "vi" || countryCode == "VN"
            val country = java.util.Locale("", countryCode)
                .getDisplayCountry(
                    if (vi) java.util.Locale("vi") else locale
                ).ifBlank { countryCode }
            val queries = listOf(
                (if (vi) "Thịnh hành tại $country" else "Trending in $country") to
                    (if (vi) "nhạc thịnh hành $country" else "top hits $country"),
                (if (vi) "Thư giãn" else "Relax") to
                    (if (vi) "nhạc thư giãn" else "relaxing music"),
                (if (vi) "Năng lượng" else "Energy") to
                    (if (vi) "nhạc sôi động" else "energy music"),
                (if (vi) "Tập trung" else "Focus") to
                    (if (vi) "nhạc tập trung học tập" else "focus music"),
                (if (vi) "Lãng mạn" else "Romance") to
                    (if (vi) "nhạc tình yêu lãng mạn" else "romantic songs"),
                (if (vi) "Tiệc tùng" else "Party") to
                    (if (vi) "nhạc party remix" else "party music"),
                (if (vi) "Ngủ ngon" else "Sleep") to
                    (if (vi) "nhạc ru ngủ" else "sleep music"),
                (if (vi) "Tập luyện" else "Workout") to
                    (if (vi) "nhạc tập gym" else "workout music"),
            )
            val dataSource = SongDataSource()
            val shelves = queries.mapNotNull { (title, query) ->
                val songs = runCatching { dataSource.search(query) }
                    .getOrNull().orEmpty()
                    .filter { song ->
                        // Skip hour-long compilations on shelves.
                        val parts = song.duration.split(":")
                            .mapNotNull { it.toIntOrNull() }
                        val seconds = when (parts.size) {
                            2 -> parts[0] * 60 + parts[1]
                            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                            else -> 0
                        }
                        seconds in 60..600
                    }
                    .take(12)
                if (songs.isEmpty()) null else HomeShelf(title, songs)
            }
            _uiState.update {
                it.copy(shelves = shelves, shelvesLoading = false)
            }
        }
    }

    fun getPlaylists() {
        viewModelScope.launch {
            getPlaylistsSuspend()
        }
    }

    fun refreshPlaylists() {
        viewModelScope.launch {
            _uiState.update { currentState ->
                currentState.copy(isRefreshing = true)
            }

            try {
                refreshPlaylistsOnce()
            } catch (ex: Exception) {
                printe(message = ex.toString(), exception = ex)
            } finally {
                _uiState.update { currentState ->
                    currentState.copy(isRefreshing = false)
                }
            }
        }
    }

    private suspend fun refreshPlaylistsOnce() {
        val settings = datastoreRepository.getSettings()

        if (settings.cookies.isEmpty() && !settings.offlineMode) {
            applyPlaylistFiltersAndUpdateState(
                playlists = emptyList(),
                settings = settings
            )
            return
        }

        val apiResult = playlistRepository.retrieveAll(settings)
            .first { result ->
                result is ApiResult.Success || result is ApiResult.Error
            }

        val playlists = when (apiResult) {
            is ApiResult.Success -> apiResult.data.toMutableList()
            is ApiResult.Error -> emptyList()
            ApiResult.Loading -> return
        }

        applyPlaylistFiltersAndUpdateState(
            playlists = playlists,
            settings = settings
        )
    }

    suspend fun getPlaylistsSuspend() {
        try {
            val settings = datastoreRepository.getSettings()

            if (settings.cookies.isEmpty() && !settings.offlineMode) {
                applyPlaylistFiltersAndUpdateState(
                    playlists = emptyList(),
                    settings = settings
                )
                return
            }

            playlistRepository.retrieveAll(settings).collect { apiResult ->
                when (apiResult) {
                    ApiResult.Loading -> {
                        _uiState.update { currentState ->
                            currentState.copy(screenState = ScreenState.Loading)
                        }
                    }

                    is ApiResult.Success -> {
                        val playlists = apiResult.data.toMutableList()
                        applyPlaylistFiltersAndUpdateState(playlists, settings)
                    }

                    is ApiResult.Error -> {
                        printe(
                            message = "Failed to load playlists",
                            exception = apiResult.exception
                        )
                        applyPlaylistFiltersAndUpdateState(
                            playlists = emptyList(),
                            settings = settings
                        )
                    }
                }
            }
        } catch (ex: Exception) {
            printe(message = ex.toString(), exception = ex)
        }
    }

    private suspend fun applyPlaylistFiltersAndUpdateState(
        playlists: List<PlaylistInfo>,
        settings: UniverseSettings
    ) {
        val mutablePlaylists = playlists.toMutableList()
        val downloadedCount = try {
            playlistRepository.getDownloadedSongsCount()
        } catch (ex: Exception) {
            printe(message = ex.toString(), exception = ex)
            0
        }
        val downloadedPlaylist = PlaylistInfo(
            id = Constants.Downloads.DOWNLOADED_PLAYLIST_ID,
            title = application.getString(R.string.downloaded),
            downloadState = PlaylistDownloadState.DOWNLOADED,
        )
        downloadedPlaylist.songCount = downloadedCount

        mutablePlaylists.add(0, downloadedPlaylist)

        _uiState.update { currentState ->
            currentState.copy(
                screenState = ScreenState.LoggedIn(
                    playlistInfos = mutablePlaylists,
                    isLoggedIn = settings.cookies.isNotEmpty()
                )
            )
        }
    }

    fun createPlaylist(title: String, description: String, privacy: Privacy) {
        viewModelScope.launch {
            try {
                val settings = datastoreRepository.getSettings()

                if (settings.cookies.isEmpty()) {
                    return@launch
                }

                playlistRepository.create(title, description, privacy, settings)
                    .collect { apiResult ->
                        if (apiResult !is ApiResult.Success || apiResult.data == null) {
                            return@collect
                        }

                        val currentState = _uiState.value.screenState
                        if (currentState !is ScreenState.LoggedIn) {
                            return@collect
                        }

                        val updatedPlaylists = currentState.playlistInfos
                            .toMutableList()
                            .apply {
                                add(index = 2.coerceAtMost(size), element = apiResult.data)
                            }

                        _uiState.update {
                            it.copy(
                                screenState = currentState.copy(
                                    playlistInfos = updatedPlaylists
                                )
                            )
                        }
                    }
            } catch (ex: Exception) {
                printe(message = ex.toString(), exception = ex)
            }
        }
    }

    fun playPlaylist(playlistInfo: PlaylistInfo, shuffle: Boolean = false) {
        viewModelScope.launch {
            try {
                val settings = datastoreRepository.getSettings()
                val result = playlistRepository.retrieveOne(Playlist(playlistInfo), settings)
                    .first { it is ApiResult.Success || it is ApiResult.Error }

                if (result is ApiResult.Success) {
                    if (shuffle) {
                        PlayerManager.shufflePlaylist(result.data)
                    } else {
                        PlayerManager.playPlaylist(result.data)
                    }
                }
            } catch (ex: Exception) {
                printe(message = ex.toString(), exception = ex)
            }
        }
    }

    fun hidePlaylist(playlistInfo: PlaylistInfo) {
        viewModelScope.launch {
            try {
                playlistRepository.hidePlaylist(playlistInfo).collect { result ->
                    if (result is ApiResult.Success) {
                        removePlaylistsFromList(setOf(playlistInfo.id))
                    }
                }
            } catch (ex: Exception) {
                printe(message = ex.toString(), exception = ex)
            }
        }
    }

    fun deletePlaylist(playlistInfo: PlaylistInfo) {
        viewModelScope.launch {
            try {
                val settings = datastoreRepository.getSettings()
                if (settings.cookies.isEmpty()) {
                    return@launch
                }
                playlistRepository.delete(playlistInfo, settings).collect { result ->
                    if (result is ApiResult.Success) {
                        removePlaylistsFromList(setOf(playlistInfo.id))
                    }
                }
            } catch (ex: Exception) {
                printe(message = ex.toString(), exception = ex)
            }
        }
    }

    fun removeFromLibrary(playlistInfo: PlaylistInfo) {
        viewModelScope.launch {
            try {
                val settings = datastoreRepository.getSettings()
                if (settings.cookies.isEmpty()) {
                    return@launch
                }
                playlistRepository.removeFromLibrary(playlistInfo, settings).collect { result ->
                    if (result is ApiResult.Success) {
                        removePlaylistsFromList(setOf(playlistInfo.id))
                    }
                }
            } catch (ex: Exception) {
                printe(message = ex.toString(), exception = ex)
            }
        }
    }

    fun removePlaylistsFromList(playlistIds: Set<String>) {
        _uiState.update { currentState ->
            val loggedIn = currentState.screenState as? ScreenState.LoggedIn
                ?: return@update currentState

            currentState.copy(
                screenState = loggedIn.copy(
                    playlistInfos = loggedIn.playlistInfos.filterNot { playlist ->
                        playlist.id in playlistIds
                    }
                )
            )
        }
    }

    fun cyclePlaylistDisplay() {
        val nextPlaylistDisplay = _uiState.value.playlistDisplay.next()
        _uiState.update { currentState ->
            currentState.copy(playlistDisplay = nextPlaylistDisplay)
        }

        viewModelScope.launch {
            datastoreRepository.save(
                DatastoreRepository.PreferenceKeys.PLAYLIST_DISPLAY,
                nextPlaylistDisplay.name
            )
        }
    }

    companion object {
        fun Factory(application: Application): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HomeViewModel(application)
            }
        }
    }
}