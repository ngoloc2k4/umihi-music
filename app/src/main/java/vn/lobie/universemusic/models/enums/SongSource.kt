package vn.lobie.universemusic.models.enums

/**
 * Where a search result came from. YouTube Music is the primary source;
 * regular YouTube catches videos that are not tagged/available as music,
 * and Invidious is the backup source when InnerTube search fails or
 * returns nothing (modelled on LiteMusic's multi-source search).
 */
enum class SongSource(val label: String) {
    YOUTUBE_MUSIC("YouTube Music"),
    YOUTUBE_VIDEO("YouTube"),
    INVIDIOUS("Invidious"),
}
