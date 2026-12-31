package com.kevxngg.monitorroot

import android.content.Context

/**
 * GPU overclock of Diablo Mode: a frequency ABOVE the ones the manufacturer allows.
 *
 * Only MediaTek's own GPU driver takes one without flashing anything: it has a file that receives a
 * frequency and a voltage (gpufreqv2/fix_custom_freq_volt on new chips, gpufreq/gpufreq_fixed_freq_volt
 * on earlier ones) and checks them against its limits. Snapdragon, Exynos, Tensor and Unisoc only take
 * frequencies that are in the kernel's table, so on them the most that can be done is to use all of it.
 *
 * Limits of Monitor's own, on top of the driver's: +30 % frequency and +10 % voltage. The voltage
 * follows the slope of the phone's own table. What is asked for is read back: if the driver did
 * not take it, it is undone and the GPU stays at its normal maximum.
 */
object GpuOverclock {
    const val MAX_FREQ = 1.30f
    const val MAX_VOLT = 1.10f
    /** Hottest the GPU may get with overclock, in °C. */
    const val GPU_LIMIT = 95f
    private const val STEP = 50   // MHz
    private const val V2 = "/proc/gpufreqv2/fix_custom_freq_volt"
    private const val V1 = "/proc/gpufreq/gpufreq_fixed_freq_volt"
    private val ROW = Regex("""\[\d+]\s*freq\s*[:=]\s*(\d+),\s*volt\s*[:=]\s*(\d+)""")

    /** Frequencies (kHz) and voltages (mV x 100) of the phone's table, fastest first. */
    class Table(val file: String, val rows: List<Pair<Int, Int>>) {
        val topKhz get() = rows.first().first
        /** Extra MHz that can be chosen. */
        val steps: List<Int> get() = (STEP..((topKhz * (MAX_FREQ - 1f)) / 1000).toInt() step STEP).toList()
    }

    /** The overclock could not be applied, or was removed because of the heat. */
    @Volatile var failed = false
        private set
    @Volatile var hot = false
        private set
    /** Extra MHz working right now. */
    @Volatile var active = 0
        private set
    private var table: Table? = null

    fun parse(file: String, lines: List<String>): Table? {
        val rows = lines.mapNotNull { l -> ROW.find(l)?.let { it.groupValues[1].toInt() to it.groupValues[2].toInt() } }
            .filter { it.first > 0 && it.second > 0 }.distinctBy { it.first }.sortedByDescending { it.first }
        return if (rows.size < 3) null else Table(file, rows)
    }

    /** Null when this phone's driver does not take custom frequencies. */
    fun read(): Table? {
        if (!RootShell.open() || RootShell.noRoot) return null
        fun exists(f: String) = RootShell.run("[ -e $f ] && echo yes").any { it.contains("yes") }
        return when {
            // On chips with a separate supply for the shader cores, the frequency is the one of the "stack"
            exists(V2) -> parse(V2, RootShell.run("cat /proc/gpufreqv2/stack_working_opp_table 2>/dev/null"))
                ?: parse(V2, RootShell.run("cat /proc/gpufreqv2/gpu_working_opp_table 2>/dev/null"))
            exists(V1) -> parse(V1, RootShell.run("cat /proc/gpufreq/gpufreq_opp_dump 2>/dev/null"))
            else -> null
        }
    }

    /** Frequency (kHz) and voltage (mV x 100) for [extraMhz] more, within the limits. */
    fun target(t: Table, extraMhz: Int): Pair<Int, Int> {
        val (topF, topV) = t.rows.first()
        val freq = minOf(topF + extraMhz * 1000, (topF * MAX_FREQ).toInt())
        // Slope of the upper part of the table (at least 10 % below the top, so rounding does not matter)
        val low = t.rows.firstOrNull { it.first <= topF * 0.9f } ?: t.rows.last()
        val slope = if (topF > low.first) (topV - low.second).coerceAtLeast(0).toFloat() / (topF - low.first) else 0f
        val volt = topV + (freq - topF) * slope
        // Steps of 6.25 mV, upwards: less voltage than needed is what hangs a GPU
        val rounded = kotlin.math.ceil(volt / 625f).toInt() * 625
        return freq to minOf(rounded, (topV * MAX_VOLT).toInt() / 625 * 625).coerceAtLeast(topV)
    }

    /** Applies [extraMhz]; true if the driver took it. */
    fun apply(ctx: Context, extraMhz: Int): Boolean {
        failed = false
        val t = read()
        table = t
        if (t == null || extraMhz <= 0) return false
        val (freq, volt) = target(t, extraMhz)
        // The start-up it was applied in: if the phone restarts with it on, it was not stable
        prefs(ctx).edit().putString("ocBoot", bootId()).commit()
        RootShell.run("echo '$freq $volt' > ${t.file}")
        if (taken(t, freq)) {
            active = extraMhz
            GameLog.add(ctx, "GPU overclock on: $freq kHz, ${volt / 100f} mV (normal maximum ${t.topKhz} kHz)")
            return true
        }
        clear(ctx)
        failed = true
        GameLog.add(ctx, "GPU overclock not taken by the driver: $freq kHz, ${volt / 100f} mV")
        return false
    }

    private fun taken(t: Table, freq: Int) =
        RootShell.run("cat ${t.file} 2>/dev/null").any { l -> Regex("""\d+""").findAll(l).any { it.value == freq.toString() } }

    /** Every few seconds: put back if something removed it, and off for this game if the GPU gets too hot. */
    fun enforce(ctx: Context) {
        val t = table ?: return
        if (active == 0) return
        if ((gpuTemp() ?: 0f) >= GPU_LIMIT) {
            GameLog.add(ctx, "GPU overclock off: too hot")
            clear(ctx)
            hot = true
            return
        }
        val (freq, volt) = target(t, active)
        if (!taken(t, freq)) RootShell.run("echo '$freq $volt' > ${t.file}")
    }

    private fun gpuTemp(): Float? = RootShell.run(
        "for z in /sys/class/thermal/thermal_zone*; do case \"${'$'}(cat ${'$'}z/type)\" in *gpu*|*GPU*) cat ${'$'}z/temp;; esac; done 2>/dev/null"
    ).mapNotNull { it.trim().toFloatOrNull() }.map { if (it > 1000) it / 1000 else it }.filter { it in 1f..150f }.maxOrNull()

    /** "0 0" is how both drivers go back to their own table. */
    fun clear(ctx: Context) {
        active = 0
        for (f in listOf(V2, V1)) RootShell.run("[ -e $f ] && echo '0 0' > $f")
        prefs(ctx).edit().remove("ocBoot").commit()
    }

    fun newSession() { failed = false; hot = false }

    /** The phone restarted with the overclock on: it is not used again until the user chooses it. */
    fun checkAfterRestart(ctx: Context) {
        val boot = prefs(ctx).getString("ocBoot", null) ?: return
        if (boot != bootId()) {
            Prefs.gameOc = 0
            Prefs.save()
            GameLog.add(ctx, "the phone restarted with the GPU overclock on: turned off")
        } else if (active == 0) clear(ctx)
        prefs(ctx).edit().remove("ocBoot").commit()
    }

    private fun bootId() = try {
        java.io.File("/proc/sys/kernel/random/boot_id").readText().trim()
    } catch (_: Exception) {
        RootShell.run("cat /proc/sys/kernel/random/boot_id").firstOrNull()?.trim().orEmpty()
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("diablo", Context.MODE_PRIVATE)
}
