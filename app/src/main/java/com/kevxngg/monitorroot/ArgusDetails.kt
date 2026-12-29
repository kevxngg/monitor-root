package com.kevxngg.monitorroot

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Last minute of CPU and memory of every process, for the small charts of the details pane. */
object ProcTrend {
    class Line(val cpu: List<Float>, val mem: List<Float>)

    var lines by mutableStateOf<Map<Int, Line>>(emptyMap())
        private set

    fun add(procs: List<ProcInfo>) {
        val old = lines
        lines = procs.associate { p ->
            val l = old[p.pid]
            p.pid to Line(((l?.cpu ?: emptyList()) + p.cpu).takeLast(HISTORY + ChartClock.SPARE), ((l?.mem ?: emptyList()) + p.rssKb.toFloat()).takeLast(HISTORY + ChartClock.SPARE))
        }
    }

    /** Sum of several processes, aligned at the newest reading. */
    fun sum(pids: List<Int>, mem: Boolean): List<Float> {
        val all = pids.mapNotNull { lines[it] }.map { if (mem) it.mem else it.cpu }
        val n = all.maxOfOrNull { it.size } ?: return emptyList()
        return List(n) { i -> all.sumOf { l -> (l.getOrNull(i - (n - l.size)) ?: 0f).toDouble() }.toFloat() }
    }
}

/** Details of the selected app or process; [row] null shows the phone itself. */
@Composable
fun DetailsPane(
    row: TaskRow?, s: Snapshot, modifier: Modifier = Modifier,
    onClose: (() -> Unit)?, onEnd: (TaskRow) -> Unit, onEndTree: (TaskRow) -> Unit, onGoDetails: (Int) -> Unit, onRule: (TaskRow) -> Unit, onFiles: (TaskRow) -> Unit,
) {
    if (row == null) PhonePane(s, modifier) else ProcessPane(row, s, modifier, onClose, onEnd, onEndTree, onGoDetails, onRule, onFiles)
}

