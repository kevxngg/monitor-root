package com.kevxngg.monitorroot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ===================== MODIFIERS =====================

fun Modifier.bottomLine(color: Color) = drawBehind {
    drawLine(color, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1f)
}

// ===================== CHART =====================

/** Chart with grid and fill; the newest value is on the right. */
@Composable
fun TaskGraph(
    values: List<Float>,
    max: Float,
    color: Color,
    modifier: Modifier,
    second: List<Float>? = null,
    grid: Boolean = true,
    live: Boolean = true,
) {
    val win = LocalWin.current
    if (win.argus) {
        ArgusGraph(values, max, color, modifier, second = second, grid = grid, live = live)
        return
    }
    val fillAlpha = if (win.dark) 0.35f else 0.18f
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val step = w / (HISTORY - 1)
        val top = if (max <= 0f) 1f else max
        if (grid) {
            val g = color.copy(alpha = if (win.dark) 0.22f else 0.14f)
            for (i in 1 until 10) {
                val y = h * i / 10f
                drawLine(g, Offset(0f, y), Offset(w, y), 1f)
            }
            for (i in 1 until 20) {
                val x = w * i / 20f
                drawLine(g, Offset(x, 0f), Offset(x, h), 1f)
            }
        }
        fun pathFor(all: List<Float>, asFill: Boolean): Path? {
            if (all.size < 2) return null
            val v = all.takeLast(HISTORY)
            val p = Path()
            v.forEachIndexed { i, value ->
                val x = w - (v.size - 1 - i) * step
                val y = h * (1f - (value / top).coerceIn(0f, 1f))
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            if (asFill) {
                p.lineTo(w, h)
                p.lineTo(w - (v.size - 1) * step, h)
                p.close()
            }
            return p
        }
        pathFor(values, true)?.let { drawPath(it, color.copy(alpha = fillAlpha)) }
        pathFor(values, false)?.let { drawPath(it, color, style = Stroke(width = 1.2.dp.toPx())) }
        if (second != null) {
            pathFor(second, false)?.let {
                drawPath(
                    it, color,
                    style = Stroke(width = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 6f))),
                )
            }
        }
        drawRect(color.copy(alpha = 0.9f), style = Stroke(width = 1.dp.toPx()))
    }
}

// ===================== COMMAND BAR =====================

@Composable
fun PageHeader(title: String, actions: @Composable RowScope.() -> Unit) {
    val win = LocalWin.current
    // Argus names the page in the tabs: only its buttons are left, and they go in the bar
    val bar = LocalPageBar.current
    if (bar != null) {
        SideEffect { bar.actions = actions }
        DisposableEffect(Unit) { onDispose { bar.actions = null } }
        return
    }
    // Phone on its side: a slimmer header, so the list below gets more rows
    val short = LocalShortHeight.current
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = if (short) 2.dp else 10.dp, bottom = if (short) 2.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val compact = LocalCompact.current
        Text(
            title, fontSize = if (short) 15.sp else if (compact && title.length > 16) 16.sp else 18.sp, fontWeight = FontWeight.SemiBold,
            color = win.text, lineHeight = 20.sp,
            maxLines = if (compact && !short) 2 else 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        actions()
    }
}

@Composable
fun CmdButton(icon: ImageVector, text: String, enabled: Boolean = true, disabledHint: String? = null, onClick: () -> Unit) {
    val win = LocalWin.current
    val compact = LocalCompact.current
    val tint = if (enabled) win.text else win.sub.copy(alpha = 0.5f)
    Row(
        Modifier
            .clip(corner(4))
            .then(if (win.argus) Modifier.background(win.control).border(1.dp, win.divider, corner(4)) else Modifier)
            // A disabled button with a reason says why when tapped
            .clickable(enabled = enabled || disabledHint != null) {
                if (enabled) onClick() else disabledHint?.let { Feedback.show(it, ok = false) }
            }
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = text, tint = tint, modifier = Modifier.size(18.dp))
        if (!compact) {
            Spacer(Modifier.width(6.dp))
            Text(text, fontSize = 13.sp, color = tint)
        }
    }
}

