package vn.lobie.universemusic.data.datasources

import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.core.youtube.YoutubeApiClient
import vn.lobie.universemusic.core.youtube.YoutubeDataExtractor
import vn.lobie.universemusic.models.AddToPlaylistOption
import vn.lobie.universemusic.models.Playlist
import vn.lobie.universemusic.models.PlaylistInfo
import vn.lobie.universemusic.models.UniverseSettings
import vn.lobie.universemusic.models.enums.Privacy

class PlaylistDataSource {
    suspend fun retrieveAll(settings: UniverseSettings): List<PlaylistInfo> {
        return YoutubeDataExtractor.extractPlaylists(
            YoutubeApiClient.browse(
                Constants.YoutubeApi.Browse.PLAYLIST_BROWSE_ID,
                settings,
                //  fields = Constants.YoutubeApi.Browse.Fields.PLAYLISTS,
            ), settings
        )
    }

    suspend fun retrieveOne(
        playlist: Playlist,
        settings: UniverseSettings,
        onProgress: (Int) -> Unit = {}
    ): Playlist {
        return playlist.copy(
            songs = YoutubeDataExtractor.extractSongList(
                YoutubeApiClient.browse(
                    playlist.info.id,
                    settings,
                    //   fields = Constants.YoutubeApi.Browse.Fields.SONGS,
                ), settings, onProgress
            )
        )
    }

    suspend fun create(
        title: String,
        description: String,
        privacy: Privacy,
        settings: UniverseSettings
    ): PlaylistInfo? {

        return YoutubeDataExtractor.extractCreatedPlaylist(
            YoutubeApiClient.createPlaylist(
                title,
                description,
                privacy,
                settings = settings
            )
        )
    }

    suspend fun delete(
        playlist: PlaylistInfo,
        settings: UniverseSettings
    ) {
        YoutubeApiClient.deletePlaylist(
            playlist,
            settings = settings
        )
    }

    suspend fun removeFromLibrary(
        playlist: PlaylistInfo,
        settings: UniverseSettings
    ) {
        YoutubeApiClient.removePlaylistFromLibrary(
            playlist,
            settings = settings
        )
    }

    suspend fun retrieveAddToPlaylistOptions(
        videoId: String,
        settings: UniverseSettings
    ): List<AddToPlaylistOption> {
        return YoutubeDataExtractor.extractAddToPlaylistOptions(
            YoutubeApiClient.getAddToPlaylists(
                videoId = videoId,
                settings = settings
            )
        )
    }

    suspend fun findSetVideoId(
        playlistId: String,
        videoId: String,
        settings: UniverseSettings
    ): String {
        val browseId = "VL${playlistId.removePrefix("VL")}"
        val playlist = retrieveOne(Playlist(PlaylistInfo(id = browseId)), settings)
        return playlist.songs
            .firstOrNull { it.youtubeId == videoId }
            ?.setVideoId
            ?: throw IllegalStateException("Track not found in playlist $browseId")
    }

    suspend fun edit(
        playlistId: String,
        settings: UniverseSettings,
        title: String? = null,
        description: String? = null,
        privacy: Privacy? = null,
        videoIdsToAdd: List<String>? = null,
        videosToRemove: List<Pair<String, String?>>? = null,
    ) {
        YoutubeApiClient.editPlaylist(
            playlistId = playlistId,
            settings = settings,
            title = title,
            description = description,
            privacy = privacy,
            videoIdsToAdd = videoIdsToAdd,
            videosToRemove = videosToRemove,
        )
    }
}
