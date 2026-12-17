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

    fun watched(ctx: Context): Set<String> = sp(ctx).getStringSet(KEY_OFF, null)?.toSet() ?: emptySet()
    fun hibernated(ctx: Context): Set<String> = sp(ctx).getStringSet(KEY_HIB, null)?.toSet() ?: emptySet()

    /** How many times each watched app turned itself back on. */
    fun counts(ctx: Context): Map<String, Int> = decodeCounts(sp(ctx).getStringSet(KEY_COUNT, null))

    fun remember(ctx: Context, pkg: String, off: Boolean) {
        val p = sp(ctx)
        val now = watched(ctx)
        val next = if (off) now + pkg else now - pkg
        val edit = p.edit().putStringSet(KEY_OFF, next)
        if (!off) edit.putStringSet(KEY_COUNT, encodeCounts(counts(ctx) - pkg))
        edit.apply()
    }

    fun rememberHibernated(ctx: Context, pkg: String, on: Boolean) {
        val now = hibernated(ctx)
        sp(ctx).edit().putStringSet(KEY_HIB, if (on) now + pkg else now - pkg).apply()
    }

    /** Boot receivers of [pkg] that are on right now. */
    fun enabledBootReceivers(pm: PackageManager, pkg: String): List<ComponentName> {
        val out = LinkedHashSet<ComponentName>()
        BOOT_ACTIONS.forEach { action ->
            @Suppress("DEPRECATION")
            val list = runCatching { pm.queryBroadcastReceivers(Intent(action).setPackage(pkg), PackageManager.MATCH_DISABLED_COMPONENTS) }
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
            else "if ! pidof ${Actions.q(pkg)} >/dev/null 2>&1 && [ -z \"\$(pgrep -f ${Actions.q("^$pkg")})\" ]; then $off; echo ${Actions.q("done $pkg")}; fi"
        }
        val done = RootShell.run(script).mapNotNull { it.trim().removePrefix("done ").takeIf { l -> l != it.trim() } }
        // Counted only when the system really changed it
        val fixed = done.filter { enabledBootReceivers(pm, it).isEmpty() }
        if (fixed.isNotEmpty()) {
            val c = counts(ctx).toMutableMap()
            fixed.forEach { c[it] = (c[it] ?: 0) + 1 }
            sp(ctx).edit().putStringSet(KEY_COUNT, encodeCounts(c)).apply()
        }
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

    /** Which of [pkgs] are hibernated now; apps open on their own when the user starts them. */
    fun hibernatedNow(pkgs: Collection<String>): Set<String> {
        if (pkgs.isEmpty()) return emptySet()
        val out = RootShell.run(pkgs.joinToString("\n") { "echo \"${it} \$(cmd app_hibernation get-state ${Actions.q(it)})\"" })
        return parseStates(out)
    }

    /** "pkg true|false" lines → the packages that are true. Pure, for the tests. */
    fun parseStates(lines: List<String>): Set<String> = lines.mapNotNull { l ->
        val parts = l.trim().split(' ')
        if (parts.size == 2 && parts[1] == "true" && parts[0].isNotEmpty()) parts[0] else null
    }.toSet()

    /** "pkg=3" entries. Pure, for the tests. */
    fun encodeCounts(m: Map<String, Int>): Set<String> = m.filterValues { it > 0 }.map { "${it.key}=${it.value}" }.toSet()

    fun decodeCounts(set: Set<String>?): Map<String, Int> = (set ?: emptySet()).mapNotNull { e ->
        val i = e.lastIndexOf('=')
        if (i <= 0) return@mapNotNull null
        val n = e.substring(i + 1).toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
        e.substring(0, i) to n
    }.toMap()
}
