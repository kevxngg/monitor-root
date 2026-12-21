package com.kevxngg.monitorroot

/**
 * Battery use per app and per part of the phone, read from Android's own estimate
 * (`dumpsys batterystats --usage`, the same numbers as Settings → Battery). It counts from the
 * last time Android reset its statistics, usually the last full charge.
 */
object BatteryStats {
    class Part(val key: String, val mah: Double)

    class UidUse(
        val uid: Int?,
        val uidText: String,
        val mah: Double,
        /** Time with the app on screen, in ms. */
        val fgMs: Long,
        /** Use while the app was not on screen: background, foreground service and cached. Null on Android 11 and older, which do not split it. */
        val bgMah: Double?,
        val screenMah: Double,
        val cpuMah: Double,
    )

    class Usage(
        val capacityMah: Int?,
        val parts: List<Part>,
        val uids: List<UidUse>,
        /** When the statistics start (epoch ms) and how long the phone ran on battery since then. */
        val sinceMs: Long?,
        val onBatteryMs: Long?,
        /** Which of Android's two formats was read; null if the output was in neither (nothing to show). */
        val format: Format? = Format.USAGE,
    ) {
        val partsTotal get() = parts.sumOf { it.mah }
        val uidsTotal get() = uids.sumOf { it.mah }
    }

    enum class Format { USAGE, LEGACY }

    const val MARK = "##MONITOR_BT"
    const val LEGACY_MARK = "##MONITOR_LEGACY"
    private const val CHECKIN_FILE = "/data/system/batterystats-checkin.bin"

    /**
     * One root call. Android 12 and newer: the estimate (`--usage`) plus the "since" line of the
     * compact format. `--checkin` is only run when Android has no pending report of its own:
     * with one, `--checkin` hands that report over and deletes it.
     * Android 11 and older have no `--usage`: the statistics since the last charge are read
     * (`--charged`, without the long history) and only the lines Monitor uses are kept.
     */
    const val COMMAND = "o=\"$(dumpsys batterystats --usage 2>&1)\"; " +
        "if printf '%s\\n' \"${'$'}o\" | grep -q '^ *Global *${'$'}'; then " +
        "printf '%s\\n' \"${'$'}o\"; echo '$MARK'; [ -e $CHECKIN_FILE ] || dumpsys batterystats --checkin | grep -m1 ',l,bt,'; " +
        "else echo '$LEGACY_MARK'; dumpsys batterystats --charged | " +
        "sed -n -e '/^  Start clock time:/p' -e '/^  Time on battery:/p' -e '/Estimated power use/,/^  [^ ]/p' " +
        "-e '/^  [u0-9][0-9ai]*:${'$'}/p' -e '/^    Foreground activities:/p'; fi"

    private val CAPACITY = Regex("""Capacity:\s*([\d.]+)""")
    private val PART = Regex("""^\s{6}([a-z_]+):\s+([\d.]+(?:E-?\d+)?)\b""")
    private val UID = Regex("""^\s*UID (\S+):\s+([\d.]+(?:E-?\d+)?)(.*)$""")
    private val STATE = Regex("""\b(fg|bg|fgs|cached):\s+([\d.]+(?:E-?\d+)?)(?:\s+\(([^)]*)\))?""")
    private val COMP = Regex("""(?<![\w:])([a-z_]+)=([\d.]+(?:E-?\d+)?)""")
    private val DUR = Regex("""(\d+)(d|h|ms|m|s)""")

