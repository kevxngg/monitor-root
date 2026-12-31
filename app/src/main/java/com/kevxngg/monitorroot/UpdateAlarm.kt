package com.kevxngg.monitorroot

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock

/**
 * Roughly 5-minute alarm that does not wake the phone: saves the battery and system history,
 * updates the widget, checks alerts and, at most once an hour,
 * looks for updates.
 */
class UpdateAlarm : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) = handle(this, ctx, intent)

    /**
     * [receiver] is the receiver the system called: goAsync() only works on that one, not on a
     * receiver created by hand ([BootReceiver] passes itself).
     */
    private fun handle(receiver: BroadcastReceiver, ctx: Context, intent: Intent) {
        val app = ctx.applicationContext
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                schedule(app)
                // After updating, the "Downloading…" notification of the previous version is removed
                if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    UpdateWorker.cancelNotification(app)
                    SelfStartup.repair(app)
                }
                Prefs.init(app)
                if (Prefs.gameMode) Thread { GameMode.start(app) }.start()
                else Thread { runCatching { ScreenFormat.recover(app) } }.start()
                // Start-up apps that turned themselves back on are turned off again
                if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
                    val pending: BroadcastReceiver.PendingResult? = receiver.goAsync()
                    Thread {
                        try {
                            runCatching { StartupGuard.enforce(app, atBoot = true) }
                                .onFailure { Diag.log("startup", "boot guard: ${it.javaClass.simpleName}: ${it.message}") }
                        } finally {
                            pending?.finish()
                        }
                    }.start()
                }
                return
            }
        }
        // The next alarm first: if something below fails, the chain is not broken
        schedule(app)
        // Updates are checked in the background at most once per hour
        UpdateWorker.enqueueIfDue(app)
        // Quick tasks on every alarm: widget, alerts, and the battery history (file work, off the main thread)
        WidgetUpdater.requestRefresh(app)
        Alerts.enqueue(app)
        val pending: BroadcastReceiver.PendingResult? = receiver.goAsync()
        Thread {
            try {
                // Each task on its own: one failing does not stop the others or crash the app
                runCatching { Prefs.ensure(app) }
                runCatching { BatteryLog.record(app) }
                runCatching { ClosedRecorder.record(app) }
                runCatching { StartupGuard.enforce(app, atBoot = false) }
                    .onFailure { Diag.log("startup", "guard: ${it.javaClass.simpleName}: ${it.message}") }
            } finally {
                pending?.finish()
            }
        }.start()
    }

    companion object {
        /** Entry for [BootReceiver]: runs the start-up work on that receiver. */
        fun onBoot(receiver: BroadcastReceiver, ctx: Context, intent: Intent) = UpdateAlarm().handle(receiver, ctx, intent)

        private const val INTERVAL = 5 * 60 * 1000L

        fun schedule(ctx: Context) {
            val am = ctx.getSystemService(AlarmManager::class.java) ?: return
            val pi = PendingIntent.getBroadcast(
                ctx, 0, Intent(ctx, UpdateAlarm::class.java).setAction("com.kevxngg.monitorroot.CHECK_UPDATE"),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            // Without waking the phone: runs when it is already awake (saves battery)
            am.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + INTERVAL, pi)
        }
    }
}

/** The notification's "Actualizar ahora" (Update now) button: downloads and installs without opening the app. */
class InstallUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val app = ctx.applicationContext
        val url = intent.getStringExtra("apk") ?: return
        val pending = goAsync()
        UpdateWorker.showProgress(app)
        Thread {
            try {
                if (!RootShell.open()) throw IllegalStateException()
                val file = Updater.download(app, url) {}
                val sha = intent.getStringExtra("sha256")
                val size = intent.getLongExtra("size", 0L)
                if (!Updater.install(app, file, sha, size)) throw IllegalStateException()
            } catch (e: Exception) {
                UpdateWorker.showFailed(app, url)
            } finally {
                pending.finish()
            }
        }.start()
    }
}

/** Start with the phone. Kept apart from [UpdateAlarm] so turning it off leaves the 5-minute alarm working. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) UpdateAlarm.onBoot(this, ctx, intent)
    }
}

/**
 * Monitor's own row in "Aplicaciones de arranque". `pm disable` force-stops the package that owns
 * the component, so changing Monitor through it closed Monitor itself: the app changes its own
 * component through PackageManager with DONT_KILL_APP instead (no root needed for its own components).
 */
object SelfStartup {
    fun isOwn(pkg: String, ctx: Context) = pkg == ctx.packageName

    fun set(ctx: Context, on: Boolean) {
        ctx.packageManager.setComponentEnabledSetting(
            ComponentName(ctx, BootReceiver::class.java),
            if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }

    /**
     * Up to 4.5 the start with the phone lived in [UpdateAlarm]: whoever turned it off also stopped the
     * background alarm. Turns the alarm back on and keeps the choice on the new boot receiver.
     */
    fun repair(ctx: Context) {
        val pm = ctx.packageManager
        val alarm = ComponentName(ctx, UpdateAlarm::class.java)
        if (pm.getComponentEnabledSetting(alarm) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) return
        pm.setComponentEnabledSetting(alarm, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP)
        set(ctx, false)
        UpdateAlarm.schedule(ctx)
    }
}
