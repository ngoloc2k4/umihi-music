package vn.lobie.universemusic.data.datasources

import vn.lobie.universemusic.core.search.SearchMerger
import vn.lobie.universemusic.core.youtube.YoutubeApiClient
import vn.lobie.universemusic.core.youtube.YoutubeDataExtractor
import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.UniverseSettings
import vn.lobie.universemusic.models.youtube.MixPage
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

class SongDataSource {
    suspend fun getSongInfo(songId: String): Song {
        return YoutubeDataExtractor.extractSongInfo(
            YoutubeApiClient.getPlayerInfo(
                songId,
                //  fields = Constants.YoutubeApi.PlayerInfo.Fields.SONG_INFO
            )
        )
    }

    suspend fun getMix(
        settings: UniverseSettings,
        videoId: String? = null,
        playlistId: String? = null,
    ): MixPage {
        return YoutubeDataExtractor.extractMixPage(
            YoutubeApiClient.getMix(
                settings = settings,
                videoId = videoId,
                playlistId = playlistId
            )
        )
    }

    suspend fun getMixContinuation(
        continuation: String,
        settings: UniverseSettings
    ): MixPage {
        return YoutubeDataExtractor.extractMixPage(
            YoutubeApiClient.getMixContinuation(continuation, settings)
        )
    }

    suspend fun searchAutoComplete(query: String): List<String> {
        return YoutubeDataExtractor.extractSearchAutocompleteResults(
            YoutubeApiClient.searchAutoComplete(
                query
            )
        )
    }

    /**
     * Multi-source search, modelled on LiteMusic:
     * YouTube Music and regular YouTube run in parallel (regular
     * YouTube catches videos not tagged/available as music), results
     * are merged with YouTube Music first and deduplicated by video
     * id. If both InnerTube sources fail or return nothing, Invidious
     * instances are the backup source. One source failing never fails
     * the whole search while another source has results.
     */
    /**
     * A long, sentence-like query is treated as lyrics: search
     * YouTube for the exact phrase (quoted), which surfaces the
     * song whose lyrics/description contain it, and put those hits
     * first. Free lyrics APIs do not offer lyrics-text search.
     */
    internal fun isLyricsQuery(query: String): Boolean {
        val words = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return words.size >= 6
    }

    private suspend fun searchByLyrics(query: String): List<Song> =
        coroutineScope {
            val phrase = "\"" + query.trim().trim('.', '…') + "\""
            val music = async {
                runCatching {
                    withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                        YoutubeDataExtractor.extractSearchResultsAll(
                            YoutubeApiClient.searchAll(query)
                        )
                    }
                }.getOrNull().orEmpty()
            }
            val regular = async {
                runCatching {
                    withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                        YoutubeDataExtractor.extractRegularSearchResults(
                            YoutubeApiClient.searchRegular(phrase)
                        )
                    }
                }.getOrNull().orEmpty()
            }
            SearchMerger.merge(query, music.await(), regular.await())
                .take(5)
        }

    suspend fun search(query: String): List<Song> = coroutineScope {
        val musicDeferred = async {
            runCatching {
                withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                    YoutubeDataExtractor.extractSearchResultsAll(
                        YoutubeApiClient.searchAll(query)
                    ).ifEmpty {
                        YoutubeDataExtractor.extractSearchResults(
                            YoutubeApiClient.search(query)
                        )
                    }
                }
            }.getOrNull().orEmpty()
        }
        val regularDeferred = async {
            runCatching {
                withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                    YoutubeDataExtractor.extractRegularSearchResults(
                        YoutubeApiClient.searchRegular(query)
                    )
                }
            }.getOrNull().orEmpty()
        }

        val merged = SearchMerger.merge(
            query, musicDeferred.await(), regularDeferred.await()
        )
        if (isLyricsQuery(query)) {
            val lyricHits = searchByLyrics(query)
            if (lyricHits.isNotEmpty()) {
                val hitIds = lyricHits.map { it.youtubeId }.toSet()
                return@coroutineScope lyricHits +
                    merged.filter { it.youtubeId !in hitIds }
            }
        }
        if (merged.isNotEmpty()) {
            return@coroutineScope merged
        }

        // Backup source: Invidious public instances.
        runCatching {
            withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                YoutubeDataExtractor.extractInvidiousSearchResults(
                    YoutubeApiClient.searchInvidious(query)
                )
            }
        }.getOrNull().orEmpty()
    }

    private companion object {
        const val SEARCH_TIMEOUT_MS = 10_000L
    }
}
