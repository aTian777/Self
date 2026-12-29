package study.loop

import io.ktor.server.application.*
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.routing
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.serialization.encodeToString
import java.security.SecureRandom
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

private fun clock() = System.nanoTime() / 1_000_000
private fun id() = UUID.randomUUID().toString()
private const val REJOIN_GRACE_MS = 8_000L

private class Client(val socket: DefaultWebSocketServerSession) {
    val messages = Channel<String>(32)
    var room: LiveRoom? = null
    var member = Member(id(), "")
    var token = id()

    fun send(reply: Reply) {
        if (messages.trySend(wire.encodeToString(reply)).isFailure) socket.cancel("client too slow")
    }
}

private class LiveRoom(val room: Room) {
    val clients = mutableMapOf<String, Client>()
    val reserved = mutableMapOf<String, Pair<Member, Long>>()
    var emptySince = 0L
    var broadcastAt = 0L

    fun expire(now: Long): Boolean {
        val expired = reserved.filterValues { (_, deadline) -> deadline <= now }
        expired.forEach { (token, record) ->
            reserved.remove(token)
            room.leave(record.first.id, now)
        }
        return expired.isNotEmpty()
    }

    fun broadcast(now: Long) {
        broadcastAt = now
        val reply = Reply(now, room.state)
        clients.values.forEach { it.send(reply) }
    }
}

private class Lobby {
    private val rooms = mutableMapOf<String, LiveRoom>()
    private val random = SecureRandom()

    private fun join(c: Client, input: Request, now: Long) {
        val name = input.name.trim()
        if (name.length !in 1..20 || name.any { it.isISOControl() }) return c.send(Reply(now, error = "昵称需要 1 至 20 个字符"))
        if (input.lesson != LESSON) return c.send(Reply(now, error = "请使用相同版本的学习素材"))
        val live = when (input.action) {
            "create" -> {
                if (rooms.size >= 1000) return c.send(Reply(now, error = "房间暂满"))
                var code: String
                do { code = (100000 + random.nextInt(900000)).toString() } while (code in rooms)
                LiveRoom(Room(code, input.rotating)).also { rooms[code] = it }
            }
            "join" -> rooms[input.code] ?: return c.send(Reply(now, error = "房间不存在或已过期"))
            else -> return c.send(Reply(now, error = "请先加入房间"))
        }
        live.expire(now)
        val previous = live.clients.values.firstOrNull { it.token == input.token }
        val reserved = live.reserved.remove(input.token)
        if (previous != null) {
            previous.room = null
            previous.socket.cancel("resumed")
            c.member = previous.member
            c.token = previous.token
        } else if (reserved != null) {
            c.member = reserved.first
            c.token = input.token
        } else {
            if (live.room.state.members.size >= CAPACITY) return c.send(Reply(now, error = "学习房已满 5 人"))
            c.member = c.member.copy(name = name)
            live.room.join(c.member)
        }
        c.room = live
        live.clients[c.member.id] = c
        c.send(Reply(now, live.room.state, c.member.id, c.token, echo = input.value))
        live.broadcast(now)
    }

    @Synchronized fun receive(c: Client, request: Request) {
        val now = clock()
        val live = c.room ?: return join(c, request, now)
        if (request.action == "leave") {
            disconnect(c, leaving = true)
            c.socket.cancel("left room")
            return
        }
        if (request.action == "ping") return c.send(Reply(now, echo = request.value))
        if (live.room.finishIfDue(now)) live.broadcast(now)
        val error = live.room.control(c.member.id, request, now)
        if (error == null) live.broadcast(now) else c.send(Reply(now, live.room.state, error = error))
    }

    @Synchronized fun disconnect(c: Client, leaving: Boolean = false) {
        val live = c.room ?: return
        val now = clock()
        live.clients.remove(c.member.id)
        if (leaving) live.room.leave(c.member.id, now) else {
            live.reserved[c.token] = c.member to (now + REJOIN_GRACE_MS)
            live.room.suspendController(c.member.id, now)
        }
        if (live.clients.isEmpty()) live.emptySince = now else live.broadcast(now)
        c.room = null
    }

    @Synchronized fun tick() {
        val now = clock()
        rooms.values.removeAll { live ->
            val expired = live.expire(now)
            if (live.clients.isEmpty()) now - live.emptySince > 30_000
            else {
                val finished = live.room.finishIfDue(now)
                if (expired || finished || now - live.broadcastAt >= 2000) live.broadcast(now)
                false
            }
        }
    }
}

fun Application.studyRooms() {
    val lobby = Lobby()
    install(WebSockets) {
        pingPeriod = 5.seconds
        timeout = 10.seconds
        maxFrameSize = 4096
    }
    launch { while (isActive) { delay(100); lobby.tick() } }
    routing {
        webSocket("/room") {
            val client = Client(this)
            val writer = launch { for (message in client.messages) send(Frame.Text(message)) }
            try {
                for (frame in incoming) {
                    val request = (frame as? Frame.Text)?.let { runCatching { wire.decodeFromString<Request>(it.readText()) }.getOrNull() }
                    if (request == null) {
                        close(CloseReason(CloseReason.Codes.CANNOT_ACCEPT, "Invalid request"))
                        break
                    }
                    lobby.receive(client, request)
                }
            } finally {
                lobby.disconnect(client)
                writer.cancel()
            }
        }
    }
}

fun main() {
    val host = System.getenv("LOOP_HOST") ?: "127.0.0.1"
    val port = System.getenv("LOOP_PORT")?.toInt() ?: 8787
    embeddedServer(CIO, host = host, port = port, module = Application::studyRooms).start(wait = true)
}
