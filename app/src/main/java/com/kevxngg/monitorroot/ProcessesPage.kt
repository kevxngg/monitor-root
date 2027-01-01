package com.kevxngg.monitorroot

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Row of the Processes tab: an app (with all its processes) or a single process. */
class TaskRow(
    val key: String,
    val name: String,
    val icon: ImageBitmap?,
    val pkg: String?,
    val procs: List<ProcInfo>,
    val launchable: Boolean,
) {
    val cpu = procs.sumOf { it.cpu.toDouble() }.toFloat()
    val rssKb = procs.sumOf { it.rssKb }
    val diskBps = procs.sumOf { it.diskBps }
    val suspended = procs.isNotEmpty() && procs.all { it.state == 'T' || it.state == 't' }
    val critical get() = pkg == null || !launchable
}

fun visibleProcs(s: Snapshot) = s.processes.filter { it.rssKb > 0 || it.cpu >= 0.1f }

fun matches(q: String, vararg fields: String?) =
    q.isBlank() || fields.any { it != null && it.contains(q.trim(), ignoreCase = true) }

fun appRows(procs: List<ProcInfo>): Pair<List<TaskRow>, List<TaskRow>> {
    val apps = ArrayList<TaskRow>()
    val bg = ArrayList<TaskRow>()
    procs.filter { it.pkg != null }.groupBy { it.pkg!! }.forEach { (pkg, list) ->
        val first = list.first()
        val row = TaskRow(
            key = "app:$pkg",
            name = if (Prefs.showPackageNames) pkg else first.label ?: pkg,
            icon = first.icon,
            pkg = pkg,
            procs = list,
            launchable = first.launchable,
        )
        if (first.launchable) apps.add(row) else bg.add(row)
    }
    return apps to bg
}

fun nativeRows(procs: List<ProcInfo>) = procs.filter { it.pkg == null }
    .map { TaskRow("pid:${it.pid}", it.name, null, null, listOf(it), false) }

fun childRow(p: ProcInfo) = TaskRow("child:${p.pid}", p.name, null, null, listOf(p), false)

/** Equal values keep a fixed order: by name, then by key (which holds the PID or package). */
private val TASK_TIE = compareBy<TaskRow>({ it.name.lowercase() }, { it.key })

fun sortRows(rows: List<TaskRow>, id: String, asc: Boolean): List<TaskRow> = LiveSort.sort(rows, asc, TASK_TIE) { r ->
    when (id) {
        "state" -> if (r.suspended) 1 else 0
        "cpu" -> LiveSort.cpu(r.cpu)
        "mem" -> r.rssKb
        "disk" -> LiveSort.disk(r.diskBps)
        "net" -> AppNet.of(r) ?: -1L
        "pid" -> r.procs.firstOrNull()?.pid ?: 0
        else -> r.name.lowercase()
    }
}

