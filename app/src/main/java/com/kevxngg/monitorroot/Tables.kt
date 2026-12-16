package com.kevxngg.monitorroot

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Which table is being drawn (the page's name), so each tab keeps its own columns. */
val LocalTable = compositionLocalOf { "" }

/**
 * The columns each table shows and how wide they are, chosen by the user like in the Windows
 * Task Manager: hold a column title to pick the columns, drag the edge of a title to resize it.
 * The Name column is always shown and fills the space left.
 */
object TableLayouts {
    const val MIN_DP = 44f
    const val MAX_DP = 420f

    private var sp: SharedPreferences? = null

    /** "table/column" of the hidden columns. */
    private val hidden = mutableStateMapOf<String, Boolean>()

    /** "table/column" → width in dp chosen by the user. */
    private val widths = mutableStateMapOf<String, Float>()

    /** The tables on screen and their columns, for the "Columnas…" menu and dialog. */
    val known = mutableStateMapOf<String, List<Col>>()

    /** Table whose column dialog is open. */
    var chooser by mutableStateOf<String?>(null)

    fun init(ctx: Context) {
        val p = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        sp = p
        hidden.clear()
        p.getStringSet("colsHidden", null)?.forEach { hidden[it] = true }
        widths.clear()
        widths.putAll(decodeWidths(p.getStringSet("colsWidth", null)))
    }

    private fun key(table: String, col: String) = "$table/$col"

    fun isHidden(table: String, col: String) = hidden[key(table, col)] == true

    fun width(table: String, c: Col): Dp = widths[key(table, c.id)]?.dp ?: c.width

    fun isCustom(table: String) = hidden.keys.any { it.startsWith("$table/") } || widths.keys.any { it.startsWith("$table/") }

    fun setHidden(table: String, col: String, hide: Boolean) {
        if (hide) hidden[key(table, col)] = true else hidden.remove(key(table, col))
        save()
    }

    /** Live while dragging; [save] once the finger is lifted. */
    fun resize(table: String, c: Col, dp: Float) {
        widths[key(table, c.id)] = dp.coerceIn(MIN_DP, MAX_DP)
    }

    fun reset(table: String) {
        hidden.keys.filter { it.startsWith("$table/") }.forEach { hidden.remove(it) }
        widths.keys.filter { it.startsWith("$table/") }.forEach { widths.remove(it) }
        save()
    }

    fun save() {
        sp?.edit()
            ?.putStringSet("colsHidden", hidden.keys.toSet())
            ?.putStringSet("colsWidth", encodeWidths(widths))
            ?.apply()
    }

    /** Pure, for the unit tests: "table/col=96" entries. */
    fun encodeWidths(m: Map<String, Float>): Set<String> = m.map { "${it.key}=${it.value.roundToInt()}" }.toSet()

    /** Damaged or out-of-range entries are skipped. */
    fun decodeWidths(set: Set<String>?): Map<String, Float> = (set ?: emptySet()).mapNotNull { e ->
        val i = e.lastIndexOf('=')
        if (i <= 0 || !e.substring(0, i).contains('/')) return@mapNotNull null
        val v = e.substring(i + 1).toFloatOrNull() ?: return@mapNotNull null
        if (v < MIN_DP || v > MAX_DP) null else e.substring(0, i) to v
    }.toMap()
}
