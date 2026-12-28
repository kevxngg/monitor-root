package com.kevxngg.monitorroot

import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * macOS Activity Monitor-style interface: title bar with
 * the tabs, the page content, and a totals bar at the bottom.
 * Uses the same pages as the Windows style.
 */
@Composable
fun MacShell(
    snap: Snapshot?,
    hist: History,
    query: String,
    onQuery: (String) -> Unit,
    page: Page,
    onPage: (Page) -> Unit,
    chrome: ChromeCollapse,
    short: Boolean,
    content: @Composable () -> Unit,
) {
    val win = LocalWin.current
    // Phone on its side: title bar and totals bar fold away while scrolling
    CollapsingChrome(
        chrome, collapsible = short, resetKey = page,
        top = { MacTitleBar(query, onQuery, page, onPage, short) },
        bottom = { if (snap != null) MacBottomPanel(snap, hist, page, short) },
    ) {
        Box(Modifier.fillMaxSize().background(win.content)) {
            content()
        }
    }
}

/** Top bar: title, tabs and search box. */
@Composable
private fun MacTitleBar(query: String, onQuery: (String) -> Unit, page: Page, onPage: (Page) -> Unit, short: Boolean) {
    val win = LocalWin.current
    val compact = LocalCompact.current
    if (short) {
        // Phone on its side: title, tabs and search share one row, so the content keeps the height
        Row(
            Modifier.fillMaxWidth().background(win.mica).padding(start = 14.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!compact) {
                Text(tr("Monitor de Actividad"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = win.text, maxLines = 1)
                Spacer(Modifier.width(8.dp))
            }
            Box(Modifier.weight(1f)) { MacTabs(page, onPage) }
            Spacer(Modifier.width(8.dp))
            MacSearch(query, onQuery, Modifier.width(if (compact) 130.dp else 200.dp))
        }
        return
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(win.mica)
            .border(width = 0.dp, color = Color.Transparent),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(tr("Monitor de Actividad"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = win.text)
                Text(tr(page.title), fontSize = 11.sp, color = win.sub)
            }
            MacSearch(query, onQuery, Modifier.width(if (compact) 150.dp else 240.dp))
        }
        MacTabs(page, onPage)
    }
}

