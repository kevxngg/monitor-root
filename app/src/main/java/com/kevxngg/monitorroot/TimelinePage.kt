package com.kevxngg.monitorroot

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date

private val RANGES = listOf(15 * 60_000L, 3_600_000L, 6 * 3_600_000L, 24 * 3_600_000L)

private enum class Metric(val title: String, val res: Res, val pct: Boolean, val value: (Timeline.Frame) -> Float?) {
    CPU("CPU", Res.CPU, true, { it.cpu }),
    MEM("Memoria", Res.MEM, true, { it.mem }),
    GPU("GPU", Res.GPU, true, { it.gpu }),
    NET("Red", Res.WIFI, false, { it.netBps?.toFloat() }),
    DISK("Disco", Res.DISK, false, { it.diskBps?.toFloat() }),
    HEAT("Temperatura", Res.TEMP, true, { it.temp }),
    BATT("Batería", Res.TEMP, true, { it.batt?.toFloat() }),
}

private fun Metric.color(win: Win): Color = if (this == Metric.HEAT) ArgusTheme.temp(win.dark) else res.color(win)

/** System history: the last hours of each resource and which apps were busy at a given moment. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimelinePage(query: String, onRun: () -> Unit) {
    val win = LocalWin.current
    var metric by remember { mutableStateOf(Metric.CPU) }
    var range by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<Long?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val frames = remember(Timeline.version) { Timeline.all() }
    val span = RANGES[range]
    val end = remember(Timeline.version) { System.currentTimeMillis() }
    val shown = remember(frames, range) { frames.filter { it.t >= end - span } }
    // What Android remembers, for the time before Monitor's first record or with the phone's alarms held back
    val ctx = LocalContext.current.applicationContext
    val android by produceState(AndroidHistory.EMPTY, end / 300_000L) {
        value = withContext(Dispatchers.IO) { runCatching { AndroidHistory.read(ctx, System.currentTimeMillis()) }.getOrDefault(AndroidHistory.EMPTY) }
    }
    val extra = when (metric) {
        Metric.CPU -> android.cpu
        Metric.NET -> android.net
        Metric.BATT -> android.battery
        else -> emptyList()
    }
    val first = listOfNotNull(shown.firstOrNull { metric.value(it) != null }?.t, extra.firstOrNull { it.t >= end - span }?.t).minOrNull()
    val start = Timeline.start(first, end, span)
    val slot = Timeline.slot(end - start)
    // With Monitor closed there is a record about every 5 minutes, later if the phone was asleep
    val gap = maxOf(20 * 60_000L, slot * 3 / 2)
    // A little before the left edge too, so the curve comes in from outside
    val main = remember(frames, range, metric, android) {
        Timeline.averages(frames.filter { it.t >= start - gap }, slot, extra.filter { it.t >= start - gap }, 10 * 60_000L, metric.value)
    }
    val moment = picked?.takeIf { it >= start }?.let { Timeline.nearest(shown, it) } ?: shown.lastOrNull()
    // Far from Monitor's records: Android's figure for that time or, without one, nothing
    val at = picked?.takeIf { it >= start }
    val own = moment?.takeIf { at != null && kotlin.math.abs(it.t - at) <= gap / 2 }
    val other = if (at == null || own != null) null else main.times.indices.filter { main.fromAndroid(it) }
        .minByOrNull { kotlin.math.abs(main.times[it] - at) }?.takeIf { kotlin.math.abs(main.times[it] - at) <= 5_400_000L }
    val cursor = own?.t ?: at
    val top = if (metric.pct) 100f else niceScale(main.values.maxOrNull() ?: 0f, 102_400f)
    val color = metric.color(win)
    val time = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val timeSec = remember { DateFormat.getTimeInstance(DateFormat.MEDIUM) }
    val box = if (win.argus) Modifier.argusCard() else Modifier.clip(corner(8)).background(win.card).border(1.dp, win.border, corner(8))

    Column(Modifier.fillMaxSize()) {
        PageHeader(tr("Historial del sistema")) {
            CmdButton(Icons.Outlined.AddBox, tr("Ejecutar nueva tarea"), onClick = onRun)
            CmdMore(
                listOf(
                    MenuEntry(tr("Grabar historial"), checked = Prefs.timeline) { Prefs.timeline = !Prefs.timeline; Prefs.save() },
                    MenuEntry(tr("Borrar historial"), Icons.Outlined.Delete, enabled = frames.isNotEmpty()) { confirm = true },
                ),
            )
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (win.argus) 0.dp else 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(box.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Metric.entries.forEach { m -> Pill(tr(m.title), m == metric, m.color(win)) { metric = m } }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Segmented(RANGES.map { (if (it < 3_600_000L) tr("%d min", it / 60_000L) else tr("%d h", it / 3_600_000L)) to null }, range) { range = it; picked = null }
                }
                if (main.times.isEmpty()) {
                    Text(
                        if (Prefs.timeline) tr("Aún no hay registros. Monitor guarda uno cada 10 segundos mientras está abierto.")
                        else tr("La grabación está apagada. Actívala en el menú Más."),
                        fontSize = 13.sp, color = win.sub, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 60.dp),
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tr(metric.title), fontSize = 12.sp, color = win.sub)
                        Text(if (metric == Metric.HEAT) "100 °C" else if (metric.pct) "100%" else formatRate(top), fontSize = 12.sp, color = win.sub, style = TabularStyle)
                    }
                    // Time runs from left to right in every language, and its labels with it
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        // The gesture must survive the new record that arrives every 10 s
                        val from by rememberUpdatedState(start)
                        val to by rememberUpdatedState(end)
                        fun pick(x: Float, width: Int) { picked = from + ((to - from) * (x / width).coerceIn(0f, 1f)).toLong() }
                        BoxWithConstraints(Modifier.fillMaxWidth().height(200.dp).tourTarget("timeline:chart")) {
                            HistoryChart(
                                main, top, color, start, end, gap,
                                Modifier.matchParentSize()
                                    .pointerInput(Unit) { detectTapGestures { pick(it.x, size.width) } }
                                    .pointerInput(Unit) {
                                        detectHorizontalDragGestures(onDragStart = { pick(it.x, size.width) }) { c, _ -> c.consume(); pick(c.position.x, size.width) }
                                    },
                                cursor = cursor,
                            )
                            if (cursor != null) {
                                // Beside the line, on the side with more room, so it covers neither the line nor the finger
                                val x = maxWidth * ((cursor - start).toFloat() / (end - start).coerceAtLeast(1)).coerceIn(0f, 1f)
                                val left = x > maxWidth / 2
                                val width = ((if (left) x else maxWidth - x) - 12.dp).coerceIn(100.dp, 190.dp)
                                CompositionLocalProvider(LocalLayoutDirection provides if (I18n.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                                    MomentTip(
                                        own, other?.let { main.values[it] }, metric, if (own != null) timeSec.format(Date(cursor)) else time.format(Date(cursor)),
                                        Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(x = if (left) x - width - 8.dp else x + 8.dp, y = 8.dp).width(width),
                                    )
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            listOf(start, (start + end) / 2, end).forEach { Text(time.format(Date(it)), fontSize = 11.sp, color = win.sub, style = TabularStyle) }
                        }
                    }
                    if (Timeline.hasGap(main, gap)) Text(tr("Línea discontinua: sin registros, con el teléfono en reposo o apagado."), fontSize = 11.sp, lineHeight = 14.sp, color = win.sub)
                }
            }
            if (at != null && own == null) EmptyMoment(
                time.format(Date(at)), other?.let { tr(metric.title) to metric.text(main.values[it]) }, box,
            ) { picked = null }
            else if (moment != null) MomentCard(moment, timeSec.format(Date(moment.t)), picked != null, query, box) { picked = null }
            Text(
                tr("Se guarda solo en este teléfono, durante 24 horas. Con Monitor cerrado se completa con una lectura breve cada pocos minutos y con lo que registra Android, sin dejar nada en segundo plano. Desliza el dedo por el gráfico para ver cada momento."),
                fontSize = 12.sp, lineHeight = 16.sp, color = win.sub, modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
    if (confirm) ConfirmDialog(
        tr("¿Borrar el historial del sistema?"), tr("Se eliminarán los registros de las últimas 24 horas."), tr("Borrar"),
        onConfirm = { Thread { Timeline.clear() }.start(); picked = null }, onDismiss = { confirm = false },
    )
}

private fun Metric.text(f: Timeline.Frame): String? = value(f)?.let { text(it) }

private fun Metric.text(v: Float): String = when (this) {
    Metric.NET, Metric.DISK -> formatRate(v)
    Metric.HEAT -> "%.0f °C".format(v)
    else -> "%.0f%%".format(v)
}

/**
 * The small card that follows the finger, as in the history of Argus: the time, the reading and the
 * apps that made it. Android gives no share per app of the others, so those show the CPU, the
 * memory and the temperature of that moment. [f] null: Monitor has no record, [android] is what the
 * system noted, if anything.
 */
