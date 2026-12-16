package vn.lobie.universemusic.core.exceptions

class GithubRateLimitException(
    val retryAfterSeconds: Long,
    message: String,
) : Exception(message)