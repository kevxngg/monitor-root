package com.kevxngg.monitorroot

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.runtime.remember
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Digits of equal width, so live figures do not shake. */
val TabularStyle: TextStyle
    @Composable get() = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")

/** The controls of the current page: in the Argus style they sit in the bar, next to the tabs. */
class PageBar {
    var actions by mutableStateOf<(@Composable RowScope.() -> Unit)?>(null)
}

val LocalPageBar = staticCompositionLocalOf<PageBar?> { null }

/** Resource the Performance page must open on (tapping an overview card). */
object PerfTarget {
    var res by mutableStateOf<Res?>(null)
}

/** Card surface of the Argus style. */
@Composable
fun Modifier.argusCard(): Modifier {
    val win = LocalWin.current
    val shape = RoundedCornerShape(8.dp)
    return clip(shape).background(win.card).border(1.dp, win.divider, shape)
}

@Composable
fun ArgusShell(
    snap: Snapshot?,
    query: String,
    onQuery: (String) -> Unit,
    page: Page,
    onPage: (Page) -> Unit,
    chrome: ChromeCollapse,
    short: Boolean,
    content: @Composable () -> Unit,
) {
    val win = LocalWin.current
    val compact = LocalCompact.current
    val bar = remember { PageBar() }
    CompositionLocalProvider(LocalPageBar provides bar) {
        CollapsingChrome(
            chrome, collapsible = short, resetKey = page,
            top = {
                Column(Modifier.fillMaxWidth().background(win.mica)) {
                    if (!short) ArgusTitleBar(query, onQuery)
                    Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { ArgusTabs(page, onPage) }
                        if (short) ArgusSearch(query, onQuery, Modifier.padding(horizontal = 8.dp).width(170.dp))
                        if (!compact) PageBarActions(bar, page)
                    }
                    if (compact && bar.actions != null) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) { PageBarActions(bar, page) }
                    }
                }
            },
            bottom = { if (snap != null) ArgusStatusBar(snap) },
        ) {
            // These pages draw their own cards; the rest are one card each
            val own = page == Page.PROCESSES || page == Page.PERFORMANCE || page == Page.TIMELINE
            Box(
                Modifier.fillMaxSize().background(win.mica).padding(horizontal = 8.dp, vertical = 6.dp)
                    .then(if (own) Modifier else Modifier.argusCard()),
            ) { content() }
        }
    }
}

@Composable
private fun PageBarActions(bar: PageBar, page: Page) {
    val actions = bar.actions ?: return
    // Phone on its side: icons only, so the tabs keep their room
    CompositionLocalProvider(LocalTable provides page.name, LocalCompact provides (LocalCompact.current || LocalShortHeight.current)) {
        Row(Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { actions() }
    }
}

@Composable
private fun ArgusTitleBar(query: String, onQuery: (String) -> Unit) {
    val win = LocalWin.current
    val compact = LocalCompact.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppLogo(26)
        Spacer(Modifier.width(12.dp))
        if (!compact) Text("Monitor", fontSize = 15.sp, color = win.text, modifier = Modifier.weight(1f))
        ArgusSearch(query, onQuery, if (compact) Modifier.weight(1f) else Modifier.width(480.dp))
        if (!compact) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ArgusSearch(query: String, onQuery: (String) -> Unit, modifier: Modifier) {
    val win = LocalWin.current
    Row(
        modifier.heightIn(min = 40.dp).clip(corner(5)).background(win.control).border(1.dp, win.border, corner(5)).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = win.sub, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(tr("Busca un nombre, paquete o PID…"), fontSize = 14.sp, color = win.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                textStyle = TextStyle(fontSize = 14.sp, color = win.text), cursorBrush = SolidColor(win.accent), modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Outlined.Close, tr("Borrar"), tint = win.sub,
                modifier = Modifier.size(36.dp).clip(CircleShape).clickable { onQuery("") }.padding(10.dp),
            )
        }
    }
}

/** Where the current tab is inside its row. */
internal class TabPlace {
    var centre = 0f
    val modifier = Modifier.onPlaced { centre = it.positionInParent().x + it.size.width / 2f }
}

/** The current tab always whole on screen, with its neighbours: it is scrolled to the middle. */
@Composable
internal fun KeepTabInView(page: Page, scroll: ScrollState, place: TabPlace) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    LaunchedEffect(page) {
        withFrameNanos { } // laid out first
        // Written right to left, the strip starts at its right end and scrolls the other way
        val centre = if (rtl) scroll.maxValue + scroll.viewportSize - place.centre else place.centre
        scroll.animateScrollTo((centre - scroll.viewportSize / 2f).toInt().coerceAtLeast(0))
    }
}

