package study.loop.solo

import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import study.loop.R

private const val MAX_SRT_BYTES = 2 * 1024 * 1024
private val SPEEDS = setOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

enum class CaptionMode { BILINGUAL, ENGLISH, CHINESE, OFF }

sealed interface SoloAction {
    data object OpenVideo : SoloAction
    data object OpenDemo : SoloAction
    data object OpenRoom : SoloAction
    data object CloseVideo : SoloAction
    data object OpenEnglish : SoloAction
    data object OpenChinese : SoloAction
    data object TogglePlaying : SoloAction
    data object Previous : SoloAction
    data object Next : SoloAction
    data object ToggleLoop : SoloAction
    data class Seek(val positionMs: Long) : SoloAction
    data class SetSpeed(val speed: Float) : SoloAction
    data class SetMode(val mode: CaptionMode) : SoloAction
}

data class SoloUiState(
    val title: String? = null,
    val playing: Boolean = false,
    val ready: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val english: String? = null,
    val chinese: String? = null,
    val mode: CaptionMode = CaptionMode.BILINGUAL,
    val looping: Boolean = false,
    val canLoop: Boolean = false,
    val canPrevious: Boolean = false,
    val canNext: Boolean = false,
    val speed: Float = 1f,
    val captionCount: Int = 0,
    val status: String = ""
)

@androidx.annotation.OptIn(UnstableApi::class)
class SoloModel(private val app: Application) : AndroidViewModel(app) {
    val player: ExoPlayer = ExoPlayer.Builder(app).build().apply { setSeekParameters(SeekParameters.EXACT) }
    private val state = MutableStateFlow(SoloUiState())
    val ui = state.asStateFlow()
    private val progress = app.getSharedPreferences("solo-progress", Context.MODE_PRIVATE)
    private var media: Uri? = null
    private var generation = 0
    private var english = CaptionTrack.empty
    private var chinese = CaptionTrack.empty
    private var loop: Cue? = null
    private var lastSave = 0L
    private val primary: CaptionTrack get() = if (english.count > 0) english else chinese

    init {
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                state.update { it.copy(status = "无法播放此视频。请换一个设备支持的文件。") }
            }

