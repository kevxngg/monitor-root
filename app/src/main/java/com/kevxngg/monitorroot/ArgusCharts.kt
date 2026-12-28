package com.kevxngg.monitorroot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * One clock for every chart: between two readings the curves slide one step. Shared, so they all
 * repaint in the same frame, and about 25 times a second: the curve moves some 20 pixels per
 * second, so more frames would only use battery.
 */
object ChartClock {
    /** How far behind the newest reading the right edge is once it settles, in readings. */
    const val LAG = 1.3f
    /** Readings kept beyond the 60 on screen: the curve must reach past both edges at the largest [slide]. */
    const val SPARE = 3

    private var intervalMs = 1000f
    private var last = 0L
    private var from = 0f

    /**
     * How many steps the newest reading is outside, on the right. A new reading adds one step and
     * never moves what is on screen. It enters beyond the edge ([LAG] over 1), because it also
     * bends the segment before it, and that must not be seen either.
     */
    var slide by mutableFloatStateOf(0f)
        private set

    /** A new reading has been added to the series. */
    fun tick(nowMs: Long) {
        val d = nowMs - last
        // Where the curve is right now: before the interval changes, or it would jump back after a late reading
        val now = position(nowMs)
        // A pause (app hidden, updates stopped) is not a reading interval
        if (last > 0 && d in 100..8000) intervalMs = intervalMs * 0.8f + d * 0.2f
        last = nowMs
        from = if (Prefs.smoothCharts) (now + 1f).coerceAtMost(SPARE.toFloat()) else 0f
        slide = from
    }

    fun position(nowMs: Long): Float = if (last > 0) at(from, nowMs - last, intervalMs) else 0f

    /** Runs while the app is on screen. */
    suspend fun run() {
        while (true) {
            kotlinx.coroutines.delay(33)
            if (slide > 0f) slide = position(android.os.SystemClock.elapsedRealtime())
        }
    }

    /**
     * Pure, for the unit tests: position [ms] after a reading that left the chart at [from]. The speed
     * is one step per interval; being ahead or behind [LAG] is made up a little at a time, over several
     * readings, because doing it in one is seen as the chart braking.
     */
    fun at(from: Float, ms: Long, interval: Float): Float {
        val speed = (1f + 0.25f * (from - 1f - LAG)) / interval
        return (from - speed * ms).coerceIn(0f, SPARE.toFloat())
    }
}

/**
 * Line chart in the Argus style: a smooth curve over a fading fill that slides continuously to the
 * left instead of jumping at every reading.
 *
 * [headroom]: space above the top of the scale (for a label), in dp. [fade]: the left side fades out,
 * under the text of the overview cards. [frame]: border and grid of the Performance charts.
 */
@Composable
fun ArgusGraph(
    values: List<Float>,
    max: Float,
    color: Color,
    modifier: Modifier,
    second: List<Float>? = null,
    frame: Boolean = true,
    grid: Boolean = true,
    fade: Boolean = false,
    headroom: Float = 0f,
    /** false for a series that does not grow with every reading (the battery's 24 hours). */
    live: Boolean = true,
) {
    val win = LocalWin.current
    val dark = win.dark
    val back = win.card
    // The frame is drawn once and only the layer with the curve moves: sliding does not redraw anything
    Box(
        modifier.clip(RoundedCornerShape(if (frame) 4.dp else 0.dp)).drawWithCache {
            val w = size.width
            val h = size.height
            val radius = CornerRadius(4.dp.toPx())
            // On a narrow card the text reaches further in, and the curve must not cross it
            val (solid, clear) = if (w < 230.dp.toPx()) 0.56f to 0.90f else 0.22f to 0.66f
            val mask = Brush.horizontalGradient(solid to back, clear to back.copy(alpha = 0f), startX = 0f, endX = w)
            onDrawWithContent {
                if (grid) {
                    val g = color.copy(alpha = if (dark) 0.20f else 0.16f)
                    for (i in 1 until ArgusTheme.GRID_ROWS) (h * i / ArgusTheme.GRID_ROWS).let { y -> drawLine(g, Offset(0f, y), Offset(w, y), 1f) }
                    for (i in 1 until ArgusTheme.GRID_COLS) (w * i / ArgusTheme.GRID_COLS).let { x -> drawLine(g, Offset(x, 0f), Offset(x, h), 1f) }
                }
                drawContent()
                if (fade) drawRect(mask)
                if (frame) drawRoundRect(color.copy(alpha = 0.55f), Offset.Zero, Size(w, h), radius, style = Stroke(1.dp.toPx()))
            }
        },
    ) {
        Spacer(
            Modifier.matchParentSize().graphicsLayer { translationX = if (live) ChartClock.slide * size.width / (HISTORY - 1) else 0f }.drawWithCache {
                val w = size.width
                val h = size.height
                val stroke = 1.5.dp.toPx()
                val step = w / (HISTORY - 1)
                val top = headroom.dp.toPx()
                val scale = if (max > 0f) max else 1f

                fun curve(v: List<Float>): Path? {
                    if (v.size < 2) return null
                    val xs = FloatArray(v.size) { w - (v.size - 1 - it) * step }
                    // Half a stroke inside, so a value at 0 or at the top is not cut
                    val ys = FloatArray(v.size) {
                        val f = (v[it] / scale).let { x -> if (x.isFinite()) x.coerceIn(0f, 1f) else 0f }
                        (h - stroke / 2) - f * (h - top - stroke)
                    }
                    val t = Curve.tangents(xs, ys)
                    return Path().apply {
                        moveTo(xs[0], ys[0])
                        for (i in 0 until v.size - 1) {
                            val third = (xs[i + 1] - xs[i]) / 3f
                            cubicTo(xs[i] + third, ys[i] + t[i * 2] * third, xs[i + 1] - third, ys[i + 1] - t[i * 2 + 1] * third, xs[i + 1], ys[i + 1])
                        }
                    }
                }

                val line = curve(values)
                val area = line?.let { p ->
                    Path().apply {
                        addPath(p)
                        lineTo(w, h)
                        lineTo(w - (values.size - 1) * step, h)
                        close()
                    }
                }
                val dashed = second?.let(::curve)
                val fill = Brush.verticalGradient(
                    listOf(color.copy(alpha = if (dark) 0.30f else 0.22f), color.copy(alpha = 0.02f)), startY = top, endY = h,
                )
                val solid = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                val dashes = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
                onDrawBehind {
                    area?.let { drawPath(it, fill) }
                    line?.let { drawPath(it, color, style = solid) }
                    dashed?.let { drawPath(it, color, style = dashes) }
                }
            },
        )
    }
}

