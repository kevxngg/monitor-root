package com.kevxngg.monitorroot

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.SystemClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.roundToLong

/** One app (or system user) on the Network tab. */
class NetRow(
    val uid: Int,
    val name: String,
    val icon: ImageBitmap?,
    val pkg: String?,
    val downBps: Long,
    val upBps: Long,
    val wifiToday: Long,
    val mobileToday: Long,
    val conns: List<NetConns.Conn>,
) {
    val key get() = "uid:$uid"
}

/** Bytes per uid: received and sent, by Wi‑Fi and by mobile data. */
private class Traffic(var wifiRx: Long = 0, var wifiTx: Long = 0, var mobRx: Long = 0, var mobTx: Long = 0) {
    val rx get() = wifiRx + mobRx
    val tx get() = wifiTx + mobTx
}

/**
 * Reads the Network tab: today's bytes per app (Android's network statistics, which also give
 * the live speed by comparing two readings) and the open connections (the kernel's socket tables).
 */
private class NetReader(private val ctx: Context) {
    // Live totals per uid (kernel counters) from the previous reading, for the speed
    private var prevLive: Map<Int, LongArray> = emptyMap()
    private var prevLiveTime = 0L
    // Today's bytes per app (Android's statistics), refreshed every 15 s
    private var today: Map<Int, Traffic> = emptyMap()
    private var todayAt = 0L
    private var granted = false
    /** false if Android refused its network statistics (no usage-stats permission). */
    @Volatile var statsOk = true
        private set