    fun parse(lines: List<String>): Usage {
        if (lines.any { it.trim() == LEGACY_MARK }) return parseLegacy(lines)
        if (lines.none { it.trim() == "Global" }) return Usage(null, emptyList(), emptyList(), null, null, format = null)
        var capacity: Int? = null
        val parts = ArrayList<Part>()
        val uids = ArrayList<UidUse>()
        var inGlobal = false
        var bt: String? = null
        var afterMark = false
        var i = 0
        while (i < lines.size) {
            val l = lines[i]
            if (l.trim() == MARK) { afterMark = true; i++; continue }
            if (afterMark) {
                if (l.contains(",bt,")) bt = l.trim()
                i++; continue
            }
            if (capacity == null) CAPACITY.find(l)?.let { capacity = it.groupValues[1].toDoubleOrNull()?.toInt() }
            val t = l.trim()
            when {
                t == "Global" -> inGlobal = true
                t.startsWith("UID ") -> {
                    inGlobal = false
                    val m = UID.find(l)
                    if (m != null) {
                        val total = m.groupValues[2].toDoubleOrNull() ?: 0.0
                        var fgMs = 0L
                        var bgMah = 0.0
                        STATE.findAll(m.groupValues[3]).forEach { s ->
                            val mah = s.groupValues[2].toDoubleOrNull() ?: 0.0
                            when (s.groupValues[1]) {
                                "fg" -> fgMs += duration(s.groupValues[3])
                                else -> bgMah += mah
                            }
                        }
                        // The next line lists the parts (screen=… cpu=…) for the whole period
                        val comps = lines.getOrNull(i + 1)?.takeIf { !it.trim().startsWith("UID ") && !it.trim().startsWith("(") }
                            ?.let { c -> COMP.findAll(c).associate { it.groupValues[1] to (it.groupValues[2].toDoubleOrNull() ?: 0.0) } }
                            ?: emptyMap()
                        uids += UidUse(
                            uid = uidOf(m.groupValues[1]),
                            uidText = m.groupValues[1],
                            mah = total,
                            fgMs = fgMs,
                            bgMah = bgMah,
                            screenMah = comps["screen"] ?: 0.0,
                            cpuMah = comps["cpu"] ?: 0.0,
                        )
                    }
                }
                inGlobal && t.startsWith("(") -> inGlobal = false
                inGlobal -> PART.find(l)?.let { m ->
                    val v = m.groupValues[2].toDoubleOrNull() ?: 0.0
                    if (v > 0) parts += Part(m.groupValues[1], v)
                }
            }
            i++
        }
        val f = bt?.split(',')
        return Usage(
            capacityMah = capacity,
            parts = parts,
            uids = uids.filter { it.mah > 0 },
            sinceMs = f?.getOrNull(9)?.toLongOrNull()?.takeIf { it > 0 },
            onBatteryMs = f?.getOrNull(5)?.toLongOrNull()?.takeIf { it > 0 },
        )
    }

    private val LEGACY_ITEM = Regex("""^ {4}(Uid (\S+)|[A-Z][A-Za-z -]*?): ([\d.]+(?:E-?\d+)?)\b(.*)$""")
    private val LEGACY_UID = Regex("""^ {2}(u\d+[ai]\d+|\d+):$""")

    /** Names Android 11 and older give to the parts of the phone, mapped to the newer keys. */
    private val LEGACY_PARTS = mapOf(
        "Screen" to "screen",
        "Idle" to "idle",
        "Cell standby" to "mobile_radio",
        "Phone calls" to "phone",
        "Wifi" to "wifi",
        "Bluetooth" to "bluetooth",
        "Flashlight" to "flashlight",
        "Camera" to "camera",
        "Ambient display" to "ambient_display",
    )

