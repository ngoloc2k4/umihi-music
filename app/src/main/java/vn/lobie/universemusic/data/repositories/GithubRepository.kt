package vn.lobie.universemusic.data.repositories


import vn.lobie.universemusic.core.ApiResult
import vn.lobie.universemusic.core.Constants
import vn.lobie.universemusic.core.exceptions.GithubRateLimitException
import vn.lobie.universemusic.data.datasources.GithubDatasource
import vn.lobie.universemusic.extensions.toException
import vn.lobie.universemusic.models.github.GithubReleaseResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class GithubRepository {
    private val githubRepository = GithubDatasource()
    fun getReleaseInfoByUrl(releaseUrl: String = Constants.Url.Github.Release.API): Flow<ApiResult<GithubReleaseResponse>> {
        return flow {
            emit(ApiResult.Loading)
            emit(ApiResult.Success(githubRepository.getReleaseInfoByUrl(releaseUrl)))
        }.catch { e ->
            if (e is GithubRateLimitException) {
                throw e
            }
            emit(ApiResult.Error(e.toException()))
        }.flowOn(Dispatchers.IO)
    }
}