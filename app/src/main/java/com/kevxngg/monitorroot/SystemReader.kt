package com.kevxngg.monitorroot

import android.content.Context
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.abs

data class ProcInfo(
    val pid: Int,
    val ppid: Int,
    val user: String,
    val androidUser: Int?,
    val name: String,
    val state: Char,
    val nice: Int,
    val cpu: Float,
    val cpuTicks: Long,
    val startTicks: Long,
    val rssKb: Long,
    val threads: Int,
    val diskBps: Long,
    val pkg: String?,
    val label: String?,
    val icon: ImageBitmap?,
    val launchable: Boolean,
    /** 64 or 32 bits depending on the zygote that launched the app (null for native processes). */
    val bits: Int? = null,
    /** [diskBps] split into read and written. */
    val readBps: Long = 0,
    val writeBps: Long = 0,
)

data class CoreInfo(val index: Int, val curMhz: Int, val maxMhz: Int, val usage: Float)
data class ThermalInfo(val name: String, val celsius: Float)
data class NetStat(val rxBps: Long = 0, val txBps: Long = 0, val rxTotal: Long = 0, val txTotal: Long = 0)

data class DiskInfo(
    val name: String,
    val type: String,
    val activePct: Float,
    val readBps: Long,
    val writeBps: Long,
    val respMs: Float,
    val totalBytes: Long,
    val freeBytes: Long,
    /** false if only the capacity is known (e.g. with Shizuku, without /proc/diskstats). */
    val ioAvailable: Boolean = true,
    /** Bytes read and written since boot. */
    val readTotal: Long = 0,
    val writeTotal: Long = 0,
    /** File system of /data (f2fs, ext4…). */
    val fsType: String? = null,
)

data class GpuInfo(
    val source: String,
    val model: String?,
    val load: Int?,
    val freqMhz: Int?,
    val maxMhz: Int?,
    val memBytes: Long?,
    val tempC: Float?,
    val tempIsSoc: Boolean,
)

data class BattInfo(
    val level: Int?,
    val tempC: Float?,
    val currentMa: Int?,
    val status: String?,
    val health: String?,
    val voltageMv: Int?,
    /** Real capacity now, design capacity and remaining charge, in mAh. */
    val fullMah: Int? = null,
    val designMah: Int? = null,
    val chargeMah: Int? = null,
    val cycles: Int? = null,
    val technology: String? = null,
    /** Charge type as reported by the kernel (Fast, Standard, Trickle…). */
    val chargeType: String? = null,
)

data class WifiData(
    val net: NetStat,
    val ip: String?,
    val ip6: String?,
    val rssi: Int?,
    val linkMbps: Int?,
    val freqMhz: Int?,
    val ssid: String?,
    val mac: String?,
    /** Wi-Fi standard of the connection (ScanResult.WIFI_STANDARD_*), null if unknown. */
    val standard: Int? = null,
)

data class MemInfo(
    val totalKb: Long,
    val availKb: Long,
    val cachedKb: Long,
    val buffersKb: Long,
    val slabKb: Long,
    val sunreclaimKb: Long,
    val committedKb: Long,
    val commitLimitKb: Long,
    val swapTotalKb: Long,
    val swapFreeKb: Long,
    val zramOrigBytes: Long,
    val zramUsedBytes: Long,
    val freeKb: Long = 0,
    val activeKb: Long = 0,
    val inactiveKb: Long = 0,
    val dirtyKb: Long = 0,
    val pageTablesKb: Long = 0,
) {
    val usedKb get() = totalKb - availKb
    val usedPct get() = if (totalKb > 0) usedKb * 100f / totalKb else 0f
}

data class Snapshot(
    val cpuTotal: Float,
    val cores: List<CoreInfo>,
    val governor: String?,
    val threads: Int,
    val handles: Long,
    val uptimeSec: Long,
    val mem: MemInfo,
    val disk: DiskInfo?,
    val gpu: GpuInfo,
    val thermals: List<ThermalInfo>,
    val mainTempC: Float?,
    val mainTempName: String?,
    val batt: BattInfo,
    val wifi: WifiData,
    val mobile: NetStat?,
    val mobileIfaces: List<String>,
    val processes: List<ProcInfo>,
    /** System load average (1, 5 and 15 minutes). */
    val loadAvg: String? = null,
    val operator: String? = null,
    val netType: String? = null,
    val roaming: Boolean? = null,
    /** false when /proc/<pid>/io cannot be read (Shizuku, or a kernel without I/O accounting). */
    val procIoAvailable: Boolean = true,
    /** Part of [cpuTotal] spent in the kernel (system and interrupts). */
    val cpuKernel: Float = 0f,
    /** false when Android hides /proc/stat (basic access): [cpuTotal] is not a real 0 %. */
    val cpuAvailable: Boolean = true,
    /** Android's own thermal status (0 = normal; Android 10+) and forecast (1 = heavy slowdown; Android 11+). */
    val thermalStatus: Int? = null,
    val thermalHeadroom: Float? = null,
)

