/*
 * Colours, sizes and curve maths ported from Argus (https://github.com/Ray-lea/Argus),
 * Copyright (C) the Argus contributors, GNU AGPL v3 or later: resources/theme.json,
 * src-gpui/src/frontend/{theme,charts}.rs and crates/argus-view-logic/src/treemap.rs.
 */
package com.kevxngg.monitorroot

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

/** The Argus palette. Its translucent layers are flattened over the window colour, as without Mica. */
object ArgusTheme {
    const val FIGURE = 34
    const val VITALS_HEIGHT = 128
    const val DEVICE_RAIL = 264
    const val DETAILS_WIDTH = 348
    const val GRID_ROWS = 4
    const val GRID_COLS = 6
    const val HEAT_OPACITY = 0.34f

    private val DARK_BG = Color(0xFF202020)
    private val LIGHT_BG = Color(0xFFF3F3F3)
    private fun white(a: Float) = Color.White.copy(alpha = a)
    private fun black(a: Float) = Color.Black.copy(alpha = a)

    val DARK = DarkWin.copy(
        argus = true,
        mica = DARK_BG,
        content = DARK_BG,
        card = white(0.035f).compositeOver(DARK_BG),
        text = Color(0xFFF1F2F6),
        sub = Color(0xFFA9ADBB),
        faint = Color(0xFF6F7384),
        border = white(0.12f).compositeOver(DARK_BG),
        divider = white(0.07f).compositeOver(DARK_BG),
        hover = white(0.12f).compositeOver(DARK_BG),
        control = white(0.06f).compositeOver(DARK_BG),
        select = Color(0xFF4CC2FF).copy(alpha = 0.16f).compositeOver(DARK_BG),
        accent = Color(0xFF4CC2FF),
        eco = Color(0xFF4FD18B),
        warn = Color(0xFFF4B446),
        danger = Color(0xFFFF6A5C),
        onDanger = Color(0xFF2A0400),
    )
    val LIGHT = LightWin.copy(
        argus = true,
        mica = LIGHT_BG,
        content = LIGHT_BG,
        card = white(0.5f).compositeOver(LIGHT_BG),
        text = Color(0xFF1B1C22),
        sub = Color(0xFF5B5F6D),
        faint = Color(0xFF8E92A0),
        border = black(0.14f).compositeOver(LIGHT_BG),
        divider = black(0.075f).compositeOver(LIGHT_BG),
        hover = Color.White,
        control = white(0.72f).compositeOver(LIGHT_BG),
        select = Color(0xFF0067C0).copy(alpha = 0.16f).compositeOver(LIGHT_BG),
        accent = Color(0xFF0067C0),
        eco = Color(0xFF1F9D55),
        warn = Color(0xFF8A5600),
        danger = Color(0xFFC42B1C),
        onDanger = Color.White,
    )

    fun res(r: Res, dark: Boolean): Color = when (r) {
        Res.CPU -> if (dark) Color(0xFF46CFF4) else Color(0xFF0A8BBD)
        Res.MEM -> if (dark) Color(0xFF9B8CFF) else Color(0xFF6A52EC)
        Res.DISK -> if (dark) Color(0xFFF4B446) else Color(0xFFC27A00)
        Res.WIFI, Res.MOBILE -> if (dark) Color(0xFF4FD18B) else Color(0xFF1F9D55)
        Res.GPU -> if (dark) Color(0xFFFF7AA8) else Color(0xFFD6336C)
        Res.TEMP -> if (dark) Color(0xFFB6DC4B) else Color(0xFF6B8E00)
    }

    fun temp(dark: Boolean) = if (dark) Color(0xFFFF8B66) else Color(0xFFCF4F26)
    fun groupBackground(dark: Boolean) = if (dark) Color(0xFFF28CB8) else Color(0xFFC2407A)
    fun groupSystem(dark: Boolean) = if (dark) Color(0xFF9AABBF) else Color(0xFF5C6E82)
    private fun heatColor(dark: Boolean) = if (dark) Color(0xFFF4AA3C) else Color(0xFFF0A01E)

