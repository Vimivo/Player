package dev.vimivo.playback

import dev.vimivo.core.concurrency.PlatformLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/** Where a seek request goes: the platform's engine. `exact` = frame-accurate; otherwise a fast keyframe seek. */
fun interface SeekSink {
    fun seek(positionMillis: Long, exact: Boolean)
}

/**
 * What a timeline shows instead of the engine's position while the user seeks.
 *
 * @property scrubMillis the drag position while a drag is in progress.
 * @property pendingMillis the target of the last exact seek, until the engine confirms it landed.
 * @property seeksIssued how many seeks were sent to the engine (exact + keyframe), for tests and diagnostics.
 * @property canSeek whether the engine reported a seekable item with a known duration.
 */
data class SeekState(
    val scrubMillis: Long? = null,
    val pendingMillis: Long? = null,
    val seeksIssued: Long = 0,
    val canSeek: Boolean = false,
) {
    /** The position the timeline must draw, or null to draw the engine's (interpolated) position. */
    val overrideMillis: Long? get() = scrubMillis ?: pendingMillis
}

/**
 * The one seek path for every timeline, keyboard shortcut, gesture and double-tap on every platform.
 *
 * - A click (or tap, key press, double-tap, accessibility action) issues exactly one exact seek.
 * - Dragging updates only the thumb and time. Releasing issues one exact seek.
 * - After an exact seek the timeline holds the target ([SeekState.pendingMillis]) until an engine report says the
 *   seek finished ([PlaybackState.isSeeking] false) at a position near the target. Reports taken before the seek
 *   landed therefore can never pull the thumb back to the old time.
 * - Relative seeks ([seekBy]) start from the pending target, so five quick presses of → move 25 s, not 5 s.
 *
 * Time is passed in (monotonic milliseconds) so the controller is pure and tested without a clock. Not thread-safe:
 * call it from the UI thread.
 */
class SeekController(
    private val sink: SeekSink,
    private val confirmToleranceMillis: Long = CONFIRM_TOLERANCE_MILLIS,
    private val confirmTimeoutMillis: Long = CONFIRM_TIMEOUT_MILLIS,
) {
    private val lock = PlatformLock()
    private val mutableState = MutableStateFlow(SeekState())
    val state: StateFlow<SeekState> = mutableState.asStateFlow()

    /** Current value, for callers (Swift, draw phases) that read rather than collect. */
    val current: SeekState get() = mutableState.value

    private var durationMillis: Long? = null
    private var previousTarget: Long? = null
    private var pendingSinceMillis = 0L
    private var sawSeekingAfterPending = false

    /** False for unknown durations and live/unseekable sources: clicks and drags are then ignored. */
    val canSeek: Boolean get() = current.canSeek

    /**
     * Feed every engine report. Returns true when this report confirmed the pending seek: the caller then restarts
     * its interpolation from [positionMillis] without blending (see [PlaybackClock.report] `snap`).
     */
    fun onEngineReport(
        positionMillis: Long,
        durationMillis: Long?,
        isSeekable: Boolean,
        isSeeking: Boolean,
        nowMillis: Long,
    ): Boolean = lock.withLock {
        this.durationMillis = durationMillis?.takeIf { it > 0 }
        val enabled = isSeekable && this.durationMillis != null
        val old = mutableState.value
        if (!enabled) {
            sawSeekingAfterPending = false
            if (old.canSeek || old.overrideMillis != null) {
                mutableState.value = old.copy(canSeek = false, scrubMillis = null, pendingMillis = null)
            }
            return@withLock old.pendingMillis != null
        }
        val pending = old.pendingMillis
        if (pending == null) {
            if (!old.canSeek) mutableState.value = old.copy(canSeek = true)
            return@withLock false
        }
        val gaveUp = nowMillis - pendingSinceMillis >= confirmTimeoutMillis
        if (isSeeking && !gaveUp) {
            sawSeekingAfterPending = true
            return@withLock false
        }
        if (!gaveUp && !matchesPending(positionMillis, pending, nowMillis)) return@withLock false
        sawSeekingAfterPending = false
        mutableState.value = old.copy(pendingMillis = null)
        true
    }

    private fun matchesPending(position: Long, target: Long, now: Long): Boolean {
        val distance = abs(position - target)
        // Do not accept an earlier target merely because it is within keyframe tolerance.
        val previous = previousTarget
        if (previous != null && abs(position - previous) < distance) return false
        if (distance <= confirmToleranceMillis) return true
        return sawSeekingAfterPending && now - pendingSinceMillis >= SETTLED_MIN_MILLIS &&
            distance <= KEYFRAME_TOLERANCE_MILLIS
    }

    /** A paused engine may stop emitting reports. Never expire a newer request. */
    fun expirePending(request: Long, nowMillis: Long) = lock.withLock {
        val current = mutableState.value
        if (current.pendingMillis != null && current.seeksIssued == request &&
            nowMillis - pendingSinceMillis >= confirmTimeoutMillis
        ) {
            sawSeekingAfterPending = false
            mutableState.value = current.copy(pendingMillis = null)
        }
    }

    /** Forget any hold, e.g. when a new file opens. */
    fun reset() = lock.withLock {
        durationMillis = null
        sawSeekingAfterPending = false
        mutableState.value = SeekState(seeksIssued = mutableState.value.seeksIssued)
    }

    /** A click, tap, accessibility "set progress" or absolute key: one exact seek. */
    fun seekTo(targetMillis: Long, nowMillis: Long) {
        val target = lock.withLock { prepareExactLocked(targetMillis, nowMillis) } ?: return
        sink.seek(target, exact = true)
    }

    /** Arrow keys, J/L, double-tap, wheel: relative to what the timeline shows ([shownMillis] when nothing pending). */
    fun seekBy(deltaMillis: Long, shownMillis: Long, nowMillis: Long) {
        val target = lock.withLock {
            val from = mutableState.value.overrideMillis ?: shownMillis
            prepareExactLocked(from + deltaMillis, nowMillis)
        } ?: return
        sink.seek(target, exact = true)
    }

    fun beginScrub(targetMillis: Long) = lock.withLock {
        val target = clampLocked(targetMillis) ?: return@withLock
        mutableState.value = mutableState.value.copy(scrubMillis = target)
    }

    fun moveScrub(targetMillis: Long) = lock.withLock {
        if (mutableState.value.scrubMillis == null) return@withLock
        val target = clampLocked(targetMillis) ?: return@withLock
        mutableState.value = mutableState.value.copy(scrubMillis = target)
    }

    /** Use the release coordinate even if the last move was coalesced. A reset invalidates the gesture. */
    fun finishScrub(targetMillis: Long, nowMillis: Long) {
        val target = lock.withLock {
            if (mutableState.value.scrubMillis == null) return@withLock null
            prepareExactLocked(targetMillis, nowMillis)
        } ?: return
        sink.seek(target, exact = true)
    }

    fun cancelScrub() = lock.withLock {
        mutableState.value = mutableState.value.copy(scrubMillis = null)
    }

    private fun prepareExactLocked(targetMillis: Long, nowMillis: Long): Long? {
        val target = clampLocked(targetMillis) ?: return null
        previousTarget = mutableState.value.pendingMillis?.takeIf { it != target }
        pendingSinceMillis = nowMillis
        sawSeekingAfterPending = false
        val cur = mutableState.value
        mutableState.value = cur.copy(scrubMillis = null, pendingMillis = target, seeksIssued = cur.seeksIssued + 1)
        return target
    }

    private fun clampLocked(target: Long): Long? {
        if (!mutableState.value.canSeek) return null
        return target.coerceIn(0L, durationMillis ?: return null)
    }

    companion object {
        const val CONFIRM_TOLERANCE_MILLIS: Long = 750L
        const val CONFIRM_TIMEOUT_MILLIS: Long = 3_000L
        private const val KEYFRAME_TOLERANCE_MILLIS = 1_500L
        private const val SETTLED_MIN_MILLIS: Long = 250L
    }
}