@Composable
private fun ProcessPane(
    r: TaskRow, s: Snapshot, modifier: Modifier, onClose: (() -> Unit)?,
    onEnd: (TaskRow) -> Unit, onEndTree: (TaskRow) -> Unit, onGoDetails: (Int) -> Unit, onRule: (TaskRow) -> Unit, onFiles: (TaskRow) -> Unit,
) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val p = r.procs.firstOrNull() ?: return
    val pkg = r.pkg ?: p.pkg
    val info by produceState<List<Pair<String, String>>>(emptyList(), p.pid) {
        value = withContext(Dispatchers.IO) { runCatching { Actions.properties(p.pid) }.getOrDefault(emptyList()) }
    }
    val pids = r.procs.map { it.pid }
    Column(modifier) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(r.icon ?: p.icon, r.name, 40.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.name, fontSize = 18.sp, color = win.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(pkg ?: p.name, fontSize = 13.sp, color = win.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                PaneIcon(Icons.Outlined.ContentCopy, tr("Copiar")) {
                    clipboard.setText(AnnotatedString("${r.name}\n${pkg ?: p.name}\nPID ${pids.joinToString(", ")}"))
                    Feedback.show(tr("Copiado"))
                }
                if (pkg != null) PaneIcon(Icons.Outlined.Info, tr("Información de la app")) { openAppInfo(ctx, pkg) }
                if (onClose != null) PaneIcon(Icons.Outlined.Close, tr("Cerrar"), onClose)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val cpu = ProcTrend.sum(pids, mem = false)
                val mem = ProcTrend.sum(pids, mem = true)
                MiniChart("CPU", "%.1f%%".format(r.cpu), cpu, niceScale(cpu.maxOrNull() ?: 0f, 10f).coerceAtMost(100f), Res.CPU.color(win), Modifier.weight(1f))
                MiniChart(tr("Memoria"), formatKb(r.rssKb), mem, (mem.maxOrNull() ?: 1f) * 1.25f, Res.MEM.color(win), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaneButton(tr("Archivos abiertos"), Modifier.weight(1f), enabled = !RootShell.noRoot) { onFiles(r) }
                if (pkg != null) PaneButton(tr("Regla"), Modifier.weight(1f), enabled = !RootShell.noRoot) { onRule(r) }
            }
            val parent = s.processes.firstOrNull { it.pid == p.ppid }
            Text(tr("Proceso"), fontSize = 13.sp, color = win.sub)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PaneLine("PID", pids.take(6).joinToString(", ") + if (pids.size > 6) "…" else "")
                PaneLine(tr("Proceso padre (PPID)"), if (parent != null) "${parent.name} (${p.ppid})" else p.ppid.toString(), link = parent != null) { onGoDetails(p.ppid) }
                PaneLine(tr("Procesos secundarios"), "${s.processes.count { it.ppid in pids }}")
                PaneLine(tr("En ejecución desde hace"), formatUptime((s.uptimeSec - p.startTicks / 100).coerceAtLeast(0)))
                PaneLine(tr("Usuario"), p.user)
                PaneLine(tr("Estado"), stateText(p.state))
                p.bits?.let { PaneLine(tr("Arquitectura"), tr("%d bits", it)) }
                PaneLine(tr("Prioridad"), "${priorityText(p.nice)} (nice ${p.nice})")
                PaneLine(tr("Subprocesos"), "${r.procs.sumOf { it.threads }}")
                PaneLine(tr("Tiempo de CPU"), formatDuration(r.procs.sumOf { it.cpuTicks } / 100))
                PaneLine(tr("Lectura de disco"), formatDiskRate(r.procs.sumOf { it.readBps }, s.procIoAvailable))
                PaneLine(tr("Escritura en disco"), formatDiskRate(r.procs.sumOf { it.writeBps }, s.procIoAvailable))
                if (pkg != null) PaneLine(tr("Modo de eficiencia"), if (pkg in Prefs.efficiency) tr("Activado") else tr("Desactivado"))
                info.forEach { (k, v) -> if (v.isNotBlank()) PaneLine(tr(k), v) }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(win.divider))
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val can = RootShell.canEnd(r.pkg)
            PaneButton(tr("Finalizar tarea"), Modifier.weight(1f), danger = true, enabled = can, hint = endHint()) { onEnd(r) }
            PaneButton(tr("Finalizar árbol"), Modifier.weight(1f), enabled = !RootShell.noRoot, hint = tr("Solo con root")) { onEndTree(r) }
        }
    }
}

/** Nothing selected: what this phone is made of. */
@Composable
private fun PhonePane(s: Snapshot, modifier: Modifier) {
    val win = LocalWin.current
    val hw = rememberDeviceInfo(s)
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.PhoneAndroid, null, tint = win.text, modifier = Modifier.size(36.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text(tr("Este teléfono"), fontSize = 18.sp, color = win.text)
                Text("${android.os.Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE}", fontSize = 12.sp, color = win.sub)
            }
        }
        val max = s.cores.maxOfOrNull { it.maxMhz }?.takeIf { it > 0 }
        PhonePart(Icons.Outlined.Memory, Res.CPU, tr("Procesador"), socName(), listOfNotNull(tr("%d núcleos", s.cores.size.takeIf { it > 0 } ?: Runtime.getRuntime().availableProcessors()), hw?.coreTypes, max?.let(::formatGhz)))
        PhonePart(Icons.Outlined.ViewModule, Res.MEM, tr("Memoria"), formatGb(s.mem.totalKb), listOfNotNull(hw?.memoryType, if (s.mem.swapTotalKb > 0) "${tr("Swap / ZRAM")} ${formatGb(s.mem.swapTotalKb)}" else null))
        s.disk?.let { PhonePart(Icons.Outlined.Storage, Res.DISK, tr("Almacenamiento"), formatBytes(it.totalBytes), listOfNotNull(hw?.storageType ?: it.type.takeIf { t -> t != "—" }, it.fsType, tr("%s libres", formatBytes(it.freeBytes)))) }
        PhonePart(Icons.Outlined.Wifi, Res.WIFI, tr("Red"), s.wifi.ssid ?: s.operator ?: "Wi‑Fi", listOfNotNull(wifiStandardLabel(s.wifi.standard, s.wifi.freqMhz), s.wifi.freqMhz?.let(::band), hw?.wifiChip, s.netType))
        PhonePart(Icons.Outlined.DeveloperBoard, Res.GPU, "GPU", s.gpu.model ?: tr(s.gpu.source), listOfNotNull(s.gpu.maxMhz?.takeIf { it > 0 }?.let { "$it MHz" }))
        PhonePart(Icons.Outlined.BatteryFull, Res.TEMP, tr("Batería"), s.batt.level?.let { "$it %" } ?: "—", listOfNotNull(s.batt.status?.let { tr(it) }, s.batt.tempC?.let { "%.1f °C".format(it) }, s.batt.fullMah?.let { "$it mAh" }))
    }
}

