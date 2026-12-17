package vn.lobie.universemusic.audio

import android.app.Application
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.core.helpers.LogHelper
import vn.lobie.universemusic.core.managers.PlayerManager
import vn.lobie.universemusic.core.youtube.StreamFormats
import vn.lobie.universemusic.core.youtube.YoutubeDataExtractor
import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.enums.VideoQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Builds one merged source per song: best audio plus the single
 * video rendition matching the selected quality (Auto caps at
 * 360p). Music-only vs video stays a track-selection change on
 * the same timeline; changing quality rebuilds the current source
 * at the same position.
 *
 * Stream URLs are resolved lazily by [ResolvingDataSource] when a
 * source actually opens on a loader thread. Resolving eagerly in
 * createMediaSource blocked the calling thread on network for
 * every queued item: the player froze for seconds on open, audio
 * eventually started, then the process died.
 */
@OptIn(UnstableApi::class)
class UniverseMediaSourceFactory(
    private val application: Application,
    cacheDataSourceFactory: DataSource.Factory,
) : MediaSource.Factory {

    private val formatsCache = ConcurrentHashMap<String, StreamFormats>()

    private val resolvingFactory = ResolvingDataSource.Factory(
        cacheDataSourceFactory
    ) { dataSpec -> resolve(dataSpec) }

    private val progressiveFactory = ProgressiveMediaSource.Factory(resolvingFactory)
    private val defaultFactory = DefaultMediaSourceFactory(cacheDataSourceFactory)

    override fun setDrmSessionManagerProvider(
        drmSessionManagerProvider: androidx.media3.exoplayer.drm.DrmSessionManagerProvider
    ): MediaSource.Factory = this

    override fun setLoadErrorHandlingPolicy(
        loadErrorHandlingPolicy: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
    ): MediaSource.Factory = this

    override fun getSupportedTypes(): IntArray = defaultFactory.supportedTypes

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val uri = mediaItem.localConfiguration?.uri?.toString().orEmpty()
        if (!uri.startsWith(Constants.YoutubeApi.YOUTUBE_URL_PREFIX)) {
            return defaultFactory.createMediaSource(mediaItem)
        }
        val song = Song.createFromYoutubeUrl(uri)

        fun source(kind: String): MediaSource {
            // Child items must carry the song metadata: ExoPlayer
            // reports the merged source's first child as the
            // current item, so blank children blanked the player,
            // queue, mini player and lock screen.
            val item = MediaItem.Builder()
                .setUri(uri)
                .setMediaId(mediaItem.mediaId)
                .setMediaMetadata(mediaItem.mediaMetadata)
                .setCustomCacheKey("${song.youtubeId}-$kind")
                .build()
            return progressiveFactory.createMediaSource(item)
        }

        // Music-only: do not even open the video stream.
        // Toggling video on rebuilds the current source.
        return if (PlayerManager.videoMode.value) {
            MergingMediaSource(source("audio"), source("video"))
        } else {
            source("audio")
        }
    }

    /**
     * Runs on a loader thread when playback actually opens the
     * source. The cache key says which stream is wanted; resolved
     * formats are cached per song so audio and video share one
     * player-info request.
     */
    private fun resolve(dataSpec: DataSpec): DataSpec {
        val cacheKey = dataSpec.key.orEmpty()
        val videoId = cacheKey.substringBeforeLast('-')
        val kind = cacheKey.substringAfterLast('-')
        if (videoId.isBlank() || (kind != "audio" && kind != "video")) {
            return dataSpec
        }
        val formats = formatsCache[videoId] ?: runBlocking(Dispatchers.IO) {
            LogHelper.printd("Resolving streams for $videoId ($kind)")
            YoutubeDataExtractor.getSongStreams(
                application,
                Song(youtubeId = videoId)
            )
        }.also { formatsCache[videoId] = it }

        val url = if (kind == "audio" || formats.videos.isEmpty()) {
            formats.audioUrl
        } else {
            val quality = PlayerManager.videoQuality.value
            val maxHeight = if (quality == VideoQuality.AUTO) 360 else quality.maxHeight
            val rendition = formats.videos
                .filter { it.height <= maxHeight }
                .maxByOrNull { it.height }
                ?: formats.videos.minByOrNull { it.height }
            rendition?.url ?: formats.audioUrl
        }
        val resolvedUri = if (url.startsWith("/")) {
            android.net.Uri.fromFile(File(url))
        } else {
            url.toUri()
        }
        return dataSpec.buildUpon().setUri(resolvedUri).build()
    }
}
