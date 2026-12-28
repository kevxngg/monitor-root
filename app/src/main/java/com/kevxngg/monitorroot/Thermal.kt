package com.kevxngg.monitorroot

import kotlin.math.abs

/**
 * Picks the CPU temperature from the kernel's thermal zones, the same way for the Performance page,
 * the floating monitor, the widget, the alerts and game mode.
 *
 * Several zones have temperature-like names but are not temperatures: on Snapdragon "soc" is the
 * battery charge (%), "socd" a power limit, "vbat"/"ibat" battery voltage and current, the "bcl" and
 * "-step" zones throttling levels. Mixed in with real sensors they gave wrong readings.
 */
object Thermal {
    private val NOT_TEMP = Regex("^(soc|socd)$|vbat|ibat|bcl|-step$|lmh|limit|droop|cdev|-lvl|_lvl", RegexOption.IGNORE_CASE)
    private val CPU = Regex("cpu|apc|mtktscpu|cluster", RegexOption.IGNORE_CASE)
    private val SOC = Regex("soc|tsens|mtktsap", RegexOption.IGNORE_CASE)
    /** Sensors inside the processor: the only ones that can really go above 95 °C. */
    private val CHIP = Regex("cpu|gpu|soc|tsens|apc|mtktscpu|cluster", RegexOption.IGNORE_CASE)
    private val BATTERY = Regex("batt", RegexOption.IGNORE_CASE)

    /**
     * A zone value in °C: most kernels report m°C. Battery zones on some kernels report tenths
     * (330 = 33.0 °C), like the battery driver itself.
     */
    fun celsius(raw: Float, type: String = ""): Float = when {
        abs(raw) >= 1000f -> raw / 1000f
        abs(raw) >= 150f && BATTERY.containsMatchIn(type) -> raw / 10f
        else -> raw
    }

    /** False for zones that report something other than a temperature. */
    fun isTemperature(type: String): Boolean = !NOT_TEMP.containsMatchIn(type.trim())

    /** Zones worth reading for the CPU temperature (CPU sensors, or the SoC's if the chip has none). */
    fun isCpuCandidate(type: String): Boolean =
        isTemperature(type) && (CPU.containsMatchIn(type) || SOC.containsMatchIn(type))

    /**
     * Discards sensors that are off or that report impossible or fixed values (for example
     * "ti-cp-standalone", which always reads 100 °C). It remembers the previous values, so each
     * reader keeps its own. Zones are told apart by [clean]'s id (their folder): several can share a type.
     */
    class Filter {
        private val last = HashMap<String, Float>()
        private val stuck = HashMap<String, Int>()

        /** The temperature in °C, or null if the zone must not be shown or used. */
        fun clean(id: String, type: String, raw: Float?, mode: String? = null): Float? {
            if (raw == null || mode == "disabled" || !isTemperature(type)) return null
            val c = celsius(raw, type)
            val times = if (last[id] == c && c >= 90f) (stuck[id] ?: 0) + 1 else 0
            last[id] = c
            stuck[id] = times
            val ok = c > 0f && c < 125f && (c < 95f || (CHIP.containsMatchIn(type) && times < 3))
            return if (ok) c else null
        }
    }

    /** The result and which sensor gave it (for the diagnostics report). */
    data class Pick(val celsius: Float, val sensor: String, val ignored: String? = null)

    /**
     * CPU temperature from (zone type, °C) readings: the hottest CPU sensor. If the chip has no CPU
     * sensor, the hottest SoC sensor. A single sensor more than 20 °C above all the others is a
     * faulty reading and is skipped.
     */
    fun cpu(readings: List<Pair<String, Float>>): Pick? {
        val valid = readings.filter { (t, c) -> c > 0f && c < 125f && isTemperature(t) }
        val pool = valid.filter { CPU.containsMatchIn(it.first) }.ifEmpty { valid.filter { SOC.containsMatchIn(it.first) } }
        val s = pool.sortedByDescending { it.second }
        if (s.isEmpty()) return null
        return if (s.size >= 3 && s[0].second - s[1].second > 20f) Pick(s[1].second, s[1].first, ignored = "${s[0].first} ${s[0].second}")
        else Pick(s[0].second, s[0].first)
    }

    // ---- Android's thermal service (dumpsys thermalservice, Android 10+) ----

    /** Thermal service sensor: name, °C and type (0 = CPU, 1 = GPU, 2 = battery, 3 = case). */
    class Sensor(val name: String, val celsius: Float, val type: Int) {
        /** Name for the lists and for [cpu]: CPU sensors always say so, whatever the maker calls them. */
        val label: String get() = if (type == 0 && !CPU.containsMatchIn(name)) "CPU $name" else name
    }

    private val SERVICE_RE = Regex("""Temperature\{mValue=(-?[\d.]+(?:E-?\d+)?), mType=(-?\d+), mName=([^,}]+)""")
    /** Battery voltage, current and charge: the service lists them next to the real temperatures. */
    private val SERVICE_NOT_TEMP = setOf(6, 7, 8)

    /**
     * Current sensors in the output of "dumpsys thermalservice". The "Cached temperatures" section is
     * not used: it keeps the value of the last warning, which can be hours old.
     */
    fun parseService(lines: List<String>): List<Sensor> =
        lines.dropWhile { !it.contains("Current temperatures from HAL") }
            .drop(1).takeWhile { it.contains("Temperature{") }
            .mapNotNull { l ->
                val m = SERVICE_RE.find(l) ?: return@mapNotNull null
                val c = m.groupValues[1].toFloatOrNull() ?: return@mapNotNull null
                val type = m.groupValues[2].toIntOrNull() ?: -1
                val name = m.groupValues[3].trim()
                if (c <= 0f || c >= 125f || type in SERVICE_NOT_TEMP || !isTemperature(name)) null else Sensor(name, c, type)
            }.distinctBy { it.name }
}
