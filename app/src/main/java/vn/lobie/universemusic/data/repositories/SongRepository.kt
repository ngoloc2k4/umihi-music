package vn.lobie.universemusic.data.repositories

import android.app.Application
import vn.lobie.universemusic.core.ApiResult
import vn.lobie.universemusic.data.database.AppDatabase
import vn.lobie.universemusic.data.datasources.SongDataSource
import vn.lobie.universemusic.extensions.toException
import vn.lobie.universemusic.models.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class SongRepository(
    private val application: Application? = null
) {
    private val songDataSource = SongDataSource()
    private val datastoreRepository = application?.let { DatastoreRepository(it) }
    private val localSongDataSource =
        application?.let { AppDatabase.getInstance(it).songRepository() }

    fun search(query: String): Flow<ApiResult<List<Song>>> {
        return flow {
            emit(ApiResult.Loading)
            val offlineMode = datastoreRepository?.getSettings()?.offlineMode == true
            if (offlineMode) {
                val localSongs = localSongDataSource?.searchDownloaded(query) ?: emptyList()
                emit(ApiResult.Success(localSongs))
            } else {
                val remoteSongs = songDataSource.search(query)
                val localSongs = localSongDataSource
                    ?.getSongsByYoutubeIds(remoteSongs.map { it.youtubeId })
                    .orEmpty()
                val localById = localSongs.associateBy { it.youtubeId }
                emit(
                    ApiResult.Success(
                        remoteSongs.map { song ->
                            localById[song.youtubeId]?.let { local ->
                                song.copy(
                                    thumbnailPath = local.thumbnailPath,
                                    audioFilePath = local.audioFilePath
                                )
                            } ?: song
                        }
                    )
                )
            }
        }.catch { e ->
            emit(ApiResult.Error(e.toException()))
        }.flowOn(Dispatchers.IO)
    }

    fun searchAutocomplete(query: String): Flow<ApiResult<List<String>>> {
        return flow {
            emit(ApiResult.Loading)
            val offlineMode = datastoreRepository?.getSettings()?.offlineMode == true
            if (offlineMode) {
                emit(ApiResult.Success(listOf()))
            } else {
                emit(ApiResult.Success(songDataSource.searchAutoComplete(query)))
            }
        }.catch { e ->
            emit(ApiResult.Error(e.toException()))
        }.flowOn(Dispatchers.IO)
    }


    fun getSongInfo(songId: String): Flow<ApiResult<Song>> {
        return flow {
            emit(ApiResult.Loading)
            emit(ApiResult.Success(songDataSource.getSongInfo(songId)))
        }.catch { e ->
            emit(ApiResult.Error(e.toException()))
        }.flowOn(Dispatchers.IO)
    }
}