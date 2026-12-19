package vn.lobie.universemusic.ui.screens.home

import android.app.Application
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed as rowItemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import vn.lobie.universemusic.R
import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.core.helpers.ComposeHelper
import vn.lobie.universemusic.core.managers.PlayerManager
import vn.lobie.universemusic.models.PlaylistInfo
import vn.lobie.universemusic.models.enums.PlaylistDisplay
import vn.lobie.universemusic.ui.components.ErrorMessage
import vn.lobie.universemusic.ui.components.LoadingAnimation
import vn.lobie.universemusic.ui.components.LoginBanner
import vn.lobie.universemusic.ui.components.ScreenHeader
import vn.lobie.universemusic.ui.components.bottomsheet.PlaylistCreationBottomSheet
import vn.lobie.universemusic.ui.components.materialu.MaterialUButton
import vn.lobie.universemusic.ui.components.playlist.PlaylistCard
import vn.lobie.universemusic.ui.components.playlist.PlaylistListItem
import vn.lobie.universemusic.ui.icons.add
import vn.lobie.universemusic.ui.icons.format_list_bulleted
import vn.lobie.universemusic.ui.icons.grid_view
import vn.lobie.universemusic.ui.icons.settings
import vn.lobie.universemusic.ui.navigation.viewmodels.SharedViewModel

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    sharedViewModel: SharedViewModel,
    onPlaylistPressed: (playlistInfo: PlaylistInfo) -> Unit,
    onLoginPressed: () -> Unit,
    openSettings: () -> Unit,
    miniPlayerBottomPadding: Dp,
    application: Application,
    homeViewModel: HomeViewModel = viewModel(
        factory =
            HomeViewModel.Factory(application = application)
    )

) {
    val uiState = homeViewModel.uiState.collectAsStateWithLifecycle().value

    var createPlaylistOpen by remember { mutableStateOf(false) }

    val deletedPlaylistIds by sharedViewModel.deletedPlaylistIds.collectAsState()
    val playlistRefreshNeeded by sharedViewModel.playlistRefreshNeeded.collectAsState()

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    val currentSongId by PlayerManager.currentSongId.collectAsStateWithLifecycle()
    val fabBottomPadding by animateDpAsState(
        targetValue = miniPlayerBottomPadding + if (currentSongId != null) {
            Constants.Ui.MiniPlayer.HEIGHT
        } else {
            0.dp
        },
        animationSpec = tween(Constants.Animation.NAVIGATION_DURATION)
    )

    LaunchedEffect(deletedPlaylistIds, playlistRefreshNeeded) {
        when {
            playlistRefreshNeeded -> {
                homeViewModel.refreshPlaylists()
                sharedViewModel.consumePlaylistRefresh()
                sharedViewModel.consumeDeletedPlaylists()
            }

            deletedPlaylistIds.isNotEmpty() -> {
                homeViewModel.removePlaylistsFromList(deletedPlaylistIds)
                sharedViewModel.consumeDeletedPlaylists()
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    ScreenHeader(
                        title = stringResource(R.string.home),
                        showBackButton = false
                    )
                },
                actions = {
                    val selectedView = uiState.playlistDisplay
                    Row {
                        FilledIconButton(
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            shapes = IconButtonDefaults.shapes(),
                            onClick = homeViewModel::cyclePlaylistDisplay
                        ) {

                            Icon(
                                imageVector = when (selectedView) {
                                    PlaylistDisplay.CARD -> format_list_bulleted
                                    PlaylistDisplay.LIST -> grid_view
                                },
                                contentDescription = null
                            )
                        }


                        FilledIconButton(
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            shapes = IconButtonDefaults.shapes(),
                            onClick = openSettings
                        ) {
                            Icon(
                                imageVector = settings,
                                contentDescription = null
                            )
                        }
                    }

                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            val loggedIn = uiState.screenState as? ScreenState.LoggedIn
            if (loggedIn?.isLoggedIn == true) {
                MaterialUButton(
                    modifier = Modifier.padding(bottom = fabBottomPadding),
                    onClick = {
                        createPlaylistOpen = true
                    },
                    icon = add,
                    text = stringResource(R.string.create_playlist)
                )
            }
        },
        contentWindowInsets = WindowInsets(0.dp),
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (uiState.screenState) {
                is ScreenState.LoggedIn -> {
                    val loggedIn = uiState.screenState
                    val playlists = loggedIn.playlistInfos.filter { !it.hidden }
                    val pullToRefreshState = rememberPullToRefreshState()


                    if (playlists.isEmpty()) {
                        Text(
                            stringResource(R.string.no_playlists),
                            textAlign = TextAlign.Center
                        )
                    } else {
                        PullToRefreshBox(
                            isRefreshing = uiState.isRefreshing,
                            state = pullToRefreshState,
                            indicator = {
                                PullToRefreshDefaults.LoadingIndicator(
                                    state = pullToRefreshState,
                                    isRefreshing = uiState.isRefreshing,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = paddingValues.calculateTopPadding())
                                )
                            },
                            onRefresh = homeViewModel::refreshPlaylists
                        ) {
                            val topbar: @Composable () -> Unit = {
                                Column {
                                    if (!loggedIn.isLoggedIn) {
                                        LoginBanner(
                                            onLoginPressed = onLoginPressed
                                        )
                                    }
                                    DashboardShelves(
                                        shelves = uiState.shelves,
                                        loading = uiState.shelvesLoading
                                    )
                                    Text(
                                        stringResource(R.string.your_playlists),
                                        style = MaterialTheme.typography.titleLarge,
                                        modifier = Modifier.padding(
                                            start = 16.dp, end = 16.dp,
                                            top = 8.dp, bottom = 4.dp
                                        )
                                    )
                                }
                            }
                            if (uiState.playlistDisplay == PlaylistDisplay.CARD) {
                                GridPlaylistView(
                                    paddingValues = paddingValues,
                                    playlists = playlists,
                                    onPlaylistPressed = onPlaylistPressed,
                                    homeViewModel = homeViewModel,
                                    topbar = topbar
                                )
                            } else if (uiState.playlistDisplay == PlaylistDisplay.LIST) {
                                ListPlaylistView(
                                    paddingValues = paddingValues,
                                    playlists = playlists,
                                    onPlaylistPressed = onPlaylistPressed,
                                    topbar = topbar
                                )
                            }
                        }
                    }
                }

                ScreenState.Loading -> LoadingAnimation()
                is ScreenState.Error -> ErrorMessage(
                    ex = uiState.screenState.exception,
                    onRetry = homeViewModel::getPlaylists
                )

            }
            if (createPlaylistOpen) {
                PlaylistCreationBottomSheet(
                    onClose = { createPlaylistOpen = false },
                    onConfirm = { title, description, privacy ->
                        homeViewModel.createPlaylist(title, description, privacy)
                        createPlaylistOpen = false
                    })

            }
        }
    }

}

