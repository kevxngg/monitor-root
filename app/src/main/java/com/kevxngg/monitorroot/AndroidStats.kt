package com.kevxngg.monitorroot

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import kotlin.math.abs

/**
 * Alternative ways to read data when Android blocks the /sys files
 * (happens with Shizuku, which runs as the "shell" user):
 *  - battery: the Android API, which any app can use without permissions
 *  - temperatures: the system thermal service (dumpsys thermalservice)
 * With root they are not used: /sys gives more sensors and better precision.
 */
object AndroidStats {
    class Battery(
        val level: Int?, val tempC: Float?, val voltageMv: Int?,
        val currentMa: Int?, val status: String?, val health: String?,
        val chargeMah: Int? = null, val technology: String? = null,
    )

    fun battery(ctx: Context): Battery {
        val i = ctx.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return Battery(null, null, null, null, null, null)
        val raw = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val status = when (st) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Cargando"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Descargando"
            BatteryManager.BATTERY_STATUS_FULL -> "Completa"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "No se está cargando"
            else -> null
        }
        val health = when (i.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Buena"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Sobrecalentada"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Agotada"
            BatteryManager.BATTERY_HEALTH_COLD -> "Fría"
            else -> null
        }
        // Current in µA; the sign depends on the manufacturer: normalized (+ charging, − discharging)
        val bm = ctx.getSystemService(BatteryManager::class.java)
        val microA = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            ?.takeIf { it != Int.MIN_VALUE && it != 0 }
        val ma = microA?.let { if (abs(it) > 10_000) it / 1000 else it }?.let {
            when (st) {
                BatteryManager.BATTERY_STATUS_CHARGING -> abs(it)
                BatteryManager.BATTERY_STATUS_DISCHARGING -> -abs(it)
                else -> it
            }
        }
        return Battery(
            level = if (raw >= 0) raw * 100 / scale else null,
            tempC = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }?.div(10f),
            voltageMv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1).takeIf { it > 0 },
            currentMa = ma,
            status = status,
            health = health,
            // Remaining charge in µAh (not every phone reports it)
            chargeMah = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                ?.takeIf { it != Int.MIN_VALUE && it > 0 }?.let { if (it > 100_000) it / 1000 else it },
            technology = i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.takeIf { it.isNotBlank() },
        )
    }

    private var cached: List<Thermal.Sensor> = emptyList()
    private var cachedAt = 0L

    /** Reads the thermal service (Android 10+; at most every 2 s, because dumpsys is somewhat heavy). */
    @Synchronized
    fun thermalSensors(): List<Thermal.Sensor> {
        if (Build.VERSION.SDK_INT < 29) return emptyList()
        val now = SystemClock.elapsedRealtime()
        if (cachedAt != 0L && now - cachedAt < 2000) return cached
        cachedAt = now
        cached = Thermal.parseService(RootShell.run("dumpsys thermalservice"))
        return cached
    }

    // ---- How hot Android itself thinks the phone is (no root, no Shizuku, no permission) ----

    /** Android's thermal status (PowerManager.THERMAL_STATUS_*), Android 10+. */
    fun thermalStatus(ctx: Context): Int? =
        if (Build.VERSION.SDK_INT < 29) null
        else runCatching { ctx.getSystemService(PowerManager::class.java)?.currentThermalStatus }.getOrNull()

    private var headroom: Float? = null
    private var headroomAt = 0L

    /**
     * Forecast 10 s ahead, Android 11+: 1.0 is the point where the phone starts slowing down a lot.
     * Android rejects calls that come too often, so it is asked at most every 10 s.
     */
    @Synchronized
    fun thermalHeadroom(ctx: Context): Float? {
        if (Build.VERSION.SDK_INT < 30) return null
        val now = SystemClock.elapsedRealtime()
        if (headroomAt != 0L && now - headroomAt < 10_000) return headroom
        headroomAt = now
        headroom = runCatching { ctx.getSystemService(PowerManager::class.java)?.getThermalHeadroom(10) }
            .getOrNull()?.takeIf { it.isFinite() && it >= 0f }
        return headroom
    }

    fun thermalStatusText(status: Int): String = when (status) {
        0 -> tr("Normal")
        1 -> tr("Ligera")
        2 -> tr("Moderada")
        3 -> tr("Grave")
        else -> tr("Crítica")
    }
}