    /**
     * Android 11 and older (`dumpsys batterystats --charged`, trimmed by [COMMAND]): the
     * "Estimated power use" list, the time each app spent on screen and the start of the period.
     * Android does not split an app's use into foreground and background there.
     */
    fun parseLegacy(lines: List<String>): Usage {
        var capacity: Int? = null
        var since: Long? = null
        var onBattery: Long? = null
        val parts = ArrayList<Part>()
        val items = ArrayList<Triple<String, Double, Map<String, Double>>>()
        val fg = HashMap<String, Long>()
        var inEstimate = false
        var uid: String? = null
        for (l in lines) {
            val t = l.trim()
            when {
                l.startsWith("  Start clock time:") -> since = runCatching {
                    java.text.SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", java.util.Locale.US).parse(t.substringAfter(':').trim())?.time
                }.getOrNull()
                l.startsWith("  Time on battery:") -> onBattery = duration(t.substringAfter(':').substringBefore('(')).takeIf { it > 0 }
                t.startsWith("Estimated power use") -> { inEstimate = true; uid = null }
                inEstimate && l.startsWith("    Capacity:") -> capacity = CAPACITY.find(l)?.groupValues?.get(1)?.toDoubleOrNull()?.toInt()
                inEstimate && LEGACY_ITEM.matches(l) -> {
                    val m = LEGACY_ITEM.find(l)!!
                    val mah = m.groupValues[3].toDoubleOrNull() ?: 0.0
                    val uidText = m.groupValues[2]
                    if (uidText.isNotEmpty()) {
                        val comps = COMP.findAll(m.groupValues[4]).associate { it.groupValues[1] to (it.groupValues[2].toDoubleOrNull() ?: 0.0) }
                        items += Triple(uidText, mah, comps)
                    } else {
                        LEGACY_PARTS[m.groupValues[1]]?.let { if (mah > 0) parts += Part(it, mah) }
                    }
                }
                LEGACY_UID.matches(l) -> { inEstimate = false; uid = t.removeSuffix(":") }
                uid != null && t.startsWith("Foreground activities:") -> fg[uid!!] = duration(t.substringAfter(':').substringBefore("realtime"))
                inEstimate && l.isNotBlank() && !l.startsWith("    ") -> inEstimate = false
            }
        }
        val uids = items.filter { it.second > 0 }.map { (text, mah, comps) ->
            UidUse(
                uid = uidOf(text), uidText = text, mah = mah,
                fgMs = fg[text] ?: 0L, bgMah = null,
                screenMah = comps["screen"] ?: 0.0, cpuMah = comps["cpu"] ?: 0.0,
            )
        }
        return Usage(capacity, parts, uids, since, onBattery, format = if (capacity != null || items.isNotEmpty() || parts.isNotEmpty()) Format.LEGACY else null)
    }

    /** "1d 3h 3m 53s 787ms" → ms. */
    fun duration(s: String?): Long = DUR.findAll(s ?: "").sumOf { m ->
        val n = m.groupValues[1].toLong()
        when (m.groupValues[2]) {
            "d" -> n * 86_400_000
            "h" -> n * 3_600_000
            "m" -> n * 60_000
            "s" -> n * 1000
            else -> n
        }
    }

    /** "1000" → 1000, "u0a316" → 10316, "u10a5" → 1010005, "u0i3" (isolated) → 99003. */
    fun uidOf(s: String): Int? {
        s.toIntOrNull()?.let { return it }
        val m = Regex("""^u(\d+)([ai])(\d+)$""").find(s) ?: return null
        val user = m.groupValues[1].toInt()
        val n = m.groupValues[3].toInt()
        return user * 100_000 + (if (m.groupValues[2] == "a") 10_000 else 99_000) + n
    }

    /** Spanish names (keys for [tr]) of the parts Android reports. */
    val PART_NAMES = mapOf(
        "screen" to "Pantalla",
        "cpu" to "Procesador (CPU)",
        "camera" to "Cámara",
        "audio" to "Audio",
        "video" to "Vídeo",
        "flashlight" to "Linterna",
        "mobile_radio" to "Red móvil",
        "wifi" to "Wi‑Fi",
        "bluetooth" to "Bluetooth",
        "sensors" to "Sensores",
        "gnss" to "GPS",
        "wakelock" to "Bloqueos de activación",
        "ambient_display" to "Pantalla ambiente",
        "idle" to "Reposo",
        "memory" to "Memoria",
        "phone" to "Llamadas",
        "system_services" to "Servicios del sistema",
        "reattributed_to_other_consumers" to "Repartido entre apps",
    )

    /** Spanish names (keys for [tr]) of well-known system users. */
    val SYSTEM_UIDS = mapOf(
        0 to "Kernel y root",
        1000 to "Sistema Android",
        1001 to "Teléfono y red móvil",
        1002 to "Bluetooth",
        1010 to "Wi‑Fi",
        1013 to "Multimedia",
        1021 to "GPS",
        1041 to "Servidor de audio",
        1047 to "Servidor de cámara",
        1066 to "Estadísticas del sistema",
        2000 to "Shell (adb)",
    )
}
