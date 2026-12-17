package com.kevxngg.monitorroot

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager

/**
 * Keeps start-up apps the way the user left them. Many apps turn their own boot receivers back on
 * while they run (Android lets an app change its own components), so an app turned off in
 * "Aplicaciones de arranque" could start with the phone again. Monitor remembers the apps the user
 * turned off and turns them off again when it finds them back on. Root only: Shizuku cannot change
 * other apps' components.
 *
 * It also remembers the apps hibernated from Monitor, to show them as such.
 */
object StartupGuard {
    val BOOT_ACTIONS = listOf(
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_LOCKED_BOOT_COMPLETED,
        "android.intent.action.QUICKBOOT_POWERON",
    )

    private const val KEY_OFF = "startupOff"
    private const val KEY_HIB = "startupHibernated"
    private const val KEY_COUNT = "startupReenabled"
    private const val KEY_ON = "startupGuardOn"

    private fun sp(ctx: Context): SharedPreferences = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    fun enabled(ctx: Context) = sp(ctx).getBoolean(KEY_ON, true)
    fun setEnabled(ctx: Context, on: Boolean) = sp(ctx).edit().putBoolean(KEY_ON, on).apply()

    private val PACKAGE = Regex("""^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z0-9_]+)+$""")

    /** Only real package names go into shell commands (Android allows letters, digits, _ and dots). */
    fun validPackage(s: String) = PACKAGE.matches(s)

    fun watched(ctx: Context): Set<String> = sp(ctx).getStringSet(KEY_OFF, null)?.filter(::validPackage)?.toSet() ?: emptySet()
    fun hibernated(ctx: Context): Set<String> = sp(ctx).getStringSet(KEY_HIB, null)?.filter(::validPackage)?.toSet() ?: emptySet()

    /** How many times each watched app turned itself back on. */
    fun counts(ctx: Context): Map<String, Int> = decodeCounts(sp(ctx).getStringSet(KEY_COUNT, null))

    /** Sets the user turned off. The alarm and the page can write at the same time: one at a time. */
    @Synchronized
    fun remember(ctx: Context, pkg: String, off: Boolean) {
        val p = sp(ctx)
        val now = watched(ctx)
        val next = if (off) now + pkg else now - pkg
        val edit = p.edit().putStringSet(KEY_OFF, next)
        if (!off) edit.putStringSet(KEY_COUNT, encodeCounts(counts(ctx) - pkg))
        edit.apply()
    }

    @Synchronized
    fun rememberHibernated(ctx: Context, pkg: String, on: Boolean) {
        val now = hibernated(ctx)
        sp(ctx).edit().putStringSet(KEY_HIB, if (on) now + pkg else now - pkg).apply()
    }

    private const val KEY_SEEDED = "startupSeeded"

    /**
     * First time on 4.7: the apps already turned off before (by Monitor or any other tool) are
     * watched too, so they stay off. Only user apps; Monitor's own row is never watched.
     */
    @Synchronized
    fun seedOnce(ctx: Context, offUserApps: Collection<String>) {
        val p = sp(ctx)
        if (p.getBoolean(KEY_SEEDED, false)) return
        val add = offUserApps.filter { validPackage(it) && it != ctx.packageName }
        p.edit().putStringSet(KEY_OFF, watched(ctx) + add).putBoolean(KEY_SEEDED, true).apply()
    }

