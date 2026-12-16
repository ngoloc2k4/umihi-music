package vn.lobie.universemusic.data.datasources

import vn.lobie.universemusic.core.youtube.YoutubeApiClient
import vn.lobie.universemusic.core.youtube.YoutubeDataExtractor
import vn.lobie.universemusic.models.Song
import vn.lobie.universemusic.models.UniverseSettings
import vn.lobie.universemusic.models.youtube.MixPage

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

    suspend fun search(query: String): List<Song> {
        return YoutubeDataExtractor.extractSearchResults(
            YoutubeApiClient.search(
                query
            )
        )
    }
}
