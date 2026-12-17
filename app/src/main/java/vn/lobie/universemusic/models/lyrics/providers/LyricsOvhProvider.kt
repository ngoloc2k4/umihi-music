package vn.lobie.universemusic.models.lyrics.providers

import vn.lobie.universemusic.BuildConfig
import vn.lobie.universemusic.core.UniverseHttpClient
import vn.lobie.universemusic.core.helpers.LogHelper
import vn.lobie.universemusic.models.lyrics.Lyrics
import vn.lobie.universemusic.models.lyrics.LyricsProvider
import vn.lobie.universemusic.models.lyrics.LyricsQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

@Serializable
private data class LyricsOvhResponse(
    val lyrics: String? = null,
    val error: String? = null,
)

/**
 * lyrics.ovh: free, no API key, plain (unsynced) lyrics.
 * Used as an additional backup source after the synced providers.
 */
class LyricsOvhProvider(
    private val json: Json = Json { ignoreUnknownKeys = true }
) : LyricsProvider {

    override val name = "lyrics.ovh"

    override suspend fun getLyrics(query: LyricsQuery): Lyrics? =
        withContext(Dispatchers.IO) {
            if (query.artist.isBlank() || query.title.isBlank()) {
                return@withContext null
            }
            try {
                val url = "https://api.lyrics.ovh/v1".toHttpUrl().newBuilder()
                    .addPathSegment(query.artist)
                    .addPathSegment(query.title)
                    .build()
                val request = Request.Builder()
                    .header("User-Agent", USER_AGENT)
                    .url(url)
                    .build()
                UniverseHttpClient.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@use null
                    }
                    val plain = json.decodeFromString<LyricsOvhResponse>(
                        response.body.string()
                    ).lyrics?.takeIf { it.isNotBlank() } ?: return@use null
                    Lyrics(lines = emptyList(), unsyncedLyrics = plain)
                }
            } catch (e: Exception) {
                LogHelper.printe(e.message.toString())
                null
            }
        }

    companion object {
        private const val USER_AGENT =
            "Universe Music v${BuildConfig.VERSION_NAME} (https://github.com/ngoloc2k4/universe-music)"
    }
}