    /** Boot receivers of [pkg] that are on right now. */
    fun enabledBootReceivers(pm: PackageManager, pkg: String): List<ComponentName> {
        val out = LinkedHashSet<ComponentName>()
        BOOT_ACTIONS.forEach { action ->
            @Suppress("DEPRECATION")
            val list = runCatching { pm.queryBroadcastReceivers(Intent(action).setPackage(pkg), PackageManager.MATCH_DISABLED_COMPONENTS) }
                .onFailure { Diag.log("startup", "could not read the boot receivers of $pkg: ${it.javaClass.simpleName}") }
                .getOrDefault(emptyList())
            list.forEach { ri ->
                val ai = ri.activityInfo ?: return@forEach
                val cn = ComponentName(ai.packageName, ai.name)
                val on = when (pm.getComponentEnabledSetting(cn)) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> ai.enabled
                    else -> false
                }
                if (on) out += cn
            }
        }
        return out.toList()
    }

    /**
     * Turns the watched apps off again where they turned themselves back on.
     * [atBoot]: right after the phone starts, every app is changed. Otherwise an app with running
     * processes is left for the next check, because `pm disable` closes the app it changes.
     * Returns the apps changed. Cheap when nothing changed: only PackageManager is asked.
     */
    fun enforce(ctx: Context, atBoot: Boolean): List<String> {
        if (!enabled(ctx) || RootShell.viaShizuku) return emptyList()
        val pm = ctx.packageManager
        val todo = watched(ctx).filter { it != ctx.packageName }
            .associateWith { pkg -> enabledBootReceivers(pm, pkg) }
            .filterValues { it.isNotEmpty() }
        if (todo.isEmpty() || !RootShell.open() || RootShell.viaShizuku) return emptyList()
        val script = todo.entries.joinToString("\n") { (pkg, comps) ->
            val off = comps.joinToString("; ") { "pm disable ${Actions.q("${it.packageName}/${it.className}")} >/dev/null 2>&1" }
            if (atBoot) "$off; echo ${Actions.q("done $pkg")}"
            else "if ! pidof ${Actions.q(pkg)} >/dev/null 2>&1 && [ -z \"\$(pgrep -f ${Actions.q("^" + pkg.replace(".", "\\.") + "(:[^ ]*)?( |\$)")})\" ]; then $off; echo ${Actions.q("done $pkg")}; fi"
        }
        val done = RootShell.run(script).mapNotNull { it.trim().removePrefix("done ").takeIf { l -> l != it.trim() } }
        // Counted only when the system really changed it
        val fixed = done.filter { enabledBootReceivers(pm, it).isEmpty() }
        if (fixed.isNotEmpty()) synchronized(this) {
            val c = counts(ctx).toMutableMap()
            fixed.forEach { c[it] = (c[it] ?: 0) + 1 }
            // commit(): written before a boot receiver finishes and the process may be closed
            sp(ctx).edit().putStringSet(KEY_COUNT, encodeCounts(c)).commit()
        }
        if (fixed.size < todo.size) Diag.log("startup", "${todo.size - fixed.size} app(s) left for the next check (open or not changed)")
        return fixed
    }

    // ---- Hibernation (Android 12+, root) ----

    fun hibernate(pkg: String, on: Boolean): Boolean {
        val v = if (on) "true" else "false"
        val q = Actions.q(pkg)
        val out = RootShell.run(
            "cmd app_hibernation set-state $q $v >/dev/null 2>&1; cmd app_hibernation set-state --global $q $v >/dev/null 2>&1; " +
                (if (on) "am force-stop $q >/dev/null 2>&1; " else "") +
                "cmd app_hibernation get-state $q"
        )
        return out.lastOrNull { it.isNotBlank() }?.trim() == v
    }

    /**
     * The hibernation state of [pkgs] as the system reports it (apps wake up when the user opens them).
     * Only packages with a clear answer are in the map; null when nothing could be read.
     */
    fun hibernatedNow(pkgs: Collection<String>): Map<String, Boolean>? {
        val list = pkgs.filter(::validPackage)
        if (list.isEmpty()) return emptyMap()
        val out = RootShell.run(list.joinToString("\n") { "echo ${Actions.q(it)} \"\$(cmd app_hibernation get-state ${Actions.q(it)})\"" })
        return parseStates(out).takeIf { it.isNotEmpty() }
    }

    /** "pkg true|false" lines → each package's state; other lines are skipped. Pure, for the tests. */
    fun parseStates(lines: List<String>): Map<String, Boolean> = lines.mapNotNull { l ->
        val parts = l.trim().split(' ')
        if (parts.size == 2 && parts[0].isNotEmpty() && (parts[1] == "true" || parts[1] == "false")) parts[0] to (parts[1] == "true") else null
    }.toMap()

    /** "pkg=3" entries. Pure, for the tests. */
    fun encodeCounts(m: Map<String, Int>): Set<String> = m.filterValues { it > 0 }.map { "${it.key}=${it.value}" }.toSet()

    fun decodeCounts(set: Set<String>?): Map<String, Int> = (set ?: emptySet()).mapNotNull { e ->
        val i = e.lastIndexOf('=')
        if (i <= 0) return@mapNotNull null
        val n = e.substring(i + 1).toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
        e.substring(0, i) to n
    }.toMap()
}