class MenuEntry(
    val text: String,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val checked: Boolean? = null,
    val onClick: () -> Unit,
)

@Composable
fun WinMenu(expanded: Boolean, onDismiss: () -> Unit, entries: List<MenuEntry>, header: String? = null) {
    val win = LocalWin.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        // A non-actionable title for menus whose row may move away while open
        header?.let {
            DropdownMenuItem(
                text = {
                    Text(
                        it, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = win.text,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                },
                enabled = false,
                onClick = {},
            )
            HorizontalDivider(color = win.divider)
        }
        entries.forEach { e ->
            val chk = e.checked
            val ic = e.icon
            val lead: (@Composable () -> Unit)? = when {
                chk != null -> {
                    {
                        if (chk) Icon(Ico.Check, null, tint = win.accent, modifier = Modifier.size(18.dp))
                        else Spacer(Modifier.size(18.dp))
                    }
                }
                ic != null -> {
                    { Icon(ic, null, tint = if (e.enabled) win.text else win.sub, modifier = Modifier.size(18.dp)) }
                }
                else -> null
            }
            DropdownMenuItem(
                text = { Text(e.text, fontSize = 13.sp, color = if (e.enabled) win.text else win.sub) },
                leadingIcon = lead,
                enabled = e.enabled,
                onClick = {
                    onDismiss()
                    e.onClick()
                },
            )
        }
    }
}

@Composable
fun CmdMore(entries: List<MenuEntry>) {
    val win = LocalWin.current
    var open by remember { mutableStateOf(false) }
    val table = LocalTable.current
    val withColumns = if (table.isNotEmpty() && TableLayouts.known.containsKey(table)) {
        entries + MenuEntry(tr("Columnas…"), Ico.ViewColumn) { TableLayouts.chooser = table }
    } else entries
    Box {
        Box(Modifier.clip(corner(4)).then(if (win.argus) Modifier.background(win.control).border(1.dp, win.divider, corner(4)) else Modifier).clickable { open = true }.padding(11.dp)) {
            Icon(Ico.MoreHoriz, tr("Más"), tint = win.text, modifier = Modifier.size(18.dp))
        }
        WinMenu(open, { open = false }, withColumns)
    }
}

// ===================== TABLE =====================

class Col(val id: String, val title: String, val width: Dp, val top: String? = null, val end: Boolean = true)

class Cell(
    val text: String,
    val heat: Float? = null,
    val icon: ImageVector? = null,
    val iconTint: Color? = null,
    /** Argus style: strength of the amber shading, and quiet text for idle values. */
    val amber: Float = 0f,
    val dim: Boolean = false,
)

/** Width of the Name column: fills the screen if there is spare space. Hidden columns don't count. */
@Composable
fun nameWidth(total: Dp, cols: List<Col>, min: Dp = 170.dp): Dp {
    val table = LocalTable.current
    val rest = cols.fold(0.dp) { acc, c -> if (TableLayouts.isHidden(table, c.id)) acc else acc + TableLayouts.width(table, c) }
    val w = total - rest
    return if (w < min) min else w
}

