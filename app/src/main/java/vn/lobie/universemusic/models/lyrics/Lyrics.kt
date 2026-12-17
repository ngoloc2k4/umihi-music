package vn.lobie.universemusic.models.lyrics

class Lyrics(
    private val lines: List<SyncedLine>,
    val unsyncedLyrics: String?,
) {

    val hasSynced
        get() = lines.isNotEmpty()

    val displayLines = if (lines.isEmpty()) {
        // Plain (unsynced) lyrics from a backup source: show every
        // line, with no timing to seek to.
        unsyncedLyrics.orEmpty()
            .lineSequence()
            .map { SyncedLine(timeMs = 0L, text = it.trim()) }
            .filter { it.text.isNotBlank() }
            .toList()
    } else lines.map {
        var cleaned = it.copy(text = it.text.trim())
        if (cleaned.text.isBlank()) {
            cleaned = it.copy(text = "…")
        }

        return@map cleaned
    }

    fun indexOfCurrentLine(positionMs: Long): Int {
        var lo = 0
        var hi = lines.size - 1
        var result = -1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (this.lines[mid].timeMs <= positionMs) {
                result = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return result
    }

}
