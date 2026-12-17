package vn.lobie.universemusic.core.youtube

data class VideoRendition(
    val height: Int,
    val width: Int,
    val bitrate: Int,
    val mimeType: String,
    val url: String,
)

/**
 * Audio plus every video rendition from one player response. The
 * media source merges them, so switching between music-only and
 * video is a track-selection change on the same timeline: no seek,
 * no re-resolve, no restart of the audio.
 */
data class StreamFormats(
    val audioUrl: String,
    val videos: List<VideoRendition>,
) {
    companion object {
        /**
         * One rendition per height, capped at 1080p, preferring
         * AVC (mp4) for decoder compatibility, then bitrate.
         */
        fun selectRenditions(all: List<VideoRendition>): List<VideoRendition> =
            all.filter { it.height in 144..1080 && it.url.isNotBlank() }
                .groupBy { it.height }
                .values
                .map { group ->
                    group.maxWithOrNull(
                        compareBy<VideoRendition> { it.mimeType.contains("avc") }
                            .thenBy { it.bitrate }
                    )!!
                }
                .sortedBy { it.height }
    }
}
