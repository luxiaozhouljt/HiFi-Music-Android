package com.luxiaozhouljt.hifimusic.core.queue

import com.luxiaozhouljt.hifimusic.core.model.PlaybackMode
import com.luxiaozhouljt.hifimusic.core.model.QueueState
import com.luxiaozhouljt.hifimusic.core.model.Track
import kotlin.random.Random

data class QueueAdvanceResult(
    val state: QueueState,
    val shouldRestartCurrent: Boolean = false,
    val reachedEnd: Boolean = false
)

/**
 * Pure functional playback queue state machine supporting:
 * - Sequential, Repeat All, Repeat One, and non-repeating Fisher-Yates Shuffle
 * - Enqueue Next ("下一首播放") across both normal and shuffle orders
 * - Drag-and-drop reorder preserving current track and shuffle mapping
 * - Safe removal of tracks before, at, or after the current track
 */
class PlaybackQueueEngine(
    private val random: Random = Random.Default
) {
    fun setQueue(
        tracks: List<Track>,
        startIndex: Int = 0,
        mode: PlaybackMode = PlaybackMode.REPEAT_ALL
    ): QueueState {
        if (tracks.isEmpty()) {
            return QueueState(tracks = emptyList(), currentIndex = -1, mode = mode)
        }
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val shuffleOrder = if (mode == PlaybackMode.SHUFFLE) {
            buildFisherYatesCycle(tracks.size, anchorIndex = safeIndex)
        } else {
            emptyList()
        }
        return QueueState(
            tracks = tracks,
            currentIndex = safeIndex,
            mode = mode,
            shuffleOrder = shuffleOrder,
            shufflePosition = if (shuffleOrder.isNotEmpty()) 0 else -1
        )
    }

    fun setMode(state: QueueState, newMode: PlaybackMode): QueueState {
        if (state.mode == newMode) return state
        if (state.isEmpty) return state.copy(mode = newMode, shuffleOrder = emptyList(), shufflePosition = -1)

        return if (newMode == PlaybackMode.SHUFFLE) {
            val cycle = buildFisherYatesCycle(state.tracks.size, anchorIndex = state.currentIndex)
            state.copy(
                mode = newMode,
                shuffleOrder = cycle,
                shufflePosition = 0
            )
        } else {
            state.copy(
                mode = newMode,
                shuffleOrder = emptyList(),
                shufflePosition = -1
            )
        }
    }

    fun cycleMode(state: QueueState): QueueState {
        val nextMode = when (state.mode) {
            PlaybackMode.SEQUENTIAL -> PlaybackMode.REPEAT_ALL
            PlaybackMode.REPEAT_ALL -> PlaybackMode.REPEAT_ONE
            PlaybackMode.REPEAT_ONE -> PlaybackMode.SHUFFLE
            PlaybackMode.SHUFFLE -> PlaybackMode.SEQUENTIAL
        }
        return setMode(state, nextMode)
    }

    fun playAt(state: QueueState, queueIndex: Int): QueueState {
        if (queueIndex !in state.tracks.indices) return state
        if (state.mode != PlaybackMode.SHUFFLE) {
            return state.copy(currentIndex = queueIndex)
        }
        val existingPos = state.shuffleOrder.indexOf(queueIndex)
        return if (existingPos >= 0) {
            state.copy(currentIndex = queueIndex, shufflePosition = existingPos)
        } else {
            val cycle = buildFisherYatesCycle(state.tracks.size, anchorIndex = queueIndex)
            state.copy(currentIndex = queueIndex, shuffleOrder = cycle, shufflePosition = 0)
        }
    }

    fun next(state: QueueState, userInitiated: Boolean): QueueAdvanceResult {
        if (state.isEmpty) return QueueAdvanceResult(state = state, reachedEnd = true)

        if (!userInitiated && state.mode == PlaybackMode.REPEAT_ONE) {
            return QueueAdvanceResult(state = state, shouldRestartCurrent = true)
        }

        return when (state.mode) {
            PlaybackMode.SEQUENTIAL -> {
                if (state.currentIndex < state.tracks.lastIndex) {
                    QueueAdvanceResult(state = state.copy(currentIndex = state.currentIndex + 1))
                } else {
                    QueueAdvanceResult(state = state, reachedEnd = true)
                }
            }
            PlaybackMode.REPEAT_ALL, PlaybackMode.REPEAT_ONE -> {
                val nextIndex = (state.currentIndex + 1) % state.tracks.size
                QueueAdvanceResult(state = state.copy(currentIndex = nextIndex))
            }
            PlaybackMode.SHUFFLE -> {
                val validOrder = ensureValidShuffleOrder(state)
                val nextShufflePos = validOrder.shufflePosition + 1
                if (nextShufflePos < validOrder.shuffleOrder.size) {
                    val nextTrackIdx = validOrder.shuffleOrder[nextShufflePos]
                    QueueAdvanceResult(
                        state = validOrder.copy(
                            currentIndex = nextTrackIdx,
                            shufflePosition = nextShufflePos
                        )
                    )
                } else {
                    // Full non-repeating cycle completed -> generate a fresh Fisher-Yates cycle
                    // avoiding immediate repeat of the just-finished track when size > 1.
                    val newCycle = buildFreshShuffleAvoidingFirst(
                        size = validOrder.tracks.size,
                        avoidFirst = validOrder.currentIndex
                    )
                    QueueAdvanceResult(
                        state = validOrder.copy(
                            currentIndex = newCycle.first(),
                            shuffleOrder = newCycle,
                            shufflePosition = 0
                        )
                    )
                }
            }
        }
    }

    fun previous(
        state: QueueState,
        currentPositionMs: Long = 0L,
        restartThresholdMs: Long = 3_000L
    ): QueueAdvanceResult {
        if (state.isEmpty) return QueueAdvanceResult(state = state, reachedEnd = true)

        if (currentPositionMs > restartThresholdMs) {
            return QueueAdvanceResult(state = state, shouldRestartCurrent = true)
        }

        return when (state.mode) {
            PlaybackMode.SEQUENTIAL -> {
                if (state.currentIndex > 0) {
                    QueueAdvanceResult(state = state.copy(currentIndex = state.currentIndex - 1))
                } else {
                    QueueAdvanceResult(state = state, shouldRestartCurrent = true)
                }
            }
            PlaybackMode.REPEAT_ALL, PlaybackMode.REPEAT_ONE -> {
                val prevIndex = if (state.currentIndex > 0) state.currentIndex - 1 else state.tracks.lastIndex
                QueueAdvanceResult(state = state.copy(currentIndex = prevIndex))
            }
            PlaybackMode.SHUFFLE -> {
                val validOrder = ensureValidShuffleOrder(state)
                val prevPos = if (validOrder.shufflePosition > 0) {
                    validOrder.shufflePosition - 1
                } else {
                    validOrder.shuffleOrder.lastIndex
                }
                val prevTrackIdx = validOrder.shuffleOrder[prevPos]
                QueueAdvanceResult(
                    state = validOrder.copy(
                        currentIndex = prevTrackIdx,
                        shufflePosition = prevPos
                    )
                )
            }
        }
    }

    /**
     * Inserts [track] immediately after the current playing track ("下一首播放").
     * If [track] already exists elsewhere in the queue, relocates it to play next cleanly.
     */
    fun enqueueNext(state: QueueState, track: Track): QueueState {
        if (state.isEmpty) {
            return setQueue(listOf(track), startIndex = 0, mode = state.mode)
        }

        val existingIndex = state.tracks.indexOfFirst { it.stableKey == track.stableKey }
        if (existingIndex == state.currentIndex) {
            return state
        }

        if (existingIndex >= 0) {
            val targetIndex = if (existingIndex < state.currentIndex) state.currentIndex else state.currentIndex + 1
            val moved = moveTrack(state, existingIndex, targetIndex.coerceIn(0, state.tracks.lastIndex))
            return if (moved.mode == PlaybackMode.SHUFFLE) {
                placeInShuffleNext(moved, moved.tracks.indexOfFirst { it.stableKey == track.stableKey })
            } else {
                moved
            }
        }

        val insertIndex = (state.currentIndex + 1).coerceIn(0, state.tracks.size)
        val newTracks = state.tracks.toMutableList().apply { add(insertIndex, track) }

        if (state.mode != PlaybackMode.SHUFFLE) {
            return state.copy(tracks = newTracks)
        }

        val valid = ensureValidShuffleOrder(state)
        val shiftedShuffle = valid.shuffleOrder.map { idx -> if (idx >= insertIndex) idx + 1 else idx }.toMutableList()
        val insertShufflePos = (valid.shufflePosition + 1).coerceIn(0, shiftedShuffle.size)
        shiftedShuffle.add(insertShufflePos, insertIndex)
        return valid.copy(
            tracks = newTracks,
            shuffleOrder = shiftedShuffle
        )
    }

    fun moveTrack(state: QueueState, fromIndex: Int, toIndex: Int): QueueState {
        if (fromIndex !in state.tracks.indices || toIndex !in state.tracks.indices || fromIndex == toIndex) {
            return state
        }
        val mutable = state.tracks.toMutableList()
        val movedItem = mutable.removeAt(fromIndex)
        mutable.add(toIndex, movedItem)

        fun remapIndex(oldIdx: Int): Int = when {
            oldIdx == fromIndex -> toIndex
            fromIndex < toIndex && oldIdx in (fromIndex + 1)..toIndex -> oldIdx - 1
            toIndex < fromIndex && oldIdx in toIndex until fromIndex -> oldIdx + 1
            else -> oldIdx
        }

        val newCurrent = remapIndex(state.currentIndex)
        val newShuffle = if (state.mode == PlaybackMode.SHUFFLE && state.shuffleOrder.isNotEmpty()) {
            state.shuffleOrder.map(::remapIndex)
        } else {
            emptyList()
        }
        val newShufflePos = if (newShuffle.isNotEmpty()) newShuffle.indexOf(newCurrent) else -1

        return state.copy(
            tracks = mutable,
            currentIndex = newCurrent,
            shuffleOrder = newShuffle,
            shufflePosition = newShufflePos
        )
    }

    fun removeAt(state: QueueState, removeIndex: Int): QueueState {
        if (removeIndex !in state.tracks.indices) return state
        if (state.tracks.size == 1) {
            return QueueState(tracks = emptyList(), currentIndex = -1, mode = state.mode)
        }

        val newTracks = state.tracks.toMutableList().apply { removeAt(removeIndex) }

        if (state.mode == PlaybackMode.SHUFFLE && state.shuffleOrder.size == state.tracks.size) {
            val removedShufflePos = state.shuffleOrder.indexOf(removeIndex)
            val newShuffle = state.shuffleOrder
                .filterNot { it == removeIndex }
                .map { idx -> if (idx > removeIndex) idx - 1 else idx }

            val newShufflePos = when {
                removeIndex == state.currentIndex -> removedShufflePos.coerceIn(0, newShuffle.lastIndex)
                removedShufflePos in 0 until state.shufflePosition -> (state.shufflePosition - 1).coerceAtLeast(0)
                else -> state.shufflePosition.coerceIn(0, newShuffle.lastIndex)
            }
            val newCurrent = newShuffle[newShufflePos]
            return state.copy(
                tracks = newTracks,
                currentIndex = newCurrent,
                shuffleOrder = newShuffle,
                shufflePosition = newShufflePos
            )
        }

        val newCurrent = when {
            removeIndex < state.currentIndex -> state.currentIndex - 1
            removeIndex == state.currentIndex -> state.currentIndex.coerceAtMost(newTracks.lastIndex)
            else -> state.currentIndex
        }
        return state.copy(
            tracks = newTracks,
            currentIndex = newCurrent,
            shuffleOrder = emptyList(),
            shufflePosition = -1
        )
    }

    private fun placeInShuffleNext(state: QueueState, trackIndex: Int): QueueState {
        if (trackIndex !in state.tracks.indices) return state
        val valid = ensureValidShuffleOrder(state)
        val mutable = valid.shuffleOrder.toMutableList()
        val oldPos = mutable.indexOf(trackIndex)
        if (oldPos < 0) return valid
        mutable.removeAt(oldPos)
        val newCurrentPos = mutable.indexOf(valid.currentIndex).coerceAtLeast(0)
        val targetPos = (newCurrentPos + 1).coerceAtMost(mutable.size)
        mutable.add(targetPos, trackIndex)
        return valid.copy(shuffleOrder = mutable, shufflePosition = newCurrentPos)
    }

    private fun ensureValidShuffleOrder(state: QueueState): QueueState {
        if (state.shuffleOrder.size == state.tracks.size &&
            state.shufflePosition in state.shuffleOrder.indices &&
            state.shuffleOrder[state.shufflePosition] == state.currentIndex
        ) {
            return state
        }
        val cycle = buildFisherYatesCycle(state.tracks.size, anchorIndex = state.currentIndex)
        return state.copy(shuffleOrder = cycle, shufflePosition = 0)
    }

    private fun buildFisherYatesCycle(size: Int, anchorIndex: Int): List<Int> {
        if (size <= 0) return emptyList()
        if (size == 1) return listOf(0)
        val rest = MutableList(size - 1) { i -> if (i >= anchorIndex) i + 1 else i }
        fisherYatesShuffle(rest)
        return buildList(size) {
            add(anchorIndex)
            addAll(rest)
        }
    }

    private fun buildFreshShuffleAvoidingFirst(size: Int, avoidFirst: Int): List<Int> {
        if (size <= 0) return emptyList()
        if (size == 1) return listOf(0)
        val indices = MutableList(size) { it }
        fisherYatesShuffle(indices)
        if (indices.first() == avoidFirst) {
            val swapWith = 1 + random.nextInt(size - 1)
            val tmp = indices[0]
            indices[0] = indices[swapWith]
            indices[swapWith] = tmp
        }
        return indices
    }

    private fun fisherYatesShuffle(list: MutableList<Int>) {
        for (i in list.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = list[i]
            list[i] = list[j]
            list[j] = tmp
        }
    }
}
