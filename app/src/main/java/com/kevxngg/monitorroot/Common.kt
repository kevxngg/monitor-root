package com.kevxngg.monitorroot

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.core.graphics.drawable.toBitmap

const val HISTORY = 60

// ===================== THEME (Windows 11 style) =====================

data class Win(
    val dark: Boolean,
    val mica: Color,
    val content: Color,
    val card: Color,
    val text: Color,
    val sub: Color,
    val border: Color,
    val divider: Color,
    val hover: Color,
    val select: Color,
    val accent: Color,
    val heatLow: Color,
    val heatMid: Color,
    val heatHigh: Color,
    val eco: Color,
    val warn: Color,
    /** Corner roundness (1 = Windows 11, 0 = macOS). */
    val radiusScale: Float = 1f,
    /** true when the macOS style is active (tabs on top, totals bar at the bottom). */
    val mac: Boolean = false,
    /** true when the Argus style is active (overview cards, details pane, smooth charts). */
    val argus: Boolean = false,
    /** Text of idle values and secondary names, quieter than [sub]. */
    val faint: Color = sub,
    /** Background of buttons and fields. */
    val control: Color = card,
    val danger: Color = Color(0xFFC42B1C),
    val onDanger: Color = Color.White,
) {
    /** Cell color by usage (0..1): light blue → blue → orange. */
    fun heat(f: Float): Color {
        val x = f.coerceIn(0f, 1f)
        return if (x <= 0.75f) lerp(heatLow, heatMid, x / 0.75f) else lerp(heatMid, heatHigh, (x - 0.75f) / 0.25f)
    }
}

val LightWin = Win(
    dark = false,
    mica = Color(0xFFEEF2F7),
    content = Color(0xFFF9F9F9),
    card = Color(0xFFFFFFFF),
    text = Color(0xFF1B1B1B),
    sub = Color(0xFF616161),
    border = Color(0xFFE3E3E3),
    divider = Color(0xFFEBEBEB),
    hover = Color(0xFFE6E8EB),
    select = Color(0xFFCDE6F7),
    accent = Color(0xFF005FB8),
    heatLow = Color(0xFFE5F2FB),
    heatMid = Color(0xFFA9D6F5),
    heatHigh = Color(0xFFF6C38F),
    eco = Color(0xFF0F7B0F),
    warn = Color(0xFF8A6100),   // B3800A was ~3.3:1 for small warning text
)

val DarkWin = Win(
    dark = true,
    mica = Color(0xFF1C1C1C),
    content = Color(0xFF272727),
    card = Color(0xFF2D2D2D),
    text = Color(0xFFFFFFFF),
    sub = Color(0xFFA8A8A8),
    border = Color(0xFF3A3A3A),
    divider = Color(0xFF333333),
    hover = Color(0xFF333333),
    select = Color(0xFF1E4057),
    accent = Color(0xFF60CDFF),
    heatLow = Color(0xFF16303F),
    heatMid = Color(0xFF1F5A80),
    heatHigh = Color(0xFF8A4B12),
    eco = Color(0xFF6CCB5F),
    warn = Color(0xFFFCE100),
)

val LocalWin = staticCompositionLocalOf { LightWin }
val LocalCompact = staticCompositionLocalOf { true }

enum class Res(val title: String, val light: Color, val dark: Color) {
    CPU("CPU", Color(0xFF0E7DB6), Color(0xFF3FB8CC)),
    MEM("Memoria", Color(0xFF5B48C2), Color(0xFF8C8FF0)),
    DISK("Disco 0", Color(0xFF3F8F0E), Color(0xFF6CCB5F)),
    WIFI("Wi‑Fi", Color(0xFFB4387F), Color(0xFFE37AC4)),
    MOBILE("Datos móviles", Color(0xFFB45F06), Color(0xFFF0A050)),
    GPU("GPU 0", Color(0xFF7B3FB8), Color(0xFFB58CF0)),
    TEMP("Batería", Color(0xFFC0392B), Color(0xFFF07060));

    fun color(w: Win) = if (w.argus) ArgusTheme.res(this, w.dark) else if (w.dark) dark else light
}

// ===================== SETTINGS =====================

object Prefs {
    private var sp: SharedPreferences? = null

    var theme by mutableIntStateOf(0)        // 0 system, 1 light, 2 dark, 3 pure black
    var uiStyle by mutableIntStateOf(0)      // 0 Windows 11, 1 macOS, 2 Argus
    var accent by mutableIntStateOf(0)       // Accents: 0 the style's own, 1 wallpaper, 2 custom, 3… presets
    var accentHue by mutableIntStateOf(212)  // hue of the custom accent, in degrees
    var smoothCharts by mutableStateOf(true)  // Argus style: the curves slide between readings
    var procView by mutableIntStateOf(0)      // Processes: 0 apps, 1 tree, 2 list, 3 distribution
    var timeline by mutableStateOf(true)      // system history: a record every 10 s while Monitor is open
    var startPage by mutableIntStateOf(0)
    var speed by mutableIntStateOf(1)        // 0 high, 1 normal, 2 low, 3 paused
    var groupByType by mutableStateOf(true)
    var showPackageNames by mutableStateOf(false)
    var efficiency by mutableStateOf(setOf<String>())
    var autoUpdate by mutableStateOf(true)
    var language by mutableStateOf("")       // "" = system language
    var defaultGovernor by mutableStateOf("") // original CPU governor (balanced mode)
    var defaultGpuGovernor by mutableStateOf("")
    var overlayStyle by mutableIntStateOf(0)    // 0 vertical, 1 horizontal
    var overlaySize by mutableIntStateOf(1)     // 0 small, 1 normal, 2 large
    var overlayOpacity by mutableIntStateOf(1)  // 0 low, 1 medium, 2 high
    // New floating panel: style (0 full, 1 compact, 2 gamer, 3 retro), scale and minimized
    // Chosen connection: -1 none chosen, 0 root, 1 Shizuku, 2 basic (neither)
    var accessMode by mutableIntStateOf(-1)
    var panelStyle by mutableIntStateOf(0)
    var panelScale by mutableFloatStateOf(1f)   // 0.7..1.4, scaled from the corner
    var panelMinimized by mutableStateOf(false)
    var panelItems by mutableStateOf(PanelLook.ITEMS.toSet())  // data shown by the compact and bar styles
    var panelColor by mutableIntStateOf(0)       // PanelLook colour preset (0 original)
    var panelBg by mutableIntStateOf(0)          // 0 style's own, 1 black, 2 light

    // Game mode
    var gameMode by mutableStateOf(false)
    var games by mutableStateOf(setOf<String>())
    var gamePower by mutableIntStateOf(1)       // 0 no changes, 1 performance, 2 balanced, 3 efficiency, 4 Diablo
    var gameOverlay by mutableStateOf(true)
    var gameKill by mutableStateOf(false)
    var gameDnd by mutableStateOf(false)
    var gameRecord by mutableStateOf(true)
    var fontSize by mutableIntStateOf(0)        // text size level (FontScale.LEVELS)
    var gameHz by mutableIntStateOf(0)          // screen refresh rate while playing (0 = no change)
    var gameProfiles by mutableStateOf(mapOf<String, GameProfile>())  // settings of each game over the general ones
    var gameKeep by mutableStateOf(setOf<String>())  // apps never closed in the background
    var gameOc by mutableIntStateOf(0)          // extra GPU MHz in Diablo Mode (MediaTek, 0 = none)
    var gameDiablo by mutableStateOf(false)
    var diabloAccepted by mutableStateOf(false) // the Diablo Mode warning was already accepted once

    // Alerts
    var alertTemp by mutableStateOf(false)
    var alertTempLimit by mutableIntStateOf(1)  // 45, 50, 55, 60 °C
    var alertCpu by mutableStateOf(false)
    var alertCpuLimit by mutableIntStateOf(1)   // 25, 50, 75 %
    var alertCharge by mutableStateOf(false)
    var alertChargeLimit by mutableIntStateOf(0) // 80, 85, 90, 100 %

    // true if the user manually changed the CPU frequency limits in Monitor
    var cpuCustomLimits by mutableStateOf(false)

    // App history: counted from here ("Eliminar historial de uso", i.e. delete usage history)
    var historyResetAt by mutableStateOf(0L)
    var skippedBuild by mutableIntStateOf(0)

    /** Reads the settings only if nothing has read them yet (background receivers). */
    fun ensure(ctx: Context) {
        if (sp == null) init(ctx)
    }

    fun init(ctx: Context) {
        val p = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        sp = p
        theme = p.getInt("theme", 0)
        uiStyle = p.getInt("uiStyle", 0)
        smoothCharts = p.getBoolean("smoothCharts", true)
        accent = p.getInt("accent", 0)
        accentHue = p.getInt("accentHue", 212).coerceIn(0, 359)
        procView = p.getInt("procView", 0)
        timeline = p.getBoolean("timeline", true)
        startPage = p.getInt("startPage", 0)
        speed = p.getInt("speed", 1)
        groupByType = p.getBoolean("group", true)
        showPackageNames = p.getBoolean("pkgNames", false)
        efficiency = p.getStringSet("eff", emptySet())?.toSet() ?: emptySet()
        autoUpdate = p.getBoolean("autoUpdate", true)
        language = p.getString("lang", "") ?: ""
        defaultGovernor = p.getString("defaultGov", "") ?: ""
        defaultGpuGovernor = p.getString("defaultGpuGov", "") ?: ""
        overlayStyle = p.getInt("ovStyle", 0)
        overlaySize = p.getInt("ovSize", 1)
        overlayOpacity = p.getInt("ovOpacity", 1)
        accessMode = p.getInt("accessMode", -1)
        panelStyle = p.getInt("panelStyle", 0)
        panelScale = p.getFloat("panelScale", 1f)
        panelMinimized = p.getBoolean("panelMin", false)
        panelItems = PanelLook.parse(p.getStringSet("panelItems", null))
        panelColor = p.getInt("panelColor", 0)
        panelBg = p.getInt("panelBg", 0)
        gameMode = p.getBoolean("gmEnabled", false)
        games = p.getStringSet("gmGames", emptySet())?.toSet() ?: emptySet()
        gamePower = p.getInt("gmPower", 1)
        gameOverlay = p.getBoolean("gmOverlay", true)
        gameKill = p.getBoolean("gmKill", false)
        gameDnd = p.getBoolean("gmDnd", false)
        gameRecord = p.getBoolean("gmRecord", true)
        gameHz = p.getInt("gmHz", 0)
        gameProfiles = GameProfile.fromJson(p.getString("gmProfiles", null))
        gameKeep = p.getStringSet("gmKeep", emptySet())?.toSet() ?: emptySet()
        gameOc = p.getInt("gmOc", 0)
        fontSize = p.getInt(FontScale.KEY, 0)
        gameDiablo = false
        if (p.getBoolean("gmDiablo", false)) gamePower = 4
        // Whoever already had Diablo Mode selected accepted the warning in a previous version
        diabloAccepted = p.getBoolean("gmDiabloOk", false) || gamePower == 4
        alertTemp = p.getBoolean("alTemp", false)
        alertTempLimit = p.getInt("alTempLimit", 1)
        alertCpu = p.getBoolean("alCpu", false)
        alertCpuLimit = p.getInt("alCpuLimit", 1)
        alertCharge = p.getBoolean("alCharge", false)
        alertChargeLimit = p.getInt("alChargeLimit", 0)
        historyResetAt = p.getLong("historyResetAt", 0L)
        cpuCustomLimits = p.getBoolean("cpuCustomLimits", false)
        skippedBuild = p.getInt("skipped", 0)
    }

    fun save() {
        sp?.edit()
            ?.putInt("theme", theme)
            ?.putInt("uiStyle", uiStyle)
            ?.putBoolean("smoothCharts", smoothCharts)
            ?.putInt("accent", accent)
            ?.putInt("accentHue", accentHue)
            ?.putInt("procView", procView)
            ?.putBoolean("timeline", timeline)
            ?.putInt("startPage", startPage)
            ?.putInt("speed", speed)
            ?.putBoolean("group", groupByType)
            ?.putBoolean("pkgNames", showPackageNames)
            ?.putStringSet("eff", efficiency)
            ?.putBoolean("autoUpdate", autoUpdate)
            ?.putString("lang", language)
            ?.putString("defaultGov", defaultGovernor)
            ?.putString("defaultGpuGov", defaultGpuGovernor)
            ?.putInt("ovStyle", overlayStyle)
            ?.putInt("ovSize", overlaySize)
            ?.putInt("ovOpacity", overlayOpacity)
            ?.putInt("accessMode", accessMode)
            ?.putInt("panelStyle", panelStyle)
            ?.putFloat("panelScale", panelScale)
            ?.putBoolean("panelMin", panelMinimized)
            ?.putStringSet("panelItems", panelItems)
            ?.putInt("panelColor", panelColor)
            ?.putInt("panelBg", panelBg)
            ?.putBoolean("gmEnabled", gameMode)
            ?.putStringSet("gmGames", games)
            ?.putInt("gmPower", gamePower)
            ?.putBoolean("gmOverlay", gameOverlay)
            ?.putBoolean("gmKill", gameKill)
            ?.putBoolean("gmDnd", gameDnd)
            ?.putBoolean("gmRecord", gameRecord)
            ?.putInt("gmHz", gameHz)
            ?.putString("gmProfiles", GameProfile.toJson(gameProfiles))
            ?.putStringSet("gmKeep", gameKeep)
            ?.putInt("gmOc", gameOc)
            ?.putInt(FontScale.KEY, fontSize)
            ?.putBoolean("gmDiablo", false)
            ?.putBoolean("gmDiabloOk", diabloAccepted)
            ?.putBoolean("alTemp", alertTemp)
            ?.putInt("alTempLimit", alertTempLimit)
            ?.putBoolean("alCpu", alertCpu)
            ?.putInt("alCpuLimit", alertCpuLimit)
            ?.putBoolean("alCharge", alertCharge)
            ?.putInt("alChargeLimit", alertChargeLimit)
            ?.putLong("historyResetAt", historyResetAt)
            ?.putBoolean("cpuCustomLimits", cpuCustomLimits)
            ?.putInt("skipped", skippedBuild)
            ?.apply()
    }

    fun profile(pkg: String): GameProfile = gameProfiles[pkg] ?: GameProfile()

    fun setProfile(pkg: String, p: GameProfile) {
        gameProfiles = if (p.isDefault) gameProfiles - pkg else gameProfiles + (pkg to p)
        save()
    }

    /** Performance profile and refresh rate a game really gets. */
    fun powerFor(pkg: String) = profile(pkg).power.takeIf { it >= 0 } ?: gamePower
    fun hzFor(pkg: String) = profile(pkg).hz.takeIf { it >= 0 } ?: gameHz

    val TEMP_LIMITS = listOf(45, 50, 55, 60)
    val CPU_LIMITS = listOf(25, 50, 75)
    val CHARGE_LIMITS = listOf(80, 85, 90, 100)

    fun refreshMs(): Long = when (speed) {
        0 -> 500L
        2 -> 4000L
        3 -> -1L
        else -> 1000L
    }
}

// ===================== APPS (cached name and icon) =====================

class AppMeta(
    val pkg: String,
    val label: String,
    val icon: ImageBitmap?,
    val launchable: Boolean,
    val system: Boolean,
    val uid: Int,
)

object Apps {
    private var pm: PackageManager? = null
    private val cache = HashMap<String, AppMeta?>()
    /** When a lookup failed: it is tried again later (the app may have been installed since). */
    private val failedAt = HashMap<String, Long>()
    private val uidPackages = HashMap<Int, List<String>>()

    fun init(ctx: Context) {
        pm = ctx.packageManager
    }

    @Synchronized
    fun meta(pkg: String): AppMeta? {
        val now = android.os.SystemClock.elapsedRealtime()
        if (cache.containsKey(pkg)) {
            val hit = cache[pkg]
            if (hit != null || !ProcessMapping.retryDue(failedAt[pkg] ?: 0L, now)) return hit
        }
        val p = pm ?: return null
        val meta = try {
            @Suppress("DEPRECATION")
            val ai = p.getApplicationInfo(pkg, 0)
            val icon = try {
                p.getApplicationIcon(ai).toBitmap(64, 64).asImageBitmap()
            } catch (e: Exception) {
                null
            }
            AppMeta(
                pkg = pkg,
                label = p.getApplicationLabel(ai).toString(),
                icon = icon,
                launchable = p.getLaunchIntentForPackage(pkg) != null,
                system = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                uid = ai.uid,
            )
        } catch (e: Exception) {
            null
        }
        cache[pkg] = meta
        if (meta == null) failedAt[pkg] = now else failedAt.remove(pkg)
        return meta
    }

    /**
     * Packages that run with [uid] (usually one; several when they share a uid).
     * Only found answers are cached: an app installed later gets its uid looked up again.
     */
    @Synchronized
    fun packagesForUid(uid: Int): List<String> {
        uidPackages[uid]?.let { return it }
        val found = try {
            pm?.getPackagesForUid(uid)?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        if (found.isNotEmpty()) uidPackages[uid] = found
        return found
    }

    fun launchablePackages(): List<String> {
        val p = pm ?: return emptyList()
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        return p.queryIntentActivities(i, 0).map { it.activityInfo.packageName }.distinct()
    }

    fun packageForUid(uid: Int): String? = pm?.getPackagesForUid(uid)?.firstOrNull()

    fun installerLabel(pkg: String): String? {
        val p = pm ?: return null
        val inst = try {
            if (Build.VERSION.SDK_INT >= 30) p.getInstallSourceInfo(pkg).installingPackageName
            else p.getInstallerPackageName(pkg)
        } catch (e: Exception) {
            null
        } ?: return null
        return meta(inst)?.label ?: inst
    }

    fun pm(): PackageManager? = pm
}

fun openAppInfo(ctx: Context, pkg: String) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}

fun searchOnline(ctx: Context, q: String) {
    try {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}

// ===================== CHART HISTORY =====================

class History(private val m: Map<String, List<Float>> = emptyMap()) {
    /** A few more samples than the chart is wide: a sliding curve must reach past both edges. */
    operator fun get(k: String): List<Float> = m[k] ?: emptyList()

    fun add(s: Snapshot): History {
        val v = HashMap<String, Float>()
        v["cpu"] = s.cpuTotal
        v["cpuk"] = s.cpuKernel
        v["net"] = ((s.wifi.net.rxBps + s.wifi.net.txBps) + (s.mobile?.let { it.rxBps + it.txBps } ?: 0L)).toFloat()
        v["dio"] = ((s.disk?.readBps ?: 0L) + (s.disk?.writeBps ?: 0L)).toFloat()
        v["mem"] = s.mem.usedPct
        v["gpu"] = (s.gpu.load ?: 0).toFloat()
        v["wrx"] = s.wifi.net.rxBps * 8f
        v["wtx"] = s.wifi.net.txBps * 8f
        v["mrx"] = (s.mobile?.rxBps ?: 0L) * 8f
        v["mtx"] = (s.mobile?.txBps ?: 0L) * 8f
        v["dact"] = s.disk?.activePct ?: 0f
        v["drd"] = (s.disk?.readBps ?: 0L).toFloat()
        v["dwr"] = (s.disk?.writeBps ?: 0L).toFloat()
        v["temp"] = s.mainTempC ?: 0f
        v["batt"] = (s.batt.level ?: 0).toFloat()
        s.cores.forEach { v["core${it.index}"] = it.usage }
        val n = HashMap(m)
        v.forEach { (k, value) -> n[k] = ((m[k] ?: emptyList()) + value).takeLast(HISTORY + ChartClock.SPARE) }
        return History(n)
    }

}

// ===================== FORMAT =====================

fun formatKb(kb: Long): String = formatBytes(kb * 1024)

fun formatBytes(b: Long): String = when {
    b >= 1L shl 40 -> "%.1f TB".format(b / 1099511627776.0)
    b >= 1L shl 30 -> "%.1f GB".format(b / 1073741824.0)
    b >= 1L shl 20 -> "%.1f MB".format(b / 1048576.0)
    b >= 1L shl 10 -> "%.0f KB".format(b / 1024.0)
    else -> "$b B"
}

fun formatGb(kb: Long): String = "%.1f GB".format(kb / 1048576.0)

fun formatMBs(bps: Long): String = "%.1f MB/s".format(bps / 1048576.0)

/**
 * Disk speed of a process or app. Small amounts are in KB/s: an app writing 20 KB/s is using the
 * disk, and "0.0 MB/s" made it look idle. [available] false: there is no data ("—"), not zero.
 */
fun formatDiskRate(bps: Long, available: Boolean = true): String = when {
    !available -> "—"
    bps <= 0L -> "0 MB/s"
    bps < 102_400L -> "%d KB/s".format(((bps + 1023) / 1024).coerceAtLeast(1))
    else -> "%.1f MB/s".format(bps / 1048576.0)
}

fun formatRate(bps: Float): String = when {
    bps >= 1048576f -> "%.1f MB/s".format(bps / 1048576f)
    else -> "%.0f KB/s".format(bps / 1024f)
}

fun formatBits(bps: Float): String = when {
    bps >= 1e9f -> "%.1f Gbps".format(bps / 1e9f)
    bps >= 1e6f -> "%.1f Mbps".format(bps / 1e6f)
    bps >= 1e3f -> "%.0f Kbps".format(bps / 1e3f)
    else -> "%.0f bps".format(bps)
}

fun formatGhz(mhz: Int): String = "%.2f GHz".format(mhz / 1000f)

fun formatUptime(sec: Long): String =
    "%d:%02d:%02d:%02d".format(sec / 86400, (sec % 86400) / 3600, (sec % 3600) / 60, sec % 60)

fun formatDuration(sec: Long): String =
    if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, (sec % 3600) / 60, sec % 60)
    else "%d:%02d".format(sec / 60, sec % 60)

