package com.kevxngg.monitorroot

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

class StartRow(
    val pkg: String,
    val label: String,
    val icon: ImageBitmap?,
    val publisher: String,
    val comps: List<ComponentName>,
    val enabledCount: Int,
    val system: Boolean,
) {
    val enabled get() = enabledCount > 0
}

/** [own]: Monitor's package. Its row only counts [BootReceiver]: WorkManager's own boot receiver is managed by WorkManager. */
private fun loadStartup(own: String): List<StartRow> {
    val pm = Apps.pm() ?: return emptyList()
    val byPkg = LinkedHashMap<String, MutableMap<ComponentName, Boolean>>()
    StartupGuard.BOOT_ACTIONS.forEach { action ->
        @Suppress("DEPRECATION")
        val list = pm.queryBroadcastReceivers(Intent(action), PackageManager.MATCH_DISABLED_COMPONENTS)
        list.forEach { ri ->
            val ai = ri.activityInfo ?: return@forEach
            if (ai.packageName == own && ai.name != BootReceiver::class.java.name) return@forEach
            val cn = ComponentName(ai.packageName, ai.name)
            val enabled = when (pm.getComponentEnabledSetting(cn)) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> ai.enabled
                else -> false
            }
            byPkg.getOrPut(ai.packageName) { LinkedHashMap() }[cn] = enabled
        }
    }
    return byPkg.mapNotNull { (pkg, comps) ->
        val m = Apps.meta(pkg) ?: return@mapNotNull null
        StartRow(
            pkg = pkg,
            label = m.label,
            icon = m.icon,
            publisher = if (m.system) tr("Sistema") else Apps.installerLabel(pkg) ?: tr("Desconocido"),
            comps = comps.keys.toList(),
            enabledCount = comps.values.count { it },
            system = m.system,
        )
    }
}

