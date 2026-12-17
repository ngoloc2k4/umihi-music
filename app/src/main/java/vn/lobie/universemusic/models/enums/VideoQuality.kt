package vn.lobie.universemusic.models.enums

/** Maximum video height when video mode is on; AUTO lets ExoPlayer pick. */
enum class VideoQuality(val maxHeight: Int, val label: String) {
    AUTO(0, "Auto"),
    P144(144, "144p"),
    P240(240, "240p"),
    P360(360, "360p"),
    P480(480, "480p"),
    P720(720, "720p"),
    P1080(1080, "1080p"),
}
