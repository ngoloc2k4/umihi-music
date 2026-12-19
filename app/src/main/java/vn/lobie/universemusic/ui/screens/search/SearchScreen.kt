package vn.lobie.universemusic.ui.screens.search

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExpandedDockedSearchBarWithGap
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarWithGapState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.lobie.universemusic.R
import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.core.managers.PlayerManager
import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.enums.SongSource
import vn.lobie.universemusic.ui.components.ErrorMessage
import vn.lobie.universemusic.ui.components.LoadingAnimation
import vn.lobie.universemusic.ui.components.bottomsheet.addtoplaylist.AddToPlaylistBottomSheet
import vn.lobie.universemusic.ui.components.song.SongListItem
import vn.lobie.universemusic.ui.icons.close
import vn.lobie.universemusic.ui.icons.search
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    application: Application,
    searchViewModel: SearchViewModel = viewModel(
        factory = SearchViewModel.Factory(application = application)
    )
) {
    val uiState = searchViewModel.uiState.collectAsStateWithLifecycle().value
    val currentSongId = PlayerManager.currentSongId.collectAsStateWithLifecycle().value
    val isLoggedIn = uiState.isLoggedIn

    var addToPlaylistSong by remember { mutableStateOf<Song?>(null) }

    val textFieldState = remember { TextFieldState(uiState.search) }
    val searchBarState = rememberSearchBarWithGapState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val searchBarColors = SearchBarDefaults.appBarWithSearchColors(
        appBarContainerColor = MaterialTheme.colorScheme.background,
        scrolledAppBarContainerColor = MaterialTheme.colorScheme.background,
        scrolledSearchBarContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )

    LaunchedEffect(textFieldState.text) {
        searchViewModel.onSearchFieldChange(textFieldState.text.toString())
    }

    val inputField: @Composable () -> Unit = {
        SearchBarDefaults.InputField(
            textFieldState = textFieldState,
            searchBarState = searchBarState,
            colors = searchBarColors.searchBarColors.inputFieldColors,
            onSearch = {
                focusManager.clearFocus()
                searchViewModel.search()
                scope.launch {
                    searchBarState.animateToCollapsed()
                }
            },
            placeholder = {
                Text(
                    modifier = Modifier.clearAndSetSemantics {},
                    text = stringResource(R.string.search),
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = search,
                    contentDescription = null,
                )
            },
            trailingIcon = {
                if (textFieldState.text.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            textFieldState.setTextAndPlaceCursorAtEnd("")
                            searchViewModel.onSearchFieldChange("")
                            focusManager.clearFocus()
                            scope.launch {
                                searchBarState.animateToCollapsed()
                            }
                        },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = close,
                            contentDescription = stringResource(R.string.close),
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
    Scaffold(
        topBar = {
            AppBarWithSearch(
                state = searchBarState,
                colors = searchBarColors,
                inputField = inputField,
            )

            ExpandedDockedSearchBarWithGap(
                state = searchBarState,
                inputField = inputField,
            ) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    uiState.suggestions.forEach { suggestion ->
                        ListItem(
                            content = { Text(suggestion) },
                            leadingContent = { Icon(search, contentDescription = null) },
                            shapes = ListItemDefaults.shapes(),
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier =
                                Modifier
                                    .clickable {
                                        textFieldState.setTextAndPlaceCursorAtEnd(suggestion)
                                        searchViewModel.onSearchFieldChange(suggestion)

                                        focusManager.clearFocus()

                                        scope.launch {
                                            searchBarState.animateToCollapsed()
                                        }

                                        searchViewModel.search()
                                    }
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        },
    ) { paddingValues ->
        SearchScreenContent(
            searchViewModel = searchViewModel,
            uiState = uiState,
            isLoggedIn = isLoggedIn,
            currentSongId = currentSongId,
            onAddToPlaylist = { addToPlaylistSong = it },
            modifier = Modifier.padding(paddingValues),
        )
    }

    addToPlaylistSong?.let { song ->
        AddToPlaylistBottomSheet(
            song = song,
            application = application,
            onClose = { addToPlaylistSong = null },
        )
    }
}

@Composable
fun SearchScreenContent(
    searchViewModel: SearchViewModel,
    uiState: SearchState,
    isLoggedIn: Boolean,
    modifier: Modifier = Modifier,
    onAddToPlaylist: (Song) -> Unit = {},
    currentSongId: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            FilterChip(
                selected = uiState.filter == SearchFilter.ALL,
                onClick = { searchViewModel.setFilter(SearchFilter.ALL) },
                label = { Text(stringResource(R.string.search_filter_all)) }
            )
            FilterChip(
                selected = uiState.filter == SearchFilter.MUSIC,
                onClick = { searchViewModel.setFilter(SearchFilter.MUSIC) },
                label = { Text(stringResource(R.string.search_filter_music)) }
            )
            FilterChip(
                selected = uiState.filter == SearchFilter.YOUTUBE,
                onClick = { searchViewModel.setFilter(SearchFilter.YOUTUBE) },
                label = { Text(stringResource(R.string.search_filter_youtube)) }
            )
        }
        when (val screenState = uiState.screenState) {
            is ScreenState.Error -> {
                ErrorMessage(
                    ex = screenState.exception,
                    onRetry = {
                        searchViewModel.search()
                    })
            }

            ScreenState.Loading -> {
                LoadingAnimation()
            }

            is ScreenState.Success -> {
                val songs = when (uiState.filter) {
                    SearchFilter.ALL -> screenState.results
                    SearchFilter.MUSIC -> screenState.results.filter {
                        it.source == SongSource.YOUTUBE_MUSIC
                    }
                    SearchFilter.YOUTUBE -> screenState.results.filter {
                        it.source != SongSource.YOUTUBE_MUSIC
                    }
                }
                if (songs.isNotEmpty()) {
                    LazyColumn(
                        verticalArrangement = Arrangement.Top,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        contentPadding = PaddingValues(bottom = Constants.Ui.SCROLLABLE_BOTTOM_PADDING),
                        modifier = Modifier
                            .fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = songs,
                            key = { index, song ->
                                "$index-${song.entryKey}"
                            }) { index, song ->
                            SongListItem(
                                song = song,
                                isCurrentSong = song.youtubeId == currentSongId,
                                onPress = {
                                    // Radio queue from this song, not the
                                    // whole result list (all same-title
                                    // variants).
                                    PlayerManager.requestPlayerOpen()
                                    PlayerManager.playMix(song)
                                },
                                playNext = {
                                    PlayerManager.addNext(song)
                                },
                                addToQueue = {
                                    PlayerManager.addToQueue(song)
                                },
                                download = {
                                    searchViewModel.downloadSong(song)
                                },
                                deleteDownload = {
                                    searchViewModel.deleteSongDownload(song)
                                },
                                addToPlaylist = if (isLoggedIn) {
                                    { onAddToPlaylist(song) }
                                } else {
                                    null
                                },
                                startMix = {
                                    PlayerManager.requestPlayerOpen()
                                    PlayerManager.playMix(song)
                                }
                            )
                        }
                    }
                } else {
                    if (uiState.history.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                bottom = Constants.Ui.SCROLLABLE_BOTTOM_PADDING
                            )
                        ) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        stringResource(R.string.search_history),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        stringResource(R.string.clear_search_history),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable {
                                            searchViewModel.clearHistory()
                                        }
                                    )
                                }
                            }
                            itemsIndexed(
                                items = uiState.history,
                                key = { _, query -> query }
                            ) { _, query ->
                                ListItem(
                                    content = { Text(query) },
                                    leadingContent = {
                                        Icon(search, contentDescription = null)
                                    },
                                    trailingContent = {
                                        IconButton(
                                            onClick = {
                                                searchViewModel.removeHistory(query)
                                            }
                                        ) {
                                            Icon(
                                                close,
                                                contentDescription = stringResource(
                                                    R.string.close
                                                )
                                            )
                                        }
                                    },
                                    modifier = Modifier.clickable {
                                        searchViewModel.onSearchFieldChange(query)
                                        searchViewModel.search()
                                    }
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(stringResource(R.string.no_results))
                        }
                    }
                }
            }
        }
    }

}