private val WS = Regex("\\s+")
private val NUM = Regex("\\d+")
private val CORE = Regex("/cpu(\\d+)/cpufreq/(scaling_cur_freq|cpuinfo_max_freq)$")
private val IPV4 = Regex("inet (\\d+\\.\\d+\\.\\d+\\.\\d+)")
private val IPV6 = Regex("inet6 ([0-9a-fA-F:]+)/\\d+ scope global")
private val GPU_NAME = Regex("gpu|mali|kgsl", RegexOption.IGNORE_CASE)
private val DISK_RE = Regex("^(sd[a-z]|mmcblk\\d+|nvme\\d+n\\d+|vd[a-z])$")
private val MOBILE_RE = Regex("^(rmnet_data\\d+|rmnet\\d+|ccmni\\d+|seth_lte\\d+|wwan\\d+)$")
private val USER_RE = Regex("^u(\\d+)_")
private val SSID_RE = Regex("SSID: \"([^\"]*)\"")
private val OPP_FREQ = Regex("freq\\s*[:=]\\s*(\\d+)", RegexOption.IGNORE_CASE)
private val SOC_TEMP = Regex("soc|mtktscpu|mtktsap|cpu|tsens|apc", RegexOption.IGNORE_CASE)
private val SSID_RE2 = Regex("connected to \"([^\"]*)\"")

private fun nums(s: String?): List<Long> =
    if (s == null) emptyList() else NUM.findAll(s).mapNotNull { it.value.toLongOrNull() }.toList()

private fun List<String>.long(i: Int) = getOrNull(i)?.toLongOrNull() ?: 0L

/** Normalizes a frequency that may come in Hz, kHz or MHz. */
private fun toMhz(v: Long): Int = when {
    v > 10_000_000 -> v / 1_000_000
    v > 10_000 -> v / 1000
    else -> v
}.toInt()

/** Readable name of the mobile network type reported by Android (gsm.network.type). */
private fun networkLabel(t: String): String = when (t.uppercase()) {
    "NR", "NR_SA", "NR_NSA" -> "5G"
    "LTE", "LTE_CA" -> "4G (LTE)"
    "HSPA", "HSPAP", "HSDPA", "HSUPA", "UMTS", "TD_SCDMA" -> "3G ($t)"
    "GPRS", "EDGE", "GSM", "CDMA", "1XRTT" -> "2G ($t)"
    "IWLAN" -> "Wi‑Fi (IWLAN)"
    else -> t
}

/** Wi-Fi channel number from the frequency in MHz. */
fun wifiChannel(mhz: Int): Int? = when (mhz) {
    2484 -> 14
    in 2412..2472 -> (mhz - 2407) / 5
    in 5160..5895 -> (mhz - 5000) / 5
    in 5955..7115 -> (mhz - 5950) / 5
    else -> null
}

private const val KG = "/sys/class/kgsl/kgsl-3d0/"
private const val BAT = "/sys/class/power_supply/battery/"

private val SYS_FILES = listOf(
    "/sys/devices/system/cpu/cpu*/cpufreq/scaling_cur_freq",
    "/sys/devices/system/cpu/cpu*/cpufreq/cpuinfo_max_freq",
    "/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor",
    "/sys/class/thermal/thermal_zone*/type",
    "/sys/class/thermal/thermal_zone*/temp",
    "/sys/class/thermal/thermal_zone*/mode",
    "${BAT}capacity", "${BAT}temp", "${BAT}current_now", "${BAT}status", "${BAT}health", "${BAT}voltage_now",
    "${BAT}charge_full", "${BAT}charge_full_design", "${BAT}charge_counter", "${BAT}cycle_count",
    "${BAT}technology", "${BAT}charge_type",
    "/proc/loadavg",
    "/proc/mtk_mali/gpu_memory",
    "/sys/block/zram0/mm_stat",
    "${KG}gpu_busy_percentage", "${KG}gpubusy", "${KG}devfreq/cur_freq", "${KG}gpuclk",
    "${KG}gpu_model", "${KG}max_gpuclk", "${KG}devfreq/max_freq",
    "/sys/class/kgsl/kgsl/page_alloc",
    "/sys/kernel/gpu/gpu_busy", "/sys/kernel/gpu/gpu_clock", "/sys/kernel/gpu/gpu_model", "/sys/kernel/gpu/gpu_max_clock",
    "/sys/kernel/ged/hal/gpu_utilization", "/sys/kernel/ged/hal/current_freqency",
    "/sys/module/ged/parameters/gpu_loading",
    "/sys/class/devfreq/*/cur_freq",
    "/sys/class/devfreq/*/max_freq",
    "/sys/class/misc/mali0/device/gpuinfo",
)

// Every process: the most expensive part of a reading (hundreds of files and a ps).
private val PROC_SCRIPT = """
    echo @@PSTAT; cat /proc/[0-9]*/stat
    echo @@PS; ps -A -o PID,USER,RSS,NAME
    echo @@IO; grep -H -e '^read_bytes' -e '^write_bytes' /proc/[0-9]*/io
""".trimIndent()

// A single root shell call per update.
private val SCRIPT = """
    echo @@STAT; grep '^cpu' /proc/stat
    echo @@UP; cat /proc/uptime
    echo @@MEM; cat /proc/meminfo
    echo @@DISK; cat /proc/diskstats
    echo @@FILE; cat /proc/sys/fs/file-nr
    echo @@SYS; grep -H . ${SYS_FILES.joinToString(" ")}
    echo @@NET; cat /proc/net/dev
    echo @@IP; ip -o addr show wlan0
""".trimIndent()

// Data that changes rarely: read every 5 updates.
private val SLOW_SCRIPT = """
    echo @@SSID; cmd wifi status
    echo @@MAC; cat /sys/class/net/wlan0/address
    echo @@GPUOPP; cat /proc/gpufreqv2/gpu_working_opp_table || cat /proc/gpufreqv2/gpu_signed_opp_table /proc/gpufreq/gpufreq_opp_dump
    echo @@TEL; echo "op=${'$'}(getprop gsm.operator.alpha)"; echo "type=${'$'}(getprop gsm.network.type)"; echo "roam=${'$'}(getprop gsm.operator.isroaming)"
    echo @@FS; grep ' /data ' /proc/mounts
""".trimIndent()

private class DiskPrev(val name: String, val rd: Long, val wr: Long, val ios: Long, val msRw: Long, val msIo: Long)

class SystemReader(context: Context) {
    private val appCtx = context.applicationContext
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private var prevCpu = HashMap<String, Pair<Long, Long>>()
    private var prevProc = HashMap<Int, Long>()
    // Total CPU ticks and time of the last process reading: processes are not read on every
    // update, so their CPU and disk use is measured over the time since that reading
    private var prevProcCpuTotal = 0L
    private var prevProcTime = 0L
    private var lastProcs: List<ProcInfo> = emptyList()
    private var lastThreads = 0
    /** Bytes read and written by each process. */
    private var prevIo = HashMap<Int, LongArray>()
    private var prevKernel = 0L
    private var prevNet = HashMap<String, Pair<Long, Long>>()
    /** Previous reading of every disk: phones with UFS have several (sda, sdb…) and any of them can be the busy one. */
    private var prevDisks = HashMap<String, DiskPrev>()
    private var lastProcIo = true
    private var prevTime = 0L
    private var counter = 0
    private var ssid: String? = null
    private var mac: String? = null
    private var gpuOppMaxMhz: Int? = null
    private var operator: String? = null
    private var netType: String? = null
    private var roaming: Boolean? = null
    private var fsType: String? = null
    private val tempFilter = Thermal.Filter()

    private fun sections(lines: List<String>): Map<String, List<String>> {
        val sec = HashMap<String, MutableList<String>>()
        var cur: MutableList<String>? = null
        for (line in lines) {
            if (line.startsWith("@@")) {
                val l = ArrayList<String>()
                sec[line.removePrefix("@@").trim()] = l
                cur = l
            } else {
                cur?.add(line)
            }
        }
        return sec
    }

    /**
     * [procs] = false skips reading every process (only the Processes, Details, Services and
     * Users tabs list them): the previous list is kept, which saves most of the work.
     */
    fun sample(procs: Boolean = true): Snapshot {
        if (counter % 5 == 0) {
            val slow = sections(RootShell.run(SLOW_SCRIPT))
            ssid = slow["SSID"]?.firstNotNullOfOrNull {
                (SSID_RE.find(it) ?: SSID_RE2.find(it))?.groupValues?.get(1)
            }?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
            mac = slow["MAC"]?.firstOrNull()?.trim()?.takeIf { it.contains(':') }
            gpuOppMaxMhz = slow["GPUOPP"].orEmpty()
                .mapNotNull { OPP_FREQ.find(it)?.groupValues?.get(1)?.toLongOrNull() }
                .maxOrNull()?.let(::toMhz) ?: gpuOppMaxMhz
            // Mobile network: with two SIMs the values come separated by commas
            fun prop(key: String) = slow["TEL"]?.firstOrNull { it.startsWith("$key=") }?.substringAfter('=')
                ?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() && !it.equals("unknown", ignoreCase = true) }
            operator = prop("op")?.distinct()?.joinToString(" / ")?.ifEmpty { null }
            netType = prop("type")?.distinct()?.joinToString(" / ") { networkLabel(it) }?.ifEmpty { null }
            roaming = prop("roam")?.takeIf { it.isNotEmpty() }?.any { it == "true" }
            fsType = slow["FS"]?.firstOrNull()?.trim()?.split(WS)?.getOrNull(2) ?: fsType
            GlInfo.load()
        }
        counter++

        val sec = sections(RootShell.run(if (procs) PROC_SCRIPT + "\n" + SCRIPT else SCRIPT))
        val now = SystemClock.elapsedRealtime()
        val dt = if (prevTime > 0) (now - prevTime) / 1000f else 0f
        prevTime = now