/** "Round" scale for speed charts. */
fun niceScale(v: Float, min: Float = 100_000f): Float {
    // An invalid value (infinite or NaN) would make the loop endless and freeze the app
    if (!v.isFinite() || v <= min) return min
    var mag = min
    while (true) {
        for (k in floatArrayOf(1f, 2.5f, 5f)) {
            val s = mag * k
            if (s >= v) return s
        }
        mag *= 10f
    }
}

fun signalQuality(rssi: Int): String = when {
    rssi >= -50 -> tr("Excelente")
    rssi >= -60 -> tr("Buena")
    rssi >= -70 -> tr("Regular")
    else -> tr("Débil")
}

fun band(freqMhz: Int): String = when {
    freqMhz < 3000 -> "2,4 GHz"
    freqMhz < 5925 -> "5 GHz"
    else -> "6 GHz"
}

/** "Wi‑Fi 6 (802.11ax)", "Wi‑Fi 6E" on 6 GHz, etc. */
fun wifiStandardLabel(standard: Int?, freqMhz: Int?): String? = when (standard) {
    1 -> "802.11a/b/g"
    4 -> "Wi‑Fi 4 (802.11n)"
    5 -> "Wi‑Fi 5 (802.11ac)"
    6 -> if ((freqMhz ?: 0) >= 5925) "Wi‑Fi 6E (802.11ax)" else "Wi‑Fi 6 (802.11ax)"
    7 -> "WiGig (802.11ad)"
    8 -> "Wi‑Fi 7 (802.11be)"
    else -> null
}

fun socName(): String =
    if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL != Build.UNKNOWN) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}"
    else Build.HARDWARE

fun avgGhz(s: Snapshot): String {
    val on = s.cores.map { it.curMhz }.filter { it > 0 }
    return if (on.isEmpty()) "—" else formatGhz(on.average().toInt())
}

fun stateText(c: Char): String = when (c) {
    'R' -> tr("En ejecución")
    'S', 'I' -> tr("En espera")
    'D' -> tr("En E/S")
    'T', 't' -> tr("Suspendido")
    'Z' -> tr("Zombi")
    else -> c.toString()
}

fun priorityText(nice: Int): String = when {
    nice <= -20 -> tr("Tiempo real")
    nice <= -10 -> tr("Alta")
    nice < 0 -> tr("Por encima de lo normal")
    nice == 0 -> tr("Normal")
    nice < 10 -> tr("Por debajo de lo normal")
    else -> tr("Baja")
}

val PRIORITIES = listOf(
    "Tiempo real" to -20,
    "Alta" to -10,
    "Por encima de lo normal" to -5,
    "Normal" to 0,
    "Por debajo de lo normal" to 5,
    "Baja" to 19,
)
