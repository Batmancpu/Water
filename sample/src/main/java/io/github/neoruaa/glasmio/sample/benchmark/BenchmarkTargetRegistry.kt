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
import kotlinx.coroutines.delay
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

internal enum class BenchmarkAction {
    TAP,
    HOLD,
    LONG_PRESS,
    DRAG_HORIZONTAL,
    DRAG_REVERSAL,
}

internal data class BenchmarkTarget(
    val id: String,
    val boundsInWindow: Rect,
    val viewRef: WeakReference<View>,
    val action: BenchmarkAction,
    val order: Int,
    val isDialog: Boolean = false,
) {
    val view: View? get() = viewRef.get()?.takeIf { it.isAttachedToWindow }
}

/**
 * In-process registry of real rendered control bounds for the unified one-button benchmark.
 * Uses [WeakReference] to avoid retaining detached Dialog/Popup views.
 * Zero Accessibility Services, zero root, zero external tooling.
 */
internal object BenchmarkTargetRegistry {
    private val targets = ConcurrentHashMap<String, BenchmarkTarget>()
    @Volatile var enabled: Boolean = false
    @Volatile var stopPillBounds: Rect? = null

    fun register(
        id: String,
        bounds: Rect,
        view: View,
        action: BenchmarkAction,
        order: Int,
        isDialog: Boolean = false,
    ) {
        if (!enabled || bounds.width <= 0f || bounds.height <= 0f) return
        targets[id] = BenchmarkTarget(id, bounds, WeakReference(view), action, order, isDialog)
    }

    fun unregister(id: String) {
        targets.remove(id)
    }

    fun clearByPrefix(prefix: String) {
        val iter = targets.keys.iterator()
        while (iter.hasNext()) {
            if (iter.next().startsWith(prefix)) iter.remove()
        }
    }

    fun clear() {
        targets.clear()
        stopPillBounds = null
    }

    fun get(id: String): BenchmarkTarget? = targets[id]?.takeIf { it.view != null }

    fun snapshot(): List<BenchmarkTarget> = targets.values
        .filter { it.view != null }
        .sortedBy { it.order }

    val boundsObserver = object : io.github.neoruaa.glasmio.core.GlasmioControlBoundsObserver {
        override fun onPositioned(tag: String, boundsInWindow: Rect, rootView: View) {
            if (!enabled) return
            register(
                id = tag,
                bounds = boundsInWindow,
                view = rootView,
                action = BenchmarkAction.TAP,
                order = 100,
                isDialog = true,
            )
        }

        override fun onDisposed(tag: String) {
            unregister(tag)
        }
    }

    suspend fun awaitTarget(id: String, timeoutMs: Long = 4_000L): BenchmarkTarget? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val found = get(id)
            if (found != null) return found
            delay(40L)
        }
        return null
    }
}

internal fun Modifier.benchmarkTarget(
    id: String,
    action: BenchmarkAction = BenchmarkAction.TAP,
    order: Int = 0,
    isDialog: Boolean = false,
): Modifier = composed {
    val view = LocalView.current
    val currentAction by rememberUpdatedState(action)
    val currentOrder by rememberUpdatedState(order)
    val currentDialog by rememberUpdatedState(isDialog)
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
                isDialog = currentDialog,
            )
        }
    }
}
