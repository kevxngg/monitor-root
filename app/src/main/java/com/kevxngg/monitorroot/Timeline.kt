package com.kevxngg.monitorroot

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Locale

/**
 * What the phone was doing earlier: a record every 10 s while Monitor is open, with the busiest
 * apps of that moment. Kept for 24 hours in a private file of the app.
 */
object Timeline {
    class Top(val name: String, val cpu: Float, val rssKb: Long)

    class Frame(
        val t: Long,
        val cpu: Float?,
        val mem: Float,
        val gpu: Float?,
        val temp: Float?,
        val batt: Int?,
        val netBps: Long,
        val diskBps: Long?,
        val top: List<Top>,
    )

    const val STEP_MS = 10_000L
    const val KEEP_MS = 24 * 3_600_000L
    private const val FILE = "timeline.tsv"

    private var file: File? = null
    private var frames: List<Frame> = emptyList()

    /** Grows with every record, so the page knows it must redraw. */
    var version by mutableIntStateOf(0)
        private set

    private var sum = 0f
    private var count = 0
    private var last = 0L

    @Synchronized
    fun all(): List<Frame> = frames

    /** Reads the saved records and drops the old ones. Off the main thread. */
    @Synchronized
    fun init(ctx: Context, now: Long) {
        if (file != null) return
        val f = File(ctx.filesDir, FILE)
        file = f
        val saved = runCatching { if (f.exists()) f.readLines() else emptyList() }.getOrDefault(emptyList())
        frames = saved.mapNotNull(::decode).filter { it.t in (now - KEEP_MS)..now }
        if (frames.size != saved.size) rewrite()
        version++
    }

    private fun rewrite() {
        runCatching { file?.writeText(frames.joinToString("") { encode(it) + "\n" }) }
    }

    /** Called with every reading; the CPU of the record is the average since the previous one. */
    @Synchronized
    fun add(s: Snapshot, now: Long) {
        if (!Prefs.timeline || file == null) return
        if (s.cpuAvailable) { sum += s.cpuTotal; count++ }
        // The first reading has no speeds or loads yet
        if (last == 0L) { last = now; return }
        if (now - last in 0 until STEP_MS) return
        last = now
        val frame = Frame(
            t = now, cpu = if (count > 0) sum / count else null, mem = s.mem.usedPct, gpu = s.gpu.load?.toFloat(),
            temp = s.mainTempC, batt = s.batt.level,
            netBps = s.wifi.net.rxBps + s.wifi.net.txBps + (s.mobile?.let { it.rxBps + it.txBps } ?: 0L),
            diskBps = s.disk?.takeIf { it.ioAvailable }?.let { it.readBps + it.writeBps },
            top = busiest(s.processes),
        )
        sum = 0f; count = 0
        val old = frames.firstOrNull()?.let { now - it.t > KEEP_MS + 3_600_000L } == true
        frames = (if (old) frames.filter { now - it.t <= KEEP_MS } else frames) + frame
        if (old) rewrite() else runCatching { file?.appendText(encode(frame) + "\n") }
        version++
    }

    @Synchronized
    fun clear() {
        frames = emptyList()
        runCatching { file?.delete() }
        version++
    }

    /** The five apps with most CPU and the three with most memory. */
    private fun busiest(procs: List<ProcInfo>): List<Top> {
        val vis = procs.filter { it.rssKb > 0 || it.cpu >= 0.1f }
        val (apps, bg) = appRows(vis)
        val rows = apps + bg + nativeRows(vis)
        return (rows.sortedByDescending { it.cpu }.take(5) + rows.sortedByDescending { it.rssKb }.take(3))
            .distinctBy { it.key }.map { Top(it.name, it.cpu, it.rssKb) }
    }

    // ---- Pure parts, for the unit tests ----

    private fun num(v: Float?) = v?.let { "%.1f".format(Locale.US, it) } ?: ""

    fun encode(f: Frame): String = buildList {
        add("${f.t}"); add(num(f.cpu)); add(num(f.mem)); add(num(f.gpu)); add(num(f.temp))
        add(f.batt?.toString() ?: ""); add("${f.netBps}"); add(f.diskBps?.toString() ?: "")
        f.top.forEach { add(it.name.replace('\t', ' ').replace('\n', ' ')); add(num(it.cpu)); add("${it.rssKb}") }
    }.joinToString("\t")

    /** null for a damaged line (for example cut because the phone turned off). */
    fun decode(line: String): Frame? {
        val f = line.split('\t')
        if (f.size < 8 || (f.size - 8) % 3 != 0) return null
        return Frame(
            t = f[0].toLongOrNull() ?: return null, cpu = f[1].toFloatOrNull(), mem = f[2].toFloatOrNull() ?: return null,
            gpu = f[3].toFloatOrNull(), temp = f[4].toFloatOrNull(), batt = f[5].toIntOrNull(),
            netBps = f[6].toLongOrNull() ?: return null, diskBps = f[7].toLongOrNull(),
            top = f.drop(8).chunked(3).map { (n, c, r) -> Top(n, c.toFloatOrNull() ?: 0f, r.toLongOrNull() ?: return null) },
        )
    }

    class Series(val times: LongArray, val values: List<Float?>)

    /** Highest value in each slot of [slotMs], so a short peak is still seen in a long range. */
    fun peaks(frames: List<Frame>, start: Long, slotMs: Long, value: (Frame) -> Float?): Series {
        val slots = frames.filter { it.t >= start }.groupBy { (it.t - start) / slotMs }.toSortedMap()
        return Series(
            LongArray(slots.size).also { a -> slots.keys.forEachIndexed { i, k -> a[i] = start + k * slotMs } },
            slots.values.map { l -> l.mapNotNull(value).maxOrNull() },
        )
    }

    fun nearest(frames: List<Frame>, t: Long): Frame? = frames.minByOrNull { kotlin.math.abs(it.t - t) }
}
