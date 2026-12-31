package com.kevxngg.monitorroot

import android.content.Context
import android.os.Build
import org.json.JSONObject

/**
 * What one game uses instead of the general settings of the Games page.
 * -1 in [power] and [hz] means "the general one"; the rest only exist per game.
 */
data class GameProfile(
    val power: Int = -1,
    val hz: Int = -1,
    /** Drawing resolution in %: 100 = the game's own, down to 30 in steps of 5. */
    val scale: Int = 100,
    /** FPS limit, 0 = none. */
    val fps: Int = 0,
    /** Screen format while playing ("16:9"), "" = the whole screen. */
    val format: String = "",
) {
    val isDefault get() = this == GameProfile()

    /** Settings different from the general ones, in a few words ("50 % · 16:9"). */
    fun short(): String = listOfNotNull(
        scale.takeIf { it < 100 }?.let { "$it %" }, format.takeIf { it.isNotEmpty() },
        hz.takeIf { it > 0 }?.let { "$it Hz" }, fps.takeIf { it > 0 }?.let { "$it FPS" },
    ).joinToString(" · ")

    companion object {
        const val MIN_SCALE = 30
        val FPS = listOf(30, 45, 60, 90, 120)

        fun toJson(all: Map<String, GameProfile>): String = JSONObject().apply {
            all.filterValues { !it.isDefault }.forEach { (pkg, p) ->
                put(pkg, JSONObject().put("power", p.power).put("hz", p.hz).put("scale", p.scale).put("fps", p.fps).put("format", p.format))
            }
        }.toString()

        fun fromJson(text: String?): Map<String, GameProfile> = try {
            val all = JSONObject(text.orEmpty().ifEmpty { "{}" })
            all.keys().asSequence().associateWith { pkg ->
                val j = all.getJSONObject(pkg)
                GameProfile(
                    j.optInt("power", -1).coerceIn(-1, 4), j.optInt("hz", -1).coerceAtLeast(-1),
                    cleanScale(j.optInt("scale", 100)), j.optInt("fps", 0).takeIf { it in FPS } ?: 0,
                    j.optString("format").takeIf { ScreenFormat.ratio(it) != null } ?: "",
                )
            }
        } catch (_: Exception) {
            emptyMap()
        }

        /** Android only takes 30 to 90 in steps of 5 (100 = untouched). */
        fun cleanScale(v: Int): Int = if (v > 90) 100 else ((v + 2) / 5 * 5).coerceIn(MIN_SCALE, 90)
    }
}

/**
 * Resolution and FPS limit of each game, with Android's own game service (Android 12+). They are
 * read by the system when the game starts, so they are set beforehand, not while playing.
 * Games Android does not know as games get the same scaling through its compatibility settings.
 */
object GameScaling {
    private const val KEY = "scaled"
    val supported get() = Build.VERSION.SDK_INT >= 31
    /** Some phones take the FPS limit and never apply it: their screen service has per-app rates turned off. */
    val fpsBlocked by lazy {
        try {
            Runtime.getRuntime().exec(arrayOf("getprop", "ro.surface_flinger.enable_frame_rate_override"))
                .inputStream.bufferedReader().readText().trim().lowercase() in setOf("false", "0")
        } catch (_: Exception) {
            false
        }
    }
    val fpsSupported get() = Build.VERSION.SDK_INT >= 33 && !fpsBlocked

    /** What was set for a game: [how] = "game", or the compatibility settings it had before. */
    class Applied(val pkg: String, val scale: Int, val fps: Int, val how: String) {
        override fun toString() = "$pkg|$scale|$fps|$how"
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("game", Context.MODE_PRIVATE)

    fun parse(s: String?): List<Applied> = s.orEmpty().split(';').mapNotNull { e ->
        val f = e.split('|')
        if (f.size < 4) null else Applied(f[0], f[1].toIntOrNull() ?: 100, f[2].toIntOrNull() ?: 0, f[3])
    }

    /** Orders for the game service on each Android version. */
    fun gameCommands(sdk: Int, pkg: String, scale: Int, fps: Int): List<String> {
        val q = Actions.q(pkg)
        val ratio = if (scale >= 100) "disable" else ratioText(scale)
        return when {
            sdk >= 34 -> listOf("cmd game set --downscale $ratio --fps $fps $q")
            sdk == 33 -> listOf("cmd game set --mode 2 --downscale $ratio --fps ${if (fps > 0) fps else "disable"} $q", "cmd game mode 2 $q")
            sdk >= 31 -> listOf("cmd game downscale $ratio $q")
            else -> emptyList()
        }
    }