/** Ways to see the processes, in the order of [Prefs.procView]. */
val PROC_VIEWS = listOf(
    "Apps" to Ico.GridView, "Árbol" to Ico.AccountTree,
    "Lista" to Ico.FormatListBulleted, "Distribución" to Ico.Dashboard,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProcessesPage(
    s: Snapshot,
    hist: History,
    query: String,
    onRun: () -> Unit,
    onGoDetails: (Int) -> Unit,
    onOpenRes: (Res) -> Unit,
) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val compact = LocalCompact.current
    val scope = rememberCoroutineScope()
    var sortId by remember { mutableStateOf("cpu") }
    var asc by remember { mutableStateOf(false) }
    var selKey by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(setOf<String>()) }
    var menuKey by remember { mutableStateOf<String?>(null) }
    // Where the open menu sits: captured when the row is long-pressed and never
    // moved after that. The list keeps live-sorting under it; the menu itself
    // stays put so it can be tapped, instead of jumping with its row.
    var menuAnchor by remember { mutableStateOf(IntOffset.Zero) }
    var pageOrigin by remember { mutableStateOf(IntOffset.Zero) }
    var confirm by remember { mutableStateOf<TaskRow?>(null) }
    var props by remember { mutableStateOf<ProcInfo?>(null) }
    // Tree branches closed and groups folded by the user
    var closed by remember { mutableStateOf(setOf<Int>()) }
    var folded by remember { mutableStateOf(setOf<Int>()) }
    var endTree by remember { mutableStateOf<TaskRow?>(null) }
    var rule by remember { mutableStateOf<TaskRow?>(null) }
    var files by remember { mutableStateOf<TaskRow?>(null) }
    var phone by remember { mutableStateOf(false) }
    val view = Prefs.procView.coerceIn(0, PROC_VIEWS.size - 1)
    val h = rememberScrollState()
    RepeatWhileVisible(3000L) { kotlinx.coroutines.withContext(Dispatchers.IO) { AppNet.read() } }

    val groups: List<Pair<String, List<TaskRow>>> = remember(s, query, sortId, asc, Prefs.groupByType, Prefs.showPackageNames, view, if (sortId == "net") AppNet.rates else null) {
        val vis = visibleProcs(s).filter { matches(query, it.name, it.label, it.pkg, it.pid.toString()) }
        if (view == 2) return@remember listOf("" to sortRows(vis.map(::childRow), sortId, asc))
        val (apps, bg) = appRows(vis)
        val native = nativeRows(vis)
        if (Prefs.groupByType) {
            listOf(
                tr("Aplicaciones") to sortRows(apps, sortId, asc),
                tr("Procesos en segundo plano") to sortRows(bg, sortId, asc),
                tr("Procesos de Android") to sortRows(native, sortId, asc),
            )
        } else {
            listOf("" to sortRows(apps + bg + native, sortId, asc))
        }
    }
    val all = groups.flatMap { it.second }
    val tree: List<ProcTree.Node> = remember(s, query, sortId, asc, view, closed) {
        if (view != 1) emptyList()
        else {
            val vis = visibleProcs(s)
            val list = if (query.isBlank()) vis else ProcTree.withParents(vis) { matches(query, it.name, it.label, it.pkg, it.pid.toString()) }
            // Branches by what they add up to: a busy app is found at once, not under an idle parent
            val families = ProcTree.families(list)
            val rank = sortRows(list.map { TaskRow("child:${it.pid}", it.name, null, null, if (sortId == "pid") listOf(it) else families.getValue(it.pid), false) }, sortId, asc).withIndex().associate { it.value.procs[0].pid to it.index }
            ProcTree.rows(list, closed, compareBy { rank[it.pid] })
        }
    }
    val selected: TaskRow? = selKey?.let { k ->
        all.firstOrNull { it.key == k }
            ?: if (k.startsWith("child:")) s.processes.firstOrNull { "child:${it.pid}" == k }?.let(::childRow) else null
    }

    fun endTask(r: TaskRow) {
        scope.launch(Dispatchers.IO) {
            if (r.pkg != null) Actions.forceStop(r.pkg) else Actions.kill(r.procs.map { it.pid })
            Feedback.show(tr("Se finalizó %s", r.name))
        }
        selKey = null
    }

    fun requestEnd(r: TaskRow) {
        if (r.critical) confirm = r else endTask(r)
    }

    fun requestTree(r: TaskRow) { endTree = r }

    fun toggleEfficiency(r: TaskRow) {
        val pkg = r.pkg ?: return
        val on = pkg !in Prefs.efficiency
        Prefs.efficiency = if (on) Prefs.efficiency + pkg else Prefs.efficiency - pkg
        Prefs.save()
        scope.launch(Dispatchers.IO) {
            Actions.setEfficiency(pkg, r.procs, on)
            Feedback.show(if (on) tr("Modo de eficiencia activado: %s", r.name) else tr("Modo de eficiencia desactivado: %s", r.name))
        }
    }

    fun menuFor(r: TaskRow): List<MenuEntry> = buildList {
        if (r.procs.size > 1) {
            add(MenuEntry(if (r.key in expanded) tr("Contraer") else tr("Expandir")) {
                expanded = if (r.key in expanded) expanded - r.key else expanded + r.key
            })
        }
        // With Shizuku only apps can be closed (native processes need root)
        val canEnd = RootShell.canEnd(r.pkg)
        add(MenuEntry(if (canEnd) tr("Finalizar tarea") else tr("Finalizar tarea") + " (${tr("solo con root")})", Ico.Block, enabled = canEnd) { requestEnd(r) })
        if (r.pkg != null) {
            val on = r.pkg in Prefs.efficiency
            add(MenuEntry(if (on) tr("Desactivar modo de eficiencia") else tr("Modo de eficiencia"), Ico.Eco, enabled = !RootShell.basic) { toggleEfficiency(r) })
            add(MenuEntry(if (RootShell.noRoot) tr("Regla") + " (${tr("solo con root")})" else tr("Regla"), Ico.Tune, enabled = !RootShell.noRoot) { rule = r })
            add(MenuEntry(tr("Información de la app"), Ico.Info) { openAppInfo(ctx, r.pkg) })
        }
        r.procs.firstOrNull()?.let { p -> add(MenuEntry(tr("Ir a detalles"), Ico.FormatListBulleted) { onGoDetails(p.pid) }) }
        add(MenuEntry(tr("Archivos abiertos") + if (RootShell.noRoot) " (${tr("solo con root")})" else "", Ico.FolderOpen, enabled = !RootShell.noRoot) { files = r })
        add(MenuEntry(tr("Buscar en línea"), Ico.Search) { searchOnline(ctx, r.pkg ?: r.name) })
        r.procs.firstOrNull()?.let { p -> add(MenuEntry(tr("Propiedades"), Ico.Description) { props = p }) }
    }

    fun sort(id: String) {
        if (sortId == id) asc = !asc else {
            sortId = id; asc = id == "name" || id == "pid"
        }
    }

    val diskPct = s.disk?.activePct ?: 0f
    val stateCol = Col("state", tr("Estado"), if (compact) 70.dp else 104.dp, end = false)
    val cpuCol = Col("cpu", "CPU", if (win.argus) 74.dp else 64.dp, if (s.cpuAvailable) "%.0f%%".format(s.cpuTotal) else "—")
    val memCol = Col("mem", tr("Memoria"), 88.dp, "%.0f%%".format(s.mem.usedPct))
    // Without disk statistics (Shizuku) there is no activity to show: "—", not a false 0 %
    val diskCol = Col("disk", tr("Disco"), 84.dp, if (s.disk?.ioAvailable == true) "%.0f%%".format(diskPct) else "—")
    val netCol = Col("net", tr("Red"), 84.dp, formatRate((s.wifi.net.rxBps + s.wifi.net.txBps + (s.mobile?.let { it.rxBps + it.txBps } ?: 0L)).toFloat()))
    val pidCol = Col("pid", "PID", 72.dp)
    // On the phone, CPU and Memory first so they are visible without scrolling.
    // Argus shows the state as a mark next to the name, not in a column
    val cols = when {
        win.argus && compact -> listOf(cpuCol, memCol, diskCol, netCol, pidCol)
        win.argus -> listOf(pidCol, cpuCol, memCol, diskCol, netCol)
        compact -> listOf(cpuCol, memCol, diskCol, netCol, stateCol)
        else -> listOf(stateCol, cpuCol, memCol, diskCol, netCol)
    } + if (view in 1..2 && !win.argus) listOf(pidCol) else emptyList()

    fun cells(r: TaskRow): List<Cell> = cols.map { c ->
        when (c.id) {
            "state" -> {
                val eco = r.pkg != null && r.pkg in Prefs.efficiency
                when {
                    r.suspended -> Cell(if (compact) "" else tr("Suspendido"), icon = Ico.PauseCircle, iconTint = win.warn)
                    eco -> Cell(if (compact) "" else tr("Eficiencia"), icon = Ico.Eco, iconTint = win.eco)
                    else -> Cell("")
                }
            }
            "cpu" -> Cell("%.1f %%".format(r.cpu), heat = r.cpu / 50f, amber = ArgusTheme.heatAlpha(ArgusTheme.Heat.PERCENT, r.cpu.toDouble()), dim = r.cpu < 0.05f)
            "mem" -> Cell(
                formatKb(r.rssKb), heat = if (s.mem.totalKb > 0) r.rssKb * 6f / s.mem.totalKb else 0f,
                amber = ArgusTheme.heatAlpha(ArgusTheme.Heat.MEMORY, r.rssKb * 1024.0), dim = r.rssKb == 0L,
            )
            "net" -> {
                val bps = AppNet.of(r)
                Cell(
                    if (bps == null) (if (r.pkg != null) "—" else "") else formatDiskRate(bps), heat = (bps ?: 0L) / 5_242_880f,
                    amber = ArgusTheme.heatAlpha(ArgusTheme.Heat.RATE, (bps ?: 0L).toDouble()), dim = (bps ?: 0L) == 0L,
                )
            }
            "pid" -> Cell(r.procs.firstOrNull()?.pid?.toString().orEmpty(), dim = true)
            else -> Cell(
                formatDiskRate(r.diskBps, s.procIoAvailable), heat = r.diskBps / 20_971_520f,
                amber = ArgusTheme.heatAlpha(ArgusTheme.Heat.RATE, r.diskBps.toDouble()), dim = r.diskBps == 0L,
            )
        }
    }

    Box(Modifier.fillMaxSize().onGloballyPositioned { pageOrigin = it.positionInRoot().round() }) {
    Column(Modifier.fillMaxSize()) {
        PageHeader(tr("Procesos")) {
            if (win.argus) Box(Modifier.tourTarget("proc:view")) { Segmented(PROC_VIEWS.map { tr(it.first) to it.second }, view) { Prefs.procView = it; Prefs.save() } }
            else ViewButton(view)
            CmdButton(Ico.AddBox, tr("Ejecutar nueva tarea"), onClick = onRun)
            CmdButton(
                Ico.Block, tr("Finalizar tarea"), enabled = selected != null && RootShell.canEnd(selected.pkg),
                disabledHint = if (selected != null) endHint() else null,
            ) { selected?.let(::requestEnd) }
            // On a phone it stays in the menu of each app: the bar has room for four buttons
            if (!compact) CmdButton(Ico.Eco, tr("Modo de eficiencia"), enabled = selected?.pkg != null && !RootShell.basic) { selected?.let(::toggleEfficiency) }
            CmdMore(
                listOf(
                    MenuEntry(tr("Agrupar por tipo"), checked = Prefs.groupByType) {
                        Prefs.groupByType = !Prefs.groupByType; Prefs.save()
                    },
                    MenuEntry(tr("Mostrar nombres de paquete"), checked = Prefs.showPackageNames) {
                        Prefs.showPackageNames = !Prefs.showPackageNames; Prefs.save()
                    },
                    MenuEntry(tr("Expandir todo"), Ico.UnfoldMore) {
                        expanded = all.filter { it.procs.size > 1 }.map { it.key }.toSet()
                        closed = emptySet(); folded = emptySet()
                    },
                    MenuEntry(tr("Contraer todo"), Ico.UnfoldLess) {
                        expanded = emptySet()
                        closed = s.processes.map { it.ppid }.toSet()
                    },
                    MenuEntry(tr("Este teléfono"), Ico.PhoneAndroid) { selKey = null; phone = true },
                )
            )
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // Details next to the table where there is room; in a sheet otherwise
            val side = win.argus && maxWidth >= 900.dp
            // The overview stays only if about ten rows still fit under it
            val band = win.argus && view != 3 && maxHeight >= 540.dp
            val tableW = if (side) maxWidth - ArgusTheme.DETAILS_WIDTH.dp - 8.dp else maxWidth
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (band) VitalsBand(s, hist, onOpen = onOpenRes)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.width(tableW).fillMaxHeight().then(if (win.argus) Modifier.argusCard() else Modifier)) {
                        when (view) {
                            3 -> Distribution(all, selKey, s) { r -> selKey = r.key }
                            1 -> TreeTable(tree, closed, { closed = it }, tableW, cols, h, sortId, asc, { sort(it) }, selKey, ::cells, query, { selKey = it }) { k, at -> menuAnchor = at; menuKey = k }
                            else -> AppsTable(
                                groups, tableW, cols, h, sortId, asc, { sort(it) }, selKey, ::cells, query, s, view,
                                expanded, { expanded = it }, folded, { folded = it }, { selKey = it },
                            ) { k, at -> menuAnchor = at; menuKey = k }
                        }
                    }
                    if (side) DetailsPane(
                        selected, s, Modifier.width(ArgusTheme.DETAILS_WIDTH.dp).fillMaxHeight().argusCard(),
                        onClose = { selKey = null }, onEnd = ::requestEnd, onEndTree = ::requestTree, onGoDetails = onGoDetails,
                        onRule = { rule = it }, onFiles = { files = it },
                    )
                }
            }
            if (win.argus && !side && (selected != null || phone) && menuKey == null) ModalBottomSheet(
                onDismissRequest = { selKey = null; phone = false }, containerColor = win.mica, contentColor = win.text,
            ) {
                DetailsPane(
                    selected, s, Modifier.fillMaxWidth(), onClose = null,
                    onEnd = ::requestEnd, onEndTree = ::requestTree, onGoDetails = onGoDetails, onRule = { rule = it }, onFiles = { files = it },
                )
            }
        }
    }
    // The row menu, anchored where the row was long-pressed. It is not part of
    // the row, so live sorting moving the row does not move or flicker it.
    val menuRow = menuKey?.let { k -> all.firstOrNull { it.key == k } ?: selected?.takeIf { it.key == k } }
    // The process ended: forget the menu, or it would open by itself if the app starts again
    LaunchedEffect(menuKey, menuRow == null) { if (menuRow == null) menuKey = null }
    if (menuKey != null && menuRow != null) {
        Box(Modifier.offset { menuAnchor - pageOrigin }.size(1.dp)) {
            WinMenu(true, { menuKey = null }, menuFor(menuRow), header = menuRow.name)
        }
    }
    }

    confirm?.let { r ->
        ConfirmDialog(
            title = tr("¿Finalizar %s?", r.name),
            text = tr("Es un proceso del sistema. Si lo finalizas, el teléfono puede volverse inestable o reiniciarse."),
            confirm = tr("Finalizar proceso"),
            onConfirm = { endTask(r) },
            onDismiss = { confirm = null },
        )
    }
    endTree?.let { r ->
        ConfirmDialog(
            title = tr("¿Finalizar el árbol de procesos de %s?", r.name),
            text = tr("Se finalizará este proceso y todos los que inició. Si son procesos del sistema, el teléfono puede reiniciarse."),
            confirm = tr("Finalizar árbol de procesos"),
            onConfirm = {
                val pids = r.procs.flatMap { Actions.tree(it.pid, s.processes) }.distinct()
                scope.launch(Dispatchers.IO) {
                    Actions.kill(pids)
                    Feedback.show(tr("Se finalizó %s", r.name))
                }
                selKey = null
            },
            onDismiss = { endTree = null },
        )
    }
    rule?.let { r -> r.procs.firstOrNull()?.pkg?.let { pkg -> RuleDialog(r.name, pkg, s.cores.size.coerceAtLeast(Runtime.getRuntime().availableProcessors())) { rule = null } } }
    files?.let { r ->
        val pids = remember(r.key) { r.procs.map { it.pid } }
        OpenFilesDialog(r.name, pids) { files = null }
    }
    props?.let { p -> PropertiesDialog(p, s.uptimeSec) { props = null } }
}

