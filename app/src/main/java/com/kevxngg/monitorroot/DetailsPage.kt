package com.kevxngg.monitorroot

import kotlin.math.roundToInt
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun DetailsPage(
    s: Snapshot,
    query: String,
    focusPid: Int?,
    onFocusConsumed: () -> Unit,
    onRun: () -> Unit,
) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var sortId by remember { mutableStateOf("cpu") }
    var asc by remember { mutableStateOf(false) }
    var selPid by remember { mutableStateOf<Int?>(null) }
    var menuPid by remember { mutableStateOf<Int?>(null) }
    var confirmEnd by remember { mutableStateOf<Pair<ProcInfo, Boolean>?>(null) } // (process, tree?)
    var confirmSuspend by remember { mutableStateOf<ProcInfo?>(null) }
    var props by remember { mutableStateOf<ProcInfo?>(null) }
    var prio by remember { mutableStateOf<ProcInfo?>(null) }
    var affinity by remember { mutableStateOf<ProcInfo?>(null) }
    val h = rememberScrollState()
    val listState = rememberLazyListState()

    val rows = remember(s, query, sortId, asc) {
        val l = visibleProcs(s).filter { matches(query, it.name, it.label, it.pkg, it.user, it.pid.toString()) }
        // Compared as shown, equal values ordered by name and PID: rows no longer swap every second
        LiveSort.sort(l, asc, compareBy({ it.name.lowercase() }, { it.pid })) { p ->
            when (sortId) {
                "pid" -> p.pid
                "state" -> stateText(p.state)
                "user" -> p.user
                "cpu" -> p.cpu.roundToInt()
                "mem" -> p.rssKb
                "threads" -> p.threads
                "prio" -> p.nice
                "arch" -> p.bits ?: 0
                "disk" -> LiveSort.disk(p.diskBps)
                else -> p.name.lowercase()
            }
        }
    }
    val selected = rows.firstOrNull { it.pid == selPid }

    // Arrival from tr("Ir a detalles") (go to details)
    LaunchedEffect(focusPid, rows.isNotEmpty()) {
        val pid = focusPid ?: return@LaunchedEffect
        val idx = rows.indexOfFirst { it.pid == pid }
        if (idx >= 0) {
            selPid = pid
            listState.scrollToItem(idx)
            onFocusConsumed()
        }
    }

    fun menuFor(p: ProcInfo): List<MenuEntry> {
        val suspended = p.state == 'T' || p.state == 't'
        // With Shizuku you cannot send signals or change priorities of other apps;
        // apps can still be closed with "am force-stop".
        val shizuku = RootShell.viaShizuku
        fun rootLabel(text: String) = if (shizuku) "$text (${tr("solo con root")})" else text
        return listOf(
            MenuEntry(
                if (shizuku && p.pkg == null) rootLabel(tr("Finalizar tarea")) else tr("Finalizar tarea"),
                Icons.Outlined.Block, enabled = !shizuku || p.pkg != null,
            ) { confirmEnd = p to false },
            MenuEntry(rootLabel(tr("Finalizar árbol de procesos")), Icons.Outlined.AccountTree, enabled = !shizuku) { confirmEnd = p to true },
            MenuEntry(
                rootLabel(if (suspended) tr("Reanudar proceso") else tr("Suspender proceso")),
                if (suspended) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, enabled = !shizuku,
            ) {
                if (!suspended && p.pkg == null) confirmSuspend = p
                else scope.launch(Dispatchers.IO) {
                    Actions.kill(listOf(p.pid), if (suspended) "CONT" else "STOP")
                    Feedback.show(if (suspended) tr("%s reanudado", p.name) else tr("%s suspendido", p.name))
                }
            },
            MenuEntry(rootLabel(tr("Establecer prioridad")), Icons.Outlined.LowPriority, enabled = !shizuku) { prio = p },
            MenuEntry(rootLabel(tr("Establecer afinidad")), Icons.Outlined.Memory, enabled = !shizuku) { affinity = p },
            MenuEntry(tr("Buscar en línea"), Icons.Outlined.Search) { searchOnline(ctx, p.pkg ?: p.name) },
            MenuEntry(tr("Propiedades"), Icons.Outlined.Description) { props = p },
        )
    }

    val cols = listOf(
        Col("pid", "PID", 64.dp),
        Col("state", tr("Estado"), 104.dp, end = false),
        Col("user", tr("Nombre de usuario"), 130.dp, end = false),
        Col("cpu", "CPU", 52.dp),
        Col("mem", tr("Memoria"), 86.dp),
        Col("threads", tr("Subprocesos"), 96.dp),
        Col("prio", tr("Prioridad"), 170.dp, end = false),
        Col("disk", tr("Disco"), 84.dp),
        Col("arch", tr("Arquitectura"), 96.dp),
    )

    fun cells(p: ProcInfo) = listOf(
        Cell(p.pid.toString()),
        Cell(stateText(p.state)),
        Cell(p.user),
        Cell("%.0f".format(p.cpu)),
        Cell(formatKb(p.rssKb)),
        Cell(p.threads.toString()),
        Cell(priorityText(p.nice)),
        Cell(formatDiskRate(p.diskBps, s.procIoAvailable)),
        Cell(p.bits?.let { tr("%d bits", it) } ?: "—"),
    )

    Column(Modifier.fillMaxSize()) {
        PageHeader(tr("Detalles")) {
            CmdButton(Icons.Outlined.AddBox, tr("Ejecutar nueva tarea"), onClick = onRun)
            CmdButton(
                Icons.Outlined.Block, tr("Finalizar tarea"), enabled = selected != null && !(RootShell.viaShizuku && selected.pkg == null),
                disabledHint = if (selected != null) tr("Con Shizuku solo se pueden finalizar apps. Los procesos del sistema necesitan root.") else null,
            ) { selected?.let { confirmEnd = it to false } }
            CmdMore(selected?.let { menuFor(it).drop(1) } ?: listOf(MenuEntry(tr("Selecciona un proceso"), enabled = false) {}))
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val nameW = nameWidth(maxWidth, cols, 160.dp)
            Column(Modifier.fillMaxSize()) {
                TableHeader(tr("Nombre"), nameW, cols, h, sortId, asc) { id ->
                    if (sortId == id) asc = !asc else {
                        sortId = id; asc = id == "name" || id == "pid" || id == "user"
                    }
                }
                if (rows.isEmpty()) {
                    if (query.isBlank()) EmptyText(tr("Cargando procesos…")) else NoMatchText(query)
                }
                LazyColumn(Modifier.fillMaxSize(), state = listState) {
                    // No item keys: with keys the list follows the top row when it moves,
                    // so it jumped every second while sorted by a live value
                    itemsIndexed(rows) { i, p ->
                        TableRow(
                            nameW, cols, cells(p), h,
                            selected = selPid == p.pid,
                            onClick = { selPid = p.pid },
                            onLongClick = { selPid = p.pid; menuPid = p.pid },
                            menu = { WinMenu(menuPid == p.pid, { menuPid = null }, menuFor(p)) },
                            height = 30.dp,
                            row = i,
                            tint = ProcColors.tint(ProcColors.kindOf(p, ctx.packageName), win.dark),
                        ) {
                            AppIcon(p.icon, p.name, 16.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (Prefs.showPackageNames) p.name else p.label ?: p.name,
                                fontSize = 12.5.sp, color = LocalRowText.current ?: win.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    confirmSuspend?.let { p ->
        ConfirmDialog(
            tr("¿Suspender %s?", p.name),
            tr("Es un proceso del sistema: suspenderlo puede congelar el teléfono hasta que lo reinicies."),
            tr("Suspender proceso"),
            onConfirm = {
                scope.launch(Dispatchers.IO) {
                    Actions.kill(listOf(p.pid), "STOP")
                    Feedback.show(tr("%s suspendido", p.name))
                }
            },
            onDismiss = { confirmSuspend = null },
        )
    }
    confirmEnd?.let { (p, tree) ->
        ConfirmDialog(
            title = if (tree) tr("¿Finalizar el árbol de procesos de %s?", p.name) else tr("¿Finalizar %s?", p.name),
            text = if (tree) tr("Se finalizará este proceso y todos los que inició. Si son procesos del sistema, el teléfono puede reiniciarse.")
            else tr("Si finalizas un proceso del sistema, el teléfono puede volverse inestable o reiniciarse."),
            confirm = if (tree) tr("Finalizar árbol de procesos") else tr("Finalizar proceso"),
            onConfirm = {
                val pids = if (tree) Actions.tree(p.pid, s.processes) else listOf(p.pid)
                val pkg = p.pkg
                scope.launch(Dispatchers.IO) {
                    if (RootShell.viaShizuku && pkg != null) Actions.forceStop(pkg) else Actions.kill(pids)
                    Feedback.show(tr("Se finalizó %s", p.name))
                }
                selPid = null
            },
            onDismiss = { confirmEnd = null },
        )
    }
    props?.let { p -> PropertiesDialog(p, s.uptimeSec) { props = null } }
    prio?.let { p ->
        PriorityDialog(p.nice, onPick = { v ->
            scope.launch(Dispatchers.IO) {
                Actions.setNice(listOf(p), v)
                Feedback.show(tr("Prioridad cambiada: %s", p.name))
            }
        }, onDismiss = { prio = null })
    }
    affinity?.let { p ->
        AffinityDialog(p.pid, s.cores.size.coerceAtLeast(Runtime.getRuntime().availableProcessors())) { affinity = null }
    }
}
