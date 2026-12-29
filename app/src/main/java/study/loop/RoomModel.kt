package study.loop

import android.media.MediaPlayer
import android.os.SystemClock
import android.widget.VideoView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private const val DEFAULT_ENDPOINT = "ws://10.0.2.2:8787/room"
private fun now() = SystemClock.elapsedRealtime()

data class UiState(
    val endpoint: String = DEFAULT_ENDPOINT,
    val room: Snapshot? = null,
    val selfId: String = "",
    val status: String = "",
    val connecting: Boolean = false,
    val connected: Boolean = false,
    val positionMs: Long = 0,
    val ready: Boolean = false
)

class RoomModel : ViewModel() {
    private data class Entry(val endpoint: String, val name: String, val code: String, val rotating: Boolean)
    private data class Player(val view: VideoView, val media: MediaPlayer)

    private val state = MutableStateFlow(UiState())
    val ui = state.asStateFlow()
    private val http = OkHttpClient.Builder().pingInterval(5, TimeUnit.SECONDS).build()
    private var socket: WebSocket? = null
    private var entry: Entry? = null
    private var token = ""
    private var retry: Job? = null
    private var connectTimeout: Job? = null
    private var attempts = 0
    private var offset = 0L
    private var bestRtt = Long.MAX_VALUE
    private var lastPing = 0L
    private var lastReply = 0L
    private var player: Player? = null
    private var foreground = false
    private var lastSeek = 0L
    private var lastSnapshot: Snapshot? = null
    private var rate = 1f

    init { viewModelScope.launch { while (isActive) { tick(); delay(120) } } }

    fun join(name: String, code: String, endpoint: String, rotate: Boolean) {
        val url = endpoint.trim()
        val parsed = when {
            url.startsWith("ws://") -> ("http://" + url.removePrefix("ws://")).toHttpUrlOrNull()
            url.startsWith("wss://") -> ("https://" + url.removePrefix("wss://")).toHttpUrlOrNull()
            else -> null
        }
        if (parsed == null || parsed.encodedPath != "/room" || parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
            state.update { it.copy(status = "请输入以 /room 结尾的 ws:// 或 wss:// 地址") }
            return
        }
        leave()
        entry = Entry(url, name.trim(), code, rotate)
        state.update { it.copy(endpoint = url, status = "正在连接…", connecting = true) }
        open()
    }

