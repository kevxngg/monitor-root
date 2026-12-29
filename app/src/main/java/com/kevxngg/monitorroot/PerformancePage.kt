package com.kevxngg.monitorroot

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val STRIP_ITEM = 190.dp
private val STRIP_GAP = 4.dp

private class SideData(val values: List<Float>, val max: Float, val line1: String, val line2: String, val second: List<Float>? = null)

private fun netScale(a: List<Float>, b: List<Float>) = niceScale((a + b).maxOrNull() ?: 0f)

/** [battDay]: battery level over the last 24 hours (the level barely moves in one minute). */
private fun sideData(r: Res, s: Snapshot, h: History, battDay: List<Float>): SideData = when (r) {
    Res.CPU -> SideData(if (s.cpuAvailable) h["cpu"] else emptyList(), 100f, if (s.cpuAvailable) "%.0f%%".format(s.cpuTotal) else "—", avgGhz(s))
    Res.MEM -> SideData(h["mem"], 100f, "${formatGb(s.mem.usedKb)} / ${formatGb(s.mem.totalKb)}", "%.0f%%".format(s.mem.usedPct))
    Res.DISK -> s.disk?.takeIf { !it.ioAvailable }?.let { d ->
        val used = if (d.totalBytes > 0) (d.totalBytes - d.freeBytes) * 100f / d.totalBytes else 0f
        SideData(emptyList(), 100f, formatBytes(d.totalBytes), tr("%d %% usado", used.toInt()))
    } ?: SideData(h["dact"], 100f, s.disk?.type ?: "—", "%.0f%%".format(s.disk?.activePct ?: 0f))
    Res.WIFI -> SideData(
        h["wrx"], netScale(h["wrx"], h["wtx"]), s.wifi.ssid ?: "Wi‑Fi",
        "↑ ${formatBits(s.wifi.net.txBps * 8f)}  ↓ ${formatBits(s.wifi.net.rxBps * 8f)}", h["wtx"],
    )
    Res.MOBILE -> SideData(
        h["mrx"], netScale(h["mrx"], h["mtx"]), if (s.mobile == null) tr("Desconectado") else tr("Datos móviles"),
        "↑ ${formatBits((s.mobile?.txBps ?: 0L) * 8f)}  ↓ ${formatBits((s.mobile?.rxBps ?: 0L) * 8f)}", h["mtx"],
    )
    Res.GPU -> SideData(
        h["gpu"], 100f, s.gpu.model ?: tr(s.gpu.source),
        (s.gpu.load?.let { "$it%" } ?: "—") + (s.gpu.tempC?.let { " (%.0f °C)".format(it) } ?: ""),
    )
    Res.TEMP -> SideData(
        battDay.takeIf { it.size >= 2 } ?: h["batt"], 100f, s.batt.level?.let { "$it %" } ?: "—",
        listOfNotNull(s.batt.status?.let { tr(it) }, s.batt.tempC?.let { "%.0f °C".format(it) }).joinToString("  "),
    )
}

