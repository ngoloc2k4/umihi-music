package vn.lobie.universemusic.audio

import android.app.Application
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.core.youtube.YoutubeDataExtractor
import vn.lobie.universemusic.models.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * Builds one merged source per song: best audio plus every video
 * rendition (144p-1080p). Music-only vs video is then just track
 * selection on the same timeline, so toggling never seeks, never
 * re-resolves and never restarts the audio. A disabled video track
 * is not downloaded. Downloaded/local songs stay audio-only.
 */
@OptIn(UnstableApi::class)
class UniverseMediaSourceFactory(
    private val application: Application,
    private val cacheDataSourceFactory: DataSource.Factory,
) : MediaSource.Factory {

    private val progressiveFactory = ProgressiveMediaSource.Factory(cacheDataSourceFactory)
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
        val formats = runBlocking(Dispatchers.IO) {
            YoutubeDataExtractor.getSongStreams(application, song)
        }

        fun source(url: String, cacheKey: String): MediaSource {
            val itemUri = if (url.startsWith("/")) {
                android.net.Uri.fromFile(File(url))
            } else {
                url.toUri()
            }
            val item = MediaItem.Builder()
                .setUri(itemUri)
                .setCustomCacheKey(cacheKey)
                .build()
            return progressiveFactory.createMediaSource(item)
        }

        val audio = source(formats.audioUrl, "${song.youtubeId}-audio")
        if (formats.videos.isEmpty()) return audio
        val videos = formats.videos.map { rendition ->
            source(rendition.url, "${song.youtubeId}-v${rendition.height}")
        }
        return MergingMediaSource(audio, *videos.toTypedArray())
    }
}
