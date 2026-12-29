package com.kevxngg.monitorroot

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.provider.Settings

/**
 * Monitor's own battery restrictions. Only changed when the user asks for it in Settings:
 * what is shown is Android's real state, not a copy of our own.
 */
object BackgroundUse {
    fun unrestricted(ctx: Context): Boolean =
        ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) == true

    /** Commands for each state; off leaves everything as Android sets it for any app. */
    fun script(pkg: String, on: Boolean): String {
        val mode = if (on) "allow" else "default"
        return "cmd deviceidle whitelist ${if (on) "+" else "-"}$pkg; " +
            "appops set $pkg RUN_IN_BACKGROUND $mode; appops set $pkg RUN_ANY_IN_BACKGROUND $mode"
    }

    /** Off the main thread. Returns the state Android ends up with. */
    fun set(ctx: Context, on: Boolean): Boolean {
        RootShell.run(script(ctx.packageName, on))
        return unrestricted(ctx)
    }

    /** Without root or Shizuku only the user can change it, in Android's own list. */
    fun openSettings(ctx: Context) {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