@Composable
fun PerformancePage(s: Snapshot, h: History, onRun: () -> Unit) {
    val win = LocalWin.current
    val clipboard = LocalClipboardManager.current
    var res by remember { mutableStateOf(Res.CPU) }
    var logical by remember { mutableStateOf(false) }
    // Opened from an overview card
    LaunchedEffect(PerfTarget.res) { PerfTarget.res?.let { res = it; PerfTarget.res = null } }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // The battery thumbnail shows the last 24 hours, like its big chart (refreshed every minute)
    val battDay by produceState(initialValue = emptyList<Float>(), s.uptimeSec / 60) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            BatteryLog.daySeries(BatteryLog.withSystem(BatteryLog.read(ctx)), System.currentTimeMillis(), HISTORY)
        }
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader(tr("Rendimiento")) {
            CmdButton(Icons.Outlined.AddBox, tr("Ejecutar nueva tarea"), onClick = onRun)
            CmdMore(
                listOf(
                    MenuEntry(tr("Gráfico: uso general"), checked = !logical, enabled = res == Res.CPU) { logical = false },
                    MenuEntry(tr("Gráfico: procesadores lógicos"), checked = logical, enabled = res == Res.CPU) { logical = true },
                    MenuEntry(tr("Copiar resumen"), Icons.Outlined.ContentCopy) {
                        clipboard.setText(AnnotatedString(summary(res, s)))
                    },
                )
            )
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val wide = maxWidth >= 640.dp
            val detail: @Composable () -> Unit = {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (res) {
                        Res.CPU -> CpuDetail(s, h, logical)
                        Res.MEM -> MemDetail(s, h)
                        Res.DISK -> DiskDetail(s, h)
                        Res.WIFI -> WifiDetail(s, h)
                        Res.MOBILE -> MobileDetail(s, h)
                        Res.GPU -> GpuDetail(s, h)
                        Res.TEMP -> TempDetail(s, h)
                    }
                }
            }
            if (wide) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(if (win.argus) 8.dp else 0.dp)) {
                    Column(
                        Modifier.width(if (win.argus) ArgusTheme.DEVICE_RAIL.dp else 230.dp).fillMaxHeight()
                            .then(if (win.argus) Modifier.argusCard() else Modifier).verticalScroll(rememberScrollState()).padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(STRIP_GAP),
                    ) {
                        Res.entries.forEach { r -> SideItem(r, r == res, sideData(r, s, h, battDay), Modifier.fillMaxWidth()) { res = r } }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight().then(if (win.argus) Modifier.argusCard() else Modifier)) { detail() }
                }
            } else {
                Column(Modifier.fillMaxSize().then(if (win.argus) Modifier.argusCard() else Modifier)) {
                    val strip = rememberScrollState()
                    val density = LocalDensity.current
                    LaunchedEffect(res) {
                        val itemPx = with(density) { (STRIP_ITEM + STRIP_GAP).toPx() }
                        // The selected card starts at the left edge: no cut fragments of the previous one,
                        // and the next card peeks in on the right to show the strip scrolls
                        strip.animateScrollTo((res.ordinal * itemPx).toInt().coerceAtLeast(0))
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(strip)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(STRIP_GAP),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Res.entries.forEach { r -> SideItem(r, r == res, sideData(r, s, h, battDay), Modifier.width(STRIP_ITEM)) { res = r } }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(win.divider))
                    Box(Modifier.weight(1f)) { detail() }
                }
            }
        }
    }
}

@Composable
private fun SideItem(r: Res, selected: Boolean, d: SideData, modifier: Modifier, onClick: () -> Unit) {
    val win = LocalWin.current
    val color = r.color(win)
    Row(
        modifier
            .heightIn(min = 68.dp)
            .clip(corner(6))
            .background(if (selected) win.hover else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(22.dp)
                .clip(corner(2))
                .background(if (selected) win.accent else Color.Transparent),
        )
        Spacer(Modifier.width(7.dp))
        val chart: @Composable () -> Unit = { TaskGraph(d.values, d.max, color, Modifier.size(64.dp, 44.dp), second = d.second, grid = false, live = r != Res.TEMP) }
        // Argus: the text first, its small chart on the right
        if (!win.argus) chart()
        Spacer(Modifier.width(if (win.argus) 4.dp else 10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(tr(r.title), fontSize = 14.sp, color = win.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(d.line1.ifEmpty { " " }, fontSize = 11.sp, color = win.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(d.line2.ifEmpty { " " }, fontSize = 11.sp, color = win.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (win.argus) { Spacer(Modifier.width(6.dp)); chart() }
    }
}

// ===================== PIECES =====================

@Composable
private fun DetailHeader(title: String, subtitle: String) {
    val win = LocalWin.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Text(title, fontSize = 26.sp, fontWeight = if (win.argus) FontWeight.Normal else FontWeight.SemiBold, color = win.text)
        Text(
            subtitle, fontSize = 13.sp, color = win.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(start = 12.dp, bottom = 4.dp),
        )
    }
}

@Composable
private fun BigGraph(
    topLeft: String,
    topRight: String,
    values: List<Float>,
    max: Float,
    color: Color,
    second: List<Float>? = null,
    height: Int = 200,
    bottomLabels: Boolean = true,
) {
    val win = LocalWin.current
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(topLeft, fontSize = 11.sp, color = win.sub)
            Text(topRight, fontSize = 11.sp, color = win.sub)
        }
        Spacer(Modifier.height(3.dp))
        TaskGraph(values, max, color, Modifier.fillMaxWidth().height(height.dp), second = second)
        if (bottomLabels) {
            Spacer(Modifier.height(3.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr("60 segundos"), fontSize = 11.sp, color = win.sub)
                Text("0", fontSize = 11.sp, color = win.sub)
            }
        }
    }
}

/** Large stats (left) and key-value data (right), as on the PC. */
@Composable
private fun StatsBlock(stats: List<Pair<String, String>>, kv: List<Pair<String, String>>) {
    val wide = !LocalCompact.current
    if (wide) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Box(Modifier.weight(1f)) { BigStats(stats) }
            Box(Modifier.weight(1f)) { KeyValues(kv) }
        }
    } else {
        BigStats(stats)
        if (kv.isNotEmpty()) KeyValues(kv)
    }
}

@Composable
private fun BigStats(items: List<Pair<String, String>>) {
    val win = LocalWin.current
    // On a phone three columns were too narrow: labels were cut ("Tiempo de…") and values lost
    // their units ("4.7 GB (517.7…"). Two columns there, three on wide screens.
    val perRow = if (LocalCompact.current) 2 else 3
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (label, value) ->
                    Column(Modifier.weight(1f)) {
                        Text(label, fontSize = 12.sp, color = win.sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        // Long values (for example "Descargando", i.e. discharging) are shrunk to fit whole
                        // The size only ever shrinks for a given stat: it no longer jumps between 19 and
                        // 16 sp every second when a rate goes from "9.8 MB/s" to "10.2 MB/s"
                        val wanted = when {
                            value.length <= 8 -> 19f
                            value.length <= 11 -> 16f
                            else -> 14f
                        }
                        var size by remember(label) { mutableFloatStateOf(wanted) }
                        if (wanted < size) size = wanted
                        // Argus: a lighter figure with its unit smaller
                        val (figure, unit) = if (win.argus) splitUnit(value) else value to ""
                        Row {
                            Text(
                                figure, fontSize = (if (win.argus) size + 3 else size).sp, fontWeight = if (win.argus) FontWeight.Light else null, color = win.text,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, style = TabularStyle, modifier = Modifier.alignByBaseline(),
                            )
                            if (unit.isNotEmpty()) Text(" $unit", fontSize = 12.sp, color = win.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.alignByBaseline())
                        }
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun KeyValues(items: List<Pair<String, String>>) {
    val win = LocalWin.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        items.forEach { (k, v) ->
            Row(Modifier.fillMaxWidth()) {
                // The label keeps its width; a long value (e.g. the driver version) takes two lines and is then cut with "…"
                Text("$k:", fontSize = 12.sp, color = win.sub, maxLines = 1)
                Text(
                    v, fontSize = 12.sp, color = win.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(start = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Legend(color: Color, solid: String, dashed: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("━ $solid", fontSize = 12.sp, color = color)
        Text("╍ $dashed", fontSize = 12.sp, color = color)
    }
}

// ===================== CPU =====================

@Composable
private fun CpuDetail(s: Snapshot, h: History, logical: Boolean) {
    val hw = rememberDeviceInfo(s)
    val win = LocalWin.current
    val color = Res.CPU.color(win)
    DetailHeader("CPU", socName())
    if (logical && s.cores.isNotEmpty()) {
        Text(tr("% de uso por procesador lógico"), fontSize = 11.sp, color = win.sub)
        val perRow = if (LocalCompact.current) 2 else 4
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            s.cores.chunked(perRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { c ->
                        Column(Modifier.weight(1f)) {
                            TaskGraph(h["core${c.index}"], 100f, color, Modifier.fillMaxWidth().height(70.dp))
                            Text(
                                "CPU ${c.index} · " + (if (c.curMhz > 0) formatGhz(c.curMhz) else tr("apagado")),
                                fontSize = 11.sp, color = win.sub,
                            )
                        }
                    }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    } else {
        BigGraph(tr("% de uso"), "100%", if (s.cpuAvailable) h["cpu"] else emptyList(), 100f, color, second = if (s.cpuAvailable) h["cpuk"] else null)
        if (s.cpuAvailable) Legend(color, tr("Uso"), tr("Tiempo del kernel"))
    }
    StatsBlock(
        listOf(
            tr("Uso") to (if (s.cpuAvailable) "%.0f%%".format(s.cpuTotal) else "—"),
            tr("Velocidad") to avgGhz(s),
            tr("Procesos") to s.processes.size.toString(),
            tr("Subprocesos") to s.threads.toString(),
            tr("Identificadores") to s.handles.toString(),
            tr("Tiempo activo") to formatUptime(s.uptimeSec),
        ),
        listOf(
            tr("Velocidad máxima") to (s.cores.maxOfOrNull { it.maxMhz }?.takeIf { it > 0 }?.let(::formatGhz) ?: "—"),
            tr("Núcleos") to s.cores.size.toString(),
            tr("Procesadores lógicos") to Runtime.getRuntime().availableProcessors().toString(),
            tr("Clústeres") to s.cores.map { it.maxMhz }.filter { it > 0 }.distinct().size.toString(),
            tr("Gobernador") to (s.governor ?: "—"),
            tr("Arquitectura") to (Build.SUPPORTED_ABIS.firstOrNull() ?: "—"),
        ) + listOfNotNull(
            s.mainTempC?.let { tr("Temperatura") to "%.0f °C".format(it) },
            s.thermalStatus?.let { tr("Estado térmico") to AndroidStats.thermalStatusText(it) },
            s.loadAvg?.let { tr("Carga media") to it },
            hw?.coreTypes?.let { tr("Tipos de núcleo") to it },
        ) + hw?.caches.orEmpty().map { (level, size) -> tr("Caché %s", level) to size },
    )
    CpuPowerSection()
    if (!logical && s.cores.isNotEmpty()) {
        Text(tr("Frecuencia por núcleo"), fontSize = 12.sp, color = win.sub)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            s.cores.forEach { c ->
                val frac = if (c.maxMhz > 0) c.curMhz.toFloat() / c.maxMhz else 0f
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("CPU ${c.index}", fontSize = 12.sp, color = win.sub, modifier = Modifier.width(52.dp))
                    Box(Modifier.weight(1f).height(10.dp).background(color.copy(alpha = 0.12f)).border(1.dp, color.copy(alpha = 0.6f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(frac.coerceIn(0f, 1f)).background(color.copy(alpha = 0.6f)))
                    }
                    Text(
                        if (c.curMhz > 0) formatGhz(c.curMhz) else tr("Apagado"),
                        fontSize = 12.sp, color = win.text, textAlign = TextAlign.End, modifier = Modifier.width(78.dp),
                    )
                }
            }
        }
    }
}

// ===================== MEMORY =====================

@Composable
private fun MemDetail(s: Snapshot, h: History) {
    val win = LocalWin.current
    val color = Res.MEM.color(win)
    val m = s.mem
    val nominalGb = nominalRamGb(m.totalKb)
    val type = rememberDeviceInfo(s)?.memoryType
    DetailHeader(tr("Memoria"), listOfNotNull(nominalGb?.let { "$it GB" } ?: formatGb(m.totalKb), type).joinToString(" "))
    BigGraph(tr("Uso de memoria"), formatGb(m.totalKb), h["mem"], 100f, color)
    if (m.totalKb > 0) {
        Column {
            Text(tr("Composición de memoria"), fontSize = 11.sp, color = win.sub)
            Spacer(Modifier.height(3.dp))
            val cached = minOf(m.cachedKb, m.availKb)
            val usedF = m.usedKb.toFloat() / m.totalKb
            val cachedF = cached.toFloat() / m.totalKb
            val freeF = 1f - usedF - cachedF
            Row(Modifier.fillMaxWidth().height(34.dp).border(1.dp, color)) {
                if (usedF > 0f) Box(Modifier.weight(usedF).fillMaxHeight().background(color.copy(alpha = 0.5f)))
                if (usedF > 0f && cachedF > 0f) Box(Modifier.width(1.dp).fillMaxHeight().background(color))
                if (cachedF > 0f) Box(Modifier.weight(cachedF).fillMaxHeight().background(color.copy(alpha = 0.2f)))
                if (cachedF > 0f && freeF > 0f) Box(Modifier.width(1.dp).fillMaxHeight().background(color))
                if (freeF > 0f) Box(Modifier.weight(freeF).fillMaxHeight())
            }
        }
    }
    val compressed = if (m.zramUsedBytes > 0) " (${formatBytes(m.zramUsedBytes)})" else ""
    StatsBlock(
        listOf(
            tr("En uso (comprimida)") to formatGb(m.usedKb) + compressed,
            tr("Disponible") to formatGb(m.availKb),
            tr("Confirmada") to "${formatGb(m.committedKb)}/${formatGb(m.commitLimitKb)}",
            tr("En caché") to formatGb(m.cachedKb),
            tr("Kernel (slab)") to formatKb(m.slabKb),
            tr("No recuperable") to formatKb(m.sunreclaimKb),
        ),
        listOfNotNull(type?.let { tr("Tipo") to it }) + listOf(
            tr("Swap / ZRAM") to tr("%s de %s", formatGb(m.swapTotalKb - m.swapFreeKb), formatGb(m.swapTotalKb)),
        ) + listOfNotNull(
            nominalGb?.let { gb -> tr("Reservada para hardware") to formatKb((gb * 1024L * 1024L - m.totalKb).coerceAtLeast(0)) },
        ) + listOf(
            tr("Datos en ZRAM") to formatBytes(m.zramOrigBytes),
        ) + listOfNotNull(
            if (m.zramUsedBytes > 0 && m.zramOrigBytes > 0) tr("Compresión de ZRAM") to "%.1f×".format(m.zramOrigBytes.toFloat() / m.zramUsedBytes) else null,
            tr("Libre") to formatKb(m.freeKb),
            if (m.activeKb > 0) tr("Activa") to formatGb(m.activeKb) else null,
            if (m.inactiveKb > 0) tr("Inactiva") to formatGb(m.inactiveKb) else null,
            tr("Búferes") to formatKb(m.buffersKb),
            tr("Pendiente de escribir") to formatKb(m.dirtyKb),
            if (m.pageTablesKb > 0) tr("Tablas de páginas") to formatKb(m.pageTablesKb) else null,
        ),
    )
    if (m.commitLimitKb > 0 && m.committedKb > m.commitLimitKb) {
        Text(
            tr("Confirmada: memoria que las apps reservaron. Android permite reservar más de la que existe, por eso puede superar el límite."),
            fontSize = 11.sp, color = LocalWin.current.sub, modifier = Modifier.padding(top = 8.dp),
        )
    }
}

// ===================== DISK =====================

@Composable
private fun DiskDetail(s: Snapshot, h: History) {
    val win = LocalWin.current
    val color = Res.DISK.color(win)
    val d = s.disk
    if (d == null) {
        DetailHeader(tr("Disco 0"), "")
        Text(tr("No se encontró el almacenamiento interno."), fontSize = 13.sp, color = win.sub)
        return
    }
    val hw = rememberDeviceInfo(s)
    if (!d.ioAvailable) {
        DetailHeader(tr("Disco 0"), hw?.storageModel ?: hw?.storageType ?: tr("Almacenamiento interno"))
        val used = d.totalBytes - d.freeBytes
        val frac = if (d.totalBytes > 0) used.toFloat() / d.totalBytes else 0f
        StatsBlock(
            listOf(
                tr("Usado") to formatBytes(used),
                tr("Disponible") to formatBytes(d.freeBytes),
                tr("Capacidad (/data)") to formatBytes(d.totalBytes),
            ),
            listOfNotNull(
                hw?.storageType?.let { tr("Tipo") to it },
                tr("Uso del almacenamiento") to "%.0f%%".format(frac * 100),
                d.fsType?.let { tr("Sistema de archivos") to it },
            ),
        )
        RootOnlyCard(tr("Actividad y velocidad del disco"))
        return
    }
    val type = "${hw?.storageType ?: d.type} (${hw?.diskName ?: d.name})"
    DetailHeader(tr("Disco 0"), hw?.storageModel ?: type)
    BigGraph(tr("Actividad"), "100%", h["dact"], 100f, color)
    val scale = niceScale((h["drd"] + h["dwr"]).maxOrNull() ?: 0f, 1_048_576f)
    BigGraph(tr("Velocidad de transferencia del disco"), formatRate(scale), h["drd"], scale, color, second = h["dwr"], height = 90)
    Legend(color, tr("Velocidad de lectura"), tr("Velocidad de escritura"))
    StatsBlock(
        listOf(
            tr("Actividad") to "%.0f%%".format(d.activePct),
            tr("Tiempo de respuesta medio") to "%.1f ms".format(d.respMs),
            tr("Velocidad de lectura") to formatRate(d.readBps.toFloat()),
            tr("Velocidad de escritura") to formatRate(d.writeBps.toFloat()),
        ),
        listOfNotNull(
            tr("Capacidad (/data)") to formatBytes(d.totalBytes),
            tr("Usado") to formatBytes(d.totalBytes - d.freeBytes) +
                (if (d.totalBytes > 0) " (%.0f%%)".format((d.totalBytes - d.freeBytes) * 100f / d.totalBytes) else ""),
            tr("Disponible") to formatBytes(d.freeBytes),
            tr("Disco del sistema") to tr("Sí"),
            tr("Tipo") to type,
            d.fsType?.let { tr("Sistema de archivos") to it },
            tr("Leído desde el encendido") to formatBytes(d.readTotal),
            tr("Escrito desde el encendido") to formatBytes(d.writeTotal),
        ),
    )
}

// ===================== WI-FI =====================

@Composable
private fun WifiDetail(s: Snapshot, h: History) {
    val win = LocalWin.current
    val color = Res.WIFI.color(win)
    val w = s.wifi
    val hw = rememberDeviceInfo(s)
    val scale = netScale(h["wrx"], h["wtx"])
    DetailHeader("Wi‑Fi", w.ssid ?: if (w.ip != null) tr("Conectado") else tr("Desconectado"))
    BigGraph(tr("Rendimiento"), formatBits(scale), h["wrx"], scale, color, second = h["wtx"])
    Legend(color, tr("Recibir"), tr("Enviar"))
    StatsBlock(
        listOf(
            tr("Enviar") to formatBits(w.net.txBps * 8f),
            tr("Recibir") to formatBits(w.net.rxBps * 8f),
            tr("Intensidad") to (w.rssi?.let { "$it dBm" } ?: "—"),
        ),
        listOfNotNull(
            hw?.wifiChip?.let { tr("Chip") to it },
            hw?.wifiDriver?.let { tr("Controlador") to it },
            tr("Nombre del adaptador") to "wlan0",
            tr("Tipo de conexión") to (wifiStandardLabel(w.standard, w.freqMhz) ?: "—"),
            "SSID" to (w.ssid ?: "—"),
            tr("Banda") to (w.freqMhz?.let { band(it) } ?: "—"),
            tr("Canal") to (w.freqMhz?.let { f -> wifiChannel(f)?.let { "$it ($f MHz)" } ?: "$f MHz" } ?: "—"),
            tr("Calidad de señal") to (w.rssi?.let(::signalQuality) ?: "—"),
            tr("Velocidad del vínculo") to (w.linkMbps?.let { "$it Mbps" } ?: "—"),
            tr("Dirección IPv4") to (w.ip ?: "—"),
            tr("Dirección IPv6") to (w.ip6 ?: "—"),
            tr("Dirección MAC") to (w.mac ?: "—"),
            tr("Recibido desde el encendido") to formatBytes(w.net.rxTotal),
            tr("Enviado desde el encendido") to formatBytes(w.net.txTotal),
        ),
    )
}

// ===================== MOBILE DATA =====================

@Composable
private fun MobileDetail(s: Snapshot, h: History) {
    val win = LocalWin.current
    val color = Res.MOBILE.color(win)
    val m = s.mobile
    val hw = rememberDeviceInfo(s)
    val scale = netScale(h["mrx"], h["mtx"])
    DetailHeader(tr("Datos móviles"), if (m == null) tr("Sin interfaz activa") else s.operator ?: hw?.modem ?: s.mobileIfaces.first())
    BigGraph(tr("Rendimiento"), formatBits(scale), h["mrx"], scale, color, second = h["mtx"])
    Legend(color, tr("Recibir"), tr("Enviar"))
    StatsBlock(
        listOf(
            tr("Enviar") to formatBits((m?.txBps ?: 0L) * 8f),
            tr("Recibir") to formatBits((m?.rxBps ?: 0L) * 8f),
        ),
        listOfNotNull(
            s.operator?.let { tr("Operador") to it },
            s.netType?.let { tr("Tipo de red") to it },
            s.roaming?.let { tr("Itinerancia") to if (it) tr("Sí") else tr("No") },
            hw?.modem?.let { tr("Módem") to it },
            hw?.baseband?.let { tr("Versión del módem") to it },
            tr("Interfaces") to (s.mobileIfaces.joinToString(", ").ifEmpty { "—" }),
            tr("Recibido desde el encendido") to formatBytes(m?.rxTotal ?: 0L),
            tr("Enviado desde el encendido") to formatBytes(m?.txTotal ?: 0L),
        ),
    )
}

// ===================== GPU =====================

@Composable
private fun GpuDetail(s: Snapshot, h: History) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val vulkan = remember { vulkanVersion(ctx.packageManager) }
    // Screen the GPU draws on: resolution and refresh rate
    val screen = remember {
        try {
            @Suppress("DEPRECATION")
            val d = (ctx.getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay
            val mode = d.mode
            "${mode.physicalWidth} × ${mode.physicalHeight} · %.0f Hz".format(d.refreshRate)
        } catch (_: Exception) {
            null
        }
    }
    val win = LocalWin.current
    val color = Res.GPU.color(win)
    val g = s.gpu
    DetailHeader("GPU 0", g.model ?: tr(g.source))
    if (g.load != null) {
        BigGraph("3D", "100%", h["gpu"], 100f, color)
    } else {
        if (RootShell.noRoot) RootOnlyCard(tr("Uso de la GPU"))
        else Text(tr("No se pudo leer el uso de la GPU en este chip."), fontSize = 13.sp, color = win.sub)
    }
    StatsBlock(
        listOf(
            tr("Uso") to (g.load?.let { "$it%" } ?: "—"),
            tr("Frecuencia") to (g.freqMhz?.let { "$it MHz" } ?: "—"),
            (tr("Temperatura") + if (g.tempIsSoc) " (SoC)" else "") to (g.tempC?.let { "%.0f °C".format(it) } ?: "—"),
        ),
        listOfNotNull(
            tr("Familia") to tr(g.source),
            GlInfo.version?.let { tr("Versión del controlador") to it },
            vulkan?.let { "Vulkan" to it },
            g.model?.let { tr("Modelo") to it },
            tr("Frecuencia máxima") to (g.maxMhz?.let { "$it MHz" } ?: "—"),
            g.memBytes?.let { (if (g.source == "Adreno") tr("Memoria de GPU compartida") else tr("Memoria de GPU en uso")) to formatBytes(it) },
            screen?.let { tr("Pantalla") to it },
        ),
    )
    GpuTuningCard()
}

// ===================== BATTERY AND TEMPERATURE =====================

@Composable
private fun TempDetail(s: Snapshot, h: History) {
    val win = LocalWin.current
    val color = Res.TEMP.color(win)
    val b = s.batt
    // Actual power in watts: positive charging in, negative draining out
    val watts = if (b.voltageMv != null && b.currentMa != null) b.voltageMv * b.currentMa / 1_000_000f else null
    DetailHeader(tr("Batería"), b.health?.let { tr("Salud de la batería") + ": " + tr(it) } ?: "")
    BatteryHistoryCard(s.uptimeSec, color, b)
    StatsBlock(
        listOf(
            tr("Carga") to (b.level?.let { "$it%" } ?: "—"),
            tr("Estado") to (b.status?.let { tr(it) } ?: "—"),
            // Charging: the plain number; discharging: with the minus sign
            tr("Potencia") to (watts?.let { "%.1f W".format(it) } ?: "—"),
            tr("Corriente") to (b.currentMa?.let { "$it mA" } ?: "—"),
            tr("Voltaje") to (b.voltageMv?.let { "%.2f V".format(it / 1000f) } ?: "—"),
            tr("Temperatura") to (b.tempC?.let { "%.1f °C".format(it) } ?: "—"),
        ),
        listOfNotNull(
            b.fullMah?.let { full ->
                val pct = b.designMah?.takeIf { it > 0 }?.let { " (%d%%)".format((full * 100L / it).toInt().coerceAtMost(100)) } ?: ""
                tr("Capacidad") to "$full mAh$pct"
            },
            b.designMah?.let { tr("Capacidad de diseño") to "$it mAh" },
            b.chargeMah?.let { tr("Carga restante") to "$it mAh" },
            b.cycles?.let { tr("Ciclos de carga") to it.toString() },
            b.technology?.let { tr("Tecnología") to it },
            b.chargeType?.takeIf { (b.currentMa ?: 0) > 0 }?.let {
                tr("Tipo de carga") to when (it) {
                    "Fast" -> tr("Rápida")
                    "Standard" -> tr("Estándar")
                    "Trickle" -> tr("Lenta")
                    else -> it
                }
            },
        ),
    )
    // Phone temperatures
    Text(tr("Temperaturas"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = win.text)
    if (s.mainTempC != null) BigGraph(tr("Temperatura del procesador"), "100 °C", h["temp"], 100f, if (win.argus) ArgusTheme.temp(win.dark) else color, height = 140)
    KeyValues(
        listOfNotNull(
            s.thermalStatus?.let { tr("Estado térmico") to AndroidStats.thermalStatusText(it) },
            // 100 % is where Android starts slowing the phone down a lot
            s.thermalHeadroom?.let { tr("Cerca del límite térmico") to "%.0f %%".format(it * 100) },
            s.thermals.firstOrNull()?.let { tr("Máxima") to "%.1f °C (%s)".format(it.celsius, it.name) },
        ) + s.thermals.take(40).map { it.name to "%.1f °C".format(it.celsius) },
    )
}

private fun summary(r: Res, s: Snapshot): String {
    // Already read when its page was shown; never read here (this runs on the main thread)
    val hw = DeviceInfo.known
    fun line(k: String, v: String) = "${tr(k)}: $v"
    val lines: List<String> = when (r) {
        Res.CPU -> listOf(
            "CPU: ${socName()}", line("Uso", "%.0f%%".format(s.cpuTotal)), line("Velocidad", avgGhz(s)),
            line("Procesos", s.processes.size.toString()), line("Subprocesos", s.threads.toString()),
            line("Tiempo activo", formatUptime(s.uptimeSec)),
        )
        Res.MEM -> listOf(
            line("Memoria", "${formatGb(s.mem.usedKb)} / ${formatGb(s.mem.totalKb)} (%.0f%%)".format(s.mem.usedPct)),
            line("Disponible", formatGb(s.mem.availKb)), line("En caché", formatGb(s.mem.cachedKb)),
        ) + listOfNotNull(hw?.memoryType?.let { line("Tipo", it) })
        Res.DISK -> s.disk?.let {
            listOf(
                "${tr("Disco 0")} (${listOfNotNull(hw?.storageModel, hw?.storageType ?: it.type).joinToString(", ")})", line("Actividad", "%.0f%%".format(it.activePct)),
                line("Velocidad de lectura", formatRate(it.readBps.toFloat())),
                line("Velocidad de escritura", formatRate(it.writeBps.toFloat())),
            )
        } ?: listOf(tr("Disco no disponible"))
        Res.WIFI -> listOf(
            "Wi‑Fi ${s.wifi.ssid ?: ""}", line("Enviar", formatBits(s.wifi.net.txBps * 8f)),
            line("Recibir", formatBits(s.wifi.net.rxBps * 8f)), "IPv4: ${s.wifi.ip ?: "—"}",
        ) + listOfNotNull(hw?.wifiChip?.let { line("Chip", it) })
        Res.MOBILE -> listOf(
            tr("Datos móviles"), line("Enviar", formatBits((s.mobile?.txBps ?: 0L) * 8f)),
            line("Recibir", formatBits((s.mobile?.rxBps ?: 0L) * 8f)),
        ) + listOfNotNull(hw?.modem?.let { line("Módem", it) }, hw?.baseband?.let { line("Versión del módem", it) })
        Res.GPU -> listOf(
            "GPU 0: ${s.gpu.model ?: tr(s.gpu.source)}", line("Uso", s.gpu.load?.let { "$it%" } ?: "—"),
            line("Frecuencia", s.gpu.freqMhz?.let { "$it MHz" } ?: "—"),
        )
        Res.TEMP -> listOf(line("Batería", "${s.batt.level ?: "—"}% · ${s.batt.status?.let { tr(it) } ?: ""} · ${s.batt.tempC ?: "—"} °C")) +
            s.thermals.take(10).map { "${it.name}: %.1f °C".format(it.celsius) }
    }
    return lines.joinToString("\n")
}

/** Fixed hardware data (cores, cache, storage), read once. */
@Composable
fun rememberDeviceInfo(s: Snapshot): DeviceInfo.Info? {
    var info by remember { mutableStateOf<DeviceInfo.Info?>(null) }
    LaunchedEffect(Unit) { info = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { DeviceInfo.get(s.disk?.name) } }
    return info
}

/** Marketed RAM size (8, 12 GB…) derived from the memory Android sees. */
fun nominalRamGb(totalKb: Long): Int? {
    if (totalKb <= 0) return null
    val gb = totalKb / 1048576.0
    return listOf(1, 2, 3, 4, 6, 8, 10, 12, 16, 18, 20, 24, 32).firstOrNull { it >= gb }
}
