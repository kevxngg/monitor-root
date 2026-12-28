package com.kevxngg.monitorroot

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Locale

/**
 * What the phone was doing earlier: a record every 10 s while Monitor is open and about every
 * 5 minutes while it is closed ([ClosedRecorder]), with the busiest apps of that moment. Kept for
 * 24 hours in a private file of the app; [AndroidHistory] completes what is missing.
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
        val netBps: Long?,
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
        val frame = frame(s, now, if (count > 0) sum / count else null)
        sum = 0f; count = 0
        put(frame)
    }

    fun frame(s: Snapshot, now: Long, cpu: Float?) = Frame(
            t = now, cpu = cpu, mem = s.mem.usedPct, gpu = s.gpu.load?.toFloat(),
            temp = s.mainTempC, batt = s.batt.level,
            netBps = s.wifi.net.rxBps + s.wifi.net.txBps + (s.mobile?.let { it.rxBps + it.txBps } ?: 0L),
            diskBps = s.disk?.takeIf { it.ioAvailable }?.let { it.readBps + it.writeBps },
            top = busiest(s.processes),
    )

    @Synchronized
    fun put(frame: Frame) {
        val now = frame.t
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
        add(f.batt?.toString() ?: ""); add(f.netBps?.toString() ?: ""); add(f.diskBps?.toString() ?: "")
        f.top.forEach { add(it.name.replace('\t', ' ').replace('\n', ' ')); add(num(it.cpu)); add("${it.rssKb}") }
    }.joinToString("\t")

    /** null for a damaged line (for example cut because the phone turned off). */
    fun decode(line: String): Frame? {
        val f = line.split('\t')
        if (f.size < 8 || (f.size - 8) % 3 != 0) return null
        return Frame(
            t = f[0].toLongOrNull() ?: return null, cpu = f[1].toFloatOrNull(), mem = f[2].toFloatOrNull() ?: return null,
            gpu = f[3].toFloatOrNull(), temp = f[4].toFloatOrNull(), batt = f[5].toIntOrNull(),
            netBps = f[6].toLongOrNull(), diskBps = f[7].toLongOrNull(),
            top = f.drop(8).chunked(3).map { (n, c, r) -> Top(n, c.toFloatOrNull() ?: 0f, r.toLongOrNull() ?: return null) },
        )
    }

    /** [android]: points taken from what Android recorded, not from Monitor. */
    class Series(val times: LongArray, val values: List<Float>, private val android: BooleanArray = BooleanArray(times.size)) {
        fun fromAndroid(i: Int) = android[i]

        /** Whether nothing is known between point [i] and the previous one. Android's points are far apart by nature. */
        fun gap(i: Int, gapMs: Long) = times[i] - times[i - 1] > (if (android[i] || android[i - 1]) maxOf(gapMs, 3 * 3_600_000L) else gapMs)
    }

    /** The chart begins at the first record of the range: before it there is nothing to see. */
    fun start(first: Long?, end: Long, span: Long): Long =
        (first ?: 0L).coerceAtMost(end - 180_000L).coerceAtLeast(end - span)

    /** Length of each point of the curve, in fixed steps so it does not change with every record. */
    fun slot(span: Long): Long = longArrayOf(15, 30, 60, 120, 180, 300, 600).map { it * 1000 }.firstOrNull { span / it <= 130 } ?: 720_000L

    /**
     * Average of each slot of [slotMs]. The slots are the same whatever the range shows, so a new
     * record adds a point and does not reshape the curve already drawn.
     */
    fun averages(frames: List<Frame>, slotMs: Long, android: List<AndroidHistory.Point> = emptyList(), apartMs: Long = 0L, value: (Frame) -> Float?): Series {
        val own = frames.mapNotNull { f -> value(f)?.takeIf { it.isFinite() }?.let { AndroidHistory.Point(f.t, it) } }
        val slots = own.groupBy { it.t / slotMs }.mapValues { it.value to false }.toMap(java.util.TreeMap())
        // Android's data only where Monitor has none nearby
        val times = LongArray(own.size) { own[it].t }
        android.filter { p ->
            val k = java.util.Arrays.binarySearch(times, p.t).let { if (it < 0) -it - 1 else it }
            (k == times.size || times[k] - p.t > apartMs) && (k == 0 || p.t - times[k - 1] > apartMs)
        }.groupBy { it.t / slotMs }.forEach { (k, l) -> if (k !in slots) slots[k] = l to true }
        val l = slots.values.toList()
        return Series(
            LongArray(l.size) { i -> l[i].first.sumOf { it.t } / l[i].first.size },
            l.map { (p, _) -> p.map { it.value }.average().toFloat() },
            BooleanArray(l.size) { l[it].second },
        )
    }

    /** Whether some stretch has no records: see [Series.gap]. */
    fun hasGap(s: Series, gapMs: Long): Boolean = (1 until s.times.size).any { s.gap(it, gapMs) }

    fun nearest(frames: List<Frame>, t: Long): Frame? = frames.minByOrNull { kotlin.math.abs(it.t - t) }
}
