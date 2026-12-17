package vn.lobie.universemusic.core.search

import vn.lobie.universemusic.models.Song

/**
 * Merges multi-source search results the LiteMusic way: primary source
 * first, then backup-source items that are not already present.
 * Deduplication is by YouTube video id, so a track found on YouTube
 * Music keeps its music metadata instead of the plain video entry.
 */
object SearchMerger {
    fun merge(vararg sources: List<Song>): List<Song> {
        val seen = HashSet<String>()
        val merged = mutableListOf<Song>()
        for (source in sources) {
            for (song in source) {
                if (song.youtubeId.isNotBlank() && seen.add(song.youtubeId)) {
                    merged.add(song)
                }
            }
        }
        return merged
    }
}