/**
 * Pointer x → timeline fraction, against the *track*, not the touch target: [trackStartPx] and [trackWidthPx] are the
 * drawn track's bounds inside the hit area (so padding and thumb insets do not skew the mapping), in the same pixel
 * space as [x]. In right-to-left layouts the start of the media is on the right.
 */
object TimelineGeometry {
    /** Reserve the duration's digit count so a changing time label cannot resize the pointer target. */
    fun clockLabel(positionMillis: Long, durationMillis: Long): String {
        val seconds = positionMillis.coerceAtLeast(0) / 1_000
        val total = maxOf(durationMillis / 1_000, seconds)
        val hours = if (total >= 3_600) (seconds / 3_600).toString().padStart((total / 3_600).toString().length, '0') + ":" else ""
        val minutes = (seconds / 60 % 60).toString().padStart(if (total >= 600) 2 else 1, '0')
        return hours + minutes + ":" + (seconds % 60).toString().padStart(2, '0')
    }


    fun fractionAt(x: Float, trackStartPx: Float, trackWidthPx: Float, rightToLeft: Boolean = false): Float {
        if (trackWidthPx <= 0f) return 0f
        val fraction = ((x - trackStartPx) / trackWidthPx).coerceIn(0f, 1f)
        return if (rightToLeft) 1f - fraction else fraction
    }

    fun millisAt(
        x: Float,
        trackStartPx: Float,
        trackWidthPx: Float,
        durationMillis: Long,
        rightToLeft: Boolean = false,
    ): Long = (fractionAt(x, trackStartPx, trackWidthPx, rightToLeft).toDouble() * durationMillis).toLong()

    /** The inverse: where [positionMillis] is drawn. */
    fun xAt(
        positionMillis: Double,
        trackStartPx: Float,
        trackWidthPx: Float,
        durationMillis: Long,
        rightToLeft: Boolean = false,
    ): Float {
        if (durationMillis <= 0) return trackStartPx
        val fraction = (positionMillis / durationMillis).coerceIn(0.0, 1.0).toFloat()
        return trackStartPx + trackWidthPx * (if (rightToLeft) 1f - fraction else fraction)
    }
}
