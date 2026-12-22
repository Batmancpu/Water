package io.github.neoruaa.glasmio.sample.benchmark

import android.view.View
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import java.util.concurrent.ConcurrentHashMap

internal enum class BenchmarkAction {
    TAP,
    HOLD,
    DRAG_HORIZONTAL,
    DRAG_REVERSAL,
}

internal data class BenchmarkTarget(
    val id: String,
    val boundsInWindow: Rect,
    val view: View,
    val action: BenchmarkAction,
    val order: Int,
)

/**
 * In-process registry of real rendered control bounds for the real-touch benchmark.
 * Zero Accessibility Services, zero root, zero external tooling.
 */
internal object BenchmarkTargetRegistry {
    private val targets = ConcurrentHashMap<String, BenchmarkTarget>()
    @Volatile var enabled: Boolean = false

    fun register(id: String, bounds: Rect, view: View, action: BenchmarkAction, order: Int) {
        if (!enabled || bounds.width <= 0f || bounds.height <= 0f) return
        targets[id] = BenchmarkTarget(id, bounds, view, action, order)
    }

    fun unregister(id: String) {
        targets.remove(id)
    }

    fun clear() {
        targets.clear()
    }

    fun snapshot(): List<BenchmarkTarget> = targets.values.sortedBy { it.order }
}

internal fun Modifier.benchmarkTarget(
    id: String,
    action: BenchmarkAction = BenchmarkAction.TAP,
    order: Int = 0,
): Modifier = composed {
    val view = LocalView.current
    val currentAction by rememberUpdatedState(action)
    val currentOrder by rememberUpdatedState(order)
    DisposableEffect(id) {
        onDispose { BenchmarkTargetRegistry.unregister(id) }
    }
    this.onGloballyPositioned { coords ->
        if (BenchmarkTargetRegistry.enabled && coords.isAttached) {
            BenchmarkTargetRegistry.register(
                id = id,
                bounds = coords.boundsInWindow(),
                view = view.rootView,
                action = currentAction,
                order = currentOrder,
            )
        }
    }
}
