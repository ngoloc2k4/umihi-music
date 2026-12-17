package vn.lobie.universemusic

import org.junit.Assert.assertEquals
import org.junit.Test
import vn.lobie.universemusic.core.search.SearchMerger
import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.enums.SongSource

class SearchMergerTest {
    private fun song(id: String, source: SongSource) =
        Song(youtubeId = id, title = id).apply { this.source = source }

    @Test
    fun `music results first, regular duplicates dropped`() {
        val merged = SearchMerger.merge(
            listOf(song("a", SongSource.YOUTUBE_MUSIC), song("b", SongSource.YOUTUBE_MUSIC)),
            listOf(song("b", SongSource.YOUTUBE_VIDEO), song("c", SongSource.YOUTUBE_VIDEO)),
        )
        assertEquals(listOf("a", "b", "c"), merged.map { it.youtubeId })
        assertEquals(SongSource.YOUTUBE_MUSIC, merged[1].source)
    }

    @Test
    fun `blank ids are dropped`() {
        val merged = SearchMerger.merge(listOf(song("", SongSource.YOUTUBE_VIDEO)))
        assertEquals(emptyList<Song>(), merged)
    }
}