@Composable
private fun PhonePart(icon: ImageVector, res: Res, kind: String, name: String, extra: List<String>) {
    val win = LocalWin.current
    val c = res.color(win)
    Row {
        Box(Modifier.size(38.dp).clip(corner(6)).background(c.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = c, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(kind, fontSize = 12.sp, color = win.sub)
            Text(name, fontSize = 14.sp, color = win.text)
            if (extra.isNotEmpty()) Text(extra.joinToString(" · "), fontSize = 12.sp, lineHeight = 16.sp, color = win.sub)
        }
    }
}

@Composable
private fun MiniChart(title: String, value: String, values: List<Float>, max: Float, color: Color, modifier: Modifier) {
    val win = LocalWin.current
    Box(modifier.height(88.dp).clip(corner(5)).background(win.control).border(1.dp, win.divider, corner(5))) {
        ArgusGraph(values, max, color, Modifier.fillMaxSize(), frame = false, grid = false, headroom = 46f)
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(title, fontSize = 12.sp, color = win.sub, maxLines = 1)
            Text(value, fontSize = 17.sp, color = win.text, maxLines = 1, style = TabularStyle)
        }
    }
}

@Composable
private fun PaneLine(k: String, v: String, link: Boolean = false, onClick: () -> Unit = {}) {
    val win = LocalWin.current
    Row(Modifier.fillMaxWidth().then(if (link) Modifier.clickable(onClick = onClick) else Modifier)) {
        Text(k, fontSize = 13.sp, lineHeight = 17.sp, color = win.sub, modifier = Modifier.weight(0.46f).padding(end = 10.dp))
        Text(v, fontSize = 13.sp, lineHeight = 17.sp, color = if (link) win.accent else win.text, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(0.54f), style = TabularStyle)
    }
}

@Composable
private fun PaneIcon(icon: ImageVector, text: String, onClick: () -> Unit) {
    Icon(icon, text, tint = LocalWin.current.text, modifier = Modifier.size(40.dp).clip(corner(5)).clickable(onClick = onClick).padding(11.dp))
}

@Composable
fun PaneButton(text: String, modifier: Modifier = Modifier, danger: Boolean = false, enabled: Boolean = true, hint: String = tr("Solo con root"), onClick: () -> Unit) {
    val win = LocalWin.current
    val bg = if (danger) win.danger else win.control
    val fg = if (danger) win.onDanger else win.text
    Box(
        modifier.heightIn(min = 44.dp).clip(corner(5)).background(if (enabled) bg else win.control)
            .then(if (danger && enabled) Modifier else Modifier.border(1.dp, win.border, corner(5)))
            .clickable { if (enabled) onClick() else Feedback.show(hint, ok = false) }.padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 13.sp, color = if (enabled) fg else win.faint, textAlign = TextAlign.Center) }
}
