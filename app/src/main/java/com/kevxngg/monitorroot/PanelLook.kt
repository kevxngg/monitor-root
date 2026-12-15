package com.kevxngg.monitorroot

/**
 * What the floating monitor shows and in which colours. Kept apart from the
 * drawing code so the rules can be unit tested.
 */
object PanelLook {
    /** Data the compact and bar styles can show, in display order. */
    val ITEMS = listOf("cpu", "gpu", "ram", "temp", "fps", "net", "batt")

    /** Style names, in the order of Prefs.panelStyle. */
    const val STYLES = 5
    const val STYLE_BAR = 4
    const val STYLE_COMPACT = 1

    /**
     * true if the panel shows the FPS. The compact and bar styles show only the chosen data;
     * the others always show them. Measuring FPS is the panel's most expensive reading,
     * so it is skipped when nobody sees it.
     */
    fun showsFps(style: Int, items: Set<String>): Boolean =
        (style != STYLE_COMPACT && style != STYLE_BAR) || "fps" in items

    /** Colour presets: 0 = the original mix of colours, then one colour for everything. */
    private val ACCENTS: List<Pair<String, Long>> = listOf(
        "Original" to 0L,
        "Azul" to 0xFF3FA9FF,
        "Verde" to 0xFF36D399,
        "Morado" to 0xFF9B5CFF,
        "Naranja" to 0xFFFF9F43,
        "Rosa" to 0xFFFF5FA2,
        "Blanco" to 0xFFF2F4F7,
    )

    /** Darker versions of the same colours, readable on the light background. */
    private val ACCENTS_LIGHT: List<Long> = listOf(
        0L, 0xFF1D6FD8, 0xFF059669, 0xFF7C3AED, 0xFFC2410C, 0xFFDB2777, 0xFF111827,
    )

    val accentNames: List<String> get() = ACCENTS.map { it.first }

    /** The chosen single colour, or null for the original colours. */
    fun accentColor(index: Int, light: Boolean): Int? {
        if (index <= 0 || index >= ACCENTS.size) return null
        return (if (light) ACCENTS_LIGHT[index] else ACCENTS[index].second).toInt()
    }

    /** Background choices, in the order of Prefs.panelBg. */
    val backgrounds = listOf("Del diseño", "Negro", "Claro")

    /** Turns one item on or off; the last one cannot be turned off (an empty panel says nothing). */
    fun toggle(items: Set<String>, key: String): Set<String> =
        if (key in items) (items - key).ifEmpty { items } else items + key

    /** Reads the saved list, dropping unknown keys; falls back to everything. */
    fun parse(saved: Set<String>?): Set<String> =
        saved?.filter { it in ITEMS }?.toSet()?.ifEmpty { null } ?: ITEMS.toSet()
}
