package io.github.neoruaa.glasmio.sample.benchmark

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay

/**
 * Dispatches real in-process touchscreen [MotionEvent]s directly to an owning [View]
 * (typically the Activity or Dialog decorView) without Accessibility Services, root, or ADB.
 */
internal object InAppTouchDriver {
    private fun obtainEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        x: Float,
        y: Float,
    ): MotionEvent = MotionEvent.obtain(downTime, eventTime, action, x, y, 0).apply {
        source = InputDevice.SOURCE_TOUCHSCREEN
    }

    private fun dispatch(view: View, downTime: Long, eventTime: Long, action: Int, x: Float, y: Float): Boolean {
        val event = obtainEvent(downTime, eventTime, action, x, y)
        return try {
            view.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    suspend fun tap(view: View, x: Float, y: Float, holdMs: Long = 55L): Boolean {
        val downTime = SystemClock.uptimeMillis()
        val downHandled = dispatch(view, downTime, downTime, MotionEvent.ACTION_DOWN, x, y)
        delay(holdMs)
        val upTime = SystemClock.uptimeMillis()
        val upHandled = dispatch(view, downTime, upTime, MotionEvent.ACTION_UP, x, y)
        return downHandled || upHandled
    }

    suspend fun holdAndRelease(view: View, x: Float, y: Float, holdMs: Long = 650L): Boolean {
        val downTime = SystemClock.uptimeMillis()
        val downHandled = dispatch(view, downTime, downTime, MotionEvent.ACTION_DOWN, x, y)
        val endNanos = withFrameNanos { it } + holdMs * 1_000_000L
        while (withFrameNanos { it } < endNanos) {
            // Keep UI frame clock advancing smoothly during press hold.
        }
        val upTime = SystemClock.uptimeMillis()
        val upHandled = dispatch(view, downTime, upTime, MotionEvent.ACTION_UP, x, y)
        return downHandled || upHandled
    }

    /**
     * Frame-paced drag using [withFrameNanos] so every rendered frame gets at most one MOVE event.
     */
    suspend fun drag(
        view: View,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long,
        cancelAtEnd: Boolean = false,
    ): Int {
        val downTime = SystemClock.uptimeMillis()
        dispatch(view, downTime, downTime, MotionEvent.ACTION_DOWN, startX, startY)
        val startNanos = withFrameNanos { it }
        val durationNanos = (durationMs.coerceAtLeast(16L)) * 1_000_000L
        var moveCount = 0
        var lastX = startX
        var lastY = startY
        while (true) {
            val now = withFrameNanos { it }
            val progress = ((now - startNanos).toFloat() / durationNanos.toFloat()).coerceIn(0f, 1f)
            lastX = startX + (endX - startX) * progress
            lastY = startY + (endY - startY) * progress
            dispatch(view, downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, lastX, lastY)
            moveCount++
            if (progress >= 1f) break
        }
        val endAction = if (cancelAtEnd) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP
        dispatch(view, downTime, SystemClock.uptimeMillis(), endAction, lastX, lastY)
        return moveCount
    }

    /**
     * Rapid back-and-forth reversal drag within a single gesture to stress spring interruptions.
     */
    suspend fun dragReversal(
        view: View,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        legDurationMs: Long = 220L,
        legs: Int = 3,
    ): Int {
        val downTime = SystemClock.uptimeMillis()
        dispatch(view, downTime, downTime, MotionEvent.ACTION_DOWN, x0, y0)
        var moveCount = 0
        var currentX = x0
        var currentY = y0
        val legNanos = legDurationMs.coerceAtLeast(32L) * 1_000_000L
        for (leg in 0 until legs) {
            val fromX = if (leg % 2 == 0) x0 else x1
            val fromY = if (leg % 2 == 0) y0 else y1
            val toX = if (leg % 2 == 0) x1 else x0
            val toY = if (leg % 2 == 0) y1 else y0
            val legStart = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val progress = ((now - legStart).toFloat() / legNanos.toFloat()).coerceIn(0f, 1f)
                currentX = fromX + (toX - fromX) * progress
                currentY = fromY + (toY - fromY) * progress
                dispatch(view, downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, currentX, currentY)
                moveCount++
                if (progress >= 1f) break
            }
        }
        dispatch(view, downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, currentX, currentY)
        return moveCount
    }

    suspend fun scrollVertical(
        view: View,
        centerX: Float,
        startY: Float,
        endY: Float,
        durationMs: Long = 260L,
    ): Int = drag(view, centerX, startY, centerX, endY, durationMs, cancelAtEnd = false)

    suspend fun exerciseTarget(target: BenchmarkTarget): Int {
        val view = target.view ?: return 0
        val b = target.boundsInWindow
        val cx = b.center.x
        val cy = b.center.y
        val stop = BenchmarkTargetRegistry.stopPillBounds
        if (stop != null && stop.contains(androidx.compose.ui.geometry.Offset(cx, cy))) return 0
        return when (target.action) {
            BenchmarkAction.TAP -> {
                tap(view, cx, cy, holdMs = 55L)
                2
            }
            BenchmarkAction.HOLD -> {
                holdAndRelease(view, cx, cy, holdMs = 450L)
                2
            }
            BenchmarkAction.LONG_PRESS -> {
                holdAndRelease(view, cx, cy, holdMs = 680L)
                2
            }
            BenchmarkAction.DRAG_HORIZONTAL -> {
                val left = b.left + b.width * 0.15f
                val right = b.right - b.width * 0.15f
                drag(view, left, cy, right, cy, durationMs = 240L)
            }
            BenchmarkAction.DRAG_REVERSAL -> {
                val left = b.left + b.width * 0.15f
                val right = b.right - b.width * 0.15f
                dragReversal(view, left, cy, right, cy, legDurationMs = 190L, legs = 3)
            }
        }
    }

    suspend fun exerciseRegisteredTargets(
        windowHeightPx: Float,
        visited: MutableSet<String>,
        onStage: (String) -> Unit,
        skipIds: Set<String> = emptySet(),
        stopAfterIds: Set<String> = emptySet(),
    ): Int {
        var events = 0
        val snapshot = BenchmarkTargetRegistry.snapshot()
        for (target in snapshot) {
            if (target.id in visited || target.id in skipIds) continue
            val b = target.boundsInWindow
            if (b.bottom <= 80f || b.top >= windowHeightPx - 120f) continue
            onStage("Touch ${target.id}")
            events += exerciseTarget(target)
            visited.add(target.id)
            delay(150L)
            if (target.id in stopAfterIds) break
        }
        return events
    }
}