        // ---- CPU (total and per core) ----
        var cpuTotal = 0f
        var cpuKernel = 0f
        var cpuTicksNow = 0L
        val coreUsage = HashMap<Int, Float>()
        val newCpu = HashMap<String, Pair<Long, Long>>()
        sec["STAT"]?.forEach { l ->
            val f = l.trim().split(WS)
            val n = f.drop(1).mapNotNull { it.toLongOrNull() }
            if (n.size < 5) return@forEach
            val total = n.take(8).sum()
            val idle = n[3] + n[4]
            // system + irq + softirq
            val kernel = n[2] + (n.getOrNull(5) ?: 0L) + (n.getOrNull(6) ?: 0L)
            val key = f[0]
            val prev = prevCpu[key]
            if (prev != null) {
                val dT = total - prev.first
                val dI = idle - prev.second
                val pct = if (dT > 0) ((dT - dI) * 100f / dT).coerceIn(0f, 100f) else 0f
                if (key == "cpu") {
                    cpuTotal = pct
                    val dK = kernel - prevKernel
                    cpuKernel = if (dT > 0) (dK * 100f / dT).coerceIn(0f, pct) else 0f
                } else {
                    key.removePrefix("cpu").toIntOrNull()?.let { coreUsage[it] = pct }
                }
            }
            newCpu[key] = total to idle
            if (key == "cpu") {
                cpuTicksNow = total
                prevKernel = kernel
            }
        }
        prevCpu = newCpu

        val uptime = sec["UP"]?.firstOrNull()?.substringBefore(' ')?.toDoubleOrNull()?.toLong()
            ?: (now / 1000)   // hidden without root or Shizuku; Android's clock counts the same

        // ---- Per-process disk I/O ----
        val ioNow = HashMap<Int, LongArray>()
        sec["IO"]?.forEach { l ->
            val b = l.indexOf("/io:")
            if (!l.startsWith("/proc/") || b < 0) return@forEach
            val pid = l.substring(6, b).toIntOrNull() ?: return@forEach
            val v = l.substring(b + 4).substringAfter(':').trim().toLongOrNull() ?: return@forEach
            val rw = ioNow.getOrPut(pid) { LongArray(2) }
            if (l.startsWith("read_bytes", b + 4)) rw[0] = v else rw[1] = v
        }

        // ---- Processes ----
        val names = HashMap<Int, Pair<String, String>>()
        val rss = HashMap<Int, Long>()
        // Basic access: Android hides Monitor even from the shell it opens, and the only process that
        // shell sees is itself. Monitor reads its own files instead.
        val own = if (RootShell.basic) ownProcess() else null
        (own?.first ?: sec["PS"]?.drop(1))?.forEach { l ->
            val p = l.trim().split(WS, limit = 4)
            if (p.size == 4) {
                val pid = p[0].toIntOrNull() ?: return@forEach
                names[pid] = p[1] to p[3]
                rss[pid] = p[2].toLongOrNull() ?: 0L
            }
        }
        val newProc = HashMap<Int, Long>()
        val procList = ArrayList<ProcInfo>()
        var threadsTotal = 0
        val procDt = if (prevProcTime > 0) (now - prevProcTime) / 1000f else 0f
        // Without /proc/stat the total is worked out from the clock: 100 ticks per second and core
        val procTicks = if (own != null) (procDt * 100 * Runtime.getRuntime().availableProcessors()).toLong()
        else if (prevProcCpuTotal > 0) cpuTicksNow - prevProcCpuTotal else 0L
        (own?.second ?: sec["PSTAT"])?.forEach { l ->
            val open = l.indexOf('(')
            val close = l.lastIndexOf(')')
            if (open < 0 || close < 0 || close + 2 > l.length) return@forEach
            val pid = l.substring(0, open).trim().toIntOrNull() ?: return@forEach
            val comm = l.substring(open + 1, close)
            val f = l.substring(close + 2).split(' ')
            if (f.size < 20) return@forEach
            val ticks = f.long(11) + f.long(12)
            val threads = f.long(17).toInt()
            threadsTotal += threads
            newProc[pid] = ticks
            val prev = prevProc[pid]
            val cpu = if (prev != null && procTicks > 0) (ticks - prev) * 100f / procTicks else 0f
            val io = ioNow[pid]
            val pio = prevIo[pid]
            fun ioRate(i: Int) = if (io != null && pio != null && procDt > 0) ((io[i] - pio[i]) / procDt).toLong().coerceAtLeast(0) else 0L
            val readBps = ioRate(0)
            val writeBps = ioRate(1)
            val (user, rawName) = names[pid] ?: ("?" to comm)
            // The app is found from the process's user (its uid); the name is only the fallback,
            // because many apps run processes whose name is not their package
            val byUid = ProcessMapping.uidOf(user)?.let { ProcessMapping.pick(rawName, Apps.packagesForUid(it)) }
            val pkgCandidate = byUid ?: rawName.substringBefore(':')
            val meta = if (pkgCandidate.contains('.') && !pkgCandidate.startsWith("/")) Apps.meta(pkgCandidate) else null
            procList.add(
                ProcInfo(
                    pid = pid,
                    ppid = f.long(1).toInt(),
                    user = user,
                    androidUser = USER_RE.find(user)?.groupValues?.get(1)?.toIntOrNull(),
                    name = if (meta != null) rawName else shortProcessName(rawName),
                    state = f[0].firstOrNull() ?: '?',
                    nice = f.long(16).toInt(),
                    cpu = cpu.coerceIn(0f, 100f),
                    cpuTicks = ticks,
                    startTicks = f.long(19),
                    rssKb = rss[pid] ?: 0L,
                    threads = threads,
                    diskBps = readBps + writeBps,
                    pkg = if (meta != null) pkgCandidate else null,
                    label = meta?.label,
                    icon = meta?.icon,
                    launchable = meta?.launchable ?: false,
                    bits = when (names[f.long(1).toInt()]?.second) {
                        "zygote64" -> 64
                        "zygote" -> 32
                        else -> null
                    },
                    readBps = readBps,
                    writeBps = writeBps,
                )
            )
        }
        if (procs) {
            // No /io line at all: the column has no data (it is not "0 MB/s")
            lastProcIo = ioNow.isNotEmpty()
            prevProc = newProc
            prevIo = ioNow
            prevProcCpuTotal = cpuTicksNow
            prevProcTime = now
            lastProcs = procList
            lastThreads = threadsTotal
        }

