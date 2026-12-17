package vn.lobie.universemusic

import org.junit.Assert.assertEquals
import org.junit.Test
import vn.lobie.universemusic.core.youtube.StreamFormats
import vn.lobie.universemusic.core.youtube.VideoRendition

class StreamFormatsTest {
    private fun rendition(height: Int, mime: String, bitrate: Int) =
        VideoRendition(height, height * 16 / 9, bitrate, mime, "https://example.com/$height")

    @Test
    fun `one rendition per height, avc preferred, capped at 1080`() {
        val selected = StreamFormats.selectRenditions(
            listOf(
                rendition(720, "video/webm; codecs=vp9", 2_000_000),
                rendition(720, "video/mp4; codecs=avc1", 1_500_000),
                rendition(360, "video/mp4; codecs=avc1", 600_000),
                rendition(1440, "video/webm; codecs=vp9", 8_000_000),
                rendition(1080, "video/mp4; codecs=avc1", 4_000_000),
            )
        )
        assertEquals(listOf(360, 720, 1080), selected.map { it.height })
        assertEquals("video/mp4; codecs=avc1", selected[1].mimeType)
    }
}
