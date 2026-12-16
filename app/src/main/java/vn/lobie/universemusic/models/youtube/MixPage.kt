package vn.lobie.universemusic.models.youtube

import vn.lobie.universemusic.models.Song

data class MixPage(
    val songs: List<Song> = emptyList(),
    val continuation: String? = null,
)