        // ---- /sys files (path -> value) ----
        val sys = LinkedHashMap<String, String>()
        sec["SYS"]?.forEach { l ->
            val i = l.indexOf(':')
            if (i > 0) sys.putIfAbsent(l.substring(0, i), l.substring(i + 1).trim())
        }

        // ---- Memory ----
        val memLines = sec["MEM"].orEmpty()
        fun memKb(key: String) =
            memLines.firstOrNull { it.startsWith("$key:") }?.split(WS)?.getOrNull(1)?.toLongOrNull() ?: 0L
        val zram = nums(sys["/sys/block/zram0/mm_stat"])
        val mem = MemInfo(
            totalKb = memKb("MemTotal"),
            availKb = memKb("MemAvailable"),
            cachedKb = memKb("Cached"),
            buffersKb = memKb("Buffers"),
            slabKb = memKb("Slab"),
            sunreclaimKb = memKb("SUnreclaim"),
            committedKb = memKb("Committed_AS"),
            commitLimitKb = memKb("CommitLimit"),
            swapTotalKb = memKb("SwapTotal"),
            swapFreeKb = memKb("SwapFree"),
            zramOrigBytes = zram.getOrNull(0) ?: 0L,
            zramUsedBytes = zram.getOrNull(2) ?: 0L,
            freeKb = memKb("MemFree"),
            activeKb = memKb("Active"),
            inactiveKb = memKb("Inactive"),
            dirtyKb = memKb("Dirty"),
            pageTablesKb = memKb("PageTables"),
        )

        // ---- Cores ----
        val curF = HashMap<Int, Int>()
        val maxF = HashMap<Int, Int>()
        sys.forEach { (k, v) ->
            val m = CORE.find(k) ?: return@forEach
            val idx = m.groupValues[1].toInt()
            val mhz = ((v.toLongOrNull() ?: 0L) / 1000).toInt()
            if (m.groupValues[2] == "scaling_cur_freq") curF[idx] = mhz else maxF[idx] = mhz
        }
        val cores = (curF.keys + maxF.keys + coreUsage.keys).sorted().distinct()
            .map { CoreInfo(it, curF[it] ?: 0, maxF[it] ?: 0, coreUsage[it] ?: 0f) }

        // ---- Temperatures ----
        // Sensors that are off, or that report impossible or fixed values, are discarded
        // (e.g. "ti-cp-standalone", which always reads 100 °C).
        val zones = sys.keys
            .filter { it.contains("thermal_zone") && it.endsWith("/temp") }
            .mapNotNull { k ->
                val base = k.removeSuffix("/temp")
                val name = sys["$base/type"] ?: base.substringAfterLast('/')
                tempFilter.clean(base, name, sys[k]?.toFloatOrNull(), sys["$base/mode"])?.let { ThermalInfo(name, it) }
            }
        // Some phones let Shizuku read a few zones but none of the processor: Android's service adds its own
        val zonesHaveCpu = Thermal.cpu(zones.map { it.name to it.celsius }) != null
        val extra = if (zonesHaveCpu) emptyList() else AndroidStats.thermalSensors()
            .filter { s -> zones.none { it.name == s.label } }.map { ThermalInfo(it.label, it.celsius) }
        val thermals = (zones + extra).sortedByDescending { it.celsius }
        // Same choice as the floating monitor. Without a processor sensor there is no processor
        // temperature: another part's (battery, antenna, case) must not pass for it
        val mainTemp = Thermal.cpu(thermals.map { it.name to it.celsius })?.let { ThermalInfo(it.sensor, it.celsius) }

