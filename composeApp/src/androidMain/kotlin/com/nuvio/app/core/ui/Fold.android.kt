package com.nuvio.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo
import kotlinx.coroutines.flow.Flow

// Leave any existing orientation alone until WindowManager reports the first layout.
internal val LocalPlayerLandscapeLockAllowed = compositionLocalOf<Boolean?> { true }

@Composable
internal fun ProvideWindowFold(layouts: Flow<WindowLayoutInfo>, content: @Composable () -> Unit) {
    val layout by layouts.collectAsStateWithLifecycle(initialValue = null)
    val halfOpen = layout?.displayFeatures
        ?.filterIsInstance<FoldingFeature>()
        ?.filter { it.state == FoldingFeature.State.HALF_OPENED }
    val hinge = halfOpen?.firstOrNull { it.orientation == FoldingFeature.Orientation.HORIZONTAL }
    val fold = hinge?.bounds?.let { bounds ->
        val window = LocalWindowInfo.current.containerSize
        // Ignore stale bounds during rotation, but keep zero-height creases.
        if (
            bounds.left != 0 || bounds.right != window.width ||
            bounds.top <= 0 || bounds.bottom !in bounds.top until window.height
        ) return@let null

        with(LocalDensity.current) { Fold(top = bounds.top.toDp(), bottom = bounds.bottom.toDp()) }
    }

    CompositionLocalProvider(
        LocalFold provides fold,
        // A landscape-locked clamshell reports a vertical crease until it can rotate.
        LocalPlayerLandscapeLockAllowed provides halfOpen?.isEmpty(),
        content = content,
    )
}
