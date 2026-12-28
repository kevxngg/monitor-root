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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

/**
 * A stretch of the system history, drawn like the Performance charts. The time with no records
 * (Monitor was closed) is hatched and named instead of left as an unexplained hole.
 */
@Composable
fun HistoryChart(
    series: Timeline.Series,
    max: Float,
    color: Color,
    start: Long,
    end: Long,
    gapMs: Long,
    modifier: Modifier,
    cursor: Long? = null,
) {
    val win = LocalWin.current
    val measurer = rememberTextMeasurer()
    val empty = tr("Sin registros")
    Spacer(
        modifier.clip(RoundedCornerShape(4.dp)).drawWithCache {
            val w = size.width
            val h = size.height
            val stroke = 1.5.dp.toPx()
            val span = (end - start).coerceAtLeast(1).toFloat()
            val scale = if (max > 0f) max else 1f
            fun x(t: Long) = (t - start) / span * w
            val parts = Timeline.segments(series, gapMs)
            val line = Path()
            val area = Path()
            // Stretches without records, from the end of one curve to the start of the next
            val holes = ArrayList<Pair<Float, Float>>()
            var covered = 0f
            parts.forEachIndexed { n, r ->
                val xs = FloatArray(r.count()) { x(series.times[r.first + it]) }
                val ys = FloatArray(xs.size) { (h - stroke / 2) - (series.values[r.first + it]!! / scale).coerceIn(0f, 1f) * (h - stroke) }
                // The newest record holds until now, and a lone one is seen as a short line
                val now = n == parts.lastIndex && end - series.times[r.last] <= gapMs
                val stop = if (now) w else if (xs.size == 1) xs[0] + 4.dp.toPx() else xs.last()
                val tangents = Curve.tangents(xs, ys)
                val one = Path().apply {
                    moveTo(xs[0], ys[0])
                    for (i in 0 until xs.size - 1) {
                        val third = (xs[i + 1] - xs[i]) / 3f
                        cubicTo(xs[i] + third, ys[i] + tangents[i * 2] * third, xs[i + 1] - third, ys[i + 1] - tangents[i * 2 + 1] * third, xs[i + 1], ys[i + 1])
                    }
                    lineTo(stop, ys.last())
                }
                line.addPath(one)
                area.addPath(Path().apply { addPath(one); lineTo(stop, h); lineTo(xs[0], h); close() })
                if (xs[0] - covered > 2.dp.toPx()) holes += covered to xs[0]
                covered = stop
            }
            if (w - covered > 2.dp.toPx()) holes += covered to w
            val label = measurer.measure(empty, TextStyle(color = win.sub, fontSize = 11.sp), maxLines = 1)
            val grid = color.copy(alpha = if (win.dark) 0.20f else 0.16f)
            val hatch = win.sub.copy(alpha = 0.16f)
            val fill = Brush.verticalGradient(listOf(color.copy(alpha = if (win.dark) 0.30f else 0.22f), color.copy(alpha = 0.02f)))
            val solid = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind {
                for (i in 1 until ArgusTheme.GRID_ROWS) (h * i / ArgusTheme.GRID_ROWS).let { y -> drawLine(grid, Offset(0f, y), Offset(w, y), 1f) }
                for (i in 1 until ArgusTheme.GRID_COLS) (w * i / ArgusTheme.GRID_COLS).let { gx -> drawLine(grid, Offset(gx, 0f), Offset(gx, h), 1f) }
                holes.forEach { (a, b) ->
                    clipRect(a, 0f, b, h) {
                        drawRect(win.card)
                        var d = a - h
                        while (d < b) { drawLine(hatch, Offset(d, h), Offset(d + h, 0f), 1.dp.toPx()); d += 9.dp.toPx() }
                    }
                    if (b - a > label.size.width + 16.dp.toPx()) {
                        val at = Offset((a + b - label.size.width) / 2, (h - label.size.height) / 2f)
                        val pad = 6.dp.toPx()
                        drawRect(win.card, at - Offset(pad, pad / 2), Size(label.size.width + pad * 2, label.size.height + pad))
                        drawText(label, topLeft = at)
                    }
                }
                drawPath(area, fill)
                drawPath(line, color, style = solid)
                cursor?.let { drawLine(win.text, Offset(x(it), 0f), Offset(x(it), h), 1.dp.toPx()) }
                drawRoundRect(color.copy(alpha = 0.55f), Offset.Zero, Size(w, h), CornerRadius(4.dp.toPx()), style = Stroke(1.dp.toPx()))
            }
        },
    )
}