/** Moments of the system history: step lines, a second reading on its own scale and the chosen moment. */
@Composable
fun StepChart(
    times: LongArray,
    values: List<Float?>,
    max: Float,
    color: Color,
    start: Long,
    end: Long,
    /** A longer gap between two records is left empty: nothing was recorded then. */
    gapMs: Long,
    modifier: Modifier,
    second: List<Float?>? = null,
    secondMax: Float = 100f,
    secondColor: Color = color,
    cursor: Long? = null,
) {
    val win = LocalWin.current
    Spacer(
        modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val span = (end - start).coerceAtLeast(1).toFloat()
            fun x(t: Long) = (t - start) / span * w
            fun build(v: List<Float?>, top: Float, asArea: Boolean): Path {
                val p = Path()
                var open = false
                var lastX = 0f
                var lastY = 0f
                fun close(at: Float) {
                    if (!open) return
                    p.lineTo(at, lastY)
                    if (asArea) { p.lineTo(at, h); p.close() }
                    open = false
                }
                for (i in times.indices) {
                    val value = v.getOrNull(i)
                    if (value == null || !value.isFinite()) { close(lastX); continue }
                    val px = x(times[i])
                    val py = h - (value / top).coerceIn(0f, 1f) * (h - 2f) - 1f
                    if (open && times[i] - times[i - 1] > gapMs) close(minOf(px, lastX + x(start + gapMs / 2)))
                    if (!open) {
                        if (asArea) { p.moveTo(px, h); p.lineTo(px, py) } else p.moveTo(px, py)
                        open = true
                    } else {
                        p.lineTo(px, lastY); p.lineTo(px, py)
                    }
                    lastX = px; lastY = py
                }
                close(if (times.isNotEmpty() && end - times.last() <= gapMs) w else lastX)
                return p
            }
            val area = build(values, max, true)
            val line = build(values, max, false)
            val over = second?.let { build(it, secondMax, false) }
            val fill = Brush.verticalGradient(listOf(color.copy(alpha = if (win.dark) 0.26f else 0.18f), color.copy(alpha = 0.02f)))
            val style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round)
            onDrawBehind {
                for (i in 0..4) (h * i / 4).let { y -> drawLine(win.divider, Offset(0f, y), Offset(w, y), 1f) }
                for (i in 1 until 6) (w * i / 6).let { gx -> drawLine(win.divider, Offset(gx, 0f), Offset(gx, h), 1f) }
                clipPath(Path().apply { addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h)) }) {
                    drawPath(area, fill)
                    drawPath(line, color, style = style)
                    over?.let { drawPath(it, secondColor, style = style) }
                    cursor?.let { drawLine(win.text, Offset(x(it), 0f), Offset(x(it), h), 1.dp.toPx()) }
                }
            }
        },
    )
}
