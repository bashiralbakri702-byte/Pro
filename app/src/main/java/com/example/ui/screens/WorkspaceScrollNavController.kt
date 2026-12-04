package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Coordinates automatic hide/show behavior for the floating Workspace navigation bar
 * across both Jetpack Compose scrollables (via [nestedScrollConnection]) and Android WebView
 * (via [onWebViewScroll]).
 *
 * Sign convention matches Compose NestedScrollConnection:
 * - Negative [dyPx]: user drags upward / scrolls down through content -> hides bar.
 * - Positive [dyPx]: user drags downward / scrolls up toward top -> reveals bar.
 */
@Stable
class WorkspaceScrollNavController(
    private val hideThresholdPx: Float = 36f,
    private val showThresholdPx: Float = 20f,
) {
    var isNavVisible by mutableStateOf(true)
        private set

    private var accumulatedDeltaPx: Float = 0f

    fun onScrollDelta(dyPx: Float) {
        if (dyPx == 0f) return
        // Reset accumulator when scroll direction reverses so responsiveness feels instant.
        if ((dyPx < 0f && accumulatedDeltaPx > 0f) || (dyPx > 0f && accumulatedDeltaPx < 0f)) {
            accumulatedDeltaPx = 0f
        }
        accumulatedDeltaPx += dyPx

        if (accumulatedDeltaPx <= -hideThresholdPx) {
            if (isNavVisible) isNavVisible = false
            accumulatedDeltaPx = 0f
        } else if (accumulatedDeltaPx >= showThresholdPx) {
            if (!isNavVisible) isNavVisible = true
            accumulatedDeltaPx = 0f
        }
    }

    /**
     * Bridges Android WebView's scrollY coordinates (where increasing scrollY means scrolling down).
     */
    fun onWebViewScroll(scrollY: Int, oldScrollY: Int) {
        if (scrollY <= 4) {
            show()
            return
        }
        val dyPx = (oldScrollY - scrollY).toFloat()
        onScrollDelta(dyPx)
    }

    fun show() {
        accumulatedDeltaPx = 0f
        isNavVisible = true
    }

    fun hide() {
        accumulatedDeltaPx = 0f
        isNavVisible = false
    }

    fun resetForTabChange() {
        show()
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (available.y != 0f) {
                onScrollDelta(available.y)
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            // Also catch scroll events where a child only reports consumed delta
            if (consumed.y != 0f && available.y == 0f) {
                onScrollDelta(consumed.y)
            }
            return Offset.Zero
        }
    }
}

@Composable
fun rememberWorkspaceScrollNavController(): WorkspaceScrollNavController {
    val density = LocalDensity.current
    val hidePx = with(density) { 18.dp.toPx() }
    val showPx = with(density) { 10.dp.toPx() }
    return remember(hidePx, showPx) {
        WorkspaceScrollNavController(
            hideThresholdPx = hidePx,
            showThresholdPx = showPx,
        )
    }
}
