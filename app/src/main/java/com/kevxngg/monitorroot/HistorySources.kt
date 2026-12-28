package com.kevxngg.monitorroot

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock

/**
 * What Android itself remembers of the last hours, for the times Monitor has no records: processor
 * use and battery level (battery statistics) and network traffic (network statistics, one total per
 * hour). It keeps no history of the memory, the graphics, the disk or the processor's temperature.
 */
object AndroidHistory {
    class Point(val t: Long, val value: Float)
    class Data(val cpu: List<Point>, val net: List<Point>, val battery: List<Point>)

    val EMPTY = Data(emptyList(), emptyList(), emptyList())

    /**
     * Both reports are huge, so awk reduces them on the phone.
     * "C,time,busy,total": processor time since the previous line, noted at each battery step.
     * "N,start,length,bytes": traffic of each hour over Wi‑Fi and mobile data, in seconds and bytes.
     */
    private const val SCRIPT = "dumpsys batterystats -c --history 2>/dev/null | awk -F, '" +
        "\$2==\"h\"{d=\$3;if(index(d,\":\")>0){if(index(d,\"TIME:\")>0){n=split(d,a,\":\");t=a[n]+0};next};t+=d;" +
        "for(i=4;i+5<=NF;i++)if(substr(\$i,1,5)==\"Dpst=\"){u=substr(\$i,6)+0;b=u+\$(i+1)+\$(i+2)+\$(i+3)+\$(i+4);" +
        "if(t>1000000000000)printf \"C,%.0f,%d,%d\\n\",t,b,b+\$(i+5)}}'; " +
        "dumpsys netstats --full 2>/dev/null | awk '" +
        "/^[A-Za-z].*:/{x=(\$0~/^Xt stats/)} x&&/ident=/{k=(\$0~/type=[01],/)} " +
        "x&&k&&/bucketDuration=/{split(\$0,a,\"bucketDuration=\");w=a[2]+0} " +
        "x&&k&&/ st=/{s=0;r=0;q=0;for(i=1;i<=NF;i++){split(\$i,a,\"=\");if(a[1]==\"st\")s=a[2];if(a[1]==\"rb\")r=a[2];if(a[1]==\"tb\")q=a[2]};" +
        "if(s>0)printf \"N,%.0f,%d,%.0f\\n\",s,w,r+q}'"

    private const val TTL_MS = 5 * 60_000L
    @Volatile private var cache = EMPTY
    @Volatile private var readAt = 0L

    /** Read with root or Shizuku, at most every 5 minutes. Off the main thread. */
    @Synchronized
    fun read(ctx: Context, now: Long): Data {
        val clock = SystemClock.elapsedRealtime()
        if (readAt != 0L && clock - readAt < TTL_MS) return cache
        if (!RootShell.open() || RootShell.basic) return cache
        readAt = clock
        val battery = runCatching { BatteryLog.withSystem(BatteryLog.read(ctx)) }.getOrDefault(emptyList())
        cache = parse(RootShell.run(SCRIPT), battery, now)
        return cache
    }

    fun parse(lines: List<String>, battery: List<BatteryLog.Entry>, now: Long): Data {
        val since = now - Timeline.KEEP_MS - 2 * 3_600_000L
        val cpu = ArrayList<Point>()
        val hours = java.util.TreeMap<Long, LongArray>()
        var before: List<String>? = null
        for (line in lines) {
            val f = line.trim().split(',')
            if (f.size != 4) continue
            val a = f[1].toLongOrNull() ?: continue
            val b = f[2].toLongOrNull() ?: continue
            val c = f[3].toLongOrNull() ?: continue
            when (f[0]) {
                "C" -> {
                    // Android repeats the last figures until the next battery step
                    if (before?.get(2) == f[2] && before[3] == f[3]) continue
                    val from = before?.get(1)?.toLongOrNull()
                    before = f
                    if (from == null || a <= from || c <= 0 || a < since || a > now) continue
                    cpu += Point((from + a) / 2, (b * 100f / c).coerceIn(0f, 100f))
                }
                "N" -> if (b > 0 && a * 1000 in since..now) {
                    hours.getOrPut(a) { longArrayOf(b, 0L) }[1] += c
                }
            }
        }
        // The hour in progress is divided by the time it has lasted
        val net = hours.map { (start, v) ->
            val end = minOf((start + v[0]) * 1000, now)
            Point((start * 1000 + end) / 2, v[1] / ((end - start * 1000) / 1000f).coerceAtLeast(60f))
        }
        return Data(cpu, net, battery.filter { it.time in since..now }.map { Point(it.time, it.level.toFloat()) })
    }
}

/**
 * A record of the system history while Monitor is closed. It takes advantage of the alarm that
 * already updates the widget and the battery history: about every 5 minutes, only when the phone is
 * awake on its own, with no notification and nothing left running.
 */
object ClosedRecorder {
    private const val APART_MS = 2 * 60_000L
    private var reader: SystemReader? = null

    @Synchronized
    fun record(ctx: Context) {
        if (!Prefs.timeline) return
        val now = System.currentTimeMillis()
        Timeline.init(ctx, now)
        // Nothing yet: Monitor has not been opened and connected, so root must not be asked for from here
        val last = Timeline.all().lastOrNull() ?: return
        // Monitor is open and already recording
        if (now - last.t in 0 until APART_MS) return
        if (!quiet()) { Timeline.put(light(ctx, now)); return }
        Apps.init(ctx) // names of the apps instead of their packages
        val r = reader ?: SystemReader(ctx).also {
            // Loads and speeds need two readings; later ones are averages since the previous alarm
            reader = it
            it.sample()
            SystemClock.sleep(1500)
        }
        val s = r.sample()
        if (s.mem.totalKb > 0) Timeline.put(Timeline.frame(s, System.currentTimeMillis(), s.cpuTotal.takeIf { s.cpuAvailable }))
    }

    /** Magisk shows a message on screen each time an app starts root: with it, only an open connection is used. */
    private fun quiet(): Boolean {
        if (RootShell.connected) return true
        if (Prefs.accessMode != 2) {
            val manager = runCatching {
                val p = ProcessBuilder("su", "-v").redirectErrorStream(true).start()
                p.outputStream.close()
                p.inputStream.bufferedReader().use { it.readLine() }.orEmpty()
            }.getOrDefault("")
            if (manager.contains("magisk", ignoreCase = true)) return false
        }
        return RootShell.open()
    }

    /** Memory and battery, which need no permission. */
    private fun light(ctx: Context, now: Long): Timeline.Frame {
        val m = ActivityManager.MemoryInfo().also { ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        return Timeline.Frame(
            t = now, cpu = null, mem = (m.totalMem - m.availMem) * 100f / m.totalMem.coerceAtLeast(1), gpu = null, temp = null,
            batt = if (level >= 0 && scale > 0) level * 100 / scale else null, netBps = null, diskBps = null, top = emptyList(),
        )
    }
}
