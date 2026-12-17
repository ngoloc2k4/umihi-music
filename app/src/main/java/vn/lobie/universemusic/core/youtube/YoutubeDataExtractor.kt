package vn.lobie.universemusic.core.youtube

import android.content.Context
import android.widget.Toast
import androidx.core.net.toUri
import vn.lobie.universemusic.R
import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.core.UniverseHttpClient
import vn.lobie.universemusic.core.helpers.LogHelper.printd
import vn.lobie.universemusic.core.helpers.LogHelper.printe
import vn.lobie.universemusic.core.helpers.UniverseHelper.safeArray
import vn.lobie.universemusic.core.helpers.UniverseHelper.safeObject
import vn.lobie.universemusic.data.database.AppDatabase
import vn.lobie.universemusic.extensions.getClientName
import vn.lobie.universemusic.extensions.toTimeString
import vn.lobie.universemusic.models.AddToPlaylistOption
import vn.lobie.universemusic.models.PlaylistInfo
import vn.lobie.universemusic.models.PlaylistType
import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.enums.SongSource
import vn.lobie.universemusic.models.UniverseSettings
import vn.lobie.universemusic.models.youtube.MixPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import org.schabi.newpipe.extractor.ServiceList
import kotlin.time.Duration.Companion.milliseconds

var visitorData: String? = null

object YoutubeDataExtractor {
    fun extractYouTubeVideoId(url: String): String? {
        val uri = url.toUri()

        return when {
            uri.host?.contains("youtu.be") == true -> uri.lastPathSegment
            uri.host?.contains("youtube.com") == true || uri.host?.contains("music.youtube.com") == true -> uri.getQueryParameter(
                "v"
            )

            else -> null
        }
    }

    private val THUMBNAIL_KEYS = listOf(
        "musicThumbnailRenderer",
        "croppedSquareThumbnailRenderer",
        "thumbnailRenderer",
        "thumbnail",
        "thumbnails",
        "foregroundThumbnail",
    )

    fun getBestThumbnailUrl(element: JsonElement?): String {
        when (element) {
            is JsonArray -> element.asReversed().forEach { item ->
                getBestThumbnailUrl(item).takeIf { it.isNotBlank() }?.let { return it }
            }

            is JsonObject -> {
                THUMBNAIL_KEYS.forEach { key ->
                    getBestThumbnailUrl(element[key]).takeIf { it.isNotBlank() }?.let { return it }
                }
                element["url"]?.jsonPrimitive?.contentOrNull?.let { return it }
            }

            else -> Unit
        }
        return ""
    }

    fun getSongInfo(songMap: JsonElement, songInfoIndex: SongInfoType): String {
        return songMap.safeObject()
            ?.get("flexColumns")
            ?.safeArray()
            ?.getOrNull(songInfoIndex.index)
            ?.safeObject()
            ?.get("musicResponsiveListItemFlexColumnRenderer")
            ?.safeObject()
            ?.get("text")
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()
            ?.mapNotNull { run ->
                run.safeObject()
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
            }
            ?.let { runs ->
                when (songInfoIndex) {
                    SongInfoType.TITLE ->
                        runs.joinToString("")

                    SongInfoType.ARTISTS ->
                        runs
                            .takeWhile { !it.contains(" • ") }
                            .joinToString("")
                }
            }
            ?: ""
    }

    suspend fun extractPlaylists(
        jsonString: String,
        settings: UniverseSettings
    ): List<PlaylistInfo> {
        val json = Json.parseToJsonElement(jsonString).jsonObject
        val playlistInfos = mutableListOf<PlaylistInfo>()

        suspend fun parseGridRenderer(renderer: JsonObject) {
            renderer["items"]
                ?.safeArray()
                ?.forEach { item ->
                    parsePlaylistItem(item)?.let { playlist ->
                        playlistInfos.add(playlist)
                    }
                }

            val continuationToken = renderer["continuations"]
                ?.safeArray()
                ?.firstOrNull()
                ?.safeObject()
                ?.get("nextContinuationData")
                ?.safeObject()
                ?.get("continuation")
                ?.jsonPrimitive
                ?.contentOrNull

            if (continuationToken != null) {
                val continuationJson = YoutubeApiClient.requestContinuation(
                    continuationToken = continuationToken,
                    settings = settings,
                    //   fields = Constants.YoutubeApi.Browse.Fields.PLAYLISTS_CONTINUATION,
                )
                playlistInfos.addAll(
                    extractPlaylists(
                        jsonString = continuationJson,
                        settings = settings
                    )
                )
            }
        }

        suspend fun parseMusicLibraryRenderer(renderer: JsonObject) {
            renderer["contents"]
                ?.safeArray()
                ?.forEach { item ->
                    parseMusicLibraryItem(item)?.let { playlist ->
                        playlistInfos.add(playlist)
                    }
                }

            val continuationToken = renderer["continuations"]
                ?.safeArray()
                ?.firstOrNull()
                ?.safeObject()
                ?.get("nextContinuationData")
                ?.safeObject()
                ?.get("continuation")
                ?.jsonPrimitive
                ?.contentOrNull

            if (continuationToken != null) {
                val continuationJson = YoutubeApiClient.requestContinuation(
                    continuationToken = continuationToken,
                    settings = settings,
                    //  fields = Constants.YoutubeApi.Browse.Fields.PLAYLISTS_CONTINUATION,
                )
                playlistInfos.addAll(
                    extractPlaylists(
                        jsonString = continuationJson,
                        settings = settings
                    )
                )
            }
        }

        val tabs = json["contents"]
            ?.safeObject()
            ?.get("singleColumnBrowseResultsRenderer")
            ?.safeObject()
            ?.get("tabs")
            ?.safeArray()
            ?: json["contents"]
                ?.safeObject()
                ?.get("twoColumnBrowseResultsRenderer")
                ?.safeObject()
                ?.get("tabs")
                ?.safeArray()

        if (tabs != null) {
            val selectedTab = tabs
                .firstOrNull {
                    it.safeObject()?.get("tabRenderer")
                        ?.safeObject()
                        ?.get("selected")
                        ?.jsonPrimitive
                        ?.booleanOrNull == true
                }
                ?.safeObject()?.get("tabRenderer")?.safeObject()

            val sectionList = selectedTab
                ?.get("content")
                ?.safeObject()
                ?.get("sectionListRenderer")
                ?.safeObject()
                ?.get("contents")
                ?.safeArray()

            if (sectionList != null) {
                for (section in sectionList) {
                    val musicLibrary =
                        section.safeObject()?.get("musicLibraryRenderer")?.safeObject()
                    if (musicLibrary != null) {
                        parseMusicLibraryRenderer(musicLibrary)
                        continue
                    }

                    val gridRenderer = section.safeObject()?.get("gridRenderer")?.safeObject()
                    if (gridRenderer != null) {
                        parseGridRenderer(gridRenderer)
                        continue
                    }

                    val nestedSectionList = section.safeObject()
                        ?.get("sectionListRenderer")?.safeObject()
                        ?.get("contents")?.safeArray()
                    if (nestedSectionList != null) {
                        for (nested in nestedSectionList) {
                            val nestedMusicLibrary =
                                nested.safeObject()?.get("musicLibraryRenderer")?.safeObject()
                            if (nestedMusicLibrary != null) {
                                parseMusicLibraryRenderer(nestedMusicLibrary)
                                continue
                            }
                            val nestedGrid =
                                nested.safeObject()?.get("gridRenderer")?.safeObject()
                            if (nestedGrid != null) {
                                parseGridRenderer(nestedGrid)
                                continue
                            }
                        }
                    }
                }
            } else if (selectedTab != null) {
                val tabContent = selectedTab["content"]?.safeObject()
                val directMusicLibrary = tabContent?.get("musicLibraryRenderer")?.safeObject()
                if (directMusicLibrary != null) {
                    parseMusicLibraryRenderer(directMusicLibrary)
                }
                val directGrid = tabContent?.get("gridRenderer")?.safeObject()
                if (directGrid != null) {
                    parseGridRenderer(directGrid)
                }
                if (directMusicLibrary == null && directGrid == null) {
                    printd("extractPlaylists: tab content has no recognizable renderer. Keys: ${tabContent?.keys}")
                }
            }
        } else {
            printd("extractPlaylists: no tabbed browse result found (may be continuation response)")
        }

        val gridContinuation = json["continuationContents"]
            ?.safeObject()
            ?.get("gridContinuation")
            ?.safeObject()
        if (gridContinuation != null) {
            parseGridRenderer(gridContinuation)
        }

        val musicLibraryContinuation = json["continuationContents"]
            ?.safeObject()
            ?.get("musicLibraryContinuation")
            ?.safeObject()
        if (musicLibraryContinuation != null) {
            parseMusicLibraryRenderer(musicLibraryContinuation)
        }

        if (playlistInfos.isEmpty() && tabs == null && gridContinuation == null && musicLibraryContinuation == null) {
            printd("extractPlaylists: no playlists found in any recognizable structure. Root keys: ${json.keys}")
        }

        return playlistInfos.distinctBy {
            it.id.removePrefix("VL")
        }
    }