    // ---- Amber shading of busy cells ----

    enum class Heat { PERCENT, MEMORY, RATE }

    /** 0..[HEAT_OPACITY]; nothing below 1 %, 200 MB or 1 MB/s. */
    fun heatAlpha(kind: Heat, value: Double): Float {
        val minimum = when (kind) { Heat.PERCENT -> 1.0; Heat.MEMORY -> 209_715_200.0; Heat.RATE -> 1_048_576.0 }
        if (!value.isFinite() || value < minimum) return 0f
        val level = when (kind) {
            Heat.PERCENT -> value / 40.0
            Heat.MEMORY -> value / 2_147_483_648.0
            Heat.RATE -> log10(value / minimum + 1) / 2.0
        }
        return (level.coerceIn(0.0, 1.0) * HEAT_OPACITY).toFloat()
    }

    fun heat(dark: Boolean, alpha: Float) = heatColor(dark).copy(alpha = alpha)
}

/** Monotone cubic curve: passes through every sample and never overshoots them. */
object Curve {
    private fun tangent(s1: Float, v1: Float, s2: Float, v2: Float): Float =
        if (v1 * v2 > 0f) {
            val left = 2 * s2 + s1
            val right = s2 + 2 * s1
            (left + right) / (left / v1 + right / v2)
        } else 0f

    /** Left and right slope of each segment between consecutive points: [left0, right0, left1, right1…]. */
    fun tangents(xs: FloatArray, ys: FloatArray): FloatArray {
        val n = xs.size - 1
        if (n < 1) return FloatArray(0)
        val span = FloatArray(n) { max(xs[it + 1] - xs[it], 1e-6f) }
        val slope = FloatArray(n) { (ys[it + 1] - ys[it]) / span[it] }
        val out = FloatArray(n * 2)
        var previous = slope[0]
        for (i in 0 until n) {
            val right = if (i + 1 < n) tangent(span[i], slope[i], span[i + 1], slope[i + 1]) else slope[i]
            out[i * 2] = previous
            out[i * 2 + 1] = right
            previous = right
        }
        return out
    }
}

/** Squarified treemap: rectangles whose area follows the weights, as close to squares as they fit. */
object Treemap {
    /** [index] in the weights given; position and size in the units of the frame. */
    class Tile(val index: Int, val x: Float, val y: Float, val w: Float, val h: Float)

    fun squarify(weights: List<Double>, width: Float, height: Float): List<Tile> {
        val kept = weights.withIndex().filter { it.value > 0 && it.value.isFinite() }.sortedByDescending { it.value }
        val total = kept.sumOf { it.value }
        if (kept.isEmpty() || total <= 0 || width <= 0 || height <= 0) return emptyList()
        val areas = kept.map { it.value / total * width * height }
        val out = ArrayList<Tile>(kept.size)
        var x = 0.0; var y = 0.0; var w = width.toDouble(); var h = height.toDouble()
        var start = 0
        while (start < kept.size) {
            val shortest = min(w, h)
            if (shortest <= 1e-6) break
            // The row grows while the next item improves its worst proportion
            var end = start
            var sum = 0.0
            var worst = Double.POSITIVE_INFINITY
            while (end < kept.size) {
                val next = sum + areas[end]
                val thick = next / shortest
                val largest = areas[start] / thick
                val smallest = areas[end] / thick
                val ratio = max(largest / thick, thick / smallest)
                if (ratio > worst) break
                worst = ratio; sum = next; end++
            }
            val thick = sum / shortest
            var along = 0.0
            for (i in start until end) {
                val side = areas[i] / thick
                if (w >= h) out.add(Tile(kept[i].index, x.toFloat(), (y + along).toFloat(), thick.toFloat(), side.toFloat()))
                else out.add(Tile(kept[i].index, (x + along).toFloat(), y.toFloat(), side.toFloat(), thick.toFloat()))
                along += side
            }
            if (w >= h) { x += thick; w -= thick } else { y += thick; h -= thick }
            start = end
        }
        return out
    }
}