/** Text tabs with the short accent line under the current one. */
@Composable
private fun ArgusTabs(page: Page, onPage: (Page) -> Unit) {
    val win = LocalWin.current
    val scroll = rememberScrollState()
    val place = remember { TabPlace() }
    KeepTabInView(page, scroll, place)
    Row(Modifier.horizontalScroll(scroll).padding(horizontal = 6.dp)) {
        Page.entries.forEach { p ->
            val on = p == page
            Text(
                tr(p.title), fontSize = 14.sp, maxLines = 1,
                color = if (on) win.text else win.sub, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                modifier = Modifier
                    .then(if (on) place.modifier else Modifier)
                    .tourTarget("nav:${p.name}")
                    .clip(corner(5))
                    .clickable(role = Role.Tab) { onPage(p) }
                    .semantics { selected = on }
                    .drawBehind {
                        if (on) {
                            val w = 16.dp.toPx(); val t = 3.dp.toPx()
                            drawRoundRect(win.accent, Offset((size.width - w) / 2, size.height - t - 4.dp.toPx()), Size(w, t), CornerRadius(t / 2))
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 14.dp),
            )
        }
    }
}

// ===================== STATUS BAR =====================

@Composable
private fun ArgusStatusBar(s: Snapshot) {
    val win = LocalWin.current
    val compact = LocalCompact.current
    var speeds by remember { mutableStateOf(false) }
    val paused = Prefs.speed == 3
    // The speed to come back to after a pause
    var before by remember { mutableIntStateOf(if (paused) 1 else Prefs.speed) }
    fun set(speed: Int) {
        if (Prefs.speed != 3) before = Prefs.speed
        Prefs.speed = speed
        Prefs.save()
    }
    Row(
        Modifier.fillMaxWidth().background(win.mica).padding(horizontal = 8.dp).heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "v${BuildConfig.VERSION_NAME}", fontSize = 12.sp, color = win.text, maxLines = 1,
                modifier = Modifier.border(1.dp, win.divider, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
            )
            if (s.threads > 0) StatusItem(tr("Subprocesos"), "%,d".format(s.threads))
            if (s.handles > 0) StatusItem(tr("Identificadores"), "%,d".format(s.handles))
            StatusItem(tr("En caché"), formatKb(s.mem.cachedKb))
            StatusItem(tr("Tiempo activo"), "${s.uptimeSec / 86400}d ${(s.uptimeSec % 86400) / 3600}h")
        }
        Spacer(Modifier.width(8.dp))
        Box {
            Row(
                Modifier.clip(CircleShape).clickable { speeds = true }.heightIn(min = 40.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(if (paused) win.warn else win.accent))
                Spacer(Modifier.width(7.dp))
                val every = when (Prefs.speed) { 0 -> "0.5"; 2 -> "4"; else -> "1" }.let { tr("%s s", it) }
                Text(
                    if (paused) tr("En pausa") else if (compact) every else tr("Se actualiza cada %s", every),
                    fontSize = 12.sp, color = win.text, maxLines = 1,
                )
            }
            WinMenu(
                speeds, { speeds = false },
                listOf(tr("Alta") to 0, tr("Normal") to 1, tr("Baja") to 2, tr("En pausa") to 3).map { (t, v) ->
                    MenuEntry(t, checked = Prefs.speed == v) { set(v) }
                },
            )
        }
        Icon(
            if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, if (paused) tr("Reanudar") else tr("Pausar"), tint = win.sub,
            modifier = Modifier.size(40.dp).clip(CircleShape).clickable { set(if (paused) before else 3) }.padding(12.dp),
        )
        Row(
            Modifier.border(1.dp, win.divider, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Shield, null, tint = win.sub, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
            Text(if (RootShell.basic) tr("Básico") else if (RootShell.viaShizuku) tr("Shizuku") else tr("Root"), fontSize = 12.sp, color = win.text, maxLines = 1)
        }
    }
}

@Composable
private fun StatusItem(label: String, value: String) {
    val win = LocalWin.current
    Row {
        Text(label, fontSize = 12.sp, color = win.sub, maxLines = 1)
        Spacer(Modifier.width(5.dp))
        Text(value, fontSize = 12.sp, color = win.text, maxLines = 1, style = TabularStyle)
    }
}

// ===================== OVERVIEW CARDS =====================

private class Vital(
    val res: Res, val name: String, val color: Color, val values: List<Float>, val max: Float, val scale: String,
    val figure: String, val unit: String, val readings: List<String>,
)

/** "7.1 MB/s" → "7.1" and "MB/s", so the unit is drawn smaller. */
fun splitUnit(v: String): Pair<String, String> {
    val i = v.indexOf(' ')
    return if (i > 0 && v[0].isDigit() || i > 0 && v[0] == '-') v.substring(0, i) to v.substring(i + 1) else v to ""
}

private fun vitals(s: Snapshot, h: History, w: Win): List<Vital> = buildList {
    val on = s.cores.map { it.curMhz }.filter { it > 0 }
    add(
        Vital(
            Res.CPU, "CPU", Res.CPU.color(w), if (s.cpuAvailable) h["cpu"] else emptyList(), 100f, "100%",
            if (s.cpuAvailable) "%.0f".format(s.cpuTotal) else "—", if (s.cpuAvailable) "%" else "",
            listOfNotNull(if (on.isEmpty()) null else avgGhz(s), s.mainTempC?.let { "%.0f °C".format(it) }),
        )
    )
    val total = "%.1f GB".format(s.mem.totalKb / 1048576.0)
    add(
        Vital(
            Res.MEM, tr("Memoria"), Res.MEM.color(w), h["mem"], 100f, total,
            "%.1f".format(s.mem.usedKb / 1048576.0), "/ $total", listOf("%.0f%%".format(s.mem.usedPct)),
        )
    )
    val d = s.disk
    if (d != null) {
        val io = d.readBps + d.writeBps
        val top = niceScale(h["dio"].maxOrNull() ?: 0f, 10_485_760f)
        val (f, u) = if (d.ioAvailable) splitUnit(formatRate(io.toFloat())) else splitUnit(formatBytes(d.totalBytes - d.freeBytes))
        add(
            Vital(
                Res.DISK, tr("Disco"), Res.DISK.color(w), if (d.ioAvailable) h["dio"] else emptyList(), top,
                if (d.ioAvailable) formatRate(top) else formatBytes(d.totalBytes), f, u,
                listOf(if (d.ioAvailable) tr("Activo %d %%", d.activePct.toInt()) else tr("%d %% usado", if (d.totalBytes > 0) ((d.totalBytes - d.freeBytes) * 100 / d.totalBytes).toInt() else 0)),
            )
        )
    }
    val rx = s.wifi.net.rxBps + (s.mobile?.rxBps ?: 0L)
    val tx = s.wifi.net.txBps + (s.mobile?.txBps ?: 0L)
    val netTop = niceScale(h["net"].maxOrNull() ?: 0f, 1_048_576f)
    val (nf, nu) = splitUnit(formatRate((rx + tx).toFloat()))
    val onMobile = s.mobile != null && s.mobile.rxBps + s.mobile.txBps > s.wifi.net.rxBps + s.wifi.net.txBps
    add(
        Vital(
            if (onMobile) Res.MOBILE else Res.WIFI, tr("Red"), Res.WIFI.color(w), h["net"], netTop, formatRate(netTop), nf, nu,
            listOf("↓ ${formatRate(rx.toFloat())}", "↑ ${formatRate(tx.toFloat())}"),
        )
    )
    add(
        Vital(
            Res.GPU, "GPU", Res.GPU.color(w), if (s.gpu.load != null) h["gpu"] else emptyList(), 100f, "100%",
            s.gpu.load?.toString() ?: "—", if (s.gpu.load != null) "%" else "",
            listOfNotNull(s.gpu.tempC?.let { "%.0f °C".format(it) }, s.gpu.freqMhz?.takeIf { it > 0 }?.let { "$it MHz" }),
        )
    )
}

/** The band of cards over the processes: one per resource, with its figure over its last minute. */
@Composable
fun VitalsBand(s: Snapshot, h: History, modifier: Modifier = Modifier, onOpen: (Res) -> Unit) {
    val win = LocalWin.current
    val cards = vitals(s, h, win)
    BoxWithConstraints(modifier.fillMaxWidth().height(ArgusTheme.VITALS_HEIGHT.dp).argusCard()) {
        val wide = maxWidth >= 720.dp
        Row(Modifier.fillMaxSize().then(if (wide) Modifier else Modifier.horizontalScroll(rememberScrollState()))) {
            cards.forEachIndexed { i, c ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(win.divider))
                // The CPU card is 1.3 parts, as in Argus
                VitalCard(c, if (wide) Modifier.weight(if (i == 0) 1.3f else 1f) else Modifier.width(if (i == 0) 200.dp else 172.dp)) { onOpen(c.res) }
            }
        }
    }
}

