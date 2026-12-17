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
                title = cleanTitle(song.title),
                artist = cleanArtist(song.artists),
                durationMs = durationSeconds * 1_000L
            )
        }

        /**
         * Regular YouTube titles carry decorations that lyrics
         * databases do not: "(Official Video)", "[Official Audio]",
         * " | Official MV", " (Lyrics)", feat. credits, etc.
         */
        internal fun cleanTitle(raw: String): String {
            var title = raw
            title = BRACKET_DECORATION.replace(title, "")
            title = PIPE_DECORATION.replace(title, "")
            title = FEAT_CREDIT.replace(title, "")
            return title.replace(WHITESPACE, " ").trim(' ', '-', '–', '|')
        }

        internal fun cleanArtist(raw: String): String {
            var artist = raw
                .removeSuffix(" - Topic")
                .removeSuffix("VEVO")
                .trim()
            // "Artist1, Artist2 & Artist3" -> primary artist only,
            // which is how lyrics databases index the track.
            artist = artist.split(',', '&').first().trim()
            artist = FEAT_CREDIT.replace(artist, "").trim()
            return artist
        }

        private val BRACKET_DECORATION = Regex(
            """[\[(][^\])]*(official|lyrics?|audio|video|mv|m/v|visualizer|hd|4k|remaster(ed)?|explicit)[^\])]*[\])]""",
            RegexOption.IGNORE_CASE
        )
        private val PIPE_DECORATION = Regex(
            """\s*\|.*$"""
        )
        private val FEAT_CREDIT = Regex(
            """\s*\(?\b(feat\.?|ft\.?|featuring)\b.*$""",
            RegexOption.IGNORE_CASE
        )
        private val WHITESPACE = Regex("""\s+""")
    }
}
