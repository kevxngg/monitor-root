package com.kevxngg.monitorroot

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** true when the window is short (a phone on its side): the top bar folds away while scrolling. */
val LocalShortHeight = staticCompositionLocalOf { false }

/** Below this height the app's top bar takes too much of the screen, so it folds away while scrolling. */
val SHORT_HEIGHT = 480.dp

/**
 * How much of the top bar is hidden, in pixels (0 = fully shown).
 * Follows the finger: scrolling the content down hides the bar first,
 * scrolling up brings it back first. On release it settles open or closed.
 */
@Stable
class ChromeCollapse {
    var maxPx by mutableFloatStateOf(0f)
        internal set
    var offsetPx by mutableFloatStateOf(0f)
        internal set
    var enabled = false
        internal set

    val fraction: Float get() = if (maxPx <= 0f) 0f else (offsetPx / maxPx).coerceIn(0f, 1f)

    fun show() { offsetPx = 0f }

    internal fun updateMax(px: Float) {
        maxPx = px
        if (offsetPx > px) offsetPx = px
    }

    /** Pure step, kept apart for the unit tests: new offset and how much of [dy] it used. */
    fun consume(dy: Float): Float {
        if (!enabled || maxPx <= 0f || dy == 0f) return 0f
        val old = offsetPx
        offsetPx = (old - dy).coerceIn(0f, maxPx)
        return old - offsetPx
    }

    /** Where a half-way bar should settle: the nearest end, or the way the fling was going. */
    fun settleTarget(velocityY: Float): Float = when {
        velocityY < -300f -> maxPx
        velocityY > 300f -> 0f
        offsetPx > maxPx / 2f -> maxPx
        else -> 0f
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            Offset(0f, consume(available.y))

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (!enabled || offsetPx <= 0f || offsetPx >= maxPx) return Velocity.Zero
            val target = settleTarget(consumed.y + available.y)
            animate(offsetPx, target, animationSpec = tween(180)) { v, _ -> offsetPx = v }
            return Velocity.Zero
        }
    }
}

@Composable
fun rememberChromeCollapse() = remember { ChromeCollapse() }

/**
 * Lays out [top] above [content] and [bottom] below it. When [collapsible], the top bar
 * slides up out of view (and the bottom bar down) as the content is scrolled, giving
 * the content the whole screen; scrolling back up brings them back.
 * [resetKey] shows the bars again, e.g. when changing page.
 */
@Composable
fun CollapsingChrome(
    state: ChromeCollapse,
    collapsible: Boolean,
    resetKey: Any?,
    top: @Composable () -> Unit,
    bottom: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    state.enabled = collapsible
    LaunchedEffect(collapsible, resetKey) { state.show() }
    Layout(
        modifier = Modifier.clipToBounds(),
        content = {
            Box { top() }
            Box(Modifier.nestedScroll(state.connection)) { content() }
            Box { bottom() }
        },
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val loose = Constraints(minWidth = w, maxWidth = w, minHeight = 0, maxHeight = h)
        val topP = measurables[0].measure(loose)
        val botP = measurables[2].measure(loose)
        state.updateMax(if (collapsible) topP.height.toFloat() else 0f)
        val off = if (collapsible) state.offsetPx.roundToInt() else 0
        val f = if (collapsible) state.fraction else 0f
        val botShift = (botP.height * f).roundToInt()
        val contentH = (h - topP.height - botP.height + off + botShift).coerceAtLeast(0)
        val contentP = measurables[1].measure(Constraints.fixed(w, contentH))
        layout(w, h) {
            contentP.place(0, topP.height - off)
            topP.place(0, -off)
            botP.place(0, h - botP.height + botShift)
        }
    }
}