        // ---- Battery ----
        // Capacities come in µAh on most kernels and in mAh on some: both are normalized to mAh
        fun battMah(key: String) = sys[BAT + key]?.toLongOrNull()?.takeIf { it > 0 }
            ?.let { if (it > 100_000) (it / 1000).toInt() else it.toInt() }
        val battSys = BattInfo(
            level = sys[BAT + "capacity"]?.toIntOrNull(),
            tempC = sys[BAT + "temp"]?.toFloatOrNull()?.div(10f),
            // Each manufacturer uses a different sign: normalized according to the state
            // (+ charging, − discharging).
            currentMa = sys[BAT + "current_now"]?.toLongOrNull()
                ?.let { if (abs(it) > 10_000) (it / 1000).toInt() else it.toInt() }
                ?.let {
                    when (sys[BAT + "status"]) {
                        "Charging" -> abs(it)
                        "Discharging" -> -abs(it)
                        else -> it
                    }
                },
            status = when (sys[BAT + "status"]) {
                "Charging" -> "Cargando"
                "Discharging" -> "Descargando"
                "Full" -> "Completa"
                "Not charging" -> "No se está cargando"
                null -> null
                else -> sys[BAT + "status"]
            },
            health = when (sys[BAT + "health"]) {
                "Good" -> "Buena"
                "Overheat" -> "Sobrecalentada"
                "Dead" -> "Agotada"
                "Cold" -> "Fría"
                null -> null
                else -> sys[BAT + "health"]
            },
            voltageMv = sys[BAT + "voltage_now"]?.toLongOrNull()
                ?.let { if (it > 100_000) (it / 1000).toInt() else it.toInt() },
            fullMah = battMah("charge_full"),
            designMah = battMah("charge_full_design"),
            chargeMah = battMah("charge_counter"),
            cycles = sys[BAT + "cycle_count"]?.toIntOrNull()?.takeIf { it > 0 },
            technology = sys[BAT + "technology"]?.takeIf { it.isNotBlank() && it != "Unknown" },
            chargeType = sys[BAT + "charge_type"]?.takeIf { it.isNotBlank() && it != "Unknown" && it != "N/A" },
        )
        // What /sys does not provide (happens with Shizuku) is filled in with Android's battery API
        val batt = if (battSys.level != null && battSys.tempC != null && battSys.voltageMv != null) battSys else {
            val api = AndroidStats.battery(appCtx)
            BattInfo(
                level = battSys.level ?: api.level,
                tempC = battSys.tempC ?: api.tempC,
                currentMa = battSys.currentMa ?: api.currentMa,
                status = battSys.status ?: api.status,
                health = battSys.health ?: api.health,
                voltageMv = battSys.voltageMv ?: api.voltageMv,
                fullMah = battSys.fullMah,
                designMah = battSys.designMah,
                chargeMah = battSys.chargeMah ?: api.chargeMah,
                cycles = battSys.cycles,
                technology = battSys.technology ?: api.technology,
                chargeType = battSys.chargeType,
            )
        }

        // ---- GPU ----
        var gpuSrc = "No detectada"
        var gpuModel: String? = null
        var gpuLoad: Int? = null
        var gpuFreqRaw: String? = null
        var gpuMaxRaw: String? = null
        var gpuMem: Long? = null
        when {
            sys.keys.any { it.startsWith(KG) } -> {
                gpuSrc = "Adreno"
                gpuModel = sys[KG + "gpu_model"]
                gpuLoad = nums(sys[KG + "gpu_busy_percentage"]).firstOrNull()?.toInt()
                    ?: nums(sys[KG + "gpubusy"]).let { n ->
                        if (n.size >= 2 && n[1] > 0) (n[0] * 100 / n[1]).toInt() else null
                    }
                gpuFreqRaw = sys[KG + "devfreq/cur_freq"] ?: sys[KG + "gpuclk"]
                gpuMaxRaw = sys[KG + "max_gpuclk"] ?: sys[KG + "devfreq/max_freq"]
                gpuMem = sys["/sys/class/kgsl/kgsl/page_alloc"]?.toLongOrNull()
            }
            "/sys/kernel/gpu/gpu_busy" in sys || "/sys/kernel/gpu/gpu_clock" in sys -> {
                gpuSrc = "Mali"
                gpuModel = sys["/sys/kernel/gpu/gpu_model"]
                gpuLoad = nums(sys["/sys/kernel/gpu/gpu_busy"]).firstOrNull()?.toInt()
                gpuFreqRaw = sys["/sys/kernel/gpu/gpu_clock"]
                gpuMaxRaw = sys["/sys/kernel/gpu/gpu_max_clock"]
            }
            "/sys/kernel/ged/hal/gpu_utilization" in sys -> {
                gpuSrc = "Mali (MediaTek)"
                // gpu_utilization always reads 0 on many newer kernels; gpu_loading is the reliable one.
                // The larger of the two is used.
                gpuLoad = listOfNotNull(
                    nums(sys["/sys/kernel/ged/hal/gpu_utilization"]).firstOrNull(),
                    nums(sys["/sys/module/ged/parameters/gpu_loading"]).firstOrNull(),
                ).maxOrNull()?.toInt()?.coerceIn(0, 100)
                gpuFreqRaw = sys["/sys/kernel/ged/hal/current_freqency"]
            }
            else -> {
                val d = sys.keys.firstOrNull { it.startsWith("/sys/class/devfreq/") && GPU_NAME.containsMatchIn(it) }
                if (d != null) {
                    gpuSrc = d.removePrefix("/sys/class/devfreq/").substringBefore('/')
                    gpuFreqRaw = sys[d]
                }
            }
        }
        // Mali on MediaTek: memory in use, in 4 KB pages ("mali0  106209")
        if (gpuMem == null) {
            gpuMem = sys["/proc/mtk_mali/gpu_memory"]?.trim()?.split(WS)?.getOrNull(1)?.toLongOrNull()
                ?.takeIf { it > 0 }?.times(4096)
        }
        // GPU devfreq (Mali on MediaTek/Exynos and others)
        val gpuDevfreq = sys.keys
            .filter { it.startsWith("/sys/class/devfreq/") && GPU_NAME.containsMatchIn(it) }
            .map { it.substringBeforeLast('/') }
            .firstOrNull()
        if (gpuFreqRaw == null && gpuDevfreq != null) gpuFreqRaw = sys["$gpuDevfreq/cur_freq"]
        val maxMhz = nums(gpuMaxRaw).maxOrNull()?.let(::toMhz)
            ?: gpuDevfreq?.let { nums(sys["$it/max_freq"]).maxOrNull()?.let(::toMhz) }
            ?: gpuOppMaxMhz
        // Name: the graphics driver's, otherwise the sysfs one
        val maliInfo = sys["/sys/class/misc/mali0/device/gpuinfo"]?.substringBefore(" r")?.trim()
        val model = GlInfo.renderer ?: gpuModel?.takeIf { it.isNotBlank() } ?: maliInfo
        // Temperature: GPU sensor; if the chip has none, the SoC's
        val gpuTemp = thermals.filter { it.name.contains("gpu", ignoreCase = true) }.maxOfOrNull { it.celsius }
        val socTemp = if (gpuTemp == null) thermals.filter { SOC_TEMP.containsMatchIn(it.name) }.maxOfOrNull { it.celsius } else null
        if (gpuLoad == null) Diag.log("gpu", "GPU usage not readable (source: $gpuSrc, model: ${model ?: "unknown"})")
        val gpu = GpuInfo(
            source = gpuSrc,
            model = model,
            load = gpuLoad?.coerceIn(0, 100),
            freqMhz = nums(gpuFreqRaw).maxOrNull()?.let(::toMhz),
            maxMhz = maxMhz,
            memBytes = gpuMem,
            tempC = gpuTemp ?: socTemp,
            tempIsSoc = gpuTemp == null && socTemp != null,
        )