@Composable
private fun VitalCard(c: Vital, modifier: Modifier, onClick: () -> Unit) {
    val win = LocalWin.current
    Box(modifier.fillMaxHeight().clickable(onClick = onClick)) {
        ArgusGraph(
            c.values, c.max, c.color, Modifier.fillMaxSize().padding(bottom = 8.dp),
            frame = false, grid = false, fade = true, headroom = 21f,
        )
        // Top of the scale: its line and its value
        Box(
            Modifier.fillMaxWidth().padding(top = 20.dp).height(1.dp).background(
                Brush.horizontalGradient(0.42f to c.color.copy(alpha = 0f), 0.75f to c.color.copy(alpha = 0.3f)),
            ),
        )
        Text(c.scale, fontSize = 11.sp, color = win.sub, maxLines = 1, style = TabularStyle, modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 14.dp))
        Column(Modifier.fillMaxSize().padding(start = 16.dp, top = 11.dp, end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(c.color))
                Spacer(Modifier.width(6.dp))
                Text(c.name, fontSize = 12.sp, color = win.sub, maxLines = 1)
            }
            Row {
                Text(c.figure, fontSize = ArgusTheme.FIGURE.sp, lineHeight = 38.sp, fontWeight = FontWeight.Light, color = win.text, maxLines = 1, style = TabularStyle, modifier = Modifier.alignByBaseline())
                if (c.unit.isNotEmpty()) {
                    Spacer(Modifier.width(3.dp))
                    Text(c.unit, fontSize = 14.sp, color = win.sub, maxLines = 1, modifier = Modifier.alignByBaseline())
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                c.readings.forEach { Text(it, fontSize = 12.sp, color = win.sub, maxLines = 1, style = TabularStyle) }
            }
        }
    }
}