    fun undoCommands(sdk: Int, pkg: String): List<String> {
        val q = Actions.q(pkg)
        return when {
            sdk >= 33 -> listOf("cmd game reset $q", "cmd game mode standard $q")
            sdk >= 31 -> listOf("cmd game downscale disable $q")
            else -> emptyList()
        }
    }

    /** 50 -> "0.5", 45 -> "0.45": the exact forms the command accepts. */
    fun ratioText(scale: Int) = if (scale % 10 == 0) "0.${scale / 10}" else "0.$scale"

    /** Compatibility settings of the scaling this app already had ("DOWNSCALED=true,DOWNSCALE_50=true"). */
    fun compatOf(dump: List<String>, pkg: String): Map<String, String> = dump.mapNotNull { l ->
        val name = Regex("""name=(DOWNSCALED|DOWNSCALE_\d+);""").find(l)?.groupValues?.get(1) ?: return@mapNotNull null
        val raw = Regex("""rawOverrides=\{([^}]*)\}""").find(l)?.groupValues?.get(1) ?: return@mapNotNull null
        raw.split(',').map { it.trim() }.firstOrNull { it.startsWith("$pkg=") }?.let { name to it.substringAfter('=') }
    }.toMap()

    private fun readCompat(pkg: String) = compatOf(RootShell.run("dumpsys platform_compat | grep name=DOWNSCALE"), pkg)

    /** Leaves in the system exactly what the profiles ask for. Does not touch a game that is being played. */
    @Synchronized
    fun sync(ctx: Context, except: String? = null) {
        if (!supported || !RootShell.open()) return
        val done = parse(prefs(ctx).getString(KEY, null)).associateBy { it.pkg }.toMutableMap()
        val wanted = if (!Prefs.gameMode) emptyMap() else Prefs.gameProfiles
            .filter { (pkg, p) -> pkg in Prefs.games && (p.scale < 100 || (p.fps > 0 && fpsSupported)) }
        for (pkg in done.keys + wanted.keys) {
            if (pkg == except) continue
            val p = wanted[pkg]
            val now = done[pkg]
            if (p != null && now != null && now.scale == p.scale && now.fps == p.fps) continue
            if (now != null) undo(now)
            done.remove(pkg)
            if (p != null) apply(ctx, done, pkg, p)
            save(ctx, done)
        }
    }

    private fun save(ctx: Context, done: Map<String, Applied>) {
        prefs(ctx).edit().putString(KEY, done.values.joinToString(";")).commit()
    }

    private fun apply(ctx: Context, done: MutableMap<String, Applied>, pkg: String, p: GameProfile) {
        // Written down first: if the app dies halfway it is still undone
        done[pkg] = Applied(pkg, p.scale, p.fps, "game")
        save(ctx, done)
        val answer = gameCommands(Build.VERSION.SDK_INT, pkg, p.scale, p.fps).flatMap { RootShell.run("$it 2>&1") }
        val ok = if (Build.VERSION.SDK_INT >= 34) RootShell.run("cmd game list-configs ${Actions.q(pkg)}").any { it.contains("Scaling", true) || it.contains("Fps", true) }
            else answer.none { it.contains("exception", true) || it.contains("error", true) || it.contains("unknown", true) || it.contains("invalid", true) }
        if (ok) return
        undoCommands(Build.VERSION.SDK_INT, pkg).forEach { RootShell.run(it) }
        if (p.scale >= 100) {
            Diag.log("game", "FPS limit not accepted by this phone: ${answer.firstOrNull()}")
            return
        }
        val before = readCompat(pkg)
        done[pkg] = Applied(pkg, p.scale, p.fps, "compat:" + before.entries.joinToString(",") { "${it.key}=${it.value}" })
        save(ctx, done)
        val q = Actions.q(pkg)
        before.keys.filter { it != "DOWNSCALED" }.forEach { RootShell.run("am compat reset $it $q") }
        RootShell.run("am compat enable DOWNSCALED $q")
        RootShell.run("am compat enable DOWNSCALE_${p.scale} $q")
        if (readCompat(pkg)["DOWNSCALE_${p.scale}"] != "true") Diag.log("game", "resolution not accepted by this phone: ${answer.firstOrNull()}")
    }