    private fun midnight(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** false if the statistics could not be read. */
    private fun query(map: HashMap<Int, Traffic>, type: Int, start: Long, end: Long): Boolean {
        return try {
            val nsm = ctx.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
            val stats = nsm.querySummary(type, null, start, end)
            val b = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(b)
                val t = map.getOrPut(b.uid) { Traffic() }
                @Suppress("DEPRECATION")
                if (type == ConnectivityManager.TYPE_WIFI) { t.wifiRx += b.rxBytes; t.wifiTx += b.txBytes }
                else { t.mobRx += b.rxBytes; t.mobTx += b.txBytes }
            }
            stats.close()
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Today's Wi‑Fi and mobile bytes. Android refreshes them itself when they are asked for
     * (at most every 15 s), so nothing is forced: forcing it writes its files to storage every time.
     */
    private fun readToday(now: Long) {
        if (todayAt != 0L && now - todayAt < 15_000L && statsOk) return
        if (!granted) {
            // The usage-stats permission lets Monitor read every app's network statistics
            // (tried again until the statistics can be read)
            RootShell.run("appops set ${ctx.packageName} GET_USAGE_STATS allow")
        }
        val start = midnight()
        val map = HashMap<Int, Traffic>()
        @Suppress("DEPRECATION")
        val wifiOk = query(map, ConnectivityManager.TYPE_WIFI, start, now)
        @Suppress("DEPRECATION")
        val mobileOk = query(map, ConnectivityManager.TYPE_MOBILE, start, now)
        granted = wifiOk || mobileOk
        statsOk = granted
        if (granted) today = map
        todayAt = now
    }

    // Synchronized: a quick return to the tab can start a new reading while the previous one finishes
    @Synchronized
    fun read(): List<NetRow> {
        val lines = RootShell.run(NetConns.UID_STATS_SCRIPT + "; " + NetConns.SCRIPT)
        val live = NetConns.parseUidStats(lines)
        val conns = NetConns.parse(lines)
        val now = SystemClock.elapsedRealtime()
        readToday(System.currentTimeMillis())

        // Speed: bytes since the previous reading, from the kernel's counters per app
        val dt = if (prevLiveTime > 0) (now - prevLiveTime) / 1000f else 0f
        val byUid = conns.groupBy { it.uid }
        val uids = today.keys + byUid.keys + live.keys
        val rows = uids.mapNotNull { uid ->
            if (uid == NetworkStats.Bucket.UID_REMOVED) return@mapNotNull null
            val t = today[uid] ?: Traffic()
            val l = live[uid]
            val p = prevLive[uid]
            val down = if (dt > 0 && l != null && p != null) ((l[0] - p[0]) / dt).roundToLong().coerceAtLeast(0) else 0L
            val up = if (dt > 0 && l != null && p != null) ((l[1] - p[1]) / dt).roundToLong().coerceAtLeast(0) else 0L
            val c = byUid[uid].orEmpty()
            if (t.rx + t.tx == 0L && c.isEmpty() && down == 0L && up == 0L) return@mapNotNull null
            val (name, icon, pkg) = who(uid)
            NetRow(uid, name, icon, pkg, down, up, t.wifiRx + t.wifiTx, t.mobRx + t.mobTx, c)
        }
        if (live.isNotEmpty()) {
            prevLive = live
            prevLiveTime = now
        }
        return rows
    }

    /** Name, icon and package of a uid: the app, or a readable name for system users. */
    private fun who(uid: Int): Triple<String, ImageBitmap?, String?> {
        if (uid == NetworkStats.Bucket.UID_TETHERING) return Triple(tr("Compartir internet"), null, null)
        val metas = Apps.packagesForUid(uid).mapNotNull { Apps.meta(it) }
        val m = metas.firstOrNull { it.launchable } ?: metas.firstOrNull()
        // The system uid (1000) is shared by dozens of system packages: it is shown as the system
        if (uid % 100_000 == 1000) return Triple(tr("Sistema Android"), m?.icon, null)
        if (m != null) return Triple(if (Prefs.showPackageNames) m.pkg else m.label, m.icon, m.pkg)
        val name = when (uid % 100_000) {
            0 -> "root"
            1000 -> tr("Sistema Android")
            else -> try {
                Apps.pm()?.getNameForUid(uid)?.removePrefix("android.uid.")?.substringBefore(':')
            } catch (_: Exception) {
                null
            } ?: "UID $uid"
        }
        return Triple(name, null, null)
    }
}

private fun connStateText(s: NetConns.State): String = when (s) {
    NetConns.State.ESTABLISHED -> tr("Establecida")
    NetConns.State.CONNECTING -> tr("Conectando")
    NetConns.State.LISTENING -> tr("Escuchando")
    NetConns.State.CLOSING -> tr("Cerrando")
    NetConns.State.OPEN -> tr("Abierta")
}

/** Text of a connection: protocol, the other end (or the local port it listens on) and its service. */
private fun connKind(c: NetConns.Conn): String {
    val svc = NetConns.service(c.proto, if (c.remote != null) c.remotePort else c.localPort)
    return c.proto + (svc?.let { "  ·  $it" } ?: "")
}

/** The other end (or the local port it listens on), with long IPv6 addresses shortened in the middle. */
private fun connAddress(c: NetConns.Conn): String =
    if (c.remote != null) NetConns.endpoint(NetConns.shortIp(c.remoteIp), c.remotePort)
    else NetConns.endpoint(NetConns.shortIp(c.localIp), c.localPort)

/**
 * One connection under its app: a full-width row (not split into the table's columns, which
 * have nothing to show for a connection), on a soft background so it reads as part of the app.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConnRow(
    c: NetConns.Conn,
    selected: Boolean,
    last: Boolean,
    indent: androidx.compose.ui.unit.Dp = 42.dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    menu: @Composable () -> Unit,
) {
    val win = LocalWin.current
    val tint = when (c.state) {
        NetConns.State.ESTABLISHED -> win.eco
        NetConns.State.CONNECTING -> win.warn
        NetConns.State.LISTENING -> win.accent
        else -> win.sub
    }
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (selected) win.select else win.card)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = indent, end = 12.dp, top = 4.dp, bottom = if (last) 8.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    connAddress(c), fontSize = 12.sp, lineHeight = 15.sp,
                    color = if (selected && win.mac) Color.White else win.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(connKind(c), fontSize = 10.5.sp, lineHeight = 13.sp, color = win.sub, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                connStateText(c.state), fontSize = 11.sp, color = tint, maxLines = 1,
                modifier = Modifier
                    .clip(corner(10))
                    .background(tint.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        menu()
    }
}

/** Second line of an app on the phone: today's data by network and its connections (only what it has). */
private fun netSummary(r: NetRow): String {
    val parts = listOfNotNull(
        if (r.wifiToday > 0) "Wi‑Fi ${formatBytes(r.wifiToday)}" else null,
        if (r.mobileToday > 0) tr("Datos") + " " + formatBytes(r.mobileToday) else null,
        when (r.conns.size) {
            0 -> null
            1 -> tr("1 conexión")
            else -> tr("%d conexiones", r.conns.size)
        },
    )
    return if (parts.isEmpty()) tr("Sin datos hoy") else parts.joinToString("  ·  ")
}

/** A speed with its arrow: strong when there is traffic, faint at zero. */
@Composable
private fun SpeedLine(down: Boolean, bps: Long, size: Float) {
    val win = LocalWin.current
    val active = bps >= 1024
    val tint = when {
        !active -> win.sub.copy(alpha = 0.6f)
        down -> win.accent
        else -> win.text
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (down) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward, null,
            tint = tint, modifier = Modifier.size((size + 1f).dp),
        )
        Spacer(Modifier.width(3.dp))
        Text(
            formatRate(bps.toFloat()), fontSize = size.sp, color = if (active) win.text else win.sub,
            fontWeight = if (down && active) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1,
        )
    }
}

/**
 * One app on the phone: no columns to scroll sideways. Name and today's data on the left,
 * the live speed on the right; its connections open underneath.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NetListRow(
    r: NetRow,
    expanded: Boolean,
    selected: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    menu: @Composable () -> Unit,
) {
    val win = LocalWin.current
    val textColor = if (selected && win.mac) Color.White else win.text
    CompositionLocalProvider(LocalRowText provides textColor) {
        Box(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (selected) win.select else Color.Transparent)
                    .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                    .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Chevron(expanded, r.conns.isNotEmpty(), onToggle)
                Spacer(Modifier.width(2.dp))
                AppIcon(r.icon, r.name, 26.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.name, fontSize = 14.sp, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        netSummary(r), fontSize = 11.5.sp, lineHeight = 14.sp,
                        color = if (selected && win.mac) Color.White.copy(alpha = 0.85f) else win.sub,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    SpeedLine(down = true, bps = r.downBps, size = 13f)
                    SpeedLine(down = false, bps = r.upBps, size = 11.5f)
                }
            }
            menu()
        }
    }
}

/** Sort order of the phone list: one tap per choice, the same choice again flips the direction. */
@Composable
private fun NetSortBar(sortId: String, asc: Boolean, onSort: (String) -> Unit) {
    val win = LocalWin.current
    val options = listOf("speed" to tr("Velocidad"), "today" to tr("Hoy"), "conns" to tr("Conexiones"), "name" to tr("Nombre"))
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (id, label) ->
            val on = id == sortId
            Row(
                Modifier
                    .clip(corner(6))
                    .background(if (on) win.select else Color.Transparent)
                    .border(1.dp, if (on) win.accent.copy(alpha = 0.6f) else win.border, corner(6))
                    .clickable { onSort(id) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, fontSize = 12.sp, color = if (on) win.text else win.sub, maxLines = 1)
                if (on) {
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        if (asc) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, null,
                        tint = win.text, modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

/** Equal values keep a fixed order: by name, then by uid. */
private val NET_TIE = compareBy<NetRow>({ it.name.lowercase() }, { it.uid })

/** Speeds are compared as they are shown (KB/s without decimals). */
private fun kbs(bps: Long): Long = (bps / 1024.0).roundToLong()

fun sortNetRows(rows: List<NetRow>, id: String, asc: Boolean): List<NetRow> = LiveSort.sort(rows, asc, NET_TIE) { r ->
    when (id) {
        "down" -> kbs(r.downBps)
        "up" -> kbs(r.upBps)
        "wifi" -> r.wifiToday
        "mobile" -> r.mobileToday
        "conns" -> r.conns.size
        "speed" -> kbs(r.downBps + r.upBps)
        "today" -> r.wifiToday + r.mobileToday
        else -> r.name.lowercase()
    }
}

@Composable
fun NetworkPage(query: String) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val reader = remember { NetReader(ctx.applicationContext) }
    var data by remember { mutableStateOf<List<NetRow>?>(null) }
    val compact = LocalCompact.current
    var sortId by remember { mutableStateOf(if (compact) "speed" else "down") }
    var asc by remember { mutableStateOf(false) }
    var selKey by remember { mutableStateOf<String?>(null) }
    var menuKey by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(setOf<String>()) }
    var showLocal by remember { mutableStateOf(false) }
    val h = rememberScrollState()

    // Only while this tab is on screen
    RepeatWhileVisible(2000) {
        data = withContext(Dispatchers.IO) { reader.read() }
    }

    val rows = remember(data, query, sortId, asc, showLocal) {
        val l = (data ?: emptyList()).map { r ->
            // Connections inside the phone (127.0.0.1, ::1) only on request
            if (showLocal) r else NetRow(
                r.uid, r.name, r.icon, r.pkg, r.downBps, r.upBps, r.wifiToday, r.mobileToday,
                r.conns.filter { !NetConns.isLoopback(it.localIp) || (it.remote != null && !NetConns.isLoopback(it.remoteIp)) },
            )
        }.filter { r ->
            (r.wifiToday + r.mobileToday > 0 || r.conns.isNotEmpty() || r.downBps > 0 || r.upBps > 0) &&
                (matches(query, r.name, r.pkg, r.uid.toString()) || r.conns.any { matches(query, it.remoteIp) })
        }
        sortNetRows(l, sortId, asc)
    }
    val totalDown = rows.sumOf { it.downBps }
    val totalUp = rows.sumOf { it.upBps }
    val maxWifi = rows.maxOfOrNull { it.wifiToday }?.coerceAtLeast(1L) ?: 1L
    val maxMobile = rows.maxOfOrNull { it.mobileToday }?.coerceAtLeast(1L) ?: 1L

    val cols = listOf(
        Col("down", tr("Descarga"), 92.dp, formatRate(totalDown.toFloat())),
        Col("up", tr("Subida"), 92.dp, formatRate(totalUp.toFloat())),
        Col("wifi", tr("Wi‑Fi hoy"), 90.dp),
        Col("mobile", tr("Datos hoy"), 90.dp),
        Col("conns", tr("Conexiones"), 104.dp),
    )

    fun cells(r: NetRow) = listOf(
        Cell(formatRate(r.downBps.toFloat()), heat = r.downBps / 2_097_152f),
        Cell(formatRate(r.upBps.toFloat()), heat = r.upBps / 2_097_152f),
        Cell(formatBytes(r.wifiToday), heat = r.wifiToday.toFloat() / maxWifi),
        Cell(formatBytes(r.mobileToday), heat = r.mobileToday.toFloat() / maxMobile),
        Cell(if (r.conns.isEmpty()) "" else r.conns.size.toString()),
    )

    fun appMenu(r: NetRow): List<MenuEntry> = buildList {
        if (r.conns.isNotEmpty()) {
            add(MenuEntry(if (r.key in expanded) tr("Contraer") else tr("Expandir")) {
                expanded = if (r.key in expanded) expanded - r.key else expanded + r.key
            })
        }
        r.pkg?.let { pkg -> add(MenuEntry(tr("Información de la app"), Icons.Outlined.Info) { openAppInfo(ctx, pkg) }) }
        add(MenuEntry(tr("Buscar en línea"), Icons.Outlined.Search) { searchOnline(ctx, r.pkg ?: r.name) })
    }

    fun connMenu(c: NetConns.Conn): List<MenuEntry> = buildList {
        val addr = c.remote ?: c.local
        add(MenuEntry(tr("Copiar dirección"), Icons.Outlined.ContentCopy) {
            clipboard.setText(AnnotatedString(addr))
            Feedback.show(tr("Copiado"))
        })
        if (c.remote != null) add(MenuEntry(tr("Buscar en línea"), Icons.Outlined.Search) { searchOnline(ctx, c.remoteIp) })
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader(tr("Red")) {
            CmdMore(
                listOf(
                    MenuEntry(tr("Mostrar conexiones locales"), checked = showLocal) { showLocal = !showLocal },
                    MenuEntry(tr("Expandir todo"), Icons.Outlined.UnfoldMore) {
                        expanded = rows.filter { it.conns.isNotEmpty() }.map { it.key }.toSet()
                    },
                    MenuEntry(tr("Contraer todo"), Icons.Outlined.UnfoldLess) { expanded = emptySet() },
                )
            )
        }
        // All apps together, right now and today
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SpeedLine(down = true, bps = totalDown, size = 13f)
            Spacer(Modifier.width(14.dp))
            SpeedLine(down = false, bps = totalUp, size = 13f)
            Spacer(Modifier.weight(1f))
            Text(
                tr("Hoy: %s", formatBytes(rows.sumOf { it.wifiToday + it.mobileToday })),
                fontSize = 12.sp, color = win.sub, maxLines = 1,
            )
        }
        if (compact) {
            NetSortBar(sortId, asc) { id ->
                if (sortId == id) asc = !asc else { sortId = id; asc = id == "name" }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 2.dp)) {
                when {
                    data == null -> EmptyText(tr("Leyendo la red…"))
                    rows.isEmpty() && query.isNotBlank() -> NoMatchText(query)
                    rows.isEmpty() && !reader.statsOk -> EmptyText(tr("Android no dejó leer las estadísticas de red. Monitor necesita root o Shizuku para darse ese permiso."))
                    rows.isEmpty() -> EmptyText(tr("Ninguna app usó la red hoy."))
                    // No item keys: with keys the list follows the top row when it moves (live sorting)
                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        rows.forEach { r ->
                            item {
                                val isOpen = r.key in expanded
                                NetListRow(
                                    r, expanded = isOpen, selected = selKey == r.key,
                                    onToggle = { expanded = if (isOpen) expanded - r.key else expanded + r.key },
                                    onClick = {
                                        selKey = r.key
                                        // A tap opens or closes its connections (nothing else to do on the phone)
                                        if (r.conns.isNotEmpty()) expanded = if (isOpen) expanded - r.key else expanded + r.key
                                    },
                                    onLongClick = { selKey = r.key; menuKey = r.key },
                                    menu = { WinMenu(menuKey == r.key, { menuKey = null }, appMenu(r)) },
                                )
                            }
                            if (r.key in expanded && r.conns.isNotEmpty()) {
                                val list = r.conns.sortedWith(compareBy({ it.state.ordinal }, { it.proto }, { it.remoteIp }, { it.remotePort }, { it.localPort }))
                                itemsIndexed(list) { ci, c ->
                                    val ck = "${r.key}|${c.proto}|${c.local}|${c.remote}"
                                    ConnRow(
                                        c, selected = selKey == ck, last = ci == list.lastIndex, indent = 72.dp,
                                        onClick = { selKey = ck },
                                        onLongClick = { selKey = ck; menuKey = ck },
                                        menu = { WinMenu(menuKey == ck, { menuKey = null }, connMenu(c)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val nameW = nameWidth(maxWidth, cols)
            Column(Modifier.fillMaxSize()) {
                TableHeader(tr("Nombre"), nameW, cols, h, sortId, asc) { id ->
                    if (sortId == id) asc = !asc else {
                        sortId = id; asc = id == "name"
                    }
                }
                when {
                    data == null -> EmptyText(tr("Leyendo la red…"))
                    rows.isEmpty() && query.isNotBlank() -> NoMatchText(query)
                    rows.isEmpty() && !reader.statsOk -> EmptyText(tr("Android no dejó leer las estadísticas de red. Monitor necesita root o Shizuku para darse ese permiso."))
                    rows.isEmpty() -> EmptyText(tr("Ninguna app usó la red hoy."))
                    // No item keys: with keys the list follows the top row when it moves (live sorting)
                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        var rowIndex = 0
                        rows.forEach { r ->
                            val ri = rowIndex++
                            item {
                                TableRow(
                                    nameW, cols, cells(r), h, row = ri,
                                    selected = selKey == r.key,
                                    onClick = { selKey = r.key },
                                    onLongClick = { selKey = r.key; menuKey = r.key },
                                    menu = { WinMenu(menuKey == r.key, { menuKey = null }, appMenu(r)) },
                                ) {
                                    val isOpen = r.key in expanded
                                    Chevron(isOpen, r.conns.isNotEmpty()) {
                                        expanded = if (isOpen) expanded - r.key else expanded + r.key
                                    }
                                    Spacer(Modifier.width(2.dp))
                                    AppIcon(r.icon, r.name)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        r.name, fontSize = 13.sp, color = LocalRowText.current ?: win.text,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (r.key in expanded && r.conns.isNotEmpty()) {
                                val list = r.conns.sortedWith(compareBy({ it.state.ordinal }, { it.proto }, { it.remoteIp }, { it.remotePort }, { it.localPort }))
                                itemsIndexed(list) { ci, c ->
                                    val ck = "${r.key}|${c.proto}|${c.local}|${c.remote}"
                                    ConnRow(
                                        c, selected = selKey == ck, last = ci == list.lastIndex,
                                        onClick = { selKey = ck },
                                        onLongClick = { selKey = ck; menuKey = ck },
                                        menu = { WinMenu(menuKey == ck, { menuKey = null }, connMenu(c)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