// ===================== CONTROLS =====================

/** Joined buttons of which one is on (views, ranges). */
@Composable
fun Segmented(options: List<Pair<String, ImageVector?>>, selected: Int, onSelect: (Int) -> Unit) {
    val win = LocalWin.current
    Row(Modifier.clip(corner(6)).background(win.control).border(1.dp, win.divider, corner(6)).padding(2.dp)) {
        options.forEachIndexed { i, (text, icon) ->
            val on = i == selected
            Box(
                Modifier.heightIn(min = 36.dp).widthIn(min = 38.dp).clip(corner(5)).background(if (!on) Color.Transparent else if (win.argus && !win.dark) win.select else win.hover)
                    .clickable(role = Role.Tab) { onSelect(i) }.semantics { this.selected = on }.padding(horizontal = if (icon == null) 12.dp else 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) Icon(icon, text, tint = if (on) win.text else win.sub, modifier = Modifier.size(18.dp))
                else Text(text, fontSize = 13.sp, color = if (on) win.text else win.sub, maxLines = 1)
            }
        }
    }
}

/** Small mark next to a name: "32 bits", "Suspendido"… */
@Composable
fun Mark(text: String, color: Color? = null) {
    val win = LocalWin.current
    Text(
        text, fontSize = 11.sp, lineHeight = 14.sp, color = color ?: win.sub, maxLines = 1,
        modifier = Modifier.border(1.dp, (color ?: win.border).copy(alpha = if (color != null) 0.7f else 1f), CircleShape).padding(horizontal = 7.dp, vertical = 1.dp),
    )
}

/** Heading of a group of processes: tinted band with the count and the sums of the group. */
@Composable
fun ArgusGroupHeading(
    title: String, count: Int, color: Color, open: Boolean, onToggle: () -> Unit,
    nameW: Dp, cols: List<Col>, totals: List<String>, h: androidx.compose.foundation.ScrollState,
) {
    val win = LocalWin.current
    val table = LocalTable.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 38.dp).background(color.copy(alpha = 0.08f)).clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.width(nameW).padding(start = 6.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Chevron(open, true, onToggle)
            Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(color))
            Spacer(Modifier.width(7.dp))
            Text(title, fontSize = 13.5.sp, color = win.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(6.dp))
            Text("$count", fontSize = 12.sp, lineHeight = 16.sp, color = color, modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.18f)).padding(horizontal = 7.dp, vertical = 2.dp))
        }
        Row(Modifier.horizontalScroll(h)) {
            cols.forEachIndexed { i, c ->
                if (TableLayouts.isHidden(table, c.id)) return@forEachIndexed
                Box(Modifier.width(TableLayouts.width(table, c)).padding(horizontal = 8.dp), contentAlignment = if (c.end) Alignment.CenterEnd else Alignment.CenterStart) {
                    Text(totals.getOrElse(i) { "" }, fontSize = 12.5.sp, color = win.faint, maxLines = 1, style = TabularStyle)
                }
            }
        }
    }
}