/**
 * Start-up apps as a plain list, one switch per app: on a phone it reads better than a table and
 * the choice is a single tap. Turned-off apps are watched ([StartupGuard]) and can be hibernated.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StartupPage(s: Snapshot, query: String, onRun: () -> Unit) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<List<StartRow>?>(null) }
    var hibernated by remember { mutableStateOf<Set<String>>(emptySet()) }
    var counts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var reload by remember { mutableIntStateOf(0) }
    var showSystem by remember { mutableStateOf(false) }
    var guardOn by remember { mutableStateOf(StartupGuard.enabled(ctx)) }
    var menuPkg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<Set<String>>(emptySet()) }
    // Android does not let the "shell" user (Shizuku) change other apps' components or hibernate them
    val rootOnly = RootShell.viaShizuku

    LaunchedEffect(reload) {
        withContext(Dispatchers.IO) {
            // Apps that turned themselves back on are turned off again before the list is shown
            runCatching { StartupGuard.enforce(ctx, atBoot = false) }
                .onFailure { Diag.log("startup", "guard: ${it.javaClass.simpleName}: ${it.message}") }
            val list = runCatching { loadStartup(ctx.packageName) }
                .onFailure { Diag.log("startup", "list: ${it.javaClass.simpleName}: ${it.message}") }
                .getOrDefault(emptyList())
            // Apps already turned off before 4.7 are kept off too
            StartupGuard.seedOnce(ctx, list.filter { !it.system && !it.enabled }.map { it.pkg })
            // Only the apps hibernated from Monitor are asked: one command per app is slow.
            // Opening an app wakes it, so the remembered list is checked against the system;
            // an app is forgotten only when the system clearly says it is awake.
            val remembered = StartupGuard.hibernated(ctx)
            val states = if (remembered.isEmpty() || RootShell.viaShizuku) null else StartupGuard.hibernatedNow(remembered)
            states?.filterValues { !it }?.keys?.forEach { StartupGuard.rememberHibernated(ctx, it, false) }
            hibernated = if (states == null) remembered else remembered.filter { states[it] != false }.toSet()
            counts = StartupGuard.counts(ctx)
            data = list
        }
    }

    val rows = remember(data, query, showSystem) {
        (data ?: emptyList())
            .filter { (showSystem || !it.system) && matches(query, it.label, it.pkg, it.publisher) }
            .sortedWith(compareBy({ !it.enabled }, { it.label.lowercase() }))
    }

    fun setEnabled(r: StartRow, on: Boolean) {
        busy = busy + r.pkg
        scope.launch(Dispatchers.IO) { try {
            val own = SelfStartup.isOwn(r.pkg, ctx)
            if (own) {
                // Monitor itself: without `pm`, which would force-stop the app while changing it
                runCatching { SelfStartup.set(ctx, on) }
            } else {
                val verb = if (on) "enable" else "disable"
                RootShell.run(r.comps.joinToString("; ") { "pm $verb ${Actions.q("${it.packageName}/${it.className}")}" })
            }
            val fresh = runCatching { loadStartup(ctx.packageName) }.getOrNull()
            // Read back: only says it worked if the system really changed it
            val now = fresh?.firstOrNull { it.pkg == r.pkg }?.enabled
            // Turning off is remembered even when only part of it worked: the guard finishes it later
            if (!own && (now == on || !on)) StartupGuard.remember(ctx, r.pkg, off = !on)
            counts = StartupGuard.counts(ctx)
            if (fresh != null) data = fresh
            Feedback.show(
                when (now) {
                    on -> if (on) tr("%s se iniciará con el teléfono", r.label) else tr("%s ya no se iniciará con el teléfono", r.label)
                    else -> tr("No se pudo cambiar %s", r.label)
                },
                ok = now == on,
            )
        } finally { busy = busy - r.pkg } }
    }

    fun setHibernated(r: StartRow, on: Boolean) {
        busy = busy + r.pkg
        scope.launch(Dispatchers.IO) {
            val ok = runCatching { StartupGuard.hibernate(r.pkg, on) }.getOrDefault(false)
            if (ok) {
                StartupGuard.rememberHibernated(ctx, r.pkg, on)
                hibernated = if (on) hibernated + r.pkg else hibernated - r.pkg
            }
            busy = busy - r.pkg
            Feedback.show(
                when {
                    !ok -> tr("No se pudo cambiar %s", r.label)
                    on -> tr("%s está hibernada: no se abrirá sola hasta que la abras tú", r.label)
                    else -> tr("%s ya no está hibernada", r.label)
                },
                ok = ok,
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader(tr("Aplicaciones de arranque")) {
            CmdButton(Icons.Outlined.AddBox, tr("Ejecutar nueva tarea"), onClick = onRun)
            CmdMore(
                listOf(
                    MenuEntry(tr("Mostrar apps del sistema"), checked = showSystem) { showSystem = !showSystem },
                    MenuEntry(tr("Mantener deshabilitadas"), checked = guardOn, enabled = !rootOnly) {
                        guardOn = !guardOn
                        StartupGuard.setEnabled(ctx, guardOn)
                        if (guardOn) reload++
                    },
                    MenuEntry(tr("Actualizar"), Icons.Outlined.Refresh) { reload++ },
                )
            )
        }
        val bootAt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, I18n.locale())
            .format(Date(System.currentTimeMillis() - s.uptimeSec * 1000))
        var bootSeconds by remember { mutableStateOf<Float?>(null) }
        LaunchedEffect(Unit) { bootSeconds = withContext(Dispatchers.IO) { DeviceInfo.get(s.disk?.name).bootSeconds } }
        Text(
            tr("Último arranque: %s", bootAt) + (bootSeconds?.let { "  ·  " + tr("Tiempo de arranque: %s s", "%.1f".format(it)) } ?: ""),
            fontSize = 12.sp, color = win.sub, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
        )
        Text(
            when {
                rootOnly -> tr("Con Shizuku solo se puede cambiar Monitor. Las demás apps necesitan root.")
                guardOn -> tr("Algunas apps vuelven a activarse solas. Monitor las desactiva otra vez. Si una sigue volviendo, hibérnala: no se abrirá hasta que la abras tú.")
                else -> tr("Algunas apps vuelven a activarse solas. Activa “Mantener deshabilitadas” en Más para que Monitor las desactive otra vez.")
            },
            fontSize = 12.sp, lineHeight = 16.sp, color = win.sub, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        )
        when {
            data == null -> EmptyText(tr("Buscando apps que se inician con el teléfono…"))
            rows.isEmpty() && query.isNotBlank() -> NoMatchText(query)
            rows.isEmpty() -> EmptyText(tr("No hay aplicaciones de arranque para mostrar."))
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(rows, key = { it.pkg }) { r ->
                    val own = SelfStartup.isOwn(r.pkg, ctx)
                    val canChange = (!rootOnly || own) && r.pkg !in busy
                    val isHib = r.pkg in hibernated
                    val back = counts[r.pkg] ?: 0
                    val state = buildList {
                        add(
                            when {
                                r.enabledCount == 0 -> tr("Deshabilitado")
                                r.enabledCount < r.comps.size -> tr("Parcial")
                                else -> tr("Habilitado")
                            }
                        )
                        if (isHib) add(tr("Hibernada"))
                        if (back == 1) add(tr("Se reactivó sola 1 vez")) else if (back > 1) add(tr("Se reactivó sola %d veces", back))
                    }.joinToString("  ·  ")
                    Box {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(corner(8))
                                .background(win.card)
                                .border(1.dp, win.border, corner(8))
                                .combinedClickable(onClick = { if (canChange) setEnabled(r, !r.enabled) }, onLongClick = { menuPkg = r.pkg })
                                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(r.icon, r.label, 32.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(r.label, fontSize = 14.sp, color = win.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(r.publisher, fontSize = 12.sp, color = win.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(state, fontSize = 12.sp, color = if (r.enabled) win.accent else win.sub, maxLines = 2)
                            }
                            Spacer(Modifier.width(6.dp))
                            Box(Modifier.semantics { contentDescription = r.label }) {
                                WinSwitch(r.enabled, if (canChange) ({ on -> setEnabled(r, on) }) else null)
                            }
                            IconButton(onClick = { menuPkg = r.pkg }) {
                                Icon(Icons.Outlined.MoreVert, tr("Más"), tint = win.sub, modifier = Modifier.size(20.dp))
                            }
                        }
                        WinMenu(
                            menuPkg == r.pkg, { menuPkg = null },
                            listOfNotNull(
                                MenuEntry(
                                    (if (r.enabled) tr("Deshabilitar") else tr("Habilitar")) +
                                        (if (rootOnly && !own) " (${tr("solo con root")})" else ""),
                                    if (r.enabled) Icons.Outlined.DoNotDisturbOn else Icons.Outlined.CheckCircle,
                                    enabled = canChange,
                                ) { setEnabled(r, !r.enabled) },
                                // Hibernating Monitor itself would stop its own background checks
                                if (own) null else MenuEntry(
                                    (if (isHib) tr("Despertar") else tr("Hibernar")) + (if (rootOnly) " (${tr("solo con root")})" else ""),
                                    Icons.Outlined.Bedtime,
                                    enabled = !rootOnly && r.pkg !in busy,
                                ) { setHibernated(r, !isHib) },
                                MenuEntry(tr("Información de la app"), Icons.Outlined.Info) { openAppInfo(ctx, r.pkg) },
                                MenuEntry(tr("Buscar en línea"), Icons.Outlined.Search) { searchOnline(ctx, r.label) },
                            ),
                        )
                    }
                }
            }
        }
    }
}
