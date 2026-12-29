package study.loop.solo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CaptionsTest {
    private val track = CaptionTrack.parseSrt("""
        2
        00:00:05.000 --> 00:00:07.000
        Next line

        1
        00:00:01,000 --> 00:00:03,000
        <i>Hello.</i>
        How are you?
    """.trimIndent())

    @Test fun parsesBomCrLfAndMultilineCue() {
        assertEquals(2, track.count)
        assertEquals("Hello.\nHow are you?", track.at(1_000)?.text)
        val text = "\uFEFF1\r\n00:00:01,000 --> 00:00:02,000\r\n早上好。\r\n"
        assertEquals("早上好。", CaptionTrack.parseSrt(text).at(1_001)?.text)
    }

    @Test fun endIsExclusiveAndGapsHaveNoCaption() {
        assertNull(track.at(999))
        assertEquals("Hello.\nHow are you?", track.at(2_999)?.text)
        assertNull(track.at(3_000))
        assertNull(track.at(4_000))
        assertEquals("Next line", track.at(5_000)?.text)
    }

    @Test fun navigatesBetweenCuesAndFromGaps() {
        assertEquals(5_000L, track.next(1_000)?.startMs)
        assertEquals(5_000L, track.next(4_000)?.startMs)
        assertEquals(1_000L, track.previous(5_400)?.startMs)
        assertEquals(1_000L, track.previous(4_000)?.startMs)
        assertNull(track.previous(2_500))
        assertNull(track.next(6_500))
    }

    @Test fun ignoresMalformedBlocksButKeepsValidCues() {
        val text = "1\n00:00:04,001 --> 00:00:04,001\nNo duration.\n\n2\nOO --> XX\nBad.\n\n3\n00:00:04,001 --> 00:00:04,002\nOK"
        assertEquals(1, CaptionTrack.parseSrt(text).count)
    }

    @Test fun newCueWinsOverlapButOlderCueCanResume() {
        val track = CaptionTrack.parseSrt("1\n00:00:00,000 --> 00:00:06,000\nEarlier\n\n2\n00:00:02,000 --> 00:00:03,000\nLater")
        assertEquals("Later", track.at(2_500)?.text)
        assertEquals("Earlier", track.at(3_000)?.text)
    }

    @Test fun loopsOnlyWhenPlayingAtEndOfCue() {
        val cue = track.at(2_000)
        assertNull(repeatTarget(cue, 2_999, 7_000, playing = true))
        assertNull(repeatTarget(cue, 3_000, 7_000, playing = false))
        assertEquals(1_000L, repeatTarget(cue, 3_000, 7_000, playing = true))
        assertEquals(1_000L, repeatTarget(cue, 2_990, 2_990, playing = true))
        assertNull(repeatTarget(cue, 999, 999, playing = true))
    }
}