        // ---- Disk ----
        // Every physical disk is read: the activity is the busiest one's, the speeds add up.
        // The name and type are those of the disk that has moved the most data since boot,
        // so they do not jump from one disk to another.
        var disk: DiskInfo? = null
        val disks = sec["DISK"].orEmpty()
            .map { it.trim().split(WS) }
            .filter { it.size >= 13 && DISK_RE.matches(it[2]) }
        val main = disks.maxByOrNull { it.long(5) + it.long(9) }
        if (main != null) {
            var act = 0f
            var rBps = 0L
            var wBps = 0L
            var resp = 0f
            var rdTotal = 0L
            var wrTotal = 0L
            val next = HashMap<String, DiskPrev>()
            disks.forEach { d ->
                val name = d[2]
                val rd = d.long(5) * 512
                val wr = d.long(9) * 512
                val ios = d.long(3) + d.long(7)
                val msRw = d.long(6) + d.long(10)
                val msIo = d.long(12)
                rdTotal += rd; wrTotal += wr
                val p = prevDisks[name]
                if (p != null && dt > 0) {
                    val a = ((msIo - p.msIo) * 100f / (dt * 1000f)).coerceIn(0f, 100f)
                    rBps += ((rd - p.rd) / dt).toLong().coerceAtLeast(0)
                    wBps += ((wr - p.wr) / dt).toLong().coerceAtLeast(0)
                    if (a >= act) {
                        act = a
                        val dIos = ios - p.ios
                        resp = if (dIos > 0) (msRw - p.msRw).toFloat() / dIos else 0f
                    }
                }
                next[name] = DiskPrev(name, rd, wr, ios, msRw, msIo)
            }
            prevDisks = next
            val name = main[2]
            val st = try {
                StatFs(Environment.getDataDirectory().path)
            } catch (e: Exception) {
                null
            }
            val type = when {
                name.startsWith("sd") -> "UFS"
                name.startsWith("mmcblk") -> "eMMC"
                name.startsWith("nvme") -> "NVMe"
                else -> "Virtual"
            }
            disk = DiskInfo(
                name, type, act, rBps, wBps, resp.coerceAtLeast(0f), st?.totalBytes ?: 0L, st?.availableBytes ?: 0L,
                readTotal = rdTotal, writeTotal = wrTotal, fsType = fsType,
            )
        }
        if (disk == null) {
            // No access to /proc/diskstats (Shizuku): capacity is shown, without activity
            val st = try { StatFs(Environment.getDataDirectory().path) } catch (e: Exception) { null }
            if (st != null) disk = DiskInfo("data", "—", 0f, 0L, 0L, 0f, st.totalBytes, st.availableBytes, ioAvailable = false, fsType = fsType)
        }

