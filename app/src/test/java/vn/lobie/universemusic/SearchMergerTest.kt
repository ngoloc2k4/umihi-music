package vn.lobie.universemusic

import org.junit.Assert.assertEquals
import org.junit.Test
import vn.lobie.universemusic.core.search.SearchMerger
import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.enums.SongSource

class SearchMergerTest {
    private fun song(id: String, title: String, source: SongSource) =
        Song(youtubeId = id, title = title).apply { this.source = source }

    @Test
    fun `relevance beats source order, duplicates keep music copy`() {
        val merged = SearchMerger.merge(
            "son tung",
            listOf(
                song("a", "Random Track", SongSource.YOUTUBE_MUSIC),
                song("b", "Son Tung M-TP", SongSource.YOUTUBE_MUSIC),
            ),
            listOf(
                song("b", "Son Tung M-TP", SongSource.YOUTUBE_VIDEO),
                song("c", "Sơn Tùng Official Video", SongSource.YOUTUBE_VIDEO),
            ),
        )
        assertEquals(listOf("b", "c", "a"), merged.map { it.youtubeId })
        assertEquals(SongSource.YOUTUBE_MUSIC, merged.first().source)
    }

    @Test
    fun `blank ids are dropped`() {
        val merged = SearchMerger.merge(
            "x",
            listOf(song("", "", SongSource.YOUTUBE_VIDEO)),
        )
        assertEquals(emptyList<Song>(), merged)
    }
}
