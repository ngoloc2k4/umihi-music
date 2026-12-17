package vn.lobie.universemusic.core.youtube

import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.core.UniverseHttpClient
import vn.lobie.universemusic.core.youtube.YoutubeAuthHelper.applyHeaders
import vn.lobie.universemusic.models.PlaylistInfo
import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.UniverseSettings
import vn.lobie.universemusic.models.enums.Privacy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

object YoutubeApiClient {
    suspend fun browse(browseId: String, settings: UniverseSettings, fields: String? = null): String {
        return requestWithContext(
            url = Constants.YoutubeApi.Browse.URL,
            idName = "browseId",
            id = browseId,
            settings = settings,
            fields = fields,
        )
    }

    suspend fun requestContinuation(
        continuationToken: String,
        settings: UniverseSettings,
        fields: String? = null,
    ): String {
        return requestWithContext(
            url = Constants.YoutubeApi.Browse.URL,
            idName = "continuation",
            id = continuationToken,
            settings = settings,
            fields = fields,
        )
    }


    suspend fun createPlaylist(
        title: String,
        description: String,
        privacy: Privacy,
        songs: List<Song> = listOf(),
        settings: UniverseSettings
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(
            idName = null,
            id = null,
            settings = settings
        )

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put("title", title)
            put("description", description)
            put("privacyStatus", privacy.value)

            put(
                "videoIds",
                buildJsonArray {
                    songs.forEach { add(it.youtubeId) }
                }
            )
        }