    private fun parsePlaylistItem(item: JsonElement): PlaylistInfo? {
        val playlistRenderer = item.safeObject()?.get("musicTwoRowItemRenderer")
            ?.safeObject()
            ?: return null

        val navigationEndpoint = playlistRenderer["navigationEndpoint"]
            ?.safeObject()
            ?: return null

        val isCreatePlaylistTile =
            navigationEndpoint["createPlaylistEndpoint"] != null

        if (isCreatePlaylistTile) {
            return null
        }

        val browseId = navigationEndpoint["browseEndpoint"]
            ?.safeObject()
            ?.get("browseId")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val title = playlistRenderer["title"]
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()
            ?.getOrNull(0)
            ?.safeObject()
            ?.get("text")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val subtitle = playlistRenderer["subtitle"]
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()

        val thumbnailRenderer = playlistRenderer["thumbnailRenderer"]
            ?: return null

        val thumbnailUrl = getBestThumbnailUrl(thumbnailRenderer)

        val playlistInfo = PlaylistInfo(
            id = browseId,
            title = title,
            coverHref = thumbnailUrl,
            type = detectPlaylistType(playlistRenderer)
        )
        playlistInfo.songCount = extractTrackCount(subtitle)
        return playlistInfo
    }

    private fun parseMusicLibraryItem(item: JsonElement): PlaylistInfo? {
        val renderer = item.safeObject()?.get("musicLibraryItemRenderer")
            ?.safeObject()
            ?: return null

        val navigationEndpoint = renderer["navigationEndpoint"]
            ?.safeObject()
            ?: return null

        val browseId = navigationEndpoint["browseEndpoint"]
            ?.safeObject()
            ?.get("browseId")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val title = renderer["title"]
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()
            ?.getOrNull(0)
            ?.safeObject()
            ?.get("text")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val thumbnailRenderer = renderer["thumbnailRenderer"]
            ?: return null

        val thumbnailUrl = getBestThumbnailUrl(thumbnailRenderer)

        val playlistInfo = PlaylistInfo(
            id = browseId,
            title = title,
            coverHref = thumbnailUrl,
            type = detectPlaylistType(renderer)
        )

        val subtitle = renderer["subtitle"]
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()

        playlistInfo.songCount = extractTrackCount(subtitle)
        return playlistInfo
    }


    private fun detectPlaylistType(renderer: JsonObject): PlaylistType {
        val menuItems = renderer["menu"]
            ?.safeObject()
            ?.get("menuRenderer")
            ?.safeObject()
            ?.get("items")
            ?.safeArray()
            ?: return PlaylistType.AUTOGENERATED

        var saved = false
        for (item in menuItems) {
            val itemObject = item.safeObject() ?: continue

            val navigationRenderer = itemObject["menuNavigationItemRenderer"]?.safeObject()
            val navigationEndpoint = navigationRenderer?.get("navigationEndpoint")?.safeObject()

            if (navigationEndpoint?.get("playlistEditorEndpoint") != null ||
                navigationEndpoint?.get("playlistDeleteEndpoint") != null
            ) {
                return PlaylistType.CREATED_BY_USER
            }

            if (isLibrarySaveToggle(itemObject["toggleMenuServiceItemRenderer"]?.safeObject())) {
                saved = true
            }

            val serviceEndpoint = itemObject["menuServiceItemRenderer"]
                ?.safeObject()
                ?.get("serviceEndpoint")
                ?.safeObject()

            val confirmEndpoint = navigationEndpoint
                ?.get("confirmDialogEndpoint")?.safeObject()
                ?.get("confirmEndpoint")?.safeObject()

            if (isLibraryRemoveEndpoint(serviceEndpoint) ||
                isLibraryRemoveEndpoint(navigationEndpoint) ||
                isLibraryRemoveEndpoint(confirmEndpoint)
            ) {
                saved = true
            }

            val iconType =
                (navigationRenderer ?: itemObject["menuServiceItemRenderer"]?.safeObject())
                    ?.get("icon")?.safeObject()
                    ?.get("iconType")?.jsonPrimitive?.contentOrNull
            if (iconType == "LIBRARY_REMOVE") {
                saved = true
            }
        }

        return if (saved) PlaylistType.SAVED else PlaylistType.AUTOGENERATED
    }