/** Page tabs as one segmented control, horizontally scrollable if they don't fit. */
@Composable
private fun MacTabs(page: Page, onPage: (Page) -> Unit) {
    val win = LocalWin.current
    val shape = RoundedCornerShape(8.dp)
    val scroll = rememberScrollState()
    val place = remember { TabPlace() }
    KeepTabInView(page, scroll, place)
    Row(Modifier.fillMaxWidth().tourTarget("mac:tabs").horizontalScroll(scroll).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(Modifier.clip(shape).background(win.hover.copy(alpha = 0.6f)).padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
            Page.entries.forEachIndexed { i, p ->
                val selected = p == page
                // Thin line between two tabs that are not the current one
                if (i > 0) Box(
                    Modifier.width(1.dp).height(16.dp)
                        .background(if (selected || Page.entries[i - 1] == page) Color.Transparent else win.border),
                )
                Text(
                    tr(p.title), fontSize = 13.sp, color = win.text, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal, maxLines = 1,
                    modifier = Modifier
                        .then(if (selected) place.modifier else Modifier)
                        .tourTarget("nav:${p.name}")
                        .then(if (selected) Modifier.shadow(1.5.dp, RoundedCornerShape(6.dp)) else Modifier)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (!selected) Color.Transparent else if (win.dark) Color(0xFF636366) else Color.White)
                        .clickable { onPage(p) }
                        .semantics { this.selected = selected }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun MacSearch(query: String, onQuery: (String) -> Unit, modifier: Modifier) {
    val win = LocalWin.current
    Row(
        modifier
            .heightIn(min = 30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(win.content)
            .border(1.dp, win.border, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = win.sub, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(tr("Buscar"), fontSize = 13.sp, color = win.sub, maxLines = 1)
            BasicTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                textStyle = TextStyle(fontSize = 13.sp, color = win.text),
                cursorBrush = SolidColor(win.accent), modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Outlined.Close, tr("Borrar"), tint = win.sub,
                modifier = Modifier.size(31.dp).clip(RoundedCornerShape(16.dp)).clickable { onQuery("") }.padding(8.dp),
            )
        }
    }
}

/**
 * Panel under the table, as in Activity Monitor: figures on the left, the chart of the page's
 * subject in the middle and the counts on the right. On a phone the chart goes first and the
 * figures scroll sideways. Pages without a subject keep a single line of totals.
 */
@Composable
private fun MacBottomPanel(s: Snapshot, h: History, page: Page, short: Boolean) {
    val win = LocalWin.current
    val compact = LocalCompact.current
    val cpuText = if (s.cpuAvailable) "%.0f%%".format(s.cpuTotal) else "—"
    if (short || page !in setOf(Page.PROCESSES, Page.DETAILS, Page.USERS, Page.SERVICES, Page.NETWORK)) {
        Row(
            Modifier.fillMaxWidth().background(win.mica).topLine(win.border).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            listOf("CPU" to cpuText, tr("Memoria") to "${s.mem.usedPct.toInt()}%", tr("Procesos") to "${s.processes.size}", tr("Subprocesos") to "${s.threads}").forEach { (k, v) ->
                Row {
                    Text("$k: ", fontSize = 12.sp, color = win.sub, maxLines = 1)
                    Text(v, fontSize = 12.sp, color = win.text, fontWeight = FontWeight.Medium, maxLines = 1, style = TabularStyle)
                }
            }
        }
        return
    }
    val net = page == Page.NETWORK
    val rx = s.wifi.net.rxBps + (s.mobile?.rxBps ?: 0L)
    val tx = s.wifi.net.txBps + (s.mobile?.txBps ?: 0L)
    val red = if (win.dark) Color(0xFFFF6961) else Color(0xFFD93025)
    val blue = if (win.dark) Color(0xFF64A8FF) else Color(0xFF0A66FF)
    val user = (s.cpuTotal - s.cpuKernel).coerceAtLeast(0f)
    fun pct(v: Float) = if (s.cpuAvailable) "%.1f %%".format(v) else "—"
    val left = if (net) listOf(Triple(tr("Recibir"), formatRate(rx.toFloat()), blue), Triple(tr("Enviar"), formatRate(tx.toFloat()), red))
    else listOf(Triple(tr("Sistema"), pct(s.cpuKernel), red), Triple(tr("Usuario"), pct(user), blue), Triple(tr("Inactivo"), pct(100f - s.cpuTotal), win.text))
    val right = if (net) listOf(tr("Datos recibidos") to formatBytes(s.wifi.net.rxTotal + (s.mobile?.rxTotal ?: 0L)), tr("Datos enviados") to formatBytes(s.wifi.net.txTotal + (s.mobile?.txTotal ?: 0L)))
    else listOf(tr("Subprocesos") to "%,d".format(s.threads), tr("Procesos") to "${s.processes.size}", tr("Memoria") to "${s.mem.usedPct.toInt()} %")

    @Composable
    fun Figures(items: List<Triple<String, String, Color>>, modifier: Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        items.forEach { (k, v, c) ->
            Row {
                Text("$k:", fontSize = 12.sp, color = win.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(v, fontSize = 12.sp, color = c, fontWeight = FontWeight.Medium, maxLines = 1, style = TabularStyle)
            }
        }
    }

    @Composable
    fun Chart(modifier: Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (net) tr("Red").uppercase() else tr("Carga de CPU").uppercase(), fontSize = 10.sp, color = win.sub, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        // Whole load in blue with the system's part in red over it
        Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(4.dp)).background(win.content).border(1.dp, win.border, RoundedCornerShape(4.dp))) {
            val top = if (net) niceScale(h["net"].maxOrNull() ?: 0f, 1_048_576f) else 100f
            ArgusGraph(if (net) h["net"] else h["cpu"], top, blue, Modifier.fillMaxSize(), frame = false, grid = false)
            if (!net) ArgusGraph(h["cpuk"], top, red, Modifier.fillMaxSize(), frame = false, grid = false)
        }
    }
    val counts = right.map { (k, v) -> Triple(k, v, win.text) }
    Row(
        Modifier.fillMaxWidth().tourTarget("mac:panel").background(win.mica).topLine(win.border).padding(horizontal = if (compact) 12.dp else 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 28.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Figures(left, Modifier.weight(1f))
        Chart(Modifier.weight(if (compact) 0.8f else 1.2f))
        Figures(counts, Modifier.weight(1f))
    }
}

private fun Modifier.topLine(color: Color) = drawBehind { drawLine(color, Offset(0f, 0.5f), Offset(size.width, 0.5f), 1f) }

/** Dialogs (new task and refresh) for the macOS style. */
@Composable
fun MacDialogs(runOpen: Boolean, onRunClose: () -> Unit, latest: UpdateInfo?, required: UpdateInfo?, onUpdateClose: () -> Unit) {
    if (runOpen) RunTaskDialog(onRunClose)
    if (required != null) UpdateDialog(required, required = true) {}
    else latest?.let { UpdateDialog(it, onDismiss = onUpdateClose) }
}
