package com.kevxngg.monitorroot

import androidx.compose.ui.semantics.semantics
import android.os.Build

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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

@Composable
fun SettingsPage(onVerified: (UpdateInfo) -> Unit = {}) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val build = remember { Updater.currentBuild(ctx) }
    val version = remember { Updater.currentVersion(ctx) }
    var checking by remember { mutableStateOf(false) }
    var checkMsg by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<UpdateInfo?>(null) }
    found?.let { UpdateDialog(it) { found = null } }
    var diagOpen by remember { mutableStateOf(false) }
    if (diagOpen) DiagDialog { diagOpen = false }
    var showAbout by remember { mutableStateOf(false) }
    var fpsTesting by remember { mutableStateOf(false) }
    var fpsReport by remember { mutableStateOf<String?>(null) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    fpsReport?.let { report ->
        AlertDialog(
            onDismissRequest = { fpsReport = null },
            title = { Text(tr("Probar medición de FPS"), fontSize = 18.sp) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(tr("Abre un juego, vuelve aquí y prueba de nuevo para comparar."), fontSize = 12.sp, color = win.sub)
                    Spacer(Modifier.height(8.dp))
                    Text(report, fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = win.text)
                }
            },
            confirmButton = {
                TextButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(report)) }) { Text(tr("Copiar información")) }
            },
            dismissButton = { TextButton(onClick = { fpsReport = null }) { Text(tr("Cerrar")) } },
        )
    }
    if (showAbout) {
        AboutPage(build) { showAbout = false }
        return
    }
    Column(Modifier.fillMaxSize()) {
        PageHeader(tr("Configuración")) {}
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SectionLabel(tr("General"))
            SettingCard(Icons.Outlined.Language, tr("Idioma"), tr("Idioma de la aplicación"), modifier = Modifier.tourTarget("settings:lang")) {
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
            SettingCard(
                Icons.Outlined.AdminPanelSettings, tr("Conexión"),
                if (RootShell.viaShizuku) tr("Shizuku: lectura del sistema. El modo de energía y los ajustes de CPU y GPU necesitan root.")
                else if (RootShell.basic) tr("Básico: solo lo que Android muestra a cualquier app. Con Shizuku o root se ven todos los procesos y sensores.")
                else tr("Root: todas las funciones."),
                modifier = Modifier.tourTarget("settings:access"),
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
            SettingCard(Icons.Outlined.Dashboard, tr("Estilo de interfaz"), tr("Cambia el diseño de toda la app. Se reinicia para aplicarlo."), modifier = Modifier.tourTarget("settings:style")) {
                WinDropdown(UiStyles.NAMES, Prefs.uiStyle.coerceIn(0, UiStyles.NAMES.size - 1)) {
                    if (it != Prefs.uiStyle) {
                        Prefs.uiStyle = it
                        Prefs.save()
                        (ctx as? android.app.Activity)?.recreate()
                    }
                }
            }
            var themes by remember { mutableStateOf(false) }
            SettingCard(
                Icons.Outlined.Palette, tr("Tema de la aplicación"), Themes.name(Prefs.theme),
                modifier = Modifier.tourTarget("settings:theme").clip(corner(6)).clickable { themes = true },
            ) {
                TextButton(onClick = { themes = true }) { Text(tr("Cambiar")) }
            }
            if (themes) ThemeDialog(Prefs.uiStyle != UiStyles.MACOS && isSystemInDarkTheme()) { themes = false }
            var accents by remember { mutableStateOf(false) }
            SettingCard(Icons.Outlined.Colorize, tr("Color de acento"), tr("Botones, selección y detalles de toda la app"), modifier = Modifier.tourTarget("settings:accent").clip(corner(6)).clickable { accents = true }) {
                AccentButton { accents = true }
            }
            if (accents) AccentDialog { accents = false }
            if (Prefs.uiStyle != UiStyles.WINDOWS) SettingCard(Icons.Outlined.ShowChart, tr("Gráficos continuos"), tr("Las curvas se deslizan entre lecturas. Apágalo para gastar menos batería."), modifier = Modifier.tourTarget("settings:smooth")) {
                WinSwitch(Prefs.smoothCharts) { Prefs.smoothCharts = it; Prefs.save() }
            }
            SettingCard(Icons.Outlined.FormatSize, tr("Tamaño del texto"), tr("Agranda los textos de la app")) {
                WinDropdown(listOf(tr("Normal"), tr("Grande"), tr("Muy grande")), Prefs.fontSize.coerceIn(0, FontScale.LEVELS.size - 1)) {
                    if (it != Prefs.fontSize) {
                        Prefs.fontSize = it
                        Prefs.save()
                        // The size is applied when the screen is created: it is recreated right away,
                        // coming back to Settings
                        (ctx as? android.app.Activity)?.let { a ->
                            a.intent.putExtra("page", "settings")
                            a.recreate()
                        }
                    }
                }
            }
            SettingCard(Icons.Outlined.Home, tr("Página de inicio predeterminada"), tr("La página que se abre al iniciar la app")) {
                WinDropdown(Page.entries.filter { it != Page.SETTINGS }.map { tr(it.title) }, Prefs.startPage) {
                    Prefs.startPage = it; Prefs.save()
                }
            }
            SettingCard(Icons.Outlined.Timer, tr("Velocidad de actualización en tiempo real"), tr("Cada cuánto se actualizan los datos")) {
                WinDropdown(listOf(tr("Alta (0,5 s)"), tr("Normal (1 s)"), tr("Baja (4 s)"), tr("En pausa")), Prefs.speed) {
                    Prefs.speed = it; Prefs.save()
                }
            }
            Spacer(Modifier.height(8.dp))
            SectionLabel(tr("Herramientas"))
            SettingCard(Icons.Outlined.PictureInPicture, tr("Monitor flotante"), tr("Muestra CPU, GPU, RAM, temperatura y FPS encima de otras apps")) {
                WinSwitch(OverlayState.running) { on ->
                    val app = ctx.applicationContext
                    scope.launch(Dispatchers.IO) {
                        if (on) {
                            if (!OverlayControl.start(app)) OverlayControl.openPermissionSettings(app)
                        } else {
                            OverlayControl.stop(app)
                        }
                    }
                }
            }
            SettingCard(Icons.Outlined.ViewAgenda, tr("Diseño del monitor flotante"), tr("También puedes tocar la esquina del panel para cambiar de diseño.")) {
                WinDropdown(
                    listOf(tr("Panel completo"), tr("Compacto"), tr("Gamer"), tr("Retro"), tr("Barra")),
                    Prefs.panelStyle.coerceIn(0, PanelLook.STYLES - 1),
                ) { Prefs.panelStyle = it; Prefs.save() }
            }
            PanelItemsCard()
            SettingCard(Icons.Outlined.Palette, tr("Color del monitor flotante"), tr("Un solo color para todo, o los colores originales")) {
                WinDropdown(PanelLook.accentNames.map { tr(it) }, Prefs.panelColor.coerceIn(0, PanelLook.accentNames.size - 1)) {
                    Prefs.panelColor = it; Prefs.save()
                }
            }
            SettingCard(Icons.Outlined.FormatColorFill, tr("Fondo del monitor flotante"), tr("El de cada diseño, negro o claro")) {
                WinDropdown(PanelLook.backgrounds.map { tr(it) }, Prefs.panelBg.coerceIn(0, PanelLook.backgrounds.size - 1)) {
                    Prefs.panelBg = it; Prefs.save()
                }
            }
            SettingCard(Icons.Outlined.Speed, tr("Probar medición de FPS"), tr("Comprueba qué métodos de medición funcionan en este teléfono.")) {
                TextButton(enabled = !fpsTesting, onClick = {
                    fpsTesting = true
                    scope.launch {
                        fpsReport = withContext(Dispatchers.IO) {
                            if (RootShell.open()) QuickStats.diagnoseFps() else tr("Sin acceso root")
                        }
                        fpsTesting = false
                    }
                }) { Text(if (fpsTesting) tr("Probando…") else tr("Probar")) }
            }
            SettingCard(Icons.Outlined.Opacity, tr("Transparencia"), tr("Qué tan transparente es el panel flotante")) {
                WinDropdown(listOf(tr("Baja"), tr("Media"), tr("Alta")), Prefs.overlayOpacity) { Prefs.overlayOpacity = it; Prefs.save() }
            }
            SettingCard(Icons.Outlined.Widgets, tr("Widget"), tr("CPU, RAM, temperatura y batería en la pantalla de inicio. También puedes añadirlo desde los widgets de tu teléfono.")) {
                TextButton(onClick = { pinWidget(ctx) }) { Text(tr("Añadir")) }
            }
            SettingCard(
                Icons.Outlined.Tune, tr("Botón de ajustes rápidos"),
                if (Build.VERSION.SDK_INT >= 33) tr("Enciende o apaga el monitor flotante desde el panel de notificaciones.")
                else tr("Edita el panel de ajustes rápidos y arrastra el botón Monitor."),
            ) {
                if (Build.VERSION.SDK_INT >= 33) TextButton(onClick = { addTile(ctx) }) { Text(tr("Añadir")) }
            }
            SettingCard(
                Icons.Outlined.BugReport, tr("Informe de diagnóstico"),
                tr("Comprueba qué funciones van bien en este teléfono y guarda lo que falla, para enviarlo si algo no va bien. No se envía nada solo."),
                modifier = Modifier.tourTarget("settings:diag"),
            ) {
                TextButton(onClick = { diagOpen = true }) { Text(tr("Ver")) }
            }
            Spacer(Modifier.height(8.dp))
            SectionLabel(tr("Alertas"))
            SettingCard(Icons.Outlined.Thermostat, tr("Temperatura alta"), tr("Avisa si el teléfono supera esta temperatura.")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WinDropdown(Prefs.TEMP_LIMITS.map { "$it °C" }, Prefs.alertTempLimit) { Prefs.alertTempLimit = it; Prefs.save() }
                    Spacer(Modifier.width(6.dp))
                    WinSwitch(Prefs.alertTemp) { Prefs.alertTemp = it; Prefs.save() }
                }
            }
            SettingCard(Icons.Outlined.Memory, tr("CPU en segundo plano"), tr("Avisa si una app usa mucha CPU sin estar en pantalla, con un botón para finalizarla.")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WinDropdown(Prefs.CPU_LIMITS.map { "$it %" }, Prefs.alertCpuLimit) { Prefs.alertCpuLimit = it; Prefs.save() }
                    Spacer(Modifier.width(6.dp))
                    WinSwitch(Prefs.alertCpu) { Prefs.alertCpu = it; Prefs.save() }
                }
            }
            SettingCard(Icons.Outlined.BatteryChargingFull, tr("Límite de carga"), tr("Avisa cuando la batería llega a este nivel mientras carga.")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WinDropdown(Prefs.CHARGE_LIMITS.map { "$it %" }, Prefs.alertChargeLimit) { Prefs.alertChargeLimit = it; Prefs.save() }
                    Spacer(Modifier.width(6.dp))
                    WinSwitch(Prefs.alertCharge) { Prefs.alertCharge = it; Prefs.save() }
                }
            }
            BackgroundUseCard()
            Text(tr("Las alertas se revisan cada pocos minutos, también con la app cerrada."), fontSize = 12.sp, color = win.sub, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(8.dp))
            SectionLabel(tr("Opciones de vista"))
            SettingCard(Icons.Outlined.Category, tr("Agrupar por tipo"), tr("Separa aplicaciones, procesos en segundo plano y de Android")) {
                WinSwitch(Prefs.groupByType) { Prefs.groupByType = it; Prefs.save() }
            }
            SettingCard(Icons.Outlined.Badge, tr("Mostrar nombres de paquete"), tr("Muestra com.ejemplo.app en lugar del nombre de la app")) {
                WinSwitch(Prefs.showPackageNames) { Prefs.showPackageNames = it; Prefs.save() }
            }
            ProcColorsCard()
            Text(
                tr("Para elegir las columnas de una pestaña, mantén pulsado el título de una columna o usa Más → Columnas…"),
                fontSize = 12.sp, color = win.sub, modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            SectionLabel(tr("Modo de eficiencia"))
            SettingCard(Icons.Outlined.Eco, tr("Apps en modo de eficiencia"), tr("%d apps con prioridad baja", Prefs.efficiency.size)) {
                TextButton(enabled = Prefs.efficiency.isNotEmpty(), onClick = {
                    // Really undo it: normal priority and active bucket again, not just forget the list
                    val pkgs = Prefs.efficiency
                    Prefs.efficiency = emptySet(); Prefs.save()
                    Thread {
                        pkgs.forEach { pkg ->
                            Actions.setEfficiency(pkg, emptyList(), false)
                        }
                        Actions.normalPriority(pkgs)
                    }.start()
                }) {
                    Text(tr("Quitar todas"))
                }
            }
            Spacer(Modifier.height(8.dp))
            SectionLabel(tr("Reglas por app"))
            SettingCard(Icons.Outlined.Tune, tr("Apps con regla"), tr("%d apps con prioridad o núcleos propios. Se crean en el menú de cada app, en Procesos.", Rules.all.size), modifier = Modifier.tourTarget("settings:rules")) {
                TextButton(enabled = Rules.all.isNotEmpty(), onClick = { Thread { Rules.clear() }.start() }) { Text(tr("Quitar todas")) }
            }
            Spacer(Modifier.height(8.dp))
            SectionLabel(tr("Actualizaciones"))
            SettingCard(Icons.Outlined.SystemUpdate, tr("Buscar actualizaciones al abrir"), tr("Avisa cuando hay una versión nueva en GitHub")) {
                WinSwitch(Prefs.autoUpdate) { Prefs.autoUpdate = it; Prefs.save() }
            }
            SettingCard(Icons.Outlined.Update, tr("Buscar ahora"), checkMsg ?: tr("Versión instalada: %s", version)) {
                TextButton(enabled = !checking, onClick = {
                    checking = true
                    checkMsg = tr("Buscando…")
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { Updater.fetch(ctx.applicationContext) }
                        checking = false
                        when (result) {
                            is UpdateResult.Success -> {
                                val info = result.info
                                onVerified(info)
                                if (Updater.isOffered(ctx, info, ignoreSkipped = true)) {
                                    if (!Updater.isRequired(ctx, info)) found = info
                                    checkMsg = tr("Versión %s disponible", info.label)
                                } else checkMsg = tr("Ya tienes la última versión (%s)", version)
                            }
                            is UpdateResult.Failure -> checkMsg = result.message()
                        }
                    }
                }) { Text(tr("Comprobar")) }
            }
            Spacer(Modifier.height(8.dp))
            SectionLabel(tr("Acerca de"))
            AboutEntry { showAbout = true }
            Spacer(Modifier.height(16.dp))
        }
    }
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
        Icons.Outlined.BatterySaver, tr("Sin restricciones de batería"),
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
            .clip(corner(6))
            .background(win.card)
            .border(1.dp, win.border, corner(6))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Checklist, null, tint = win.text, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Datos del monitor flotante"), fontSize = 14.sp, color = win.text)
                Text(tr("Qué muestran los diseños Compacto y Barra. Quita lo que no uses para que ocupe menos."), fontSize = 12.sp, color = win.sub)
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
                        Icon(Icons.Outlined.Check, null, tint = win.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(names[key] ?: key, fontSize = 13.sp, color = if (on) win.text else win.sub)
                }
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
        .clip(corner(6))
        .background(win.card)
        .border(1.dp, win.border, corner(6))
        // Title, description and control are read together by TalkBack
        .semantics(mergeDescendants = true) {}
        .padding(horizontal = 14.dp, vertical = 12.dp)
    if (stacked) {
        Column(card) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = win.text, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Text(title, fontSize = 14.sp, color = win.text, modifier = Modifier.weight(1f))
            }
            Text(subtitle, fontSize = 12.sp, color = win.sub, modifier = Modifier.padding(start = 34.dp))
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                control()
            }
        }
        return
    }
    Row(card, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = win.text, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = win.text)
            Text(subtitle, fontSize = 12.sp, color = win.sub)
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
            Icon(Icons.Outlined.KeyboardArrowDown, null, tint = win.sub, modifier = Modifier.size(16.dp))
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
                            Text(a.pkg, fontSize = 11.sp, color = win.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().clickable { admin = !admin }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = admin, onCheckedChange = { admin = it })
                    Text(tr("Crear esta tarea con privilegios de administrador (root)"), fontSize = 13.sp, color = win.text)
                }
                if (running) Text(tr("Ejecutando…"), fontSize = 12.sp, color = win.sub)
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