@Composable
private fun MomentTip(f: Timeline.Frame?, android: Float?, metric: Metric, time: String, modifier: Modifier) {
    val win = LocalWin.current
    Column(
        modifier.clip(corner(8)).background(win.content).border(1.dp, win.border, corner(8)).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(time, fontSize = 13.sp, lineHeight = 16.sp, color = win.text, fontWeight = FontWeight.Medium, style = TabularStyle, maxLines = 1)
        if (f == null) {
            if (android != null) TipRow(tr(metric.title), metric.text(android), metric.color(win), strong = true)
            Text(if (android != null) tr("Registrado por Android") else tr("Sin registros"), fontSize = 12.sp, lineHeight = 15.sp, color = win.sub)
            return@Column
        }
        TipRow(tr(metric.title), metric.text(f) ?: "—", metric.color(win), strong = true)
        val apps = when (metric) {
            Metric.CPU -> f.top.filter { it.cpu >= 0.1f }.sortedByDescending { it.cpu }.map { it.name to "%.1f %%".format(it.cpu) }
            Metric.MEM -> f.top.sortedByDescending { it.rssKb }.map { it.name to formatKb(it.rssKb) }
            else -> emptyList()
        }.take(4)
        val others = if (metric == Metric.CPU || metric == Metric.MEM) emptyList() else listOf(Metric.CPU, Metric.MEM, Metric.HEAT).filter { it != metric }
        if (apps.isEmpty() && others.isEmpty()) return@Column
        Box(Modifier.fillMaxWidth().padding(vertical = 1.dp).height(1.dp).background(win.divider))
        apps.forEach { (name, value) -> TipRow(name, value, null) }
        others.forEach { m -> m.text(f)?.let { TipRow(tr(m.title), it, m.color(win)) } }
    }
}

