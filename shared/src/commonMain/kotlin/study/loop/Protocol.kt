package study.loop

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val LESSON = "daily-en-v1"
const val CLIP_MS = 60_000L
const val CAPACITY = 5
val wire = Json { encodeDefaults = true; ignoreUnknownKeys = true }

@Serializable
data class Request(
    val action: String,
    val name: String = "",
    val code: String = "",
    val rotating: Boolean = false,
    val lesson: String = LESSON,
    val token: String = "",
    val version: Long = -1,
    val value: Long = 0
)

@Serializable
data class Member(val id: String, val name: String)

@Serializable
data class Snapshot(
    val code: String,
    val members: List<Member>,
    val controllerId: String,
    val rotating: Boolean,
    val version: Long,
    val playing: Boolean,
    val startMs: Long,
    val anchorMs: Long,
    val anchorTime: Long
) {
    val endMs get() = startMs + CLIP_MS
    val durationMs get() = 2 * CLIP_MS
    fun positionAt(now: Long): Long {
        val elapsed = if (playing) (now - anchorTime).coerceAtLeast(0) else 0
        return (anchorMs + elapsed).coerceIn(startMs, endMs)
    }
}

@Serializable
data class Reply(
    val now: Long,
    val room: Snapshot? = null,
    val selfId: String = "",
    val token: String = "",
    val error: String = "",
    val echo: Long? = null
)

fun playbackRate(errorMs: Long): Float = when {
    errorMs > 100 -> 1.04f
    errorMs < -100 -> 0.96f
    else -> 1f
}