            override fun onEvents(player: Player, events: Player.Events) { refresh() }
        })
        viewModelScope.launch {
            while (isActive) {
                if (media != null && player.isPlaying) {
                    refresh()
                    if (SystemClock.elapsedRealtime() - lastSave >= 5_000) saveProgress()
                }
                delay(45)
            }
        }
    }

    fun openVideo(uri: Uri) {
        select(uri, "本地视频")
        val request = generation
        viewModelScope.launch {
            val title = withContext(Dispatchers.IO) {
                safely {
                    app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    }
                }
            }
            if (request == generation && !title.isNullOrBlank()) state.update { it.copy(title = title) }
        }
    }

    fun openDemo() {
        val uri = Uri.parse("android.resource://${app.packageName}/${R.raw.solo_practice}")
        select(uri, "日常对话 · 点咖啡与问路")
        val request = generation
        viewModelScope.launch {
            val tracks = withContext(Dispatchers.IO) {
                listOf(R.raw.solo_en, R.raw.solo_zh).map { id ->
                    app.resources.openRawResource(id).bufferedReader().use { CaptionTrack.parseSrt(it.readText()) }
                }
            }
            if (request == generation) {
                english = tracks[0]
                chinese = tracks[1]
                refresh()
            }
        }
    }

    private fun select(uri: Uri, title: String) {
        close()
        media = uri
        state.update { it.copy(title = title) }
        val resume = progress.getLong(uri.toString(), 0L)
        player.setMediaItem(MediaItem.fromUri(uri), resume)
        player.prepare()
        refresh()
    }

    fun openSubtitles(uri: Uri, isEnglish: Boolean) {
        if (media == null) return
        val request = generation
        viewModelScope.launch {
            val subtitles = withContext(Dispatchers.IO) {
                safely { CaptionTrack.parseSrt(app.contentResolver.readSubRip(uri)) }
            }
            if (request != generation) return@launch
            if (subtitles == null || subtitles.count == 0) {
                state.update { it.copy(status = "读不到有效字幕。请选择不超过 2 MB 的 UTF-8 SRT 文件。") }
                return@launch
            }
            if (isEnglish) english = subtitles else chinese = subtitles
            loop = null
            state.update { it.copy(status = "${if (isEnglish) "英文" else "中文"}字幕已加载 · ${subtitles.count} 条") }
            refresh()
        }
    }

    fun control(action: SoloAction) {
        if (media == null) return
        when (action) {
            SoloAction.TogglePlaying -> {
                if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) {
                    player.pause()
                    saveProgress()
                } else {
                    if (player.playbackState == Player.STATE_ENDED) player.seekTo(loop?.startMs ?: 0L)
                    player.play()
                }
            }
            SoloAction.ToggleLoop -> loop = if (loop != null) null else primary.at(player.currentPosition)
            SoloAction.Previous -> jump(primary.previous(player.currentPosition))
            SoloAction.Next -> jump(primary.next(player.currentPosition))
            is SoloAction.Seek -> {
                loop = null
                player.seekTo(action.positionMs.coerceIn(0, state.value.durationMs))
                saveProgress()
            }
            is SoloAction.SetMode -> state.update { it.copy(mode = action.mode) }
            is SoloAction.SetSpeed -> {
                if (action.speed !in SPEEDS) return
                player.setPlaybackSpeed(action.speed)
                state.update { it.copy(speed = action.speed) }
            }
            else -> return
        }
        refresh()
    }

    private fun jump(cue: Cue?) {
        if (cue == null || cue.startMs >= state.value.durationMs) return
        if (loop != null) loop = cue
        player.seekTo(cue.startMs)
        saveProgress()
    }

    private fun refresh() {
        if (media == null) return
        val ready = player.playerError == null && player.duration != C.TIME_UNSET && player.duration > 0
        val position = player.currentPosition.coerceAtLeast(0L)
        val target = repeatTarget(loop, position, player.duration, player.playWhenReady && ready)
        if (target != null && target < player.duration) {
            player.seekTo(target)
            return
        }
        state.update {
            it.copy(playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED, ready = ready,
                positionMs = position, durationMs = if (ready) player.duration else 0,
                english = english.at(position)?.text, chinese = chinese.at(position)?.text,
                looping = loop != null, canLoop = primary.at(position) != null,
                canPrevious = ready && primary.previous(position) != null,
                canNext = ready && primary.next(position)?.let { cue -> cue.startMs < player.duration } == true,
                captionCount = primary.count)
        }
    }

    private fun saveProgress() {
        val uri = media ?: return
        if (player.duration <= 0) return
        val position = if (player.currentPosition >= player.duration - 250) 0 else player.currentPosition
        progress.edit().putLong(uri.toString(), position).apply()
        lastSave = SystemClock.elapsedRealtime()
    }

    fun background() { player.pause(); saveProgress() }

    fun close() {
        saveProgress()
        generation++
        media = null
        loop = null
        english = CaptionTrack.empty
        chinese = CaptionTrack.empty
        player.pause()
        player.clearMediaItems()
        state.value = SoloUiState(mode = state.value.mode, speed = state.value.speed)
    }

    override fun onCleared() { saveProgress(); player.release() }
}

private fun ContentResolver.readSubRip(uri: Uri): String = openInputStream(uri)?.use { stream ->
    val output = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (true) {
        val n = stream.read(buf)
        if (n == -1) break
        require(output.size() + n <= MAX_SRT_BYTES)
        output.write(buf, 0, n)
    }
    output.toString(Charsets.UTF_8.name())
} ?: error("No subtitle input stream")

private inline fun <T> safely(read: () -> T): T? = try { read() }
catch (cancelled: CancellationException) { throw cancelled }
catch (_: Exception) { null }