@Composable
private fun TipRow(name: String, value: String, color: Color?, strong: Boolean = false) {
    val win = LocalWin.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (color != null) Box(Modifier.size(8.dp).clip(corner(2)).background(color))
        Text(name, fontSize = 12.sp, lineHeight = 15.sp, color = if (color == null) win.text else win.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(value, fontSize = 12.sp, lineHeight = 15.sp, color = if (strong) win.text else win.sub, fontWeight = if (strong) FontWeight.Medium else FontWeight.Normal, style = TabularStyle, maxLines = 1)
    }
}

@Composable
private fun MomentTitle(time: String, chosen: Boolean, onLatest: () -> Unit) {
    val win = LocalWin.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(time, fontSize = 18.sp, color = win.text, style = TabularStyle, modifier = Modifier.weight(1f))
        if (chosen) Pill(tr("Ver el último"), false, win.accent, onLatest)
    }
}

/** A moment Monitor did not record: Android's figure ([android]: name and value), if it has one. */
@Composable
private fun EmptyMoment(time: String, android: Pair<String, String>?, box: Modifier, onLatest: () -> Unit) {
    val win = LocalWin.current
    Column(box.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MomentTitle(time, true, onLatest)
        if (android != null) Column {
            Text(android.first, fontSize = 12.sp, color = win.sub)
            Text(android.second, fontSize = 15.sp, color = win.text, style = TabularStyle)
        }
        Text(if (android != null) tr("Registrado por Android") else tr("Sin registros"), fontSize = 12.sp, color = win.sub)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MomentCard(f: Timeline.Frame, time: String, chosen: Boolean, query: String, box: Modifier, onLatest: () -> Unit) {
    val win = LocalWin.current
    Column(box.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MomentTitle(time, chosen, onLatest)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOfNotNull(
                f.cpu?.let { "CPU" to "%.0f%%".format(it) }, tr("Memoria") to "%.0f%%".format(f.mem), f.gpu?.let { "GPU" to "%.0f%%".format(it) },
                f.netBps?.let { tr("Red") to formatRate(it.toFloat()) }, f.diskBps?.let { tr("Disco") to formatRate(it.toFloat()) },
                f.temp?.let { tr("Temperatura") to "%.0f °C".format(it) }, f.batt?.let { tr("Batería") to "$it%" },
            ).forEach { (k, v) ->
                Column {
                    Text(k, fontSize = 12.sp, color = win.sub)
                    Text(v, fontSize = 15.sp, color = win.text, style = TabularStyle)
                }
            }
        }
        val top = f.top.filter { matches(query, it.name) }
        if (top.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(win.divider))
            Row {
                Text(tr("Más activas en ese momento"), fontSize = 12.sp, lineHeight = 15.sp, color = win.sub, modifier = Modifier.weight(1f))
                Text("CPU", fontSize = 12.sp, color = win.sub, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
                Text(tr("Memoria"), fontSize = 12.sp, color = win.sub, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(88.dp).padding(start = 8.dp))
            }
            top.forEach {
                Row {
                    Text(it.name, fontSize = 13.sp, color = win.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("%.1f %%".format(it.cpu), fontSize = 13.sp, color = win.text, textAlign = TextAlign.End, style = TabularStyle, modifier = Modifier.width(64.dp))
                    Text(formatKb(it.rssKb), fontSize = 13.sp, color = win.text, textAlign = TextAlign.End, style = TabularStyle, modifier = Modifier.width(88.dp))
                }
            }
        }
    }
}

/** Rounded choice; [color] marks what it stands for. */
@Composable
fun Pill(text: String, on: Boolean, color: Color, onClick: () -> Unit) {
    val win = LocalWin.current
    Row(
        Modifier.heightIn(min = 36.dp).clip(CircleShape).background(if (on) color.copy(alpha = 0.18f) else Color.Transparent)
            .border(1.dp, if (on) color else win.border, CircleShape).clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { selected = on }.padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, fontSize = 13.sp, color = if (on) win.text else win.sub, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal, maxLines = 1)
    }
}