        // ---- Network ----
        val ifaces = HashMap<String, Pair<Long, Long>>()
        sec["NET"]?.forEach { l ->
            val i = l.indexOf(':')
            if (i <= 0) return@forEach
            val f = l.substring(i + 1).trim().split(WS)
            if (f.size >= 9) ifaces[l.substring(0, i).trim()] = f.long(0) to f.long(8)
        }
        // Android hides /proc/net/dev without root or Shizuku: its own counters give the same totals
        if (ifaces.isEmpty()) {
            val mRx = TrafficStats.getMobileRxBytes().coerceAtLeast(0)
            val mTx = TrafficStats.getMobileTxBytes().coerceAtLeast(0)
            ifaces["wlan0"] = (TrafficStats.getTotalRxBytes() - mRx).coerceAtLeast(0) to (TrafficStats.getTotalTxBytes() - mTx).coerceAtLeast(0)
            if (mRx + mTx > 0) ifaces["rmnet0"] = mRx to mTx
        }
        val newNet = HashMap<String, Pair<Long, Long>>()
        fun rate(key: String, rx: Long, tx: Long): NetStat {
            val p = prevNet[key]
            newNet[key] = rx to tx
            if (p == null || dt <= 0f) return NetStat(0, 0, rx, tx)
            return NetStat(
                ((rx - p.first) / dt).toLong().coerceAtLeast(0),
                ((tx - p.second) / dt).toLong().coerceAtLeast(0),
                rx, tx,
            )
        }
        val w = ifaces["wlan0"]
        // If wlan0 disappears for a moment, no zero is stored: on return it would look like a huge spike
        val wifiNet = if (w == null) NetStat() else rate("wlan0", w.first, w.second)
        val mobileNames = ifaces.keys.filter { MOBILE_RE.matches(it) }
            .sortedWith(compareBy({ it.trimEnd(Char::isDigit) }, { it.takeLastWhile(Char::isDigit).toIntOrNull() ?: 0 }))
        val mobile = if (mobileNames.isEmpty()) null else rate(
            "mobile",
            mobileNames.sumOf { ifaces[it]?.first ?: 0L },
            mobileNames.sumOf { ifaces[it]?.second ?: 0L },
        )
        prevNet = newNet

        val ipLines = sec["IP"].orEmpty()
        @Suppress("DEPRECATION")
        val info = wifiManager.connectionInfo
        val wifi = WifiData(
            net = wifiNet,
            ip = ipLines.firstNotNullOfOrNull { IPV4.find(it)?.groupValues?.get(1) },
            ip6 = ipLines.firstNotNullOfOrNull { IPV6.find(it)?.groupValues?.get(1) },
            rssi = info?.rssi?.takeIf { it > -127 && it < 0 },
            linkMbps = info?.linkSpeed?.takeIf { it > 0 },
            freqMhz = info?.frequency?.takeIf { it > 0 },
            ssid = ssid,
            mac = mac,
            standard = if (android.os.Build.VERSION.SDK_INT >= 30) info?.wifiStandard?.takeIf { it > 0 } else null,
        )

        return Snapshot(
            cpuTotal = cpuTotal,
            cores = cores,
            governor = sys["/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor"],
            threads = lastThreads,
            handles = sec["FILE"]?.firstOrNull()?.trim()?.split(WS)?.long(0) ?: 0L,
            uptimeSec = uptime,
            mem = mem,
            disk = disk,
            gpu = gpu,
            thermals = thermals,
            mainTempC = mainTemp?.celsius,
            mainTempName = mainTemp?.name,
            batt = batt,
            wifi = wifi,
            mobile = mobile,
            mobileIfaces = mobileNames,
            processes = lastProcs,
            loadAvg = sys["/proc/loadavg"]?.split(WS)?.take(3)?.takeIf { it.size == 3 }?.joinToString("  "),
            operator = operator,
            netType = netType,
            roaming = roaming,
            procIoAvailable = lastProcIo,
            cpuKernel = cpuKernel,
            cpuAvailable = prevCpu.isNotEmpty(),
            thermalStatus = AndroidStats.thermalStatus(appCtx),
            thermalHeadroom = AndroidStats.thermalHeadroom(appCtx),
        )
    }
}

/**
 * Name shown for a process that is not an app: the program without its folder
 * ("/system/bin/surfaceflinger" -> "surfaceflinger"). Kernel threads keep their whole
 * name, which has a slash of its own: "[kworker/1:3-events]", not "1:3-events]".
 */
fun shortProcessName(raw: String): String =
    if (raw.startsWith("[")) raw else raw.substringAfterLast('/')

/** Monitor's own process, as lines of `ps -o PID,USER,RSS,NAME` and of /proc/PID/stat. */
private fun ownProcess(): Pair<List<String>, List<String>>? = runCatching {
    val uid = android.os.Process.myUid()
    val rss = java.io.File("/proc/self/status").readLines().first { it.startsWith("VmRSS:") }.filter(Char::isDigit)
    val user = "u${uid / 100_000}_a${uid % 100_000 - 10_000}"
    listOf("${android.os.Process.myPid()} $user $rss ${BuildConfig.APPLICATION_ID}") to java.io.File("/proc/self/stat").readLines()
}.getOrNull()
