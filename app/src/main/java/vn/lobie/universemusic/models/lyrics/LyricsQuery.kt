package vn.lobie.universemusic.models.lyrics

import vn.lobie.universemusic.models.Song

data class LyricsQuery(
    val title: String,
    val artist: String,
    val durationMs: Long,
    val album: String = "",
) {
    companion object {
        fun fromSong(song: Song): LyricsQuery {
            val durationSeconds = song.durationSeconds ?: 0
            return LyricsQuery(
                title = song.title,
                artist = song.artists,
                durationMs = durationSeconds * 1_000L
            )
        }
    }
}