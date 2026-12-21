package com.kevxngg.monitorroot

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** A row of the Battery tab: a part of the phone (screen, CPU…) or an app. */
private class BattRow(
    val key: String,
    val name: String,
    val icon: ImageBitmap?,
    val pkg: String?,
    val mah: Double,
    val share: Float,
    val fgMs: Long?,
    val bgMah: Double?,
    val cpuMah: Double?,
    val partIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
)

private fun partIcon(key: String) = when (key) {
    "screen", "ambient_display" -> Icons.Outlined.Smartphone
    "cpu" -> Icons.Outlined.Memory
    "camera" -> Icons.Outlined.PhotoCamera
    "audio" -> Icons.AutoMirrored.Outlined.VolumeUp
    "video" -> Icons.Outlined.Movie
    "flashlight" -> Icons.Outlined.FlashlightOn
    "mobile_radio", "phone" -> Icons.Outlined.SignalCellularAlt
    "wifi" -> Icons.Outlined.Wifi
    "bluetooth" -> Icons.Outlined.Bluetooth
    "gnss" -> Icons.Outlined.LocationOn
    "sensors" -> Icons.Outlined.Sensors
    "wakelock" -> Icons.Outlined.LockClock
    else -> Icons.Outlined.BatteryStd
}

private fun appRow(u: BatteryStats.UidUse, total: Double): BattRow {
    val pkgs = u.uid?.let { Apps.packagesForUid(it) }.orEmpty()
    val system = u.uid?.let { BatteryStats.SYSTEM_UIDS[it % 100_000] }
    // Apps that share a user (the system's, Google's…) are named after the user, not one of them
    val pkg = pkgs.singleOrNull() ?: pkgs.firstOrNull { Apps.meta(it)?.launchable == true }
    val meta = if (system == null) pkg?.let { Apps.meta(it) } else null
    val name = when {
        system != null -> tr(system)
        meta != null -> meta.label + if (pkgs.size > 1) " (+${pkgs.size - 1})" else ""
        pkgs.isNotEmpty() -> pkgs.first()
        else -> "UID ${u.uidText}"
    }
    return BattRow(
        key = "uid:${u.uidText}", name = name, icon = meta?.icon, pkg = meta?.pkg,
        mah = u.mah, share = if (total > 0) (u.mah / total).toFloat() else 0f,
        fgMs = u.fgMs, bgMah = u.bgMah, cpuMah = u.cpuMah,
    )
}

/**
 * Battery use: the phone as a whole (screen, processor, radio…) and per app, the way
 * Settings → Battery counts it, with time on screen and use in the background.
 */
@Composable
fun BatteryPage(s: Snapshot, query: String, onRun: () -> Unit) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var usage by remember { mutableStateOf<BatteryStats.Usage?>(null) }
    var failed by remember { mutableStateOf(false) }
    // Why there is nothing to show: no access, a format Monitor does not know, or no data yet
    var failText by remember { mutableStateOf("No se pudo leer el uso de batería. Hace falta root o Shizuku.") }
    var reload by remember { mutableIntStateOf(0) }
    var sortId by remember { mutableStateOf("mah") }
    var asc by remember { mutableStateOf(false) }
    var selKey by remember { mutableStateOf<String?>(null) }
    var menuKey by remember { mutableStateOf<String?>(null) }
    val h = rememberScrollState()

    suspend fun load() {
        val (out, u) = withContext(Dispatchers.IO) {
            val out = runCatching { RootShell.run(BatteryStats.COMMAND) }.getOrDefault(emptyList())
            out to runCatching { BatteryStats.parse(out) }
                .onFailure { Diag.log("battery", "parse: ${it.javaClass.simpleName}: ${it.message}") }
                .getOrNull()
        }
        failed = u == null || (u.uids.isEmpty() && u.parts.isEmpty())
        if (failed) {
            failText = when {
                out.none { it.isNotBlank() } -> "No se pudo leer el uso de batería. Hace falta root o Shizuku."
                u?.format == null -> "Este Android da el uso de batería en un formato que Monitor aún no reconoce."
                else -> "Android todavía no tiene datos de uso desde la última carga."
            }
            // The first lines go to the diagnostic report, so an unknown format can be added
            if (u?.format == null && out.any { it.isNotBlank() }) {
                Diag.log("battery", "SDK ${android.os.Build.VERSION.SDK_INT}, unknown output: " + out.take(25).joinToString(" | ").take(1500))
            }
        }
        if (u != null && !failed) usage = u
    }
    // Android updates its estimate every few minutes: once a minute is enough
    RepeatWhileVisible(60_000L, reload) { load() }

    val u = usage
    val parts = remember(u, query, sortId, asc) {
        val total = u?.partsTotal ?: 0.0
        val l = u?.parts.orEmpty().map { p ->
            BattRow(
                key = "part:${p.key}", name = BatteryStats.PART_NAMES[p.key]?.let { tr(it) } ?: p.key, icon = null, pkg = null,
                mah = p.mah, share = if (total > 0) (p.mah / total).toFloat() else 0f,
                fgMs = null, bgMah = null, cpuMah = null, partIcon = partIcon(p.key),
            )
        }.filter { matches(query, it.name) }
        sortBatt(l, sortId, asc)
    }
    val apps = remember(u, query, sortId, asc) {
        val total = u?.uidsTotal ?: 0.0
        val l = u?.uids.orEmpty().map { appRow(it, total) }.filter { matches(query, it.name, it.pkg) }
        sortBatt(l, sortId, asc)
    }

    val cols = listOf(
        Col("share", tr("Uso"), 64.dp),
        Col("mah", "mAh", 72.dp),
        Col("fg", tr("En pantalla"), 92.dp),
        Col("bg", tr("Segundo plano"), 104.dp),
        Col("cpu", "CPU (mAh)", 84.dp),
    )

    fun cells(r: BattRow): List<Cell> = cols.map { c ->
        when (c.id) {
            "share" -> Cell("%.1f %%".format(r.share * 100), heat = r.share * 3f)
            "mah" -> Cell(mahText(r.mah), heat = r.share * 3f)
            "fg" -> Cell(r.fgMs?.takeIf { it >= 60_000 }?.let { formatHoursMinutes((it / 60_000).toInt()) } ?: if (r.fgMs != null) "—" else "")
            "bg" -> Cell(r.bgMah?.let { mahText(it) } ?: "", heat = if (r.bgMah != null && r.mah > 0) (r.bgMah / r.mah).toFloat() * r.share * 3f else null)
            else -> Cell(r.cpuMah?.let { mahText(it) } ?: "")
        }
    }

    fun menuFor(r: BattRow): List<MenuEntry> = buildList {
        val pkg = r.pkg ?: return@buildList
        add(MenuEntry(tr("Forzar detención"), Icons.Outlined.Close) {
            scope.launch(Dispatchers.IO) {
                Actions.forceStop(pkg)
                // Read back: the app has no process left only if it really stopped
                val left = RootShell.run("pidof ${Actions.q(pkg)} || echo none").firstOrNull()?.trim()
                val ok = left == "none"
                Feedback.show(if (ok) tr("Se finalizó %s", r.name) else tr("No se pudo finalizar %s", r.name), ok = ok)
            }
        })
        add(MenuEntry(tr("Información de la app"), Icons.Outlined.Info) { openAppInfo(ctx, pkg) })
        add(MenuEntry(tr("Buscar en línea"), Icons.Outlined.Search) { searchOnline(ctx, r.name) })
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader(tr("Batería")) {
            CmdButton(Icons.Outlined.AddBox, tr("Ejecutar nueva tarea"), onClick = onRun)
            CmdButton(Icons.Outlined.Refresh, tr("Actualizar")) { reload++ }
            CmdButton(Icons.Outlined.BatteryChargingFull, tr("Uso de batería de Android")) {
                try {
                    ctx.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                    ctx.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
        BatterySummary(s.batt, u)
        if (u != null && failed) {
            Text(
                tr("No se pudo actualizar: se muestran los últimos datos leídos."),
                color = win.sub, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
            )
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val nameW = nameWidth(maxWidth, cols)
            Column(Modifier.fillMaxSize()) {
                TableHeader(tr("Nombre"), nameW, cols, h, sortId, asc) { id ->
                    if (sortId == id) asc = !asc else {
                        sortId = id; asc = id == "name"
                    }
                }
                when {
                    u == null && failed -> EmptyText(tr(failText))
                    u == null -> EmptyText(tr("Leyendo el uso de batería…"))
                    parts.isEmpty() && apps.isEmpty() && query.isNotBlank() -> NoMatchText(query)
                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        listOf(tr("Por componente") to parts, tr("Por aplicación") to apps).forEach { (title, list) ->
                            if (list.isEmpty()) return@forEach
                            item(key = "title:$title") { GroupTitle("$title (${list.size})") }
                            itemsIndexed(list, key = { _, r -> r.key }) { i, r ->
                                TableRow(
                                    nameW, cols, cells(r), h,
                                    selected = selKey == r.key,
                                    onClick = { selKey = r.key },
                                    onLongClick = { selKey = r.key; if (r.pkg != null) menuKey = r.key },
                                    menu = { WinMenu(menuKey == r.key, { menuKey = null }, menuFor(r)) },
                                    row = i,
                                ) {
                                    if (r.partIcon != null) {
                                        Icon(r.partIcon, null, tint = win.accent, modifier = Modifier.size(18.dp))
                                    } else {
                                        AppIcon(r.icon, r.name)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(r.name, fontSize = 13.sp, color = LocalRowText.current ?: win.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun sortBatt(l: List<BattRow>, sortId: String, asc: Boolean): List<BattRow> {
    val sorted = when (sortId) {
        "name" -> l.sortedBy { it.name.lowercase() }
        "fg" -> l.sortedBy { it.fgMs ?: -1L }
        "bg" -> l.sortedBy { it.bgMah ?: -1.0 }
        "cpu" -> l.sortedBy { it.cpuMah ?: -1.0 }
        else -> l.sortedBy { it.mah }
    }
    return if (asc) sorted else sorted.reversed()
}

private fun mahText(v: Double) = when {
    v >= 100 -> "%.0f".format(v)
    v >= 1 -> "%.1f".format(v)
    v > 0 -> "<1"
    else -> "0"
}

/** Level, state and the period the numbers cover. */
@Composable
private fun BatterySummary(b: BattInfo, u: BatteryStats.Usage?) {
    val win = LocalWin.current
    val first = buildList {
        b.level?.let { add("$it %") }
        b.status?.let { add(tr(it)) }
        b.tempC?.let { add("%.1f °C".format(it)) }
        b.health?.let { add(tr("Salud de la batería") + ": " + tr(it)) }
    }.joinToString("  ·  ")
    val second = buildList {
        u?.sinceMs?.let {
            add(tr("Desde %s", DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, I18n.locale()).format(Date(it))))
        }
        u?.onBatteryMs?.let { add(tr("%s con batería", formatHoursMinutes((it / 60_000).toInt()))) }
        u?.let { x ->
            val total = x.partsTotal.takeIf { it > 0 } ?: x.uidsTotal
            val cap = x.capacityMah?.takeIf { it > 0 }
            add(
                if (cap != null) tr("Consumo estimado: %s mAh (%s cargas completas)", "%.0f".format(total), "%.1f".format(total / cap))
                else tr("Consumo estimado: %s mAh", "%.0f".format(total))
            )
        }
    }.joinToString("  ·  ")
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        if (first.isNotEmpty()) Text(first, fontSize = 12.sp, color = win.text)
        if (second.isNotEmpty()) Text(second, fontSize = 12.sp, lineHeight = 16.sp, color = win.sub)
    }
}