    private fun isLibraryRemoveEndpoint(endpoint: JsonObject?): Boolean =
        endpoint?.keys?.any { key ->
            key.contains("Library", ignoreCase = true) && key.contains("Remove", ignoreCase = true)
        } == true

    private fun isLibrarySaveToggle(toggleRenderer: JsonObject?): Boolean {
        if (toggleRenderer?.get("isToggled")?.jsonPrimitive?.booleanOrNull != true) {
            return false
        }

        val hasLikeEndpoint = toggleRenderer["toggledServiceEndpoint"]
            ?.safeObject()?.get("likeEndpoint") != null
        return hasLikeEndpoint || toggleRenderer["toggledText"]
            ?.safeObject()?.get("runs")?.safeArray()
            ?.any { run ->
                run.safeObject()?.get("text")?.jsonPrimitive
                    ?.contentOrNull?.contains("library", ignoreCase = true) == true
            } == true
    }


    private val ADD_TO_PLAYLIST_RENDERER_KEYS: Set<String> = setOf(
        "playlistAddToOptionRenderer",
        "addToPlaylistItemRenderer",
        "musicResponsiveListItemRenderer",
        "musicTwoRowItemRenderer",
    )

    fun extractAddToPlaylistOptions(jsonString: String): List<AddToPlaylistOption> {
        val json = Json.parseToJsonElement(jsonString).jsonObject

        val root = json["contents"]
            ?.safeArray()
            ?.firstNotNullOfOrNull { it.safeObject()?.get("addToPlaylistRenderer") }
            ?: return emptyList()

        val collected = mutableListOf<AddToPlaylistOption>()
        collectAddToPlaylistOptions(root, collected)

        val seen = mutableSetOf<String>()
        return collected
            .filter { !isLikedMusicPlaylist(it.playlistId) }
            .filter { seen.add(it.playlistId) }
    }

    private fun isLikedMusicPlaylist(playlistId: String): Boolean {
        return playlistId.removePrefix("VL") == "LM"
    }

    private fun collectAddToPlaylistOptions(
        value: JsonElement?,
        sink: MutableList<AddToPlaylistOption>
    ) {
        when (value) {
            is JsonObject -> {
                ADD_TO_PLAYLIST_RENDERER_KEYS.forEach { key ->
                    value[key]?.safeObject()?.let { renderer ->
                        parseAddToPlaylistOption(renderer)?.let { sink.add(it) }
                    }
                }
                value.forEach { (_, child) -> collectAddToPlaylistOptions(child, sink) }
            }

            is JsonArray -> value.forEach { collectAddToPlaylistOptions(it, sink) }

            else -> Unit
        }
    }

    private fun parseAddToPlaylistOption(renderer: JsonObject): AddToPlaylistOption? {
        val playlistId = findAddToPlaylistPlaylistId(renderer) ?: return null
        val title = extractOptionText(
            renderer,
            "title",
            "text",
            "label",
            "primaryText",
            "header",
            "flexColumns",
        ) ?: return null
        if (title == "Create new playlist" || title == "New playlist") {
            return null
        }

        val thumbnailUrl = getBestThumbnailUrl(renderer).takeIf { it.isNotBlank() }

        return AddToPlaylistOption(
            playlistId = playlistId,
            title = title,
            subtitle = extractOptionText(renderer, "subtitle", "secondaryText"),
            thumbnailUrl = thumbnailUrl,
        )
    }

    private fun findAddToPlaylistPlaylistId(value: JsonElement?): String? {
        when (value) {
            is JsonObject -> {
                value["playlistId"]?.jsonPrimitive?.contentOrNull?.let { id ->
                    if (id.isNotBlank()) return id
                }
                value["browseId"]?.jsonPrimitive?.contentOrNull?.let { id ->
                    if (id.startsWith("VL") || id.startsWith("PL")) return id
                }
                value.forEach { (_, child) ->
                    findAddToPlaylistPlaylistId(child)?.let { return it }
                }
            }

            is JsonArray -> value.forEach {
                findAddToPlaylistPlaylistId(it)?.let { id -> return id }
            }

            else -> Unit
        }
        return null
    }

    private fun extractOptionText(renderer: JsonObject, vararg keys: String): String? {
        for (key in keys) {
            if (key == "flexColumns") {
                val text = renderer["flexColumns"]
                    ?.safeArray()
                    ?.firstOrNull()
                    ?.safeObject()
                    ?.get("musicResponsiveListItemFlexColumnRenderer")
                    ?.safeObject()
                    ?.get("text")
                extractTextValue(text)?.let { return it }
                continue
            }

            extractTextValue(renderer[key])?.let { return it }
        }
        extractTextValue(renderer["runs"])?.let { return it }
        return null
    }

    private fun extractTextValue(element: JsonElement?): String? {
        if (element is JsonArray) {
            return element.mapNotNull { run ->
                run.safeObject()?.get("text")?.jsonPrimitive?.contentOrNull
            }
                .joinToString("")
                .takeIf { it.isNotBlank() }
        }

        val obj = element?.safeObject() ?: return null
        return obj["runs"]
            ?.safeArray()
            ?.mapNotNull { run ->
                run.safeObject()?.get("text")?.jsonPrimitive?.contentOrNull
            }
            ?.joinToString("")
            ?.takeIf { it.isNotBlank() }
            ?: obj["simpleText"]?.jsonPrimitive?.contentOrNull
    }


    fun extractTrackCount(runs: JsonArray?): Int? {
        val regex = Regex("""^(\d[\d,.\p{Zs}]*)\p{Zs}""")
        return runs?.firstNotNullOfOrNull { run ->
            run.safeObject()
                ?.takeIf { it.keys == setOf("text") }
                ?.get("text")?.jsonPrimitive?.contentOrNull
                ?.let(regex::find)
                ?.groupValues?.get(1)
                ?.filter(Char::isDigit)
                ?.toIntOrNull()
        }
    }

