package vn.lobie.universemusic.data.repositories

import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.lyrics.Lyrics
import vn.lobie.universemusic.models.lyrics.LyricsProvider
import vn.lobie.universemusic.models.lyrics.LyricsQuery
import vn.lobie.universemusic.models.lyrics.providers.BetterLyricsProvider
import vn.lobie.universemusic.models.lyrics.providers.LrcLibProvider
import vn.lobie.universemusic.models.lyrics.providers.LyricsOvhProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Multi-source free lyrics: LRCLIB and BetterLyrics (synced) plus
 * lyrics.ovh (plain) run in parallel. A synced result always wins;
 * otherwise the first plain result in provider order is used. One
 * provider failing or timing out never blocks the others.
 */
class LyricsRepository(
    private val providers: List<LyricsProvider> = ORDER
) {
    suspend fun getLyrics(song: Song): Lyrics? = coroutineScope {
        val query = LyricsQuery.fromSong(song)
        val deferred = providers.map { provider ->
            async {
                runCatching {
                    withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                        provider.getLyrics(query)
                    }
                }.getOrNull()
            }
        }
        val results = deferred.map { it.await() }
        results.firstOrNull { it?.hasSynced == true }
            ?: results.firstOrNull { it != null }
    }

    companion object {
        private const val PROVIDER_TIMEOUT_MS = 8_000L
        private val ORDER = listOf(
            LrcLibProvider(),
            BetterLyricsProvider(),
            LyricsOvhProvider(),
        )
    }
}