@Composable
fun TableHeader(
    nameTitle: String,
    nameW: Dp,
    cols: List<Col>,
    h: ScrollState,
    sortId: String,
    asc: Boolean,
    /** Figure over the Name title (number of rows). */
    nameTop: String? = null,
    /** null: the columns cannot be sorted (headers are not clickable). */
    onSort: ((String) -> Unit)?,
) {
    val win = LocalWin.current
    val table = LocalTable.current
    // Lets the "Columnas…" menu and dialog know this table's columns
    if (table.isNotEmpty()) {
        SideEffect {
            val now = TableLayouts.known[table]
            if (now == null || now.map { it.id to it.title } != cols.map { it.id to it.title }) TableLayouts.known[table] = cols
        }
        DisposableEffect(table) { onDispose { TableLayouts.known.remove(table) } }
    }
    val openColumns: (() -> Unit)? = if (table.isEmpty()) null else ({ TableLayouts.chooser = table })
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min)
            .then(if (win.mac) Modifier.background(win.mica) else if (win.argus) Modifier.background(win.control) else Modifier)
            .bottomLine(win.border),
    ) {
        HeaderCell(nameTitle, nameTop, sortId == "name", asc, nameW, false, onSort?.let { { it("name") } }, openColumns)
        Row(Modifier.horizontalScroll(h)) {
            cols.forEach { c ->
                if (TableLayouts.isHidden(table, c.id)) return@forEach
                val w = TableLayouts.width(table, c)
                Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 6.dp).background(win.divider))
                Box(Modifier.width(w - 1.dp).fillMaxHeight().then(if (c.id == "net") Modifier.tourTarget("col:net") else Modifier)) {
                    HeaderCell(c.title, c.top, sortId == c.id, asc, w - 1.dp, c.end, onSort?.let { { it(c.id) } }, openColumns)
                    if (table.isNotEmpty()) ResizeHandle(table, c, Modifier.align(Alignment.CenterEnd))
                }
            }
        }
    }
    if (table.isNotEmpty() && TableLayouts.chooser == table) ColumnsDialog(table, nameTitle) { TableLayouts.chooser = null }
}

/** Edge of a column title: dragging it sideways changes the column's width. */
@Composable
private fun ResizeHandle(table: String, c: Col, modifier: Modifier) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val id = c.id
    val default = c.width
    Box(
        modifier.width(14.dp).fillMaxHeight().pointerInput(table, id, default) {
            detectHorizontalDragGestures(onDragEnd = { TableLayouts.save() }, onDragCancel = { TableLayouts.save() }) { change, dx ->
                change.consume()
                val col = Col(id, "", default)
                val now = TableLayouts.width(table, col).value
                TableLayouts.resize(table, col, now + (if (rtl) -dx else dx) / density.density)
            }
        },
    )
}

