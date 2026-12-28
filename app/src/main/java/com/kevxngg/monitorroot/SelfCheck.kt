package com.kevxngg.monitorroot

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Check now": tries every feature of Monitor on this phone, right now, through the same code
 * the app uses (two real readings, the battery command, the shell…), and says for each one
 * whether it works, is not available here, or fails, and why.
 *
 * The result is kept in the diagnostics report, so it can be sent with it.
 */
object SelfCheck {
    enum class State { OK, LIMITED, UNAVAILABLE, FAIL }

    class Item(val name: String, val state: State, val detail: String)

    private const val FILE = "selfcheck.txt"

    fun run(ctx: Context): List<Item> {
        val app = ctx.applicationContext
        val items = ArrayList<Item>()
        fun add(name: String, state: State, detail: String) { items += Item(tr(name), state, detail) }
        fun check(name: String, block: () -> Unit) = runCatching(block).onFailure {
            add(name, State.FAIL, "${it.javaClass.simpleName}: ${it.message ?: ""}".take(160))
        }

        // ---- Access ----
        val uid = runCatching { RootShell.run("id -u") }.getOrDefault(emptyList()).firstOrNull()?.trim()
        val root = uid == "0"
        when {
            root -> add("Acceso", State.OK, tr("Root: todas las funciones."))
            uid == "2000" -> add("Acceso", State.LIMITED, tr("Shizuku: lectura del sistema. Las funciones de root no están disponibles."))
            RootShell.basic -> add("Acceso", State.LIMITED, tr("Básico (sin root)"))
            uid != null -> add("Acceso", State.LIMITED, "uid $uid")
            else -> add("Acceso", State.FAIL, tr("Ni root ni Shizuku responden."))
        }

        // ---- Readings: two in a row, as the app does, so the speeds and loads are real ----
        var s: Snapshot? = null
        check("Lectura del sistema") {
            val reader = SystemReader(app)
            reader.sample(true)
            Thread.sleep(1200)
            s = reader.sample(true)
        }
        s?.let { s ->
            if (!s.cpuAvailable) add("CPU", State.UNAVAILABLE, tr("Necesita root o Shizuku."))
            else if (s.cores.isNotEmpty()) add("CPU", State.OK, tr("%d núcleos, uso %d %%", s.cores.size, s.cpuTotal.toInt()))
            else add("CPU", State.FAIL, tr("No se pudo leer el uso de la CPU."))
            val mhz = s.cores.maxOfOrNull { it.curMhz } ?: 0
            if (mhz > 0) add("Frecuencia de la CPU", State.OK, "$mhz MHz")
            else add("Frecuencia de la CPU", State.UNAVAILABLE, tr("Este teléfono no deja leerla."))
            if (s.mem.totalKb > 0) add("Memoria", State.OK, formatGb(s.mem.totalKb))
            else add("Memoria", State.FAIL, tr("No se pudo leer."))
            val temp = s.mainTempC
            if (temp != null) add("Temperatura", State.OK, "%.0f °C · %s".format(temp, s.mainTempName ?: ""))
            else add("Temperatura", State.UNAVAILABLE, tr("No se encontró un sensor de temperatura legible."))
            s.thermalStatus?.let { t ->
                add("Estado térmico", State.OK, AndroidStats.thermalStatusText(t) + (s.thermalHeadroom?.let { " · %.0f %%".format(it * 100) } ?: ""))
            }
            val gpu = s.gpu.load
            if (gpu != null) add("GPU", State.OK, "$gpu % · ${s.gpu.model ?: s.gpu.source}")
            else add("GPU", State.UNAVAILABLE, tr("Este teléfono no da la carga de la GPU."))
            val d = s.disk
            when {
                d == null -> add("Disco", State.FAIL, tr("No se pudo leer."))
                d.ioAvailable -> add("Disco", State.OK, "${d.name} · ${d.type}")
                else -> add("Disco", State.LIMITED, tr("Solo la capacidad: la actividad del disco necesita root."))
            }
            if (s.procIoAvailable) add("Disco por proceso", State.OK, tr("Se lee el disco de cada proceso."))
            else add("Disco por proceso", State.UNAVAILABLE, tr("El acceso o el kernel no dejan leer el disco de cada proceso."))
            if (s.processes.isNotEmpty()) add("Procesos", State.OK, tr("%d procesos", s.processes.size))
            else add("Procesos", State.FAIL, tr("No se pudo leer la lista de procesos."))
            if (s.batt.level != null) add("Batería", State.OK, "${s.batt.level} %")
            else add("Batería", State.FAIL, tr("No se pudo leer."))
        }

        // ---- Battery use per app ----
        check("Uso de batería") {
            val out = RootShell.run(BatteryStats.COMMAND)
            val u = BatteryStats.parse(out)
            when {
                out.none { it.isNotBlank() } -> add("Uso de batería", State.FAIL, tr("Android no devolvió nada."))
                u.format == null -> {
                    add("Uso de batería", State.FAIL, tr("Formato no reconocido."))
                    Diag.log("check", "battery output: " + out.take(25).joinToString(" | ").take(1500))
                }
                u.uids.isEmpty() && u.parts.isEmpty() -> add("Uso de batería", State.LIMITED, tr("Aún no hay datos desde la última carga."))
                else -> add(
                    "Uso de batería", State.OK,
                    tr("%d apps", u.uids.size) + if (u.format == BatteryStats.Format.LEGACY) " · Android 11-" else "",
                )
            }
        }

        // ---- Features that need root ----
        if (root) {
            add("Apps de inicio", State.OK, tr("Se pueden apagar y mantener apagadas."))
            if (Build.VERSION.SDK_INT >= 31) {
                check("Hibernar") {
                    val r = RootShell.run("cmd app_hibernation get-state ${app.packageName}").joinToString(" ").trim()
                    if (r == "true" || r == "false") add("Hibernar", State.OK, tr("Disponible."))
                    else add("Hibernar", State.FAIL, r.ifEmpty { tr("Android no respondió.") }.take(160))
                }
            } else add("Hibernar", State.UNAVAILABLE, tr("Necesita Android 12 o posterior."))
        } else {
            add("Apps de inicio", State.UNAVAILABLE, tr("Necesita root."))
            add("Hibernar", State.UNAVAILABLE, tr("Necesita root."))
        }

        // ---- Permissions of the app ----
        if (Settings.canDrawOverlays(app)) add("Monitor flotante", State.OK, tr("Permiso concedido."))
        else add("Monitor flotante", State.LIMITED, tr("Falta el permiso para mostrarse sobre otras apps."))
        if (Build.VERSION.SDK_INT >= 33) {
            if (app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                add("Notificaciones", State.OK, tr("Permiso concedido."))
            } else add("Notificaciones", State.LIMITED, tr("Sin permiso: no llegarán los avisos."))
        }

        save(app, items)
        return items
    }

    private fun mark(s: State) = when (s) {
        State.OK -> "OK  "
        State.LIMITED -> "PART"
        State.UNAVAILABLE -> "N/A "
        State.FAIL -> "FAIL"
    }

    private fun save(ctx: Context, items: List<Item>) {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val text = "$time\n" + items.joinToString("\n") { "[${mark(it.state)}] ${it.name}: ${it.detail}" } + "\n"
        runCatching { File(ctx.filesDir, FILE).writeText(text) }
        items.filter { it.state == State.FAIL }.forEach { Diag.log("check", "${it.name}: ${it.detail}") }
    }

    /** Last check, for the report; null if it was never run. */
    fun last(ctx: Context): String? = runCatching { File(ctx.filesDir, FILE).takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear(ctx: Context) {
        File(ctx.filesDir, FILE).delete()
    }
}
