package vn.lobie.universemusic

import org.junit.Assert.assertEquals
import org.junit.Test
import vn.lobie.universemusic.models.lyrics.LyricsQuery

class LyricsQueryTest {
    @Test
    fun `official video decorations are stripped`() {
        assertEquals(
            "Nơi Này Có Anh",
            LyricsQuery.cleanTitle("Nơi Này Có Anh (Official Music Video)")
        )
        assertEquals(
            "Shape of You",
            LyricsQuery.cleanTitle("Shape of You [Official Audio] | Ed Sheeran")
        )
        assertEquals(
            "Levitating",
            LyricsQuery.cleanTitle("Levitating (feat. DaBaby) (Official Lyrics Video)")
        )
    }

    @Test
    fun `artist is reduced to primary name`() {
        assertEquals("Sơn Tùng M-TP", LyricsQuery.cleanArtist("Sơn Tùng M-TP - Topic"))
        assertEquals("Ed Sheeran", LyricsQuery.cleanArtist("Ed SheeranVEVO"))
        assertEquals("Dua Lipa", LyricsQuery.cleanArtist("Dua Lipa, DaBaby"))
    }
}
