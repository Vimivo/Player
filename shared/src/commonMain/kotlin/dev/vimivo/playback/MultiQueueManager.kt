package dev.vimivo.playback

import dev.vimivo.core.model.MediaKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Which playback lane owns a queue snapshot. */
enum class QueueLane {
    MUSIC,
    VIDEO,
    ;

    companion object {
        fun forKind(kind: MediaKind): QueueLane = when (kind) {
            MediaKind.AUDIO -> MUSIC
            MediaKind.VIDEO, MediaKind.STREAM -> VIDEO
        }
    }
}

/** A user-saved named queue snapshot that can be restored at any time. */
data class NamedQueueSnapshot(
    val id: String,
    val name: String,
    val lane: QueueLane,
    val itemCount: Int,
    val savedAtEpochMillis: Long,
    val snapshot: PlaybackQueueSnapshot,
)

/** Immutable multi-queue state exposing separate Music and Video lanes plus saved snapshots. */
data class MultiQueueState(
    val activeLane: QueueLane = QueueLane.MUSIC,
    val musicQueue: PlaybackQueueSnapshot? = null,
    val videoQueue: PlaybackQueueSnapshot? = null,
    val savedSnapshots: List<NamedQueueSnapshot> = emptyList(),
) {
    fun laneSnapshot(lane: QueueLane): PlaybackQueueSnapshot? = when (lane) {
        QueueLane.MUSIC -> musicQueue
        QueueLane.VIDEO -> videoQueue
    }

    fun hasSuspendedOtherLane(): Boolean = otherLaneSnapshot() != null

    fun otherLane(): QueueLane = when (activeLane) {
        QueueLane.MUSIC -> QueueLane.VIDEO
        QueueLane.VIDEO -> QueueLane.MUSIC
    }

    fun otherLaneSnapshot(): PlaybackQueueSnapshot? = laneSnapshot(otherLane())
        ?.takeIf { it.playbackItems.isNotEmpty() }
}

/**
 * Coordinates separate Music and Video queues plus user-saved queue snapshots so playing a video
 * never wipes an active album/playlist queue (and vice versa).
 */
class MultiQueueManager(
    private val maxSavedSnapshots: Int = DEFAULT_MAX_SNAPSHOTS,
) {
    private val _state = MutableStateFlow(MultiQueueState())
    val state: StateFlow<MultiQueueState> = _state.asStateFlow()

    /**
     * Records the current queue snapshot into its active lane before switching to [targetLane].
     * Returns the previously saved snapshot of [targetLane] if one exists.
     */
    fun switchLane(
        targetLane: QueueLane,
        currentSnapshot: PlaybackQueueSnapshot?,
    ): PlaybackQueueSnapshot? {
        val current = _state.value
        val updated = if (currentSnapshot != null && currentSnapshot.playbackItems.isNotEmpty()) {
            storeInLane(current, current.activeLane, currentSnapshot)
        } else {
            current
        }
        val next = updated.copy(activeLane = targetLane)
        _state.value = next
        return next.laneSnapshot(targetLane)?.takeIf { it.playbackItems.isNotEmpty() }
    }

    /** Updates the currently active lane's saved snapshot in place. */
    fun recordActiveSnapshot(lane: QueueLane, snapshot: PlaybackQueueSnapshot?) {
        val current = _state.value
        if (snapshot == null || snapshot.playbackItems.isEmpty()) {
            _state.value = current.copy(activeLane = lane)
            return
        }
        _state.value = storeInLane(current.copy(activeLane = lane), lane, snapshot)
    }

    /** Saves a named snapshot that the user can restore later. */
    fun saveNamedSnapshot(
        name: String,
        snapshot: PlaybackQueueSnapshot,
        lane: QueueLane = _state.value.activeLane,
        nowEpochMillis: Long = 0L,
    ): NamedQueueSnapshot? {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || snapshot.playbackItems.isEmpty()) return null
        val id = "qsnap-${nowEpochMillis}-${cleanName.lowercase().hashCode().toUInt()}"
        val entry = NamedQueueSnapshot(
            id = id,
            name = cleanName,
            lane = lane,
            itemCount = snapshot.playbackItems.size,
            savedAtEpochMillis = nowEpochMillis,
            snapshot = snapshot,
        )
        val filtered = _state.value.savedSnapshots.filterNot { it.name.equals(cleanName, ignoreCase = true) }
        _state.value = _state.value.copy(
            savedSnapshots = (listOf(entry) + filtered).take(maxSavedSnapshots),
        )
        return entry
    }

    fun deleteNamedSnapshot(id: String) {
        _state.value = _state.value.copy(
            savedSnapshots = _state.value.savedSnapshots.filterNot { it.id == id },
        )
    }

    fun findNamedSnapshot(id: String): NamedQueueSnapshot? =
        _state.value.savedSnapshots.firstOrNull { it.id == id }

    private fun storeInLane(
        state: MultiQueueState,
        lane: QueueLane,
        snapshot: PlaybackQueueSnapshot,
    ): MultiQueueState = when (lane) {
        QueueLane.MUSIC -> state.copy(musicQueue = snapshot)
        QueueLane.VIDEO -> state.copy(videoQueue = snapshot)
    }

    private companion object {
        const val DEFAULT_MAX_SNAPSHOTS = 24
    }
}