    fun extractCreatedPlaylist(jsonString: String): PlaylistInfo? {
        val json = Json.parseToJsonElement(jsonString).jsonObject

        val renderer = json["actions"]
            ?.safeArray()
            ?.firstNotNullOfOrNull { action ->
                action.safeObject()?.get("handlePlaylistCreationCommand")
                    ?.safeObject()
                    ?.get("createdPlaylist")
                    ?.safeObject()
                    ?.get("musicTwoRowItemRenderer")
                    ?.safeObject()
            }
            ?: return null

        val title = renderer["title"]
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()
            ?.getOrNull(0)
            ?.safeObject()
            ?.get("text")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val browseId = renderer["navigationEndpoint"]
            ?.safeObject()
            ?.get("browseEndpoint")
            ?.safeObject()
            ?.get("browseId")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: return null

        val thumbnailUrl = getBestThumbnailUrl(
            renderer["thumbnailRenderer"] ?: return null
        )

        val playlistInfo = PlaylistInfo(
            id = browseId,
            title = title,
            coverHref = thumbnailUrl,
            type = PlaylistType.CREATED_BY_USER
        )
        playlistInfo.songCount = 0
        return playlistInfo
    }

    fun extractSearchAutocompleteResults(jsonString: String): List<String> {
        val json = Json.parseToJsonElement(jsonString)

        return json.safeObject()
            ?.get("contents")
            ?.safeArray()
            ?.flatMap { section ->
                section.safeObject()
                    ?.get("searchSuggestionsSectionRenderer")
                    ?.safeObject()
                    ?.get("contents")
                    ?.safeArray()
                    ?.mapNotNull { item ->
                        item.safeObject()
                            ?.get("searchSuggestionRenderer")
                            ?.safeObject()
                            ?.get("suggestion")
                            ?.safeObject()
                            ?.get("runs")
                            ?.safeArray()
                            ?.mapNotNull { run ->
                                run.safeObject()
                                    ?.get("text")
                                    ?.jsonPrimitive
                                    ?.contentOrNull
                            }
                            ?.joinToString("")
                    }
                    ?: emptyList()
            }
            ?: emptyList()
    }

    fun extractSearchResults(jsonString: String): List<Song> {
        val json = Json.parseToJsonElement(jsonString).jsonObject

        val tabs = json["contents"]
            ?.safeObject()?.get("tabbedSearchResultsRenderer")
            ?.safeObject()?.get("tabs")
            ?.safeArray() ?: return emptyList()


        val selectedTab = tabs.firstOrNull {
            it.safeObject()?.get("tabRenderer")
                ?.safeObject()?.get("selected")
                ?.jsonPrimitive?.booleanOrNull == true
        }?.safeObject()?.get("tabRenderer")?.safeObject() ?: return emptyList()

        val contents = selectedTab["content"]
            ?.safeObject()?.get("sectionListRenderer")
            ?.safeObject()?.get("contents")
            ?.safeArray() ?: return emptyList()

        val songRendererList =
            contents
                .firstNotNullOfOrNull {
                    it.safeObject()?.get("musicShelfRenderer")
                        ?.safeObject()?.get("contents")
                        ?.safeArray()
                }
                ?: return emptyList()

        return songRendererList.mapNotNull { extractSong(it) }
    }

    /**
     * Unfiltered search in YouTube Music presentation order: the
     * top-result card first (this is what makes a lyrics query
     * surface its song first), then every shelf's songs/videos.
     */
    fun extractSearchResultsAll(jsonString: String): List<Song> {
        val json = Json.parseToJsonElement(jsonString).jsonObject
        val tabs = json["contents"]
            ?.safeObject()?.get("tabbedSearchResultsRenderer")
            ?.safeObject()?.get("tabs")
            ?.safeArray() ?: return emptyList()
        val selectedTab = tabs.firstOrNull {
            it.safeObject()?.get("tabRenderer")
                ?.safeObject()?.get("selected")
                ?.jsonPrimitive?.booleanOrNull == true
        }?.safeObject()?.get("tabRenderer")?.safeObject() ?: return emptyList()
        val contents = selectedTab["content"]
            ?.safeObject()?.get("sectionListRenderer")
            ?.safeObject()?.get("contents")
            ?.safeArray() ?: return emptyList()

        val songs = mutableListOf<Song>()
        for (section in contents) {
            val obj = section.safeObject() ?: continue
            obj["musicCardShelfRenderer"]?.safeObject()?.let { card ->
                extractTopResultCard(card)?.let { songs.add(it) }
                card["contents"]?.safeArray()?.forEach { item ->
                    extractSong(item)?.let { songs.add(it) }
                }
            }
            obj["musicShelfRenderer"]?.safeObject()
                ?.get("contents")?.safeArray()
                ?.forEach { item -> extractSong(item)?.let { songs.add(it) } }
        }
        return songs.distinctBy { it.youtubeId }
    }

    private fun extractTopResultCard(card: JsonObject): Song? {
        val videoId = card["onTap"]?.safeObject()
            ?.get("watchEndpoint")?.safeObject()
            ?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: card["title"]?.safeObject()?.get("runs")?.safeArray()
                ?.firstOrNull()?.safeObject()
                ?.get("navigationEndpoint")?.safeObject()
                ?.get("watchEndpoint")?.safeObject()
                ?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: return null
        fun runsText(key: String): String =
            card[key]?.safeObject()?.get("runs")?.safeArray()
                ?.mapNotNull {
                    it.safeObject()?.get("text")?.jsonPrimitive?.contentOrNull
                }
                ?.joinToString("") ?: ""
        val subtitle = runsText("subtitle")
        return Song(
            youtubeId = videoId,
            title = runsText("title"),
            artists = subtitle.substringAfter("•").substringBeforeLast("•").trim(),
            duration = subtitle.substringAfterLast("•").trim(),
            thumbnailHref = getBestThumbnailUrl(card["thumbnail"]),
        )
    }

    /**
     * Regular YouTube search results (videoRenderer). These are videos
     * that may not be tagged or available on YouTube Music; playback
     * still goes through the normal YouTube stream resolution.
     */
    fun extractRegularSearchResults(jsonString: String): List<Song> {
        val json = Json.parseToJsonElement(jsonString).safeObject() ?: return emptyList()
        val contents = json["contents"]?.safeObject()
            ?.get("twoColumnSearchResultsRenderer")?.safeObject()
            ?.get("primaryContents")?.safeObject()
            ?.get("sectionListRenderer")?.safeObject()
            ?.get("contents")?.safeArray() ?: return emptyList()

        val songs = mutableListOf<Song>()
        for (section in contents) {
            val items = section.safeObject()
                ?.get("itemSectionRenderer")?.safeObject()
                ?.get("contents")?.safeArray() ?: continue
            for (item in items) {
                val renderer = item.safeObject()
                    ?.get("videoRenderer")?.safeObject() ?: continue
                val videoId = renderer["videoId"]?.jsonPrimitive?.contentOrNull
                    ?: continue
                val title = runsText(renderer["title"])
                if (title.isBlank()) continue
                val channel = runsText(
                    renderer["ownerText"] ?: renderer["longBylineText"]
                    ?: renderer["shortBylineText"]
                )
                val duration = renderer["lengthText"]?.safeObject()
                    ?.get("simpleText")?.jsonPrimitive?.contentOrNull.orEmpty()
                songs.add(
                    Song(
                        youtubeId = videoId,
                        title = title,
                        artists = channel.ifBlank { "YouTube" },
                        duration = duration,
                        thumbnailHref = getBestThumbnailUrl(renderer["thumbnail"]),
                    ).apply { source = SongSource.YOUTUBE_VIDEO }
                )
            }
        }
        return songs
    }