        return requestWithBody(
            url = Constants.YoutubeApi.Create.URL,
            body = body,
            settings = settings
        )
    }

    suspend fun deletePlaylist(
        playlist: PlaylistInfo,
        settings: UniverseSettings
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(
            idName = null,
            id = null,
            settings = settings
        )

        val playlistId = playlist.id.removePrefix("VL")

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put("playlistId", playlistId)
        }


        return requestWithBody(
            url = Constants.YoutubeApi.Delete.URL,
            body = body,
            settings = settings
        )
    }

    suspend fun editPlaylist(
        playlistId: String,
        settings: UniverseSettings,
        title: String? = null,
        description: String? = null,
        privacy: Privacy? = null,
        videoIdsToAdd: List<String>? = null,
        videosToRemove: List<Pair<String, String?>>? = null,
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(
            idName = null,
            id = null,
            settings = settings
        )

        val strippedPlaylistId = playlistId.removePrefix("VL")

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put("playlistId", strippedPlaylistId)

            put(
                "actions",
                buildJsonArray {
                    title?.let {
                        add(
                            buildJsonObject {
                                put("action", "ACTION_SET_PLAYLIST_NAME")
                                put("playlistName", it)
                            }
                        )
                    }
                    description?.let {
                        add(
                            buildJsonObject {
                                put("action", "ACTION_SET_PLAYLIST_DESCRIPTION")
                                put("playlistDescription", it)
                            }
                        )
                    }
                    privacy?.let {
                        add(
                            buildJsonObject {
                                put("action", "ACTION_SET_PLAYLIST_PRIVACY")
                                put("playlistPrivacy", "PRIVACY_${it.value}")
                            }
                        )
                    }
                    videoIdsToAdd?.forEach { videoId ->
                        add(
                            buildJsonObject {
                                put("action", "ACTION_ADD_VIDEO")
                                put("addedVideoId", videoId)
                            }
                        )
                    }
                    videosToRemove?.forEach { (videoId, setVideoId) ->
                        add(
                            buildJsonObject {
                                put("action", "ACTION_REMOVE_VIDEO")
                                put("removedVideoId", videoId)
                                if (setVideoId != null) {
                                    put("setVideoId", setVideoId)
                                }
                            }
                        )
                    }
                }
            )
        }

        return requestWithBody(
            url = Constants.YoutubeApi.Edit.URL,
            body = body,
            settings = settings
        )
    }

    suspend fun getPlayerInfo(
        videoId: String,
        client: JsonObject? = null,
        visitorData: String? = null,
        settings: UniverseSettings? = null,
        fields: String? = null,
        includePlaybackContext: Boolean = false,
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(
            idName = "videoId",
            id = videoId,
            settings = settings,
            client = client,
            visitorData = visitorData,
        )

        val body = if (includePlaybackContext) {
            buildJsonObject {
                baseBody.forEach { (key, value) -> put(key, value) }
                put(
                    "playbackContext",
                    buildJsonObject {
                        put(
                            "adPlaybackContext",
                            buildJsonObject {
                                put("pyv", true)
                            }
                        )
                    }
                )
            }
        } else {
            baseBody
        }

        return requestWithBody(
            url = Constants.YoutubeApi.PlayerInfo.URL,
            body = body,
            settings = settings,
            client = client,
            visitorData = visitorData,
            fields = fields,
        )
    }


    suspend fun getMix(
        settings: UniverseSettings,
        videoId: String? = null,
        playlistId: String? = null,
    ): String {
        require(videoId != null || playlistId != null) {
            "A videoId or a playlistId is required to start a mix"
        }

        val baseBody = YoutubeAuthHelper.buildContextBody(
            idName = null,
            id = null,
            settings = settings
        )

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put("enablePersistentPlaylistPanel", true)
            put("tunerSettingValue", "AUTOMIX_SETTING_NORMAL")
            put("params", "wAEB")
            put("isAudioOnly", true)
            put("queueContextParams", "")

            if (videoId != null) {
                put("videoId", videoId)
                put("playlistId", "RDAMVM$videoId")
            } else if (playlistId != null) {
                val sourceId = playlistId.removePrefix("VL")
                put(
                    "playlistId",
                    if (sourceId.startsWith("RDAMPL")) {
                        sourceId
                    } else {
                        "RDAMPL$sourceId"
                    }
                )
            }
        }

        return requestWithBody(
            url = Constants.YoutubeApi.Next.URL,
            body = body,
            settings = settings
        )
    }

    suspend fun getMixContinuation(continuation: String, settings: UniverseSettings): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(
            idName = null,
            id = null,
            settings = settings
        )

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put("continuation", continuation)
        }

        return requestWithBody(
            url = Constants.YoutubeApi.Next.URL,
            body = body,
            settings = settings
        )
    }

    suspend fun setLike(
        videoId: String,
        liked: Boolean,
        settings: UniverseSettings
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(
            idName = null,
            id = null,
            settings = settings
        )

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put(
                "target",
                buildJsonObject {
                    put("videoId", videoId)
                }
            )
        }

        val url = if (liked) {
            Constants.YoutubeApi.Like.LIKE_URL
        } else {
            Constants.YoutubeApi.Like.REMOVE_LIKE_URL
        }

        return requestWithBody(
            url = url,
            body = body,
            settings = settings
        )
    }

    suspend fun removePlaylistFromLibrary(
        playlist: PlaylistInfo,
        settings: UniverseSettings
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(
            idName = null,
            id = null,
            settings = settings
        )

        val playlistId = playlist.id.removePrefix("VL")

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put(
                "target",
                buildJsonObject {
                    put("playlistId", playlistId)
                }
            )
        }

        return requestWithBody(
            url = Constants.YoutubeApi.Like.REMOVE_LIKE_URL,
            body = body,
            settings = settings
        )
    }

    suspend fun getAddToPlaylists(
        videoId: String,
        settings: UniverseSettings
    ): String {
        val baseBody = YoutubeAuthHelper.buildContextBody(
            idName = null,
            id = null,
            settings = settings
        )

        val body = buildJsonObject {
            baseBody.forEach { (key, value) ->
                put(key, value)
            }

            put(
                "videoIds",
                buildJsonArray {
                    add(videoId)
                }
            )
            put("excludeWatchLater", false)
        }

        return requestWithBody(
            url = Constants.YoutubeApi.GetAddToPlaylist.URL,
            body = body,
            settings = settings
        )
    }

    suspend fun searchAutoComplete(query: String): String {
        return requestWithContext(
            url = Constants.YoutubeApi.SearchAutocomplete.URL,
            idName = "input",
            id = query
        )
    }


    suspend fun search(query: String): String {
        return requestWithContext(
            url = Constants.YoutubeApi.Search.URL,
            idName = "query",
            id = query,
            params = Constants.YoutubeApi.Search.FILTER
        )
    }

    /** Unfiltered YouTube Music search: top result card + shelves, like the YTM app. */
    suspend fun searchAll(query: String): String {
        return requestWithContext(
            url = Constants.YoutubeApi.Search.URL,
            idName = "query",
            id = query
        )
    }

    /** Regular YouTube search (WEB client): videos not on YouTube Music. */
    suspend fun searchRegular(query: String): String {
        return requestWithContext(
            url = Constants.YoutubeApi.Search.REGULAR_URL,
            idName = "query",
            id = query,
            client = Constants.YoutubeApi.Client.WEB,
            params = Constants.YoutubeApi.Search.REGULAR_FILTER
        )
    }

    /** Backup search via public Invidious instances, tried in order. */
    suspend fun searchInvidious(query: String): String = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        for (instance in Constants.YoutubeApi.Invidious.INSTANCES) {
            try {
                val url = "$instance/api/v1/search".toHttpUrl().newBuilder()
                    .addQueryParameter("q", query)
                    .addQueryParameter("type", "video")
                    .build()
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", Constants.YoutubeApi.USER_AGENT)
                    .build()
                UniverseHttpClient.client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Invidious $instance HTTP ${response.code}")
                    }
                    return@withContext response.body.string()
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("All Invidious instances failed")
    }

    private suspend fun requestWithBody(
        url: String,
        body: Any,
        settings: UniverseSettings? = null,
        client: JsonObject? = null,
        visitorData: String? = null,
        fields: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val mediaType = "application/json; charset=utf-8".toMediaType()

        val requestBody = body
            .toString()
            .toRequestBody(mediaType)

        val httpUrl = if (fields != null) {
            url.toHttpUrl().newBuilder()
                .addQueryParameter($$"$fields", fields)
                .build()
        } else {
            url.toHttpUrl()
        }

        val request = Request.Builder()
            .url(httpUrl)
            .post(requestBody)
            .applyHeaders(httpUrl, settings, visitorData, client)
            .build()

        UniverseHttpClient.client
            .newCall(request)
            .execute()
            .use { response ->
                if (!response.isSuccessful) {
                    val bodyPreview = response.body.string().take(500)
                    throw IOException(
                        "HTTP ${response.code}: ${response.message} — body=$bodyPreview"
                    )
                }

                response.body.string()
            }
    }

    private suspend fun requestWithContext(
        url: String,
        idName: String,
        id: String,
        settings: UniverseSettings? = null,
        client: JsonObject? = null,
        visitorData: String? = null,
        fields: String? = null,
        params: String? = null,
    ): String {
        val body = YoutubeAuthHelper.buildContextBody(
            idName,
            id,
            settings,
            client,
            visitorData,
            params
        )

        return requestWithBody(
            url = url,
            body = body,
            settings = settings,
            client = client,
            visitorData = visitorData,
            fields = fields,
        )
    }
}
