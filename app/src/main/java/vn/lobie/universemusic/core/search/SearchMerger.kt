package vn.lobie.universemusic.core.search

import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.enums.SongSource
import java.text.Normalizer

/**
 * Merges search results from several sources into one list ranked
 * by relevance, not by source: position within its source,
 * accent-insensitive whole-word title/artist match against the
 * query, and a small YouTube Music boost so the music version
 * wins ties. Duplicates by videoId keep the first source's copy.
 */
object SearchMerger {
    fun merge(query: String, vararg sources: List<Song>): List<Song> {
        val tokens = normalize(query).split(' ').filter { it.isNotBlank() }
        val seen = HashSet<String>()
        val scored = mutableListOf<Pair<Double, Song>>()
        for (source in sources) {
            source.forEachIndexed { index, song ->
                if (song.youtubeId.isBlank() || !seen.add(song.youtubeId)) {
                    return@forEachIndexed
                }
                scored.add(score(song, index, tokens) to song)
            }
        }
        return scored.sortedByDescending { it.first }.map { it.second }
    }

    private fun score(song: Song, index: Int, tokens: List<String>): Double {
        var score = 100.0 / (index + 1)
        if (song.source == SongSource.YOUTUBE_MUSIC) score += 15.0
        if (tokens.isNotEmpty()) {
            val title = normalize(song.title)
            val titleWords = title.split(' ').toSet()
            val artistWords = normalize(song.artists).split(' ').toSet()
            score += 60.0 * tokens.count { it in titleWords } / tokens.size
            score += 25.0 * tokens.count { it in artistWords } / tokens.size
            if (title.startsWith(tokens.first())) score += 20.0
        }
        return score
    }

    internal fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('đ', 'd')
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex(" +"), " ")
            .trim()
}