/** Button of the other styles to change how the processes are seen. */
@Composable
private fun ViewButton(view: Int) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.tourTarget("proc:view")) {
        CmdButton(PROC_VIEWS[view].second, tr("Vista")) { open = true }
        WinMenu(open, { open = false }, PROC_VIEWS.mapIndexed { i, (t, _) -> MenuEntry(tr(t), checked = i == view) { Prefs.procView = i; Prefs.save() } })
    }
}

/** Apps by group (with their processes inside) or, in the List view, every process. */
@Composable
private fun AppsTable(
    groups: List<Pair<String, List<TaskRow>>>, width: Dp, cols: List<Col>, h: androidx.compose.foundation.ScrollState,
    sortId: String, asc: Boolean, onSort: (String) -> Unit, selKey: String?,
    cells: (TaskRow) -> List<Cell>, query: String, s: Snapshot, view: Int,
    expanded: Set<String>, onExpanded: (Set<String>) -> Unit, folded: Set<Int>, onFolded: (Set<Int>) -> Unit,
    onSelect: (String) -> Unit, onMenu: (String, IntOffset) -> Unit,
) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val nameW = nameWidth(width, cols)
    val rowPos = remember { mutableStateMapOf<String, IntOffset>() }
    val count = groups.sumOf { g -> g.second.sumOf { it.procs.size } }
    TableHeader(tr("Nombre"), nameW, cols, h, sortId, asc, nameTop = if (win.argus) tr("%d procesos", count) else null, onSort = onSort)
    if (count == 0) EmptyText(if (query.isBlank()) tr("Cargando procesos…") else tr("Ningún proceso coincide con “%s”.", query))
    LazyColumn(Modifier.fillMaxSize()) {
        var rowIndex = 0
        groups.forEachIndexed { gi, (title, rows) ->
            if (rows.isEmpty()) return@forEachIndexed
            // No item keys: with keys the list follows the top row when it moves,
            // so it jumped every second while sorted by a live value
            if (title.isNotEmpty()) item {
                if (win.argus) {
                    val sum = TaskRow("group:$gi", title, null, null, rows.flatMap { it.procs }, true)
                    val color = when (gi) { 0 -> win.accent; 1 -> ArgusTheme.groupBackground(win.dark); else -> ArgusTheme.groupSystem(win.dark) }
                    val net = if (rows.any { it.pkg != null }) AppNet.rates?.let { rows.sumOf { r -> AppNet.of(r) ?: 0L } } else null
                    val totals = cols.map { c ->
                        when (c.id) {
                            "cpu" -> "%.1f %%".format(sum.cpu)
                            "mem" -> formatKb(sum.rssKb)
                            "disk" -> formatDiskRate(sum.diskBps, s.procIoAvailable)
                            "net" -> net?.let { formatDiskRate(it) } ?: ""
                            else -> ""
                        }
                    }
                    ArgusGroupHeading(title, rows.size, color, gi !in folded, { onFolded(if (gi in folded) folded - gi else folded + gi) }, nameW, cols, totals, h)
                } else GroupTitle("$title (${rows.size})")
            }
            if (win.argus && gi in folded) return@forEachIndexed
            rows.forEach { r ->
                val ri = rowIndex++
                val isOpen = r.key in expanded
                item {
                    val p = r.procs.first()
                    TableRow(
                        nameW, cols, cells(r), h, row = ri,
                        tint = ProcColors.tint(
                            if (view == 2) ProcColors.kindOf(p, ctx.packageName)
                            else ProcColors.kindOf(r.pkg, ctx.packageName, r.suspended, r.pkg?.let { Apps.meta(it)?.system } == true, r.launchable),
                            win.dark,
                        ),
                        selected = selKey == r.key, onClick = { onSelect(r.key) },
                        onLongClick = { onSelect(r.key); onMenu(r.key, rowPos[r.key] ?: IntOffset.Zero) },
                        onPositioned = { rowPos[r.key] = it },
                    ) {
                        if (view != 2) {
                            Chevron(isOpen, r.procs.size > 1) { onExpanded(if (isOpen) expanded - r.key else expanded + r.key) }
                            Spacer(Modifier.width(2.dp))
                        }
                        AppIcon(r.icon ?: p.icon, r.name)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (r.procs.size > 1) "${r.name} (${r.procs.size})" else r.name,
                            fontSize = 13.sp, color = LocalRowText.current ?: win.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (win.argus) Marks(r)
                    }
                }
                if (r.procs.size > 1 && isOpen) {
                    itemsIndexed(LiveSort.sort(r.procs, false, compareBy({ it.name.lowercase() }, { it.pid })) { LiveSort.cpu(it.cpu) }) { ci, p ->
                        val cr = childRow(p)
                        TableRow(
                            nameW, cols, cells(cr), h, row = ci,
                            tint = ProcColors.tint(ProcColors.kindOf(p, ctx.packageName), win.dark),
                            selected = selKey == cr.key, onClick = { onSelect(cr.key) },
                            onLongClick = { onSelect(cr.key); onMenu(cr.key, rowPos[cr.key] ?: IntOffset.Zero) },
                            onPositioned = { rowPos[cr.key] = it },
                        ) {
                            Spacer(Modifier.width(34.dp))
                            AppIcon(null, p.name, 16.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (win.argus) p.name else "${p.name} (${p.pid})", fontSize = 12.5.sp, color = LocalRowText.current ?: win.text,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** State of an app next to its name. */
@Composable
private fun Marks(r: TaskRow) {
    val win = LocalWin.current
    val p = r.procs.firstOrNull() ?: return
    val marks = listOfNotNull(
        if (r.suspended) tr("Suspendido") to win.warn else null,
        if (r.pkg != null && r.pkg in Prefs.efficiency) tr("Eficiencia") to win.eco else null,
        if (r.pkg != null && r.pkg in Rules.all) tr("Regla") to win.accent else null,
        if (p.bits == 32) tr("%d bits", 32) to null else null,
    )
    marks.take(if (LocalCompact.current) 1 else 2).forEach { (t, c) ->
        Spacer(Modifier.width(6.dp))
        Mark(t, c)
    }
}

/** Each process under the one that started it. */
@Composable
private fun TreeTable(
    nodes: List<ProcTree.Node>, closed: Set<Int>, onClosed: (Set<Int>) -> Unit, width: Dp, cols: List<Col>,
    h: androidx.compose.foundation.ScrollState, sortId: String, asc: Boolean, onSort: (String) -> Unit, selKey: String?,
    cells: (TaskRow) -> List<Cell>, query: String, onSelect: (String) -> Unit, onMenu: (String, IntOffset) -> Unit,
) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val nameW = nameWidth(width, cols, 200.dp)
    val rowPos = remember { mutableStateMapOf<String, IntOffset>() }
    TableHeader(tr("Nombre"), nameW, cols, h, sortId, asc, nameTop = if (win.argus) tr("%d procesos", nodes.sumOf { it.family.size }) else null, onSort = onSort)
    if (nodes.isEmpty()) EmptyText(if (query.isBlank()) tr("Cargando procesos…") else tr("Ningún proceso coincide con “%s”.", query))
    LazyColumn(Modifier.fillMaxSize()) {
        itemsIndexed(nodes) { i, n ->
            val p = n.proc
            // The menu and the buttons act on this process alone, also when the branch is closed
            val r = childRow(p)
            val shut = p.pid in closed
            // A closed branch shows the totals of everything inside
            val shown = if (n.family.size > 1) TaskRow(r.key, r.name, null, null, n.family, false) else r
            TableRow(
                nameW, cols, cells(shown), h, row = i,
                tint = ProcColors.tint(ProcColors.kindOf(p, ctx.packageName), win.dark),
                selected = selKey == r.key, onClick = { onSelect(r.key) },
                onLongClick = { onSelect(r.key); onMenu(r.key, rowPos[r.key] ?: IntOffset.Zero) },
                onPositioned = { rowPos[r.key] = it },
            ) {
                Spacer(Modifier.width((n.depth.coerceAtMost(6) * 14).dp))
                Chevron(!shut, n.children > 0) { onClosed(if (shut) closed - p.pid else closed + p.pid) }
                Spacer(Modifier.width(2.dp))
                AppIcon(p.icon, p.name, 16.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    (if (Prefs.showPackageNames) p.name else p.label ?: p.name) + if (n.family.size > 1) " (${n.family.size})" else "",
                    fontSize = 12.5.sp, color = LocalRowText.current ?: win.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Every app as a rectangle as big as the memory or CPU it takes. */
@Composable
private fun Distribution(rows: List<TaskRow>, selKey: String?, s: Snapshot, onSelect: (TaskRow) -> Unit) {
    val win = LocalWin.current
    var byCpu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Segmented(listOf(tr("Memoria") to null, "CPU" to null), if (byCpu) 1 else 0) { byCpu = it == 1 }
            Spacer(Modifier.width(12.dp))
            Text(
                if (byCpu) "%.0f%%".format(s.cpuTotal) else "${formatGb(s.mem.usedKb)} / ${formatGb(s.mem.totalKb)}",
                fontSize = 13.sp, color = win.sub, style = TabularStyle,
            )
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val w = maxWidth.value
            val hgt = maxHeight.value
            // Small ones are joined in "Others": a sliver cannot be read or tapped
            val shown = remember(rows, byCpu, w, hgt) {
                val v = rows.map { it to (if (byCpu) it.cpu.toDouble() else it.rssKb.toDouble()) }.filter { it.second > 0 }.sortedByDescending { it.second }
                val least = v.sumOf { it.second } * 500 / (w * hgt).coerceAtLeast(1f)
                v.filter { it.second >= least } to v.filter { it.second < least }.sumOf { it.second }
            }
            val (big, rest) = shown
            if (big.isEmpty()) EmptyText(tr("Nada que mostrar ahora mismo."))
            Treemap.squarify(big.map { it.second } + rest, w, hgt).forEach { t ->
                val r = big.getOrNull(t.index)?.first
                val value = big.getOrNull(t.index)?.second ?: rest
                val base = when {
                    r == null -> win.sub
                    r.pkg == null -> ArgusTheme.groupSystem(win.dark)
                    r.launchable -> win.accent
                    else -> ArgusTheme.groupBackground(win.dark)
                }
                val on = r != null && r.key == selKey
                Column(
                    Modifier.offset(t.x.dp, t.y.dp).size(t.w.dp, t.h.dp).padding(1.dp).clip(corner(4)).background(base.copy(alpha = if (on) 0.5f else 0.24f))
                        .border(1.dp, base.copy(alpha = if (on) 1f else 0.5f), corner(4))
                        .then(if (r != null) Modifier.clickable { onSelect(r) } else Modifier).padding(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    if (t.w > 44 && t.h > 24) Text(r?.name ?: tr("Otros"), fontSize = 12.sp, lineHeight = 14.sp, color = win.text, maxLines = if (t.h > 60) 2 else 1, overflow = TextOverflow.Ellipsis)
                    if (t.w > 44 && t.h > 44) Text(if (byCpu) "%.1f %%".format(value) else formatKb(value.toLong()), fontSize = 11.sp, color = win.sub, maxLines = 1, style = TabularStyle)
                }
            }
        }
    }
}
