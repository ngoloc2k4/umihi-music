package vn.lobie.universemusic.data.repositories

import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.lyrics.Lyrics
import vn.lobie.universemusic.models.lyrics.LyricsQuery
import vn.lobie.universemusic.models.lyrics.providers.BetterLyricsProvider
import vn.lobie.universemusic.models.lyrics.providers.LrcLibProvider

class LyricsRepository {
    suspend fun getLyrics(song: Song): Lyrics? {
        val query = LyricsQuery.fromSong(song)
        for (provider in ORDER) {
            val lyrics = provider.getLyrics(query)

            if (lyrics != null) {
                return lyrics
            }
        }
        return null
    }

    companion object {
        private val ORDER = listOf(
            LrcLibProvider(),
            BetterLyricsProvider(),
        )
    }
}
