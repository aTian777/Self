package study.loop

class Room(code: String, rotating: Boolean) {
    var state = Snapshot(code, emptyList(), "", rotating, 0, false, 0, 0, 0)
        private set

    fun join(member: Member) {
        check(state.members.size < CAPACITY && state.members.none { it.id == member.id })
        state = state.copy(
            members = state.members + member,
            version = state.version + 1,
            controllerId = state.controllerId.ifEmpty { member.id }
        )
    }

    fun leave(id: String, now: Long) {
        if (state.members.none { it.id == id }) return
        val rest = state.members.filterNot { it.id == id }
        if (state.controllerId == id) {
            val next = if (rest.isEmpty()) "" else nextId()
            update(now, playing = false, controller = next)
        } else state = state.copy(version = state.version + 1)
        state = state.copy(members = rest)
    }

    private fun nextId(): String {
        val order = state.members
        val current = order.indexOfFirst { it.id == state.controllerId }
        return order[(current + 1) % order.size].id
    }

    private fun update(
        now: Long,
        playing: Boolean = state.playing,
        controller: String = state.controllerId,
        start: Long = state.startMs,
        position: Long = state.positionAt(now)
    ) {
        state = state.copy(version = state.version + 1, playing = playing, controllerId = controller,
            anchorTime = now, anchorMs = position, startMs = start)
    }

    fun finishIfDue(now: Long): Boolean {
        if (!state.playing || state.positionAt(now) < state.endMs) return false
        if (state.rotating && state.members.size > 1) {
            val nextStart = CLIP_MS - state.startMs
            update(now, false, nextId(), nextStart, nextStart)
        } else update(now, false, position = state.startMs)
        return true
    }

    fun suspendController(id: String, now: Long) {
        if (id == state.controllerId && state.playing) update(now, playing = false)
    }

    fun control(id: String, request: Request, now: Long): String? {
        if (id.isEmpty() || state.controllerId != id) return "当前没有控制权"
        if (request.version != state.version) return "进度已更新，请重试"
        when (request.action) {
            "play" -> update(now, true, position = if (state.anchorMs >= state.endMs) state.startMs else state.positionAt(now))
            "pause" -> update(now, false)
            "seek" -> update(now, position = request.value.coerceIn(state.startMs, state.endMs))
            "clip" -> {
                if (request.value !in 0L..1L) return "没有这个片段"
                val start = request.value * CLIP_MS
                update(now, false, start = start, position = start)
            }
            "pass" -> {
                if (!state.rotating || state.members.size < 2) return "目前不能交接"
                update(now, false, nextId())
            }
            else -> return "未知操作"
        }
        return null
    }
}
