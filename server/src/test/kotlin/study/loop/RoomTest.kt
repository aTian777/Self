package study.loop

import kotlin.test.*

class RoomTest {
    private val host = Member("a", "Host")
    private val guest = Member("b", "Guest")
    private val third = Member("c", "Third")

    private fun create(rotating: Boolean = true) = Room("123456", rotating).apply {
        join(host); join(guest); join(third)
    }

    @Test fun ownershipAndVersion() {
        val room = create()
        assertNotNull(room.control(guest.id, Request("play", version = 3), 1000))
        assertNull(room.control(host.id, Request("play", version = 3), 1000))
        assertEquals(2500L, room.state.positionAt(3500))
        assertNotNull(room.control(host.id, Request("pause", version = 3), 3500))
        assertNull(room.control(host.id, Request("pass", version = 4), 3500))
        assertEquals(guest.id, room.state.controllerId)
        assertFalse(room.state.playing)
        assertEquals(2500L, room.state.anchorMs)
        assertNotNull(room.control(host.id, Request("seek", version = 5, value = 3000), 3500))
    }

    @Test fun endingAClipHandsOffAndStartsNextClipPaused() {
        val room = create()
        room.control(host.id, Request("seek", version = 3, value = 59_900), 1000)
        room.control(host.id, Request("play", version = 4), 1000)
        assertFalse(room.finishIfDue(1099))
        assertTrue(room.finishIfDue(1100))
        assertEquals(guest.id, room.state.controllerId)
        assertEquals(60_000L, room.state.anchorMs)
        assertFalse(room.state.playing)
        assertFalse(room.finishIfDue(1200))
    }

    @Test fun leavingTransfersOwnershipInJoinOrder() {
        val room = create()
        room.control(host.id, Request("pass", version = 3), 1000)
        room.leave(guest.id, 1100)
        assertEquals(third.id, room.state.controllerId)
        assertEquals(listOf(host, third), room.state.members)
    }

    @Test fun joinAndDepartureAdvanceTheSnapshotVersion() {
        val room = create()
        assertEquals(3L, room.state.version)
        room.leave(third.id, 1100)
        assertEquals(4L, room.state.version)
        assertEquals(host.id, room.state.controllerId)
        assertNotNull(room.control(host.id, Request("play", version = 3), 1200))
    }

    @Test fun roomPausesWhenControllerLosesConnection() {
        val room = create()
        assertNull(room.control(host.id, Request("play", version = 3), 1000))
        room.suspendController(host.id, 1300)
        assertFalse(room.state.playing)
        assertEquals(300L, room.state.anchorMs)
        assertEquals(host.id, room.state.controllerId)
    }

    @Test fun hostModeCannotManuallyPass() {
        val room = create(false)
        assertNotNull(room.control(host.id, Request("pass", version = 3), 1000))
        room.leave(host.id, 1100)
        assertEquals(guest.id, room.state.controllerId)
    }
}