    /** Invidious /api/v1/search?type=video results (backup source). */
    fun extractInvidiousSearchResults(jsonString: String): List<Song> {
        val array = Json.parseToJsonElement(jsonString).safeArray() ?: return emptyList()
        return array.mapNotNull { item ->
            val obj = item.safeObject() ?: return@mapNotNull null
            if (obj["type"]?.jsonPrimitive?.contentOrNull != "video") {
                return@mapNotNull null
            }
            val videoId = obj["videoId"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (title.isBlank()) return@mapNotNull null
            val lengthSeconds = obj["lengthSeconds"]?.jsonPrimitive?.intOrNull ?: 0
            val thumbnail = obj["videoThumbnails"]?.safeArray()
                ?.lastOrNull()?.safeObject()
                ?.get("url")?.jsonPrimitive?.contentOrNull.orEmpty()
            Song(
                youtubeId = videoId,
                title = title,
                artists = obj["author"]?.jsonPrimitive?.contentOrNull
                    ?.ifBlank { "YouTube" } ?: "YouTube",
                duration = if (lengthSeconds > 0) lengthSeconds.toTimeString() else "",
                thumbnailHref = thumbnail,
            ).apply { source = SongSource.INVIDIOUS }
        }
    }

    private fun runsText(element: JsonElement?): String {
        val obj = element?.safeObject() ?: return ""
        obj["simpleText"]?.jsonPrimitive?.contentOrNull?.let { return it }
        return obj["runs"]?.safeArray()
            ?.mapNotNull { it.safeObject()?.get("text")?.jsonPrimitive?.contentOrNull }
            ?.joinToString("")
            .orEmpty()
    }

    fun extractMixPage(jsonString: String): MixPage {
        val root = Json.parseToJsonElement(jsonString).safeObject() ?: return MixPage()
        val panel = findMixPanel(root) ?: return MixPage()

        return MixPage(
            songs = parseMixPanelContents(panel["contents"]?.safeArray()),
            continuation = extractNextMixContinuation(panel)
        )
    }

    private fun findMixPanel(root: JsonObject): JsonObject? {
        val continuationPanel = root["continuationContents"]?.safeObject()
            ?.get("playlistPanelContinuation")?.safeObject()

        if (continuationPanel != null) {
            return continuationPanel
        }

        return root["contents"]?.safeObject()
            ?.get("singleColumnMusicWatchNextResultsRenderer")?.safeObject()
            ?.get("tabbedRenderer")?.safeObject()
            ?.get("watchNextTabbedResultsRenderer")?.safeObject()
            ?.get("tabs")?.safeArray()
            ?.firstNotNullOfOrNull { tab ->
                tab.safeObject()?.get("tabRenderer")?.safeObject()
                    ?.get("content")?.safeObject()
                    ?.get("musicQueueRenderer")?.safeObject()
                    ?.get("content")?.safeObject()
                    ?.get("playlistPanelRenderer")?.safeObject()
            }
    }

    private fun parseMixPanelContents(contents: JsonArray?): List<Song> {
        if (contents == null) {
            return emptyList()
        }

        return contents.mapNotNull { item ->
            val itemObject = item.safeObject() ?: return@mapNotNull null
            val renderer = itemObject["playlistPanelVideoRenderer"]?.safeObject()
                ?: itemObject["playlistPanelVideoWrapperRenderer"]
                    ?.safeObject()
                    ?.get("primaryRenderer")
                    ?.safeObject()
                    ?.get("playlistPanelVideoRenderer")
                    ?.safeObject()
                ?: return@mapNotNull null

            val videoId = renderer["videoId"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            val title = renderer["title"]?.safeObject()
                ?.get("runs")?.safeArray()
                ?.mapNotNull { run ->
                    run.safeObject()?.get("text")?.jsonPrimitive?.contentOrNull
                }
                ?.joinToString("")
                .orEmpty()
            val artists = renderer["longBylineText"]?.safeObject()
                ?.get("runs")?.safeArray()
                ?.mapNotNull { run ->
                    run.safeObject()?.get("text")?.jsonPrimitive?.contentOrNull
                }
                ?.joinToString("")
                ?.substringBefore(" • ")
                .orEmpty()
            val duration = renderer["lengthText"]?.safeObject()
                ?.get("runs")?.safeArray()
                ?.firstOrNull()
                ?.safeObject()
                ?.get("text")
                ?.jsonPrimitive
                ?.contentOrNull
                .orEmpty()

            Song(
                youtubeId = videoId,
                title = title,
                artists = artists,
                duration = duration,
                thumbnailHref = getBestThumbnailUrl(renderer["thumbnail"]),
                isAvailable = renderer["unplayableText"] == null
            )
        }
    }

    private fun extractNextMixContinuation(panel: JsonObject): String? {
        return panel["continuations"]?.safeArray()
            ?.firstNotNullOfOrNull { continuation ->
                continuation.safeObject()
                    ?.get("nextRadioContinuationData")?.safeObject()
                    ?.get("continuation")?.jsonPrimitive?.contentOrNull
            }
    }

    fun extractSongInfo(jsonString: String): Song {
        val json = Json.parseToJsonElement(jsonString).jsonObject
        val details = json["videoDetails"]?.safeObject()

        val videoId = details?.get("videoId")?.jsonPrimitive?.contentOrNull ?: ""
        val title = details?.get("title")?.jsonPrimitive?.contentOrNull ?: ""

        val artists = details?.get("author")?.jsonPrimitive?.contentOrNull ?: ""
        val lengthSeconds: Int =
            details?.get("lengthSeconds")?.jsonPrimitive?.contentOrNull?.toInt()
                ?: 0

        val isExplicit = json["microformat"]
            ?.safeObject()?.get("microformatDataRenderer")
            ?.safeObject()?.get("familySafe")
            ?.jsonPrimitive?.booleanOrNull
            ?.let { !it }
            ?: false

        return Song(
            youtubeId = videoId,
            title = title,
            artists = artists,
            duration = lengthSeconds.toTimeString(),
            thumbnailHref = getBestThumbnailUrl(details?.get("thumbnail")),
            isExplicit = isExplicit
        )
    }


    suspend fun extractSongList(
        jsonString: String,
        settings: UniverseSettings,
        onProgress: (Int) -> Unit = {}
    ): List<Song> {
        val json = Json.parseToJsonElement(jsonString).jsonObject

        val sectionList = json["contents"]
            ?.safeObject()?.get("twoColumnBrowseResultsRenderer")
            ?.safeObject()?.get("secondaryContents")
            ?.safeObject()?.get("sectionListRenderer")
            ?.safeObject()

        val shelfContents = sectionList
            ?.get("contents")
            ?.safeArray()
            ?.firstNotNullOfOrNull {
                it.safeObject()?.get("musicPlaylistShelfRenderer")?.safeObject()
            }
            ?.get("contents")
            ?.safeArray()

        if (shelfContents != null) {
            return parseSongsFromContents(shelfContents, settings, onProgress)
        }

        val altContents = json["contents"]
            ?.safeObject()?.get("singleColumnBrowseResultsRenderer")
            ?.safeObject()?.get("tabs")
            ?.safeArray()?.firstOrNull()
            ?.safeObject()?.get("tabRenderer")
            ?.safeObject()?.get("content")
            ?.safeObject()?.get("sectionListRenderer")
            ?.safeObject()?.get("contents")
            ?.safeArray()?.firstOrNull()
            ?.safeObject()?.get("musicPlaylistShelfRenderer")
            ?.safeObject()?.get("contents")
            ?.safeArray()

        if (altContents != null) {
            return parseSongsFromContents(altContents, settings, onProgress)
        }

        printd("extractSongList: could not find playlist contents. Root keys: ${json.keys}")

        return emptyList()
    }

    private fun extractContinuationContents(jsonString: String): JsonArray? {
        val json = Json.parseToJsonElement(jsonString).jsonObject

        val appendItems = json["onResponseReceivedActions"]
            ?.safeArray()?.getOrNull(0)
            ?.safeObject()?.get("appendContinuationItemsAction")
            ?.safeObject()?.get("continuationItems")
            ?.safeArray()

        if (appendItems != null) {
            return appendItems
        }

        val continuationContents = json["continuationContents"]?.safeObject()

        val playlistShelfContents = continuationContents
            ?.get("musicPlaylistShelfContinuation")
            ?.safeObject()
            ?.get("contents")
            ?.safeArray()

        if (playlistShelfContents != null) {
            return playlistShelfContents
        }

        val sectionListContents = continuationContents
            ?.get("sectionListContinuation")
            ?.safeObject()
            ?.get("contents")
            ?.safeArray()

        if (sectionListContents != null) {
            val shelfContentsInSection = sectionListContents
                .firstNotNullOfOrNull {
                    it.safeObject()?.get("musicPlaylistShelfRenderer")?.safeObject()
                }
                ?.get("contents")
                ?.safeArray()
            if (shelfContentsInSection != null) {
                return shelfContentsInSection
            }
        }

        printd(
            "extractContinuationSongs: no continuationItems found. " +
                    "Keys: ${json.keys} | continuationContents keys: ${continuationContents?.keys}"
        )

        return null
    }


    private suspend fun parseSongsFromContents(
        contents: JsonArray?,
        settings: UniverseSettings,
        onProgress: (Int) -> Unit,
        songs: MutableList<Song> = mutableListOf()
    ): List<Song> {
        var currentContents = contents

        while (true) {
            val page = currentContents ?: break
            var continuationToken: String? = null

            for (shelf in page) {
                val continuationContent = shelf.safeObject()?.get("continuationItemRenderer")

                if (continuationContent != null) {
                    val continuationObject =
                        continuationContent.safeObject()?.get("continuationEndpoint")
                            ?.safeObject()
                    continuationToken = continuationObject
                        ?.get("continuationCommand")
                        ?.safeObject()
                        ?.get("token")
                        ?.jsonPrimitive?.contentOrNull
                        ?: continuationObject
                            ?.get("commandExecutorCommand")
                            ?.safeObject()
                            ?.get("commands")
                            ?.safeArray()
                            ?.firstOrNull { it.safeObject()?.get("continuationCommand") != null }
                            ?.safeObject()
                            ?.get("continuationCommand")
                            ?.safeObject()
                            ?.get("token")
                            ?.jsonPrimitive?.contentOrNull

                    continue
                }


                val song = extractSong(shelf) ?: continue
                songs.add(
                    song
                )
                onProgress(songs.size)
            }

            currentContents = if (continuationToken != null) {
                extractContinuationContents(
                    YoutubeApiClient.requestContinuation(
                        continuationToken = continuationToken,
                        settings = settings,
                    )
                )
            } else {
                null
            }
        }

        return songs
    }

    fun extractSong(
        json: JsonElement,
    ): Song? {
        val songContent =
            json.safeObject()?.get("musicResponsiveListItemRenderer")?.safeObject() ?: return null
        val thumbnailUrl = getBestThumbnailUrl(songContent["thumbnail"] ?: return null)

        val unavailable =
            songContent["musicItemRendererDisplayPolicy"]?.jsonPrimitive?.contentOrNull == "MUSIC_ITEM_RENDERER_DISPLAY_POLICY_GREY_OUT"
        val title = getSongInfo(songContent, SongInfoType.TITLE)
        val artists = getSongInfo(songContent, SongInfoType.ARTISTS)
        val videoId = songContent["playlistItemData"]
            ?.safeObject()?.get("videoId")
            ?.jsonPrimitive?.contentOrNull ?: return null

        val setVideoId = songContent["playlistItemData"]
            ?.safeObject()?.get("playlistSetVideoId")
            ?.jsonPrimitive?.contentOrNull
            ?: songContent["playlistItemData"]
                ?.safeObject()?.get("setVideoId")
                ?.jsonPrimitive?.contentOrNull
            ?: extractRemovalSetVideoId(json)


        val duration = extractDuration(songContent)

        val isExplicit = songContent["badges"]
            ?.safeArray()
            ?.any { badge ->
                badge.safeObject()
                    ?.get("musicInlineBadgeRenderer")
                    ?.safeObject()
                    ?.get("icon")
                    ?.safeObject()
                    ?.get("iconType")
                    ?.jsonPrimitive
                    ?.contentOrNull == "MUSIC_EXPLICIT_BADGE"
            } ?: false

        val isLiked = songContent["menu"]
            ?.safeObject()?.get("menuRenderer")
            ?.safeObject()?.get("topLevelButtons")
            ?.safeArray()
            ?.firstOrNull { item ->
                item.safeObject()?.get("likeButtonRenderer") != null
            }
            ?.safeObject()?.get("likeButtonRenderer")
            ?.safeObject()?.get("likeStatus")
            ?.jsonPrimitive?.contentOrNull == "LIKE"

        return Song(
            youtubeId = videoId,
            title = title,
            artists = artists,
            duration = duration,
            thumbnailHref = thumbnailUrl,
            isExplicit = isExplicit,
            isLiked = isLiked,
            isAvailable = !unavailable
        ).also { song ->
            song.setVideoId = setVideoId
        }

    }

    private fun extractRemovalSetVideoId(element: JsonElement): String? {
        val jsonObject = element.safeObject() ?: return null
        val actions = jsonObject["playlistEditEndpoint"]
            ?.safeObject()?.get("actions")
            ?.safeArray()
        if (actions != null) {
            for (action in actions) {
                val actionObject = action.safeObject() ?: continue
                if (actionObject["action"]?.jsonPrimitive?.contentOrNull == "ACTION_REMOVE_VIDEO") {
                    actionObject["setVideoId"]
                        ?.jsonPrimitive?.contentOrNull?.let { return it }
                }
            }
        }
        for (value in jsonObject.values) {
            extractRemovalSetVideoId(value)?.let { return it }
        }
        return null
    }


    suspend fun getSongPlayerUrl(
        context: Context,
        song: Song,
        allowLocal: Boolean = false
    ): String {
        val localSongRepository = AppDatabase.getInstance(context).songRepository()
        var savedSong: Song? = null
        try {
            savedSong = localSongRepository.getSong(song.youtubeId)
        } catch (ex: Exception) {
            Toast.makeText(
                context,
                context.getString(R.string.failed_get_local_song),
                Toast.LENGTH_LONG
            )
                .show()
            printe(ex.toString())
        }

        if (savedSong != null) {
            if (allowLocal && savedSong.audioFilePath != null) {
                printd("[${song.youtubeId}] Was downloaded")
                return savedSong.audioFilePath
            }

            if (savedSong.streamUrl != null) {
                if (isYoutubeUrlValid(savedSong.streamUrl)) {
                    printd("[${song.youtubeId}] Got url from saved")
                    return savedSong.streamUrl
                }
                printd("[${song.youtubeId}] Saved url was invalid")
            }
        }

        val newUri = getSongUrlFromYoutube(song)
        localSongRepository.setStreamUrl(songId = song.youtubeId, streamUrl = newUri)
        printd("[${song.youtubeId}] Got url from YouTube and saved song")
        return newUri
    }


    private fun extractDuration(songContent: JsonObject): String {
        val durationRegex = Regex("""\d+:\d{2}(:\d{2})?""")

        val fixedDuration = songContent["fixedColumns"]
            ?.safeArray()
            ?.firstOrNull()
            ?.safeObject()
            ?.get("musicResponsiveListItemFixedColumnRenderer")
            ?.safeObject()
            ?.get("text")
            ?.safeObject()
            ?.get("runs")
            ?.safeArray()
            ?.firstOrNull()
            ?.safeObject()
            ?.get("text")
            ?.jsonPrimitive
            ?.contentOrNull

        if (fixedDuration != null) {
            return fixedDuration
        }

        val flexColumns = songContent["flexColumns"]
            ?.safeArray()
            ?: return ""

        for (column in flexColumns) {
            val runs = column.safeObject()?.get("musicResponsiveListItemFlexColumnRenderer")
                ?.safeObject()
                ?.get("text")
                ?.safeObject()
                ?.get("runs")
                ?.safeArray()
                ?: continue

            for (run in runs) {
                val text = run.safeObject()?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: continue

                if (durationRegex.matches(text)) {
                    return text
                }
            }
        }

        return ""
    }

    /**
     * Audio + video renditions for seamless music/video switching.
     * Downloaded songs return their local file as audio-only.
     */
    suspend fun getSongStreams(context: Context, song: Song): StreamFormats {
        val localSongRepository = AppDatabase.getInstance(context).songRepository()
        val savedSong = runCatching { localSongRepository.getSong(song.youtubeId) }
            .getOrNull()
        if (savedSong?.audioFilePath != null) {
            return StreamFormats(audioUrl = savedSong.audioFilePath, videos = emptyList())
        }

        resolveAnonymousStreamFormats(song.youtubeId)?.let { formats ->
            localSongRepository.setStreamUrl(
                songId = song.youtubeId,
                streamUrl = formats.audioUrl
            )
            return formats
        }

        printd("${song.youtubeId} : Falling back to NewPipe for streams")
        return withContext(Dispatchers.IO) { resolveNewPipeStreamFormats(song) }
    }

    private suspend fun resolveAnonymousStreamFormats(
        videoId: String,
    ): StreamFormats? = withContext(Dispatchers.IO) {
        val softCap = Constants.YoutubeApi.SOFT_TRIES_PER_CLIENT
        val hardCap = Constants.YoutubeApi.HARD_TRIES_PER_CLIENT
        for (client in Constants.YoutubeApi.Client.FALLBACK_ORDER) {
            var hardTries = 0
            var softTries = 0
            while (hardTries < hardCap && softTries < softCap) {
                val previousVisitorData = visitorData
                try {
                    val response = YoutubeApiClient.getPlayerInfo(
                        videoId = videoId,
                        client = client,
                        visitorData = visitorData,
                    )
                    val formats = parseStreamFormats(response)
                    if (formats != null && isYoutubeUrlValid(formats.audioUrl)) {
                        return@withContext formats
                    }
                    throw Exception("No usable stream formats")
                } catch (ex: Exception) {
                    hardTries++
                    if (previousVisitorData != visitorData) continue
                    softTries++
                    printe("[${client.getClientName()}] ${ex.message}")
                }
            }
        }
        null
    }

    internal fun parseStreamFormats(text: String): StreamFormats? {
        val root = Json.parseToJsonElement(text).jsonObject
        root["responseContext"]?.safeObject()
            ?.get("visitorData")?.jsonPrimitive?.contentOrNull
            ?.let { if (it != visitorData) visitorData = it }

        val adaptive = root["streamingData"]?.safeObject()
            ?.get("adaptiveFormats")?.safeArray() ?: return null
        val formats = adaptive.mapNotNull { it.safeObject() }
            .filter { it["url"]?.jsonPrimitive?.contentOrNull?.isNotBlank() == true }

        val audioUrl = formats
            .filter {
                it["mimeType"]?.jsonPrimitive?.contentOrNull
                    ?.startsWith("audio/", ignoreCase = true) == true
            }
            .maxByOrNull { it["bitrate"]?.jsonPrimitive?.intOrNull ?: 0 }
            ?.get("url")?.jsonPrimitive?.contentOrNull ?: return null

        val videos = formats
            .filter {
                it["mimeType"]?.jsonPrimitive?.contentOrNull
                    ?.startsWith("video/", ignoreCase = true) == true
            }
            .mapNotNull { format ->
                val height = format["height"]?.jsonPrimitive?.intOrNull
                    ?: return@mapNotNull null
                VideoRendition(
                    height = height,
                    width = format["width"]?.jsonPrimitive?.intOrNull ?: 0,
                    bitrate = format["bitrate"]?.jsonPrimitive?.intOrNull ?: 0,
                    mimeType = format["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    url = format["url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                )
            }

        return StreamFormats(
            audioUrl = audioUrl,
            videos = StreamFormats.selectRenditions(videos),
        )
    }

    private fun resolveNewPipeStreamFormats(song: Song): StreamFormats {
        val extractor = ServiceList.YouTube.getStreamExtractor(song.youtubeUrl)
        extractor.fetchPage()
        val audioUrl = extractor.audioStreams
            .filter { it.content.isNotBlank() }
            .maxByOrNull { it.averageBitrate }
            ?.content ?: error("No valid audio streams found")
        val videos = extractor.videoOnlyStreams
            .filter { it.content.isNotBlank() }
            .mapNotNull { stream ->
                val height = Regex("""(\d+)p""").find(stream.resolution)
                    ?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
                VideoRendition(
                    height = height,
                    width = 0,
                    bitrate = stream.bitrate,
                    mimeType = stream.format?.mimeType.orEmpty(),
                    url = stream.content,
                )
            }
        return StreamFormats(
            audioUrl = audioUrl,
            videos = StreamFormats.selectRenditions(videos),
        )
    }

    private suspend fun getSongUrlFromYoutube(
        song: Song,
        retries: Int = Constants.YoutubeApi.RETRY_COUNT
    ): String {
        var lastError: Throwable? = null

        val fastUrl = resolveAnonymousStreamUrl(song.youtubeId)

        if (fastUrl != null) {
            return fastUrl
        }

        printd("${song.youtubeId} : Falling back to NewPipe")
        repeat(retries) { attempt ->
            try {
                return withContext(Dispatchers.IO) {
                    resolveNewPipeStreamUrl(song)
                }
            } catch (e: Throwable) {
                lastError = e

                printe(
                    "${song.youtubeId} : Failed attempt ${attempt + 1}/$retries with NewPipe: " +
                            "${e::class.simpleName}: ${e.message ?: "no message"}"
                )

                if (attempt < retries - 1) {
                    delay((Constants.YoutubeApi.RETRY_DELAY * (attempt + 1)).milliseconds)
                }
            }
        }

        throw Exception(
            "${song.youtubeId} : Fatal fail. Could not get it after $retries attempts",
            lastError
        )
    }

    private suspend fun resolveAnonymousStreamUrl(
        videoId: String,
    ): String? = withContext(Dispatchers.IO) {
        suspend fun executeRequest(client: JsonObject): String {
            val response = YoutubeApiClient.getPlayerInfo(
                videoId = videoId,
                client = client,
                visitorData = visitorData,
            )

            return extractStreamFromRawResponse(response)
        }

        val softCap = Constants.YoutubeApi.SOFT_TRIES_PER_CLIENT
        val hardCap = Constants.YoutubeApi.HARD_TRIES_PER_CLIENT

        var totalRequests = 0

        for (client in Constants.YoutubeApi.Client.FALLBACK_ORDER) {
            val clientName = client.getClientName()
            var hardTries = 0
            var softTries = 0

            while (hardTries < hardCap && softTries < softCap) {
                val previousVisitorData = visitorData

                totalRequests++
                val errorMessage = try {
                    val stream = executeRequest(client)
                    printd(
                        "[$clientName] Resolved stream in $totalRequests total request(s)"
                    )
                    return@withContext stream

                } catch (ex: Exception) {
                    ex.message
                }

                val visitorDataUpdated = previousVisitorData != visitorData
                hardTries++

                if (visitorDataUpdated) {
                    printd(
                        "[$clientName] Updating visitor data"
                    )
                    continue
                }

                softTries++

                printe(
                    "[${clientName}] $errorMessage"
                )
            }
        }

        null
    }

    private fun resolveNewPipeStreamUrl(song: Song): String {
        val service = ServiceList.YouTube
        val extractor = service.getStreamExtractor(song.youtubeUrl)

        extractor.fetchPage()

        val bestAudioStream = extractor.audioStreams
            .filter { it.content.isNotBlank() }
            .maxByOrNull { it.averageBitrate }
            ?: error("No valid audio streams found")

        return bestAudioStream.content
    }

    private suspend fun extractStreamFromRawResponse(
        text: String,
    ): String {
        val root = Json.parseToJsonElement(text).jsonObject

        val newVisitorData = root["responseContext"]
            ?.safeObject()
            ?.get("visitorData")
            ?.jsonPrimitive
            ?.contentOrNull

        if (newVisitorData != null && newVisitorData != visitorData) {
            visitorData = newVisitorData
        }

        val status = root["playabilityStatus"]
            ?.safeObject()
            ?.get("status")
            ?.jsonPrimitive
            ?.contentOrNull

        val reason = root["playabilityStatus"]
            ?.safeObject()
            ?.get("reason")
            ?.jsonPrimitive
            ?.contentOrNull

        val directUrl = root["streamingData"]
            ?.safeObject()
            ?.get("adaptiveFormats")
            ?.safeArray()
            ?.asSequence()
            ?.mapNotNull { it.safeObject() }
            ?.filter {
                it["url"]?.jsonPrimitive?.contentOrNull?.isNotBlank() == true
            }
            ?.filter {
                it["mimeType"]
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.startsWith("audio/", ignoreCase = true) == true
            }
            ?.maxByOrNull {
                it["bitrate"]?.jsonPrimitive?.intOrNull ?: 0
            }
            ?.get("url")
            ?.jsonPrimitive
            ?.contentOrNull

        if (directUrl == null) {
            throw Exception("($status) $reason")
        }

        if (!isYoutubeUrlValid(directUrl)) {
            throw Exception("($status) Url was invalid")
        }

        return directUrl
    }

    private suspend fun isYoutubeUrlValid(url: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .head()
                .build()

            UniverseHttpClient.client
                .newCall(request)
                .execute()
                .use { response ->
                    response.code in 200..399
                }
        } catch (_: Exception) {
            false
        }
    }
}


enum class SongInfoType(val index: Int) {
    TITLE(0),
    ARTISTS(1),
}