@Composable
fun GridPlaylistView(
    paddingValues: PaddingValues,
    playlists: List<PlaylistInfo>,
    onPlaylistPressed: (PlaylistInfo) -> Unit,
    homeViewModel: HomeViewModel,
    topbar: @Composable (() -> Unit),
) {
    LazyVerticalGrid(
        modifier = Modifier.fillMaxSize(),
        columns = GridCells.Adaptive(minSize = 150.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(
            top = paddingValues.calculateTopPadding() + 8.dp,
            bottom = Constants.Ui.SCROLLABLE_BOTTOM_PADDING,
            end = 8.dp,
            start = 8.dp
        )

    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            topbar()
        }
        itemsIndexed(
            items = playlists,
            key = { index, playlist ->
                ComposeHelper.getLazyKey(
                    playlist,
                    playlist.id,
                    index
                )
            }
        ) { _, playlist ->
            PlaylistCard(
                playlistInfo = playlist,
                onClicked = { onPlaylistPressed(playlist) },
                onPlay = {
                    homeViewModel.playPlaylist(
                        playlist,
                        shuffle = false
                    )
                },
                onShuffle = {
                    homeViewModel.playPlaylist(
                        playlist,
                        shuffle = true
                    )
                },
                onHide = { homeViewModel.hidePlaylist(playlist) },
                onDelete = { homeViewModel.deletePlaylist(playlist) },
                onRemoveFromLibrary = {
                    homeViewModel.removeFromLibrary(playlist)
                }
            )
        }
    }
}


@Composable
fun ListPlaylistView(
    paddingValues: PaddingValues,
    playlists: List<PlaylistInfo>,
    onPlaylistPressed: (PlaylistInfo) -> Unit,
    topbar: @Composable (() -> Unit),
) {
    LazyVerticalGrid(
        modifier = Modifier.fillMaxSize(),
        columns = GridCells.Adaptive(minSize = 300.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(
            top = paddingValues.calculateTopPadding() + 8.dp,
            bottom = Constants.Ui.SCROLLABLE_BOTTOM_PADDING,
            end = 8.dp,
            start = 8.dp
        )

    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            topbar()
        }
        itemsIndexed(
            items = playlists,
            key = { index, playlist ->
                ComposeHelper.getLazyKey(
                    playlist,
                    playlist.id,
                    index
                )
            }
        ) { _, playlist ->
            PlaylistListItem(
                playlistInfo = playlist,
                onClick = { onPlaylistPressed(playlist) },
            )
        }
    }

}



@Composable
fun DashboardShelves(
    shelves: List<HomeShelf>,
    loading: Boolean,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        val hour = java.util.Calendar.getInstance()
            .get(java.util.Calendar.HOUR_OF_DAY)
        Text(
            text = stringResource(
                when (hour) {
                    in 5..11 -> R.string.good_morning
                    in 12..17 -> R.string.good_afternoon
                    else -> R.string.good_evening
                }
            ),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        if (loading && shelves.isEmpty()) {
            Text(
                stringResource(R.string.loading_recommendations),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        shelves.forEach { shelf ->
            Text(
                shelf.title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(
                    start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp
                )
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItemsIndexed(
                    items = shelf.songs,
                    key = { index, song -> "$index-${song.youtubeId}" }
                ) { index, song ->
                    Card(
                        modifier = Modifier
                            .width(160.dp)
                            .clickable {
                                PlayerManager.requestPlayerOpen()
                                PlayerManager.playQueue(
                                    mediaItems = shelf.songs.map { it.mediaItem },
                                    startIndex = index
                                )
                            }
                    ) {
                        Column {
                            AsyncImage(
                                model = song.thumbnailHref,
                                contentDescription = song.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Text(
                                song.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(
                                    start = 10.dp, end = 10.dp, top = 8.dp
                                )
                            )
                            Text(
                                song.artists,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(
                                    start = 10.dp, end = 10.dp, bottom = 10.dp
                                )
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