    private fun open() {
        val request = entry ?: return
        bestRtt = Long.MAX_VALUE
        connectTimeout?.cancel()
        socket = http.newWebSocket(okhttp3.Request.Builder().url(request.endpoint).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) = onSocket(webSocket) {
                webSocket.send(wire.encodeToString(Request(
                    action = if (request.code.isEmpty()) "create" else "join",
                    name = request.name, code = request.code, rotating = request.rotating, token = token, value = now()
                )))
            }
            override fun onMessage(webSocket: WebSocket, text: String) = onSocket(webSocket) {
                val reply = runCatching { wire.decodeFromString<Reply>(text) }.getOrNull() ?: return@onSocket
                receive(reply)
            }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) = onSocket(webSocket) {
                webSocket.close(code, null)
                disconnected()
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = onSocket(webSocket) { disconnected() }
        })
        val current = socket
        connectTimeout = viewModelScope.launch {
            delay(8_000)
            if (current === socket && !state.value.connected) { current?.cancel(); disconnected() }
        }
    }

    private fun onSocket(s: WebSocket, block: () -> Unit) {
        viewModelScope.launch { if (s === socket) block() }
    }

    private fun receive(reply: Reply) {
        val at = now()
        if (reply.room != null) lastReply = at
        reply.echo?.let { sent ->
            val rtt = at - sent
            if (rtt in 0..bestRtt) { offset = reply.now - (sent + rtt / 2); bestRtt = rtt }
        }
        val snapshot = reply.room
        if (snapshot != null) {
            val old = state.value.room
            if (old != null && snapshot.version < old.version) return
            if (reply.selfId.isNotBlank()) {
                connectTimeout?.cancel()
                entry = entry?.copy(code = snapshot.code)
                token = reply.token
                attempts = 0
                if (bestRtt == Long.MAX_VALUE) offset = reply.now - at
                state.update { it.copy(selfId = reply.selfId, connected = true, connecting = false) }
            }
            state.update { it.copy(room = snapshot, status = reply.error, positionMs = snapshot.positionAt(at + offset)) }
            tick()
        } else if (reply.error.isNotEmpty()) {
            leave()
            state.update { it.copy(status = reply.error) }
        }
    }

    private fun disconnected() {
        connectTimeout?.cancel()
        socket = null
        player?.view?.pause()
        if (entry?.code.isNullOrEmpty() || attempts >= 5) {
            leave()
            state.update { it.copy(status = "连接失败。请检查服务器地址或重新加入。") }
            return
        }
        state.update { it.copy(connecting = true, connected = false, status = "连接中断，正在重新加入…") }
        retry?.cancel()
        retry = viewModelScope.launch {
            delay((500L shl attempts++).coerceAtMost(4_000L))
            open()
        }
    }

    fun control(action: String, value: Long) {
        val ui = state.value
        val room = ui.room ?: return
        if (!ui.connected || !ui.ready || room.controllerId != ui.selfId) return
        socket?.send(wire.encodeToString(Request(action, version = room.version, value = value)))
    }

    fun leave() {
        retry?.cancel()
        connectTimeout?.cancel()
        val old = socket
        socket = null
        if (state.value.connected) old?.send(wire.encodeToString(Request("leave")))
        old?.close(1000, null)
        entry = null
        token = ""
        attempts = 0
        lastSnapshot = null
        player?.view?.pause()
        player = null
        state.value = UiState(endpoint = state.value.endpoint)
    }

    fun foreground(value: Boolean) {
        foreground = value
        if (!value) player?.view?.pause() else tick()
    }

    fun attach(video: VideoView, media: MediaPlayer) {
        if (state.value.room == null) return
        player = Player(video, media)
        lastSnapshot = null
        lastSeek = 0
        rate = 1f
        state.update { it.copy(ready = true) }
        tick()
    }

    fun detach(video: VideoView) {
        if (player?.view !== video) return
        player = null
        state.update { it.copy(ready = false) }
    }

    fun videoError(video: VideoView) {
        detach(video)
        state.update { it.copy(status = "测试视频无法播放。请退出房间后重试。") }
    }

    private fun tick() {
        val ui = state.value
        val snapshot = ui.room ?: return
        val at = now()
        if (!ui.connected) return
        if (at - lastReply >= 5500) {
            socket?.cancel()
            disconnected()
            return
        }
        if (at - lastPing >= 2_000) {
            lastPing = at
            socket?.send(wire.encodeToString(Request("ping", value = at)))
        }
        val target = snapshot.positionAt(at + offset)
        state.update { it.copy(positionMs = target) }
        val current = player ?: return
        if (!foreground) return
        val video = current.view
        val error = target - video.currentPosition
        val previous = lastSnapshot
        val changed = previous == null || previous.anchorTime != snapshot.anchorTime ||
            previous.anchorMs != snapshot.anchorMs || previous.playing != snapshot.playing
        lastSnapshot = snapshot
        val playing = snapshot.playing && target < snapshot.endMs
        if (!playing) video.pause()
        val seek = previous == null || (changed && abs(error) >= 80) || (abs(error) >= 500 && at - lastSeek >= 450)
        if (seek) {
            current.media.seekTo(target, MediaPlayer.SEEK_CLOSEST)
            lastSeek = at
        }
        if (!playing) return
        if (!video.isPlaying) video.start()
        val nextRate = if (seek) 1f else playbackRate(error)
        if (rate != nextRate) {
            runCatching { current.media.playbackParams = current.media.playbackParams.setSpeed(nextRate) }
            rate = nextRate
        }
    }

    override fun onCleared() { leave(); http.dispatcher.executorService.shutdown(); http.connectionPool.evictAll() }
}