    private fun undo(a: Applied) {
        if (a.how == "game") {
            undoCommands(Build.VERSION.SDK_INT, a.pkg).forEach { RootShell.run(it) }
            return
        }
        val q = Actions.q(a.pkg)
        RootShell.run("am compat reset DOWNSCALED $q")
        RootShell.run("am compat reset DOWNSCALE_${a.scale} $q")
        a.how.removePrefix("compat:").split(',').filter { it.contains('=') }.forEach { e ->
            RootShell.run("am compat ${if (e.endsWith("=true")) "enable" else "disable"} ${e.substringBefore('=')} $q")
        }
    }
}

/** Screen format while playing (16:9, 4:3...): the picture gets that shape, with black bars around it. */
object ScreenFormat {
    private const val KEY = "wmSize"
    val ALL = listOf("21:9", "20:9", "19.5:9", "18:9", "16:9", "16:10", "3:2", "4:3", "5:4", "1:1")

    fun ratio(format: String): Float? {
        val a = format.substringBefore(':', "").toFloatOrNull() ?: return null
        val b = format.substringAfter(':', "").toFloatOrNull() ?: return null
        return if (a >= b && b > 0) a / b else null
    }

    /** [w] x [h] cut to [format], keeping the orientation; null if it is already that shape or unknown. */
    fun size(w: Int, h: Int, format: String): Pair<Int, Int>? {
        val r = ratio(format) ?: return null
        val short = minOf(w, h); val long = maxOf(w, h)
        if (short <= 0 || kotlin.math.abs(long.toFloat() / short - r) < 0.02f) return null
        // Even numbers: video hardware does not like odd sizes
        val (s, l) = if (long.toFloat() / short > r) short to (short * r).toInt() / 2 * 2 else (long / r).toInt() / 2 * 2 to long
        return if (w <= h) s to l else l to s
    }

    /** Formats that change something on a [w] x [h] screen. */
    fun options(w: Int, h: Int) = ALL.filter { size(w, h, it) != null }

    /** "wm size" answer -> the phone's own size and the one set over it, if any. */
    fun parse(lines: List<String>): Pair<String?, String?> {
        fun of(name: String) = lines.firstOrNull { it.contains(name, true) }?.let { Regex("""\d+x\d+""").find(it)?.value }
        return of("Physical") to of("Override")
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("game", Context.MODE_PRIVATE)

    /**
     * Games lay out their screens when they start, so the format has to be there before they open.
     * Until when (elapsedRealtime) the screen waits with a format for a game that is being opened.
     */
    @Volatile private var waitingUntil = 0L
    val opening get() = android.os.SystemClock.elapsedRealtime() < waitingUntil

    fun prepare(ctx: Context, format: String) {
        if (format.isEmpty()) return
        waitingUntil = android.os.SystemClock.elapsedRealtime() + 20_000
        apply(ctx, format)
    }

    fun opened() { waitingUntil = 0L }

    fun isOn(ctx: Context) = prefs(ctx).contains(KEY)

    /** Returns true if the screen now has that format. */
    @Synchronized
    fun apply(ctx: Context, format: String): Boolean {
        val before = prefs(ctx).getString(KEY, null)   // another format is on: the size it had before that one counts
        val (own, now) = parse(RootShell.run("wm size"))
        val set = if (before != null) before.takeIf { it != "reset" } else now
        val (w, h) = (set ?: own)?.split('x')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 2 } ?: return false
        val (nw, nh) = size(w, h, format) ?: run {
            restore(ctx)   // the phone already has that shape
            return false
        }
        // On disk before changing it: this one survives a reboot, so it must always be possible to undo
        prefs(ctx).edit().putString(KEY, set ?: "reset").commit()
        RootShell.run("wm size ${nw}x$nh")
        return true
    }

    @Synchronized
    fun restore(ctx: Context) {
        val before = prefs(ctx).getString(KEY, null) ?: return
        if (!RootShell.open()) return
        RootShell.run("wm size $before")
        val now = parse(RootShell.run("wm size")).second
        if (now == before.takeIf { it != "reset" }) prefs(ctx).edit().remove(KEY).commit()
    }

    /** The app died in the middle of a game: the screen goes back to its size. */
    fun recover(ctx: Context) {
        if (GameModeState.playing == null && !opening && isOn(ctx)) restore(ctx)
    }

    fun screen(ctx: Context): Pair<Int, Int> = try {
        @Suppress("DEPRECATION")
        val m = (ctx.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay.mode
        m.physicalWidth to m.physicalHeight
    } catch (_: Exception) {
        1080 to 2400
    }
}
