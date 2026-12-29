package study.loop.solo

data class Cue(val startMs: Long, val endMs: Long, val text: String) {
    init { require(startMs >= 0 && endMs > startMs && text.isNotBlank()) }
}

class CaptionTrack private constructor(private val cues: List<Cue>) {
    private val latestEnd = LongArray(cues.size).also { ends ->
        var maxEnd = 0L
        for (index in cues.indices) {
            maxEnd = maxOf(maxEnd, cues[index].endMs)
            ends[index] = maxEnd
        }
    }
    val count: Int get() = cues.size

    private fun after(positionMs: Long): Int {
        var lo = 0
        var hi = cues.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (cues[mid].startMs <= positionMs) lo = mid + 1 else hi = mid
        }
        return lo
    }

    fun at(positionMs: Long): Cue? {
        var index = after(positionMs) - 1
        while (index >= 0 && latestEnd[index] > positionMs) {
            val cue = cues[index--]
            if (cue.endMs > positionMs) return cue
        }
        return null
    }

    fun next(positionMs: Long): Cue? = cues.getOrNull(after(positionMs))

    fun previous(positionMs: Long): Cue? {
        val currentStart = at(positionMs)?.startMs ?: positionMs
        return cues.getOrNull(after(currentStart - 1) - 1)
    }

    companion object {
        val empty = CaptionTrack(emptyList())

        fun parseSrt(input: String): CaptionTrack {
            val text = input.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
            val entries = text.split(BLANK_LINE).mapNotNull { block ->
                val lines = block.trim().lineSequence().toList()
                val timeIndex = if (lines.firstOrNull()?.toIntOrNull() != null) 1 else 0
                val times = TIMECODE.matchEntire(lines.getOrNull(timeIndex)?.trim().orEmpty()) ?: return@mapNotNull null
                val start = timestamp(times.groupValues[1]) ?: return@mapNotNull null
                val end = timestamp(times.groupValues[2]) ?: return@mapNotNull null
                val words = lines.drop(timeIndex + 1).joinToString("\n").replace(SUBTITLE_TAG, "").trim()
                if (end <= start || words.isBlank()) null else Cue(start, end, words)
            }
            return CaptionTrack(entries.sortedBy(Cue::startMs))
        }

        private val BLANK_LINE = Regex("\\n[ \\t]*\\n+")
        private const val TIME = "[0-9]{1,5}:[0-5][0-9]:[0-5][0-9][,.][0-9]{3}"
        private val TIMECODE = Regex("($TIME)\\s*-->\\s*($TIME)(?:\\s+.*)?")
        private val SUBTITLE_TAG = Regex("</?(?:b|i|u|font)(?:\\s+[^>]*)?>", RegexOption.IGNORE_CASE)

        private fun timestamp(token: String): Long? {
            val (h, m, s, ms) = token.split(':', ',', '.').map { it.toLongOrNull() ?: return null }
            return ((h * 60 + m) * 60 + s) * 1000 + ms
        }
    }
}

fun repeatTarget(loop: Cue?, positionMs: Long, durationMs: Long, playing: Boolean): Long? =
    loop?.startMs?.takeIf { playing && it < durationMs && positionMs >= minOf(loop.endMs, durationMs) }
