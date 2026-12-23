package io.github.neoruaa.glasmio.core

import android.view.View
import androidx.annotation.RestrictTo
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView

/**
 * Optional library-group observer used by the sample app's in-process benchmark to discover
 * exact bounds and owning window root views for controls inside Popups, Dialogs, submenus,
 * and message context menus. Null by default with zero runtime overhead.
 */
@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
interface GlasmioControlBoundsObserver {
    fun onPositioned(tag: String, boundsInWindow: Rect, rootView: View)
    fun onDisposed(tag: String)
}

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
val LocalGlasmioControlBoundsObserver = compositionLocalOf<GlasmioControlBoundsObserver?> { null }

@RestrictTo(RestrictTo.Scope.LIBRARY_GROUP)
fun Modifier.glasmioObserveBounds(tag: String): Modifier = composed {
    val observer = LocalGlasmioControlBoundsObserver.current ?: return@composed this
    val view = LocalView.current
    DisposableEffect(observer, tag) {
        onDispose { observer.onDisposed(tag) }
    }
    this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            observer.onPositioned(tag, coords.boundsInWindow(), view.rootView)
        }
    }
}
