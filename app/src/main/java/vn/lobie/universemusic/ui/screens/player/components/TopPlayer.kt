package vn.lobie.universemusic.ui.screens.player.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.lobie.universemusic.R
import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.ui.components.LoadingAnimation
import vn.lobie.universemusic.ui.screens.player.LyricsState
import vn.lobie.universemusic.ui.screens.player.Thumbnail
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import vn.lobie.universemusic.core.managers.PlayerManager

@Composable
fun TopPlayer(
    currentSong: Song?,
    isLyricsShown: Boolean,
    lyricsState: LyricsState,
    positionMs: () -> Long,
    modifier: Modifier
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val availableHeight = maxHeight.takeIf { it != Dp.Infinity } ?: maxWidth

        val collapsedHeight = minOf(maxWidth, availableHeight)
        val height by animateDpAsState(
            targetValue = if (isLyricsShown) {
                availableHeight
            } else {
                collapsedHeight
            },
            animationSpec = tween(
                durationMillis = Constants.Player.LYRICS_TRANSITION_DURATION,
                easing = FastOutSlowInEasing
            ),
            label = "topPlayerHeight"
        )

        val videoMode by PlayerManager.videoMode.collectAsState()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            if (!isLyricsShown && videoMode) {
                VideoSurface(modifier = Modifier.fillMaxSize())
            } else if (!isLyricsShown) {
                Thumbnail(
                    href = currentSong?.thumbnailHref.toString(),
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Card(
                    shape = RoundedCornerShape(16.dp), modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        when (lyricsState) {
                            is LyricsState.Loaded -> {
                                val lyrics = lyricsState.data
                                if (lyrics == null) {
                                    Text(
                                        stringResource(R.string.no_lyrics_found),
                                        style = MaterialTheme.typography.headlineSmall,
                                        textAlign = TextAlign.Center
                                    )
                                } else {
                                    LyricsDisplay(lyrics = lyrics, positionMs = positionMs)
                                }

                            }

                            LyricsState.Unloaded -> {
                                LoadingAnimation()
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Attaches the session player's video output to a SurfaceView.
 * Detaching on dispose keeps audio playing in music-only mode.
 */
@Composable
private fun VideoSurface(modifier: Modifier = Modifier) {
    val controller by PlayerManager.controllerState.collectAsState()
    var aspectRatio by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableFloatStateOf(16f / 9f)
    }

    DisposableEffect(controller) {
        val player = controller
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    aspectRatio = videoSize.width.toFloat() / videoSize.height
                }
            }
        }
        player?.addListener(listener)
        onDispose { player?.removeListener(listener) }
    }

    Box(
        modifier = modifier.background(androidx.compose.ui.graphics.Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { context -> SurfaceView(context) },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio),
            update = { surfaceView ->
                controller?.setVideoSurfaceView(surfaceView)
            },
            onRelease = { surfaceView ->
                controller?.clearVideoSurfaceView(surfaceView)
            },
        )
    }
}
