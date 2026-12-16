package vn.lobie.universemusic.models.lyrics


interface LyricsProvider {
    val name: String
    suspend fun getLyrics(query: LyricsQuery): Lyrics?
}