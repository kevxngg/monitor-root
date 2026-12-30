package com.kevxngg.monitorroot

import androidx.compose.ui.semantics.semantics
import android.os.Build

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ===================== SETTINGS =====================

/** The parts Settings is divided into. [color]: tile of the macOS style, where each one has its own. */
enum class SettingsSection(val title: String, val about: String, val icon: ImageVector, val color: Long) {
    GENERAL("General", "Idioma, conexión, página de inicio y velocidad", Ico.Settings, 0xFF8E8E93),
    APPEARANCE("Apariencia", "Estilo, tema, colores y tamaño del texto", Ico.Brush, 0xFF5E5CE6),
    FLOATING("Monitor flotante", "Panel sobre otras apps, widget y botón rápido", Ico.PictureInPicture, 0xFF0A84FF),
    ALERTS("Alertas y batería", "Temperatura, CPU, carga y segundo plano", Ico.Bell, 0xFFE0453A),
    PROCESSES("Procesos y reglas", "Vista de la lista, colores, eficiencia y reglas", Ico.GridView, 0xFFD9730D),
    UPDATES("Actualizaciones y ayuda", "Versiones nuevas, diagnóstico y prueba de FPS", Ico.SystemUpdate, 0xFF248A3D),
    ABOUT("Acerca de", "Tu teléfono, licencia y agradecimientos", Ico.Info, 0xFF636366),
}

/** The open section, null for the list. Outside the page so the guide can open one and a restart comes back to it. */
object SettingsNav {
    var section by mutableStateOf<SettingsSection?>(null)
}

/** One option: where it is, what it is found by and how it is drawn. */
class SettingItem(val section: SettingsSection, val title: String, val words: String, val label: String?, val content: @Composable () -> Unit)

/** Options that have every word of [query] in their name, description or section, with or without accents. */
fun findSettings(items: List<SettingItem>, query: String, sectionName: (SettingsSection) -> String = { tr(it.title) }): List<SettingItem> {
    val words = plain(query).split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    // First the ones found by their name
    return items.filter { i ->
        val text = plain("${i.title} ${i.words} ${sectionName(i.section)}")
        words.all { it in text }
    }.sortedByDescending { i -> plain(i.title).let { t -> words.all { it in t } } }
}

private val MARKS = Regex("\\p{M}+")
private fun plain(s: String) = MARKS.replace(java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD), "").lowercase().replace(Regex("\\s+"), " ").trim()

private class SettingsList {
    val items = ArrayList<SettingItem>()

    /** An option with its control on the right. [label]: small title over it, starts a new group. */
    fun add(
        section: SettingsSection, icon: ImageVector, title: String, about: String, tour: String? = null, label: String? = null,
        onClick: (() -> Unit)? = null, control: @Composable () -> Unit,
    ) {
        items += SettingItem(section, title, about, label) {
            SettingCard(
                icon, title, about,
                modifier = Modifier.then(if (tour != null) Modifier.tourTarget("settings:$tour") else Modifier)
                    .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
                control = control,
            )
        }
    }

    fun custom(section: SettingsSection, title: String, words: String, label: String? = null, content: @Composable () -> Unit) {
        items += SettingItem(section, title, words, label, content)
    }
}

/** Search for a new version by hand, shared by the summary and the Updates section. */
private class UpdateCheck(val ctx: android.content.Context, val scope: kotlinx.coroutines.CoroutineScope, val version: String) {
    var busy by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    var found by mutableStateOf<UpdateInfo?>(null)

    fun run() {
        if (busy) return
        busy = true
        message = tr("Buscando…")
        scope.launch {
            val result = withContext(Dispatchers.IO) { Updater.fetch(ctx.applicationContext) }
            busy = false
            message = when (result) {
                is UpdateResult.Success -> {
                    val info = result.info
                    if (Updater.isOffered(ctx, info, ignoreSkipped = true)) {
                        found = info
                        tr("Versión %s disponible", info.label)
                    } else tr("Ya tienes la última versión (%s)", version)
                }
                is UpdateResult.Failure -> result.message()
            }
        }
    }
}

/** Settings: a list of sections, or every matching option while the search box has text. */
@Composable
fun SettingsPage(snap: Snapshot, query: String) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = remember { Updater.currentVersion(ctx) }
    val updates = remember { UpdateCheck(ctx, scope, version) }
    updates.found?.let { UpdateDialog(it) { updates.found = null } }
    val items = settingItems(updates)
    val section = SettingsNav.section
    val home = rememberScrollState()

    if (query.isNotBlank()) {
        SearchResults(items, query)
        return
    }
    if (!LocalCompact.current) {
        // Room for both: sections on the left, the open one on the right
        val open = section ?: SettingsSection.GENERAL
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.width(300.dp).fillMaxHeight()) { SectionList(home, open, updates) }
            Box(Modifier.width(1.dp).fillMaxHeight().background(win.divider))
            Box(Modifier.weight(1f)) { SectionPage(open, items, snap, onBack = null) }
        }
        return
    }
    androidx.activity.compose.BackHandler(enabled = section != null) { SettingsNav.section = null }
    AnimatedContent(
        section, label = "settings",
        transitionSpec = {
            // A short push: into a section from the end side, back from the start
            val dir = if (targetState != null) 1 else -1
            (slideInHorizontally(tween(200)) { dir * it / 10 } + fadeIn(tween(160))) togetherWith fadeOut(tween(90))
        },
    ) { s ->
        if (s == null) Column(Modifier.fillMaxSize()) { SectionList(home, null, updates) }
        else SectionPage(s, items, snap) { SettingsNav.section = null }
    }
}

@Composable
private fun SectionList(scroll: androidx.compose.foundation.ScrollState, selected: SettingsSection?, updates: UpdateCheck) {
    val win = LocalWin.current
    PageHeader(tr("Configuración")) {}
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsSummary(updates)
        Column(Modifier.fillMaxWidth().clip(corner(10)).background(win.card).border(1.dp, win.border, corner(10))) {
            SettingsSection.entries.forEachIndexed { i, s ->
                if (i > 0) Box(Modifier.padding(start = 62.dp).fillMaxWidth().height(1.dp).background(win.divider))
                val on = s == selected
                Row(
                    Modifier.fillMaxWidth().background(if (on) win.select else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { SettingsNav.section = s }
                        .semantics { if (selected != null) this.selected = on }
                        .heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(s.icon, androidx.compose.ui.graphics.Color(s.color))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr(s.title), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = win.text)
                        Text(tr(s.about), fontSize = 12.sp, color = win.sub, lineHeight = 16.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(Ico.KeyboardArrowRight, null, tint = win.sub, modifier = Modifier.size(16.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** An icon on a square: full colour as in macOS, softly tinted with the accent in the other styles. */
@Composable
fun IconTile(icon: ImageVector, color: androidx.compose.ui.graphics.Color, size: Int = 34) {
    val win = LocalWin.current
    val solid = win.mac
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size / 4).dp)).background(if (solid) color else win.accent.copy(alpha = if (win.dark) 0.18f else 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (solid) androidx.compose.ui.graphics.Color.White else win.accent, modifier = Modifier.size((size * 0.58f).dp))
    }
}

/** What is installed and how it reads the phone, with a button to look for a new version. */
@Composable
private fun SettingsSummary(updates: UpdateCheck) {
    val win = LocalWin.current
    Row(
        Modifier.fillMaxWidth().clip(corner(10)).background(win.card).border(1.dp, win.border, corner(10))
            .clickable { SettingsNav.section = SettingsSection.ABOUT }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppLogo(46)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Monitor Root", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = win.text)
            val access = if (RootShell.basic) tr("Básico") else if (RootShell.viaShizuku) tr("Shizuku") else tr("Root")
            Text("${tr("Versión")} ${updates.version} · $access", fontSize = 12.sp, color = win.sub, lineHeight = 16.sp)
            updates.message?.let { Text(it, fontSize = 12.sp, color = win.accent, lineHeight = 16.sp) }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(44.dp).clip(corner(8)).clickable(enabled = !updates.busy) { updates.run() },
            contentAlignment = Alignment.Center,
        ) {
            if (updates.busy) CircularProgressIndicator(Modifier.size(18.dp), color = win.accent, strokeWidth = 2.dp)
            else Icon(Ico.Refresh, tr("Buscar actualizaciones"), tint = win.accent, modifier = Modifier.size(20.dp))
        }
    }
}

/** A section with its name on top. [onBack] null: the list is next to it and no way back is needed. */
@Composable
private fun SectionPage(section: SettingsSection, items: List<SettingItem>, snap: Snapshot, onBack: (() -> Unit)?) {
    val win = LocalWin.current
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = if (onBack == null) 16.dp else 4.dp, end = 8.dp, top = 6.dp, bottom = 2.dp).heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) Box(Modifier.size(44.dp).clip(corner(4)).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                Icon(Ico.ArrowBack, tr("Volver"), tint = win.text, modifier = Modifier.size(20.dp))
            }
            Text(tr(section.title), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = win.text)
        }
        key(section) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (section == SettingsSection.ABOUT) AboutContent(snap)
                else {
                    val own = items.filter { it.section == section }
                    // An option with a label starts a new card
                    val groups = ArrayList<ArrayList<SettingItem>>()
                    own.forEach { if (groups.isEmpty() || it.label != null) groups.add(arrayListOf(it)) else groups.last().add(it) }
                    groups.forEach { g ->
                        g.first().label?.let { SectionLabel(it) }
                        SettingsGroup(g.map { it.content })
                    }
                    val note = when (section) {
                        SettingsSection.ALERTS -> tr("Las alertas se revisan cada pocos minutos, también con la app cerrada.")
                        SettingsSection.PROCESSES -> tr("Para elegir las columnas de una pestaña, mantén pulsado el título de una columna o usa Más → Columnas…")
                        else -> null
                    }
                    note?.let { Text(it, fontSize = 12.sp, color = win.sub, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 4.dp)) }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** The options found, ready to use right there, under the name of their section. */
@Composable
private fun SearchResults(items: List<SettingItem>, query: String) {
    val win = LocalWin.current
    val found = findSettings(items, query)
    Column(Modifier.fillMaxSize()) {
        PageHeader(tr("Configuración")) {}
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (found.isEmpty()) Text(tr("Ningún ajuste coincide con «%s».", query.trim()), fontSize = 13.sp, color = win.sub, modifier = Modifier.padding(4.dp))
            found.groupBy { it.section }.forEach { (s, list) ->
                key(s) {
                    SectionLabel(tr(s.title))
                    SettingsGroup(list.map { i -> { key(i.title) { i.content() } } })
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Every option, in the order it is shown inside its section. */
@Composable
private fun settingItems(updates: UpdateCheck): List<SettingItem> {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var diagOpen by remember { mutableStateOf(false) }
    if (diagOpen) DiagDialog { diagOpen = false }
    var themes by remember { mutableStateOf(false) }
    if (themes) ThemeDialog(Prefs.uiStyle != UiStyles.MACOS && isSystemInDarkTheme()) { themes = false }
    var accents by remember { mutableStateOf(false) }
    if (accents) AccentDialog { accents = false }
    var fpsTesting by remember { mutableStateOf(false) }
    var fpsReport by remember { mutableStateOf<String?>(null) }
    fpsReport?.let { FpsReportDialog(it) { fpsReport = null } }

    // The app is drawn again from scratch and comes back to this section
    fun restart() {
        (ctx as? android.app.Activity)?.let { a ->
            a.intent.putExtra("page", "settings")
            a.recreate()
        }
    }

    val l = SettingsList()

    // ---- General ----
    val general = SettingsSection.GENERAL
    l.add(general, Ico.Language, tr("Idioma"), tr("Idioma de la aplicación"), tour = "lang") {
        val codes = listOf("") + I18n.LANGS.map { it.first }
        // Its own name, and below what it is called in the current language
        val names = listOf(tr("Usar idioma del sistema")) + I18n.LANGS.map { (code, own, _) ->
            val here = I18n.nameOf(code)
            if (here.equals(own, ignoreCase = true)) own else "$own\n$here"
        }
        WinDropdown(names, codes.indexOf(Prefs.language).coerceAtLeast(0)) {
            Prefs.language = codes[it]
            Prefs.save()
            I18n.apply(Prefs.language)
        }
    }
    l.add(
        general, Ico.AdminPanelSettings, tr("Conexión"),
        if (RootShell.viaShizuku) tr("Shizuku: lectura del sistema. El modo de energía y los ajustes de CPU y GPU necesitan root.")
        else if (RootShell.basic) tr("Básico: solo lo que Android muestra a cualquier app. Con Shizuku o root se ven todos los procesos y sensores.")
        else tr("Root: todas las funciones."),
        tour = "access",
    ) {
        WinDropdown(listOf(tr("Root"), tr("Shizuku"), tr("Básico")), Prefs.accessMode.coerceIn(0, 2)) {
            if (it != Prefs.accessMode.coerceIn(0, 2)) {
                Prefs.accessMode = it
                Prefs.save()
                // Restart the app to connect using the chosen mode (the old shell is closed off
                // the main thread: closing waits for any command in progress)
                val activity = ctx as? android.app.Activity
                Thread {
                    RootShell.reset()
                    activity?.runOnUiThread { activity.recreate() }
                }.start()
            }
        }
    }
    l.add(general, Ico.Home, tr("Página de inicio predeterminada"), tr("La página que se abre al iniciar la app")) {
        WinDropdown(Page.entries.filter { it != Page.SETTINGS }.map { tr(it.title) }, Prefs.startPage) { Prefs.startPage = it; Prefs.save() }
    }
    l.add(general, Ico.Timer, tr("Velocidad de actualización en tiempo real"), tr("Cada cuánto se actualizan los datos")) {
        WinDropdown(listOf(tr("Alta (0,5 s)"), tr("Normal (1 s)"), tr("Baja (4 s)"), tr("En pausa")), Prefs.speed) { Prefs.speed = it; Prefs.save() }
    }

    // ---- Appearance ----
    val look = SettingsSection.APPEARANCE
    l.add(look, Ico.Dashboard, tr("Estilo de interfaz"), tr("Cambia el diseño de toda la app. Se reinicia para aplicarlo."), tour = "style") {
        WinDropdown(UiStyles.NAMES, Prefs.uiStyle.coerceIn(0, UiStyles.NAMES.size - 1)) {
            if (it != Prefs.uiStyle) { Prefs.uiStyle = it; Prefs.save(); restart() }
        }
    }
    l.add(look, Ico.Palette, tr("Tema de la aplicación"), Themes.name(Prefs.theme), tour = "theme", onClick = { themes = true }) {
        TextButton(onClick = { themes = true }) { Text(tr("Cambiar")) }
    }
    l.add(look, Ico.Colorize, tr("Color de acento"), tr("Botones, selección y detalles de toda la app"), tour = "accent", onClick = { accents = true }) {
        AccentButton { accents = true }
    }
    if (Prefs.uiStyle != UiStyles.WINDOWS) {
        l.add(look, Ico.ShowChart, tr("Gráficos continuos"), tr("Las curvas se deslizan entre lecturas. Apágalo para gastar menos batería."), tour = "smooth") {
            WinSwitch(Prefs.smoothCharts) { Prefs.smoothCharts = it; Prefs.save() }
        }
    }
    l.add(look, Ico.FormatSize, tr("Tamaño del texto"), tr("Agranda los textos de la app")) {
        WinDropdown(listOf(tr("Normal"), tr("Grande"), tr("Muy grande")), Prefs.fontSize.coerceIn(0, FontScale.LEVELS.size - 1)) {
            // The size is applied when the screen is created
            if (it != Prefs.fontSize) { Prefs.fontSize = it; Prefs.save(); restart() }
        }
    }

    // ---- Floating monitor ----
    val panel = SettingsSection.FLOATING
    l.add(panel, Ico.PictureInPicture, tr("Monitor flotante"), tr("Muestra CPU, GPU, RAM, temperatura y FPS encima de otras apps")) {
        WinSwitch(OverlayState.running) { on ->
            val app = ctx.applicationContext
            scope.launch(Dispatchers.IO) {
                if (on) {
                    if (!OverlayControl.start(app)) OverlayControl.openPermissionSettings(app)
                } else OverlayControl.stop(app)
            }
        }
    }
    l.add(panel, Ico.ViewAgenda, tr("Diseño del monitor flotante"), tr("También puedes tocar la esquina del panel para cambiar de diseño."), label = tr("Apariencia")) {
        WinDropdown(
            listOf(tr("Panel completo"), tr("Compacto"), tr("Gamer"), tr("Retro"), tr("Barra")),
            Prefs.panelStyle.coerceIn(0, PanelLook.STYLES - 1),
        ) { Prefs.panelStyle = it; Prefs.save() }
    }
    l.custom(panel, tr("Datos del monitor flotante"), "CPU GPU RAM FPS " + tr("Temperatura") + " " + tr("Red") + " " + tr("Batería")) { PanelItemsCard() }
    l.add(panel, Ico.Palette, tr("Color del monitor flotante"), tr("Un solo color para todo, o los colores originales")) {
        WinDropdown(PanelLook.accentNames.map { tr(it) }, Prefs.panelColor.coerceIn(0, PanelLook.accentNames.size - 1)) { Prefs.panelColor = it; Prefs.save() }
    }
    l.add(panel, Ico.FormatColorFill, tr("Fondo del monitor flotante"), tr("El de cada diseño, negro o claro")) {
        WinDropdown(PanelLook.backgrounds.map { tr(it) }, Prefs.panelBg.coerceIn(0, PanelLook.backgrounds.size - 1)) { Prefs.panelBg = it; Prefs.save() }
    }
    l.add(panel, Ico.Opacity, tr("Transparencia"), tr("Qué tan transparente es el panel flotante")) {
        WinDropdown(listOf(tr("Baja"), tr("Media"), tr("Alta")), Prefs.overlayOpacity) { Prefs.overlayOpacity = it; Prefs.save() }
    }
    l.add(
        panel, Ico.Widgets, tr("Widget"),
        tr("CPU, RAM, temperatura y batería en la pantalla de inicio. También puedes añadirlo desde los widgets de tu teléfono."), label = tr("Accesos rápidos"),
    ) { TextButton(onClick = { pinWidget(ctx) }) { Text(tr("Añadir")) } }
    l.add(
        panel, Ico.Tune, tr("Botón de ajustes rápidos"),
        if (Build.VERSION.SDK_INT >= 33) tr("Enciende o apaga el monitor flotante desde el panel de notificaciones.")
        else tr("Edita el panel de ajustes rápidos y arrastra el botón Monitor."),
    ) { if (Build.VERSION.SDK_INT >= 33) TextButton(onClick = { addTile(ctx) }) { Text(tr("Añadir")) } }

    // ---- Alerts and battery ----
    val alerts = SettingsSection.ALERTS
    l.add(alerts, Ico.Thermostat, tr("Temperatura alta"), tr("Avisa si el teléfono supera esta temperatura."), label = tr("Alertas")) {
        AlertControl(Prefs.TEMP_LIMITS.map { "$it °C" }, Prefs.alertTempLimit, { Prefs.alertTempLimit = it }, Prefs.alertTemp) { Prefs.alertTemp = it }
    }
    l.add(alerts, Ico.Memory, tr("CPU en segundo plano"), tr("Avisa si una app usa mucha CPU sin estar en pantalla, con un botón para finalizarla.")) {
        AlertControl(Prefs.CPU_LIMITS.map { "$it %" }, Prefs.alertCpuLimit, { Prefs.alertCpuLimit = it }, Prefs.alertCpu) { Prefs.alertCpu = it }
    }
    l.add(alerts, Ico.BatteryChargingFull, tr("Límite de carga"), tr("Avisa cuando la batería llega a este nivel mientras carga.")) {
        AlertControl(Prefs.CHARGE_LIMITS.map { "$it %" }, Prefs.alertChargeLimit, { Prefs.alertChargeLimit = it }, Prefs.alertCharge) { Prefs.alertCharge = it }
    }
    l.custom(alerts, tr("Sin restricciones de batería"), tr("CPU en segundo plano"), label = tr("Batería")) { BackgroundUseCard() }

    // ---- Processes and rules ----
    val procs = SettingsSection.PROCESSES
    l.add(procs, Ico.Category, tr("Agrupar por tipo"), tr("Separa aplicaciones, procesos en segundo plano y de Android"), label = tr("Opciones de vista")) {
        WinSwitch(Prefs.groupByType) { Prefs.groupByType = it; Prefs.save() }
    }
    l.add(procs, Ico.Badge, tr("Mostrar nombres de paquete"), tr("Muestra com.ejemplo.app en lugar del nombre de la app")) {
        WinSwitch(Prefs.showPackageNames) { Prefs.showPackageNames = it; Prefs.save() }
    }
    l.custom(procs, tr("Colores de procesos"), tr("Colorea las filas de Procesos y Detalles según el tipo de proceso.")) { ProcColorsCard() }
    l.add(procs, Ico.Eco, tr("Apps en modo de eficiencia"), tr("%d apps con prioridad baja", Prefs.efficiency.size), label = tr("Reglas por app")) {
        TextButton(enabled = Prefs.efficiency.isNotEmpty(), onClick = {
            // Really undo it: normal priority and active bucket again, not just forget the list
            val pkgs = Prefs.efficiency
            Prefs.efficiency = emptySet(); Prefs.save()
            Thread {
                pkgs.forEach { pkg -> Actions.setEfficiency(pkg, emptyList(), false) }
                Actions.normalPriority(pkgs)
            }.start()
        }) { Text(tr("Quitar todas")) }
    }
    l.add(
        procs, Ico.Tune, tr("Apps con regla"),
        tr("%d apps con prioridad o núcleos propios. Se crean en el menú de cada app, en Procesos.", Rules.all.size), tour = "rules",
    ) { TextButton(enabled = Rules.all.isNotEmpty(), onClick = { Thread { Rules.clear() }.start() }) { Text(tr("Quitar todas")) } }

    // ---- Updates and help ----
    val help = SettingsSection.UPDATES
    l.add(help, Ico.SystemUpdate, tr("Buscar actualizaciones al abrir"), tr("Avisa cuando hay una versión nueva en GitHub"), label = tr("Actualizaciones")) {
        WinSwitch(Prefs.autoUpdate) { Prefs.autoUpdate = it; Prefs.save() }
    }
    l.add(help, Ico.Update, tr("Buscar ahora"), updates.message ?: tr("Versión instalada: %s", updates.version)) {
        TextButton(enabled = !updates.busy, onClick = { updates.run() }) { Text(tr("Comprobar")) }
    }
    l.add(
        help, Ico.BugReport, tr("Informe de diagnóstico"),
        tr("Comprueba qué funciones van bien en este teléfono y guarda lo que falla, para enviarlo si algo no va bien. No se envía nada solo."),
        tour = "diag", label = tr("Ayuda"),
    ) { TextButton(onClick = { diagOpen = true }) { Text(tr("Ver")) } }
    l.add(help, Ico.Speed, tr("Probar medición de FPS"), tr("Comprueba qué métodos de medición funcionan en este teléfono.")) {
        TextButton(enabled = !fpsTesting, onClick = {
            fpsTesting = true
            scope.launch {
                fpsReport = withContext(Dispatchers.IO) { if (RootShell.open()) QuickStats.diagnoseFps() else tr("Sin acceso root") }
                fpsTesting = false
            }
        }) { Text(if (fpsTesting) tr("Probando…") else tr("Probar")) }
    }
    return l.items
}

/** The limit of an alert and its switch. */
@Composable
private fun AlertControl(options: List<String>, limit: Int, onLimit: (Int) -> Unit, on: Boolean, onSwitch: (Boolean) -> Unit) {
    // With large text the controls already have a line of their own
    if (LocalCompact.current && LocalDensity.current.fontScale > 1.1f) {
        WinDropdown(options, limit) { onLimit(it); Prefs.save() }
        Spacer(Modifier.width(10.dp))
        WinSwitch(on) { onSwitch(it); Prefs.save() }
        return
    }
    // One over the other: side by side they leave the text too narrow on a phone
    Column(horizontalAlignment = Alignment.End) {
        WinSwitch(on) { onSwitch(it); Prefs.save() }
        WinDropdown(options, limit) { onLimit(it); Prefs.save() }
    }
}

@Composable
private fun FpsReportDialog(report: String, onDismiss: () -> Unit) {
    val win = LocalWin.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Probar medición de FPS"), fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(tr("Abre un juego, vuelve aquí y prueba de nuevo para comparar."), fontSize = 12.sp, color = win.sub, lineHeight = 16.sp)
                Spacer(Modifier.height(8.dp))
                Text(report, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = win.text)
            }
        },
        confirmButton = {
            TextButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(report)) }) { Text(tr("Copiar información")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cerrar")) } },
    )
}

/** Monitor without Android's battery restrictions, only if the user wants it. */
@Composable
private fun BackgroundUseCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(BackgroundUse.unrestricted(ctx)) }
    // It can also be changed in Android's settings: read again on coming back
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.currentStateFlow.collect { if (it == androidx.lifecycle.Lifecycle.State.RESUMED) on = BackgroundUse.unrestricted(ctx) }
    }
    SettingCard(
        Ico.BatterySaver, tr("Sin restricciones de batería"),
        tr("Android no frena a Monitor en segundo plano: alertas e historial más puntuales, con algo más de consumo. Monitor no lo cambia por su cuenta."),
    ) {
        WinSwitch(on) { want ->
            if (RootShell.basic) BackgroundUse.openSettings(ctx)
            else scope.launch { on = withContext(Dispatchers.IO) { BackgroundUse.set(ctx.applicationContext, want) } }
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LocalWin.current.text, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

/** Which data the compact and bar styles of the floating monitor show. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanelItemsCard() {
    val win = LocalWin.current
    val names = mapOf(
        "cpu" to "CPU", "gpu" to "GPU", "ram" to "RAM", "temp" to tr("Temperatura"),
        "fps" to "FPS", "net" to tr("Red"), "batt" to tr("Batería"),
    )
    Column(
        Modifier
            .fillMaxWidth()
            .settingSurface()
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Ico.Checklist, null, tint = win.text, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Datos del monitor flotante"), fontSize = 14.sp, color = win.text)
                Text(tr("Qué muestran los diseños Compacto y Barra. Quita lo que no uses para que ocupe menos."), fontSize = 12.sp, color = win.sub, lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            Modifier.padding(start = 34.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PanelLook.ITEMS.forEach { key ->
                val on = key in Prefs.panelItems
                // The last one left cannot be turned off: an empty panel would show nothing
                val locked = on && Prefs.panelItems.size == 1
                Row(
                    Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (on) win.accent.copy(alpha = 0.16f) else win.content)
                        .border(1.dp, if (on) win.accent else win.border, RoundedCornerShape(18.dp))
                        .toggleable(value = on, enabled = !locked, role = Role.Checkbox) {
                            Prefs.panelItems = PanelLook.toggle(Prefs.panelItems, key); Prefs.save()
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (on) {
                        Icon(Ico.Check, null, tint = win.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(names[key] ?: key, fontSize = 13.sp, color = if (on) win.text else win.sub)
                }
            }
        }
    }
}

/** true inside a [SettingsGroup], which draws the card for all its options. */
private val LocalSettingGroup = staticCompositionLocalOf { false }

/** An option on its own is a card; inside a group it is one of its rows. */
@Composable
fun Modifier.settingSurface(): Modifier {
    if (LocalSettingGroup.current) return this
    val win = LocalWin.current
    return clip(corner(6)).background(win.card).border(1.dp, win.border, corner(6))
}

/** Several options in one card, with a line between them. */
@Composable
fun SettingsGroup(items: List<@Composable () -> Unit>) {
    val win = LocalWin.current
    Column(Modifier.fillMaxWidth().clip(corner(10)).background(win.card).border(1.dp, win.border, corner(10))) {
        CompositionLocalProvider(LocalSettingGroup provides true) {
            items.forEachIndexed { i, item ->
                if (i > 0) Box(Modifier.padding(start = 48.dp).fillMaxWidth().height(1.dp).background(win.divider))
                item()
            }
        }
    }
}

@Composable
fun SettingCard(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier, control: @Composable () -> Unit) {
    val win = LocalWin.current
    // Phone with large text: the control goes below, so the text keeps the card's full width
    val stacked = LocalCompact.current && LocalDensity.current.fontScale > 1.1f
    val card = modifier
        .fillMaxWidth()
        .settingSurface()
        // Title, description and control are read together by TalkBack
        .semantics(mergeDescendants = true) {}
        .padding(horizontal = 14.dp, vertical = 12.dp)
    if (stacked) {
        Column(card) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = win.sub, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Text(title, fontSize = 14.sp, color = win.text, lineHeight = 19.sp, modifier = Modifier.weight(1f))
            }
            Text(subtitle, fontSize = 12.sp, color = win.sub, lineHeight = 16.sp, modifier = Modifier.padding(start = 34.dp))
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                control()
            }
        }
        return
    }
    Row(card, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = win.sub, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = win.text, lineHeight = 19.sp)
            Text(subtitle, fontSize = 12.sp, color = win.sub, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(8.dp))
        control()
    }
}

@Composable
fun WinDropdown(options: List<String>, selected: Int, enabled: Boolean = true, onSelect: (Int) -> Unit) {
    val win = LocalWin.current
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                // Narrow on phones; with large text the control sits on its own line (SettingCard), so it can be wider
                .widthIn(max = if (LocalCompact.current && LocalDensity.current.fontScale <= 1.1f) 132.dp else 170.dp)
                .clip(corner(4))
                .background(win.content)
                .border(1.dp, win.border, corner(4))
                .clickable(enabled = enabled) { open = true }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                options.getOrElse(selected) { "" }, fontSize = 13.sp, color = if (enabled) win.text else win.sub,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            Icon(Ico.KeyboardArrowDown, null, tint = win.sub, modifier = Modifier.size(16.dp))
        }
        WinMenu(open, { open = false }, options.mapIndexed { i, o -> MenuEntry(o, checked = i == selected) { onSelect(i) } })
    }
}

@Composable
fun WinSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?) {
    val win = LocalWin.current
    Switch(
        checked = checked,
        onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedTrackColor = win.accent,
            checkedThumbColor = if (win.dark) win.mica else win.card,
            uncheckedTrackColor = win.content,
            uncheckedBorderColor = win.sub,
            uncheckedThumbColor = win.sub,
        ),
    )
}

// ===================== RUN NEW TASK =====================

@Composable
fun RunTaskDialog(onDismiss: () -> Unit) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var admin by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppMeta>>(emptyList()) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            Apps.launchablePackages().mapNotNull { Apps.meta(it) }.sortedBy { it.label.lowercase() }
        }
    }
    val suggestions = if (text.isBlank()) emptyList() else apps.filter {
        it.label.contains(text, true) || it.pkg.contains(text, true)
    }.take(5)

    fun launch(pkg: String): Boolean {
        val i = Apps.pm()?.getLaunchIntentForPackage(pkg) ?: return false
        ctx.startActivity(i)
        return true
    }

    fun submit() {
        val t = text.trim()
        if (t.isEmpty()) return
        val exact = apps.firstOrNull { it.pkg == t || it.label.equals(t, true) }
        if (exact != null && launch(exact.pkg)) {
            onDismiss()
            return
        }
        running = true
        scope.launch {
            output = withContext(Dispatchers.IO) { Actions.runCommand(t, admin) }
            running = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Crear nueva tarea"), fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    tr("Escribe el nombre de una app para abrirla, o un comando para ejecutarlo."),
                    fontSize = 13.sp, color = win.sub,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; output = null },
                    label = { Text(tr("Abrir")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                suggestions.forEach { a ->
                    Row(
                        Modifier.fillMaxWidth().clip(corner(4)).clickable { if (launch(a.pkg)) onDismiss() }.padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(a.icon, a.label, 20.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(a.label, fontSize = 13.sp, color = win.text)
                            Text(a.pkg, fontSize = 11.sp, color = win.sub, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().clickable { admin = !admin }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = admin, onCheckedChange = { admin = it })
                    Text(tr("Crear esta tarea con privilegios de administrador (root)"), fontSize = 13.sp, color = win.text)
                }
                if (running) Text(tr("Ejecutando…"), fontSize = 12.sp, color = win.sub, lineHeight = 16.sp)
                output?.let {
                    Text(
                        it, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = win.text,
                        modifier = Modifier.fillMaxWidth().background(win.content).padding(8.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(enabled = !running && text.isNotBlank(), onClick = { submit() }) { Text(tr("Aceptar")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cerrar")) } },
    )
}

private fun pinWidget(ctx: android.content.Context) {
    val manager = android.appwidget.AppWidgetManager.getInstance(ctx)
    if (manager.isRequestPinAppWidgetSupported) {
        manager.requestPinAppWidget(android.content.ComponentName(ctx, MonitorWidget::class.java), null, null)
    }
}

private fun addTile(ctx: android.content.Context) {
    if (Build.VERSION.SDK_INT < 33) return
    try {
        ctx.getSystemService(android.app.StatusBarManager::class.java)?.requestAddTileService(
            android.content.ComponentName(ctx, MonitorTileService::class.java),
            tr("Monitor flotante"),
            android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_fg),
            ctx.mainExecutor,
        ) { }
    } catch (_: Exception) {
    }
}