@Composable
private fun ColumnsDialog(table: String, nameTitle: String, onDismiss: () -> Unit) {
    val win = LocalWin.current
    val cols = TableLayouts.known[table] ?: return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Columnas"), fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    tr("Elige qué columnas ver. Para cambiar el ancho de una columna, arrastra el borde derecho de su título."),
                    fontSize = 13.sp, color = win.sub, modifier = Modifier.padding(bottom = 6.dp),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = true, onCheckedChange = null, enabled = false, modifier = Modifier.padding(12.dp))
                    Text(nameTitle, fontSize = 14.sp, color = win.sub)
                }
                cols.forEach { c ->
                    val shown = !TableLayouts.isHidden(table, c.id)
                    Row(
                        Modifier.fillMaxWidth().clickable { TableLayouts.setHidden(table, c.id, shown) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = shown, onCheckedChange = { TableLayouts.setHidden(table, c.id, !it) })
                        Text(c.title, fontSize = 14.sp, color = win.text)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Aceptar")) } },
        dismissButton = {
            TextButton(enabled = TableLayouts.isCustom(table), onClick = { TableLayouts.reset(table) }) { Text(tr("Restablecer")) }
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeaderCell(title: String, top: String?, active: Boolean, asc: Boolean, width: Dp, end: Boolean, onClick: (() -> Unit)?, onLongClick: (() -> Unit)?) {
    val win = LocalWin.current
    val align = if (end) Alignment.End else Alignment.Start
    Column(
        Modifier.width(width).fillMaxHeight()
            .then(
                if (onClick != null || onLongClick != null) Modifier.combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick)
                else Modifier
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = align,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Box(Modifier.fillMaxWidth().height(12.dp), contentAlignment = Alignment.Center) {
            if (active) {
                Icon(
                    if (asc) Ico.KeyboardArrowUp else Ico.KeyboardArrowDown,
                    null, tint = win.sub, modifier = Modifier.size(14.dp),
                )
            }
        }
        if (top != null) Text(top, fontSize = 15.sp, color = win.text, maxLines = 1)
        // Long titles ("Receptores de inicio", large text) wrap to a second line instead of being cut off
        Text(title, fontSize = 12.sp, lineHeight = 14.sp, color = win.sub, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = if (end) TextAlign.End else TextAlign.Start)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TableRow(
    nameW: Dp,
    cols: List<Col>,
    cells: List<Cell>,
    h: ScrollState,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    menu: @Composable () -> Unit = {},
    /** Where the row is on screen, for anchoring a menu where it was long-pressed. */
    onPositioned: (IntOffset) -> Unit = {},
    height: Dp = 34.dp,
    row: Int = 0,                    // row position, for the gray/white zebra striping of the Mac style
    /** Process highlighting colour for the whole row (see [ProcColors]). */
    tint: Color? = null,
    name: @Composable RowScope.() -> Unit,
) {
    val win = LocalWin.current
    val table = LocalTable.current
    val rowBg = when {
        selected -> win.select
        tint != null -> tint
        win.mac && row % 2 == 1 -> win.card
        else -> Color.Transparent
    }
    val textColor = if (selected && win.mac) Color.White else win.text
    CompositionLocalProvider(LocalRowText provides textColor) { Box(Modifier.fillMaxWidth().onGloballyPositioned { onPositioned(it.positionInRoot().round()) }) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .heightIn(min = if (win.argus) maxOf(height, 37.dp) else height)
                .background(rowBg)
                .then(if (win.argus) Modifier.bottomLine(win.divider) else Modifier)
                .then(if (win.argus && selected) Modifier.drawBehind { drawRect(win.accent, size = size.copy(width = 3.dp.toPx())) } else Modifier)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.width(nameW).fillMaxHeight().padding(start = 8.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = name,
            )
            Row(Modifier.fillMaxHeight().horizontalScroll(h)) {
                cols.forEachIndexed { i, c ->
                    if (TableLayouts.isHidden(table, c.id)) return@forEachIndexed
                    val cell = cells.getOrNull(i) ?: Cell("")
                    val bg = if (win.argus) (if (cell.amber > 0f) ArgusTheme.heat(win.dark, cell.amber) else Color.Transparent)
                    else if (!selected && !win.mac && cell.heat != null) win.heat(cell.heat) else Color.Transparent
                    Row(
                        Modifier.width(TableLayouts.width(table, c)).fillMaxHeight().padding(start = 1.dp).background(bg).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (c.end) Arrangement.End else Arrangement.Start,
                    ) {
                        if (cell.icon != null) {
                            Icon(cell.icon, null, tint = if (selected && win.mac) Color.White else (cell.iconTint ?: win.sub), modifier = Modifier.size(16.dp))
                            if (cell.text.isNotEmpty()) Spacer(Modifier.width(4.dp))
                        }
                        Text(cell.text, fontSize = 12.5.sp, color = if (win.argus && cell.dim) win.faint else textColor, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TabularStyle)
                    }
                }
            }
        }
        menu()
    } }
}

@Composable
fun GroupTitle(text: String) {
    val win = LocalWin.current
    Text(
        text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = win.text,
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 14.dp, bottom = 6.dp),
    )
}

@Composable
fun AppIcon(icon: ImageBitmap?, name: String, size: Dp = 18.dp) {
    if (icon != null) {
        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(size))
    } else {
        val win = LocalWin.current
        Box(
            Modifier.size(size).clip(corner(3)).background(if (win.dark) Color(0xFF4A5A6A) else Color(0xFF8AA4BC)),
            contentAlignment = Alignment.Center,
        ) {
            Text((name.firstOrNull { it.isLetterOrDigit() } ?: '?').uppercase(), fontSize = 10.sp, lineHeight = 12.sp, color = Color.White)
        }
    }
}

/** Text colour of the table row being drawn (white on the selected macOS row), for the name column. */
val LocalRowText = compositionLocalOf<Color?> { null }

@Composable
fun Chevron(expanded: Boolean, visible: Boolean, onClick: () -> Unit) {
    val win = LocalWin.current
    val rowText = LocalRowText.current
    Box(
        Modifier.size(22.dp).clip(corner(3)).then(if (visible) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (visible) {
            Icon(
                if (expanded) Ico.KeyboardArrowDown else Ico.KeyboardArrowRight,
                null, tint = if (rowText == Color.White) Color.White else win.sub, modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
fun EmptyText(text: String) {
    val win = LocalWin.current
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = win.sub, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

/** A search that found nothing. */
@Composable
fun NoMatchText(query: String) = EmptyText(tr("Nada coincide con “%s”.", query))

// ===================== DIALOGS =====================

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 18.sp) },
        text = { Text(text, fontSize = 14.sp) },
        confirmButton = { TextButton(onClick = { onDismiss(); onConfirm() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}

@Composable
fun PropertiesDialog(p: ProcInfo, uptimeSec: Long, onDismiss: () -> Unit) {
    val win = LocalWin.current
    var info by remember(p.pid) { mutableStateOf<List<Pair<String, String>>?>(null) }
    LaunchedEffect(p.pid) { info = withContext(Dispatchers.IO) { Actions.properties(p.pid) } }
    val started = (uptimeSec - p.startTicks / 100).coerceAtLeast(0)
    val base = listOf(
        tr("Nombre") to p.name,
        "PID" to p.pid.toString(),
        tr("Proceso padre (PPID)") to p.ppid.toString(),
        tr("Usuario") to p.user,
        tr("Estado") to stateText(p.state),
        tr("Prioridad") to "${priorityText(p.nice)} (nice ${p.nice})",
        tr("Subprocesos") to p.threads.toString(),
        tr("Memoria") to formatKb(p.rssKb),
        tr("Tiempo de CPU") to formatDuration(p.cpuTicks / 100),
        tr("En ejecución desde hace") to formatUptime(started),
    ) + listOfNotNull(p.pkg?.let { tr("Paquete") to it })
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Propiedades"), fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (base + (info ?: emptyList()).map { (k, v) -> tr(k) to v }).forEach { (k, v) ->
                    Column {
                        Text(k, fontSize = 11.sp, color = win.sub)
                        Text(v.ifBlank { "—" }, fontSize = 13.sp, color = win.text)
                    }
                }
                if (info == null) Text(tr("Cargando…"), fontSize = 12.sp, color = win.sub)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cerrar")) } },
    )
}

@Composable
fun PriorityDialog(current: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val win = LocalWin.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Establecer prioridad"), fontSize = 18.sp) },
        text = {
            Column {
                PRIORITIES.forEach { (label, value) ->
                    Row(
                        Modifier.fillMaxWidth().clip(corner(4)).clickable { onDismiss(); onPick(value) }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = priorityText(current) == tr(label), onClick = { onDismiss(); onPick(value) })
                        Text(tr(label), fontSize = 14.sp, color = win.text)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}

@Composable
fun AffinityDialog(pid: Int, cores: Int, onDismiss: () -> Unit) {
    val win = LocalWin.current
    var mask by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(pid) { mask = withContext(Dispatchers.IO) { Actions.getAffinity(pid) } ?: ((1L shl cores) - 1) }
    val m = mask
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Afinidad del procesador"), fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(tr("¿Qué núcleos pueden ejecutar este proceso?"), fontSize = 13.sp, color = win.sub)
                if (m != null) {
                    val all = (1L shl cores) - 1
                    Row(Modifier.fillMaxWidth().clickable { mask = if ((m and all) == all) 1L else all }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = (m and all) == all, onCheckedChange = { mask = if (it) all else 1L })
                        Text(tr("<Todos los procesadores>"), fontSize = 14.sp, color = win.text)
                    }
                    for (i in 0 until cores) {
                        val bit = 1L shl i
                        Row(Modifier.fillMaxWidth().clickable { mask = m xor bit }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = (m and bit) != 0L, onCheckedChange = { mask = if (it) m or bit else m and bit.inv() })
                            Text("CPU $i", fontSize = 14.sp, color = win.text)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = m != null && m != 0L,
                onClick = {
                    val v = m ?: return@TextButton
                    onDismiss()
                    Thread { Actions.setAffinity(pid, v) }.start()
                },
            ) { Text(tr("Aceptar")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}

/**
 * Repeats [block] every [intervalMs] only while the app is on screen.
 * It stops when the app is minimized and resumes on its own on return: no background battery use.
 */
@Composable
fun RepeatWhileVisible(intervalMs: Long, key: Any? = Unit, block: suspend () -> Unit) {
    val owner = androidx.compose.ui.platform.LocalContext.current as? androidx.lifecycle.LifecycleOwner
    LaunchedEffect(owner, key) {
        val loop: suspend () -> Unit = {
            while (true) {
                block()
                kotlinx.coroutines.delay(intervalMs)
            }
        }
        if (owner != null) owner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) { loop() } else loop()
    }
}

/** Why the selected task cannot be ended with the current access. */
fun endHint(): String =
    if (RootShell.basic) tr("Para finalizar tareas, conecta Monitor con root o con Shizuku en Configuración.")
    else tr("Con Shizuku solo se pueden finalizar apps. Los procesos del sistema necesitan root.")

/**
 * Basic access: says what is missing on the pages that depend on seeing the whole system,
 * instead of leaving them half empty without a reason.
 */
@Composable
fun BasicNotice(page: Page) {
    if (!RootShell.basic) return
    val text = when (page) {
        Page.PROCESSES, Page.DETAILS, Page.USERS ->
            tr("Modo básico: Android solo deja ver los procesos de Monitor. Conecta con root o con Shizuku para verlos todos.")
        Page.PERFORMANCE ->
            tr("Modo básico: Android oculta el uso de la CPU, los sensores y la actividad del disco. La memoria, la red y la batería son reales.")
        Page.STARTUP, Page.SERVICES, Page.BATTERY, Page.NETWORK, Page.HISTORY, Page.GAMES ->
            tr("Modo básico: esta página necesita root o Shizuku para funcionar completa.")
        else -> return
    }
    val win = LocalWin.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(corner(8))
            .background(win.card).border(1.dp, win.border, corner(8)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ico.Info, null, tint = win.accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 12.sp, lineHeight = 16.sp, color = win.sub, modifier = Modifier.weight(1f))
    }
}

/**
 * Notice for functions that change the system: with Shizuku, Monitor can read
 * everything but cannot write to root-owned files (governors, frequencies, priorities).
 */
@Composable
fun RootOnlyCard(title: String) {
    val win = LocalWin.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(corner(8))
            .background(win.card)
            .border(1.dp, win.border, corner(8))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ico.Lock, null, tint = win.warn, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = win.text)
            Spacer(Modifier.height(2.dp))
            Text(tr("Solo con root"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = win.warn)
            Spacer(Modifier.height(4.dp))
            Text(
                if (RootShell.basic) tr("Esta función cambia el sistema. Conecta con root en Configuración para usarla.")
                else tr("Con Shizuku Monitor puede leer el sistema, pero esta función necesita cambiarlo. Conecta con root en Configuración para usarla."),
                fontSize = 12.sp, color = win.sub,
            )
        }
    }
}
