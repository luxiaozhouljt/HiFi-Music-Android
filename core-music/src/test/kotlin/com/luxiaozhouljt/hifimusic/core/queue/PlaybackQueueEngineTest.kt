package com.luxiaozhouljt.hifimusic.core.queue

import com.luxiaozhouljt.hifimusic.core.model.PlaybackMode
import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.TrackSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlaybackQueueEngineTest {

    private fun sampleTracks(count: Int): List<Track> = (0 until count).map { i ->
        Track(
            id = "t$i",
            title = "Track $i",
            artist = "Artist $i",
            album = "Album",
            uri = "https://example.org/track_$i.mp3",
            durationMs = 180_000L,
            sourceType = TrackSourceType.NAVIDROME_SUBSONIC
        )
    }

    @Test
    fun `sequential stops at end while repeat all wraps around`() {
        val engine = PlaybackQueueEngine(Random(42))
        val seq = engine.setQueue(sampleTracks(3), startIndex = 2, mode = PlaybackMode.SEQUENTIAL)
        val endRes = engine.next(seq, userInitiated = false)
        assertTrue(endRes.reachedEnd)
        assertEquals(2, endRes.state.currentIndex)

        val rep = engine.setMode(seq, PlaybackMode.REPEAT_ALL)
        val wrapRes = engine.next(rep, userInitiated = false)
        assertFalse(wrapRes.reachedEnd)
        assertEquals(0, wrapRes.state.currentIndex)
    }

    @Test
    fun `repeat one loops on natural end but advances on user skip`() {
        val engine = PlaybackQueueEngine(Random(42))
        val state = engine.setQueue(sampleTracks(3), startIndex = 1, mode = PlaybackMode.REPEAT_ONE)

        val natural = engine.next(state, userInitiated = false)
        assertTrue(natural.shouldRestartCurrent)
        assertEquals(1, natural.state.currentIndex)

        val userSkip = engine.next(state, userInitiated = true)
        assertFalse(userSkip.shouldRestartCurrent)
        assertEquals(2, userSkip.state.currentIndex)
    }

    @Test
    fun `fisher-yates shuffle visits every track once without repeat and avoids immediate repeat on new cycle`() {
        val engine = PlaybackQueueEngine(Random(12345))
        val tracks = sampleTracks(8)
        var state = engine.setQueue(tracks, startIndex = 3, mode = PlaybackMode.SHUFFLE)

        val visited = mutableListOf(state.currentIndex)
        repeat(tracks.size - 1) {
            state = engine.next(state, userInitiated = false).state
            visited += state.currentIndex
        }

        // First track is anchored at startIndex=3 and every track visited exactly once
        assertEquals(3, visited.first())
        assertEquals(tracks.size, visited.toSet().size)

        val lastOfCycle = state.currentIndex
        val firstOfNextCycle = engine.next(state, userInitiated = false).state.currentIndex
        assertNotEquals(lastOfCycle, firstOfNextCycle)
    }

    @Test
    fun `enqueueNext places track immediately after current in both sequential and shuffle modes`() {
        val engine = PlaybackQueueEngine(Random(99))
        val tracks = sampleTracks(4)
        val extra = Track(
            id = "extra",
            title = "Inserted Next",
            artist = "Guest",
            album = "Single",
            uri = "https://example.org/extra.flac",
            sourceType = TrackSourceType.EXTERNAL_STREAM
        )

        var seqState = engine.setQueue(tracks, startIndex = 1, mode = PlaybackMode.SEQUENTIAL)
        seqState = engine.enqueueNext(seqState, extra)
        assertEquals("extra", engine.next(seqState, userInitiated = true).state.currentTrack?.id)

        var shuffleState = engine.setQueue(tracks, startIndex = 0, mode = PlaybackMode.SHUFFLE)
        shuffleState = engine.enqueueNext(shuffleState, extra)
        assertEquals("extra", engine.next(shuffleState, userInitiated = false).state.currentTrack?.id)
    }

    @Test
    fun `moveTrack and removeAt handle current track boundaries cleanly`() {
        val engine = PlaybackQueueEngine(Random(7))
        var state = engine.setQueue(sampleTracks(4), startIndex = 1, mode = PlaybackMode.REPEAT_ALL)

        // Drag current track (index 1 = t1) to index 3
        state = engine.moveTrack(state, fromIndex = 1, toIndex = 3)
        assertEquals("t1", state.currentTrack?.id)
        assertEquals(3, state.currentIndex)

        // Remove track before current (index 0) -> current stays t1, index becomes 2
        state = engine.removeAt(state, 0)
        assertEquals("t1", state.currentTrack?.id)
        assertEquals(2, state.currentIndex)

        // Remove current track when it is last (index 2) -> falls back to new last index 1
        state = engine.removeAt(state, 2)
        assertEquals(2, state.tracks.size)
        assertEquals(1, state.currentIndex)

        // Remove until empty
        state = engine.removeAt(state, 1)
        state = engine.removeAt(state, 0)
        assertTrue(state.isEmpty)
        assertEquals(-1, state.currentIndex)
    }

    @Test
    fun `previous restarts track past threshold and steps back under threshold`() {
        val engine = PlaybackQueueEngine(Random(5))
        val state = engine.setQueue(sampleTracks(3), startIndex = 2, mode = PlaybackMode.SEQUENTIAL)

        val restart = engine.previous(state, currentPositionMs = 5_000L)
        assertTrue(restart.shouldRestartCurrent)
        assertEquals(2, restart.state.currentIndex)

        val prev = engine.previous(state, currentPositionMs = 1_000L)
        assertFalse(prev.shouldRestartCurrent)
        assertEquals(1, prev.state.currentIndex)
    }
}
