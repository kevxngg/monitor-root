package com.kevxngg.monitorroot

import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import android.graphics.Color as AColor
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** [filled]: icon while it is the open page. [procs]: the page lists processes, so every reading includes them (the rest read them every 5 s). */
enum class Page(val title: String, val icon: ImageVector, val procs: Boolean = false, val filled: ImageVector = icon) {
    PROCESSES("Procesos", Ico.GridView, procs = true, filled = Ico.Filled.GridView),
    PERFORMANCE("Rendimiento", Ico.MonitorHeart, filled = Ico.Filled.MonitorHeart),
    HISTORY("Historial de aplicaciones", Ico.History, filled = Ico.Filled.History),
    STARTUP("Aplicaciones de arranque", Ico.Rocket, filled = Ico.Filled.Rocket),
    USERS("Usuarios", Ico.People, procs = true, filled = Ico.Filled.People),
    DETAILS("Detalles", Ico.FormatListBulleted, procs = true, filled = Ico.Filled.FormatListBulleted),
    SERVICES("Servicios", Ico.Extension, procs = true, filled = Ico.Filled.Extension),
    GAMES("Juegos", Ico.SportsEsports, filled = Ico.Filled.SportsEsports),
    // Last before Settings: the saved start page is an index, so the earlier pages keep theirs
    NETWORK("Red", Ico.Globe, filled = Ico.Filled.Globe),
    // Added after Network for the same reason
    BATTERY("Batería", Ico.BatteryChargingFull, filled = Ico.Filled.BatteryChargingFull),
    TIMELINE("Historial del sistema", Ico.Timeline, filled = Ico.Filled.Timeline),
    SETTINGS("Configuración", Ico.Settings, filled = Ico.Filled.Settings),
}

class MainActivity : ComponentActivity() {
    /**
     * Text size (Settings > Text size): Android's own font scale × the chosen level, once.
     * Applied to the activity's configuration, so every screen, dialog and menu follows it.
     * The level is read straight from the preferences file: Prefs is not loaded yet here.
     */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        val level = try {
            newBase.getSharedPreferences("prefs", Context.MODE_PRIVATE).getInt(FontScale.KEY, 0)
        } catch (_: Exception) {
            0
        }
        if (level != 0) {
            applyOverrideConfiguration(Configuration().apply {
                fontScale = FontScale.effective(newBase.resources.configuration.fontScale, level)
            })
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Diag.init(applicationContext)
        Prefs.init(applicationContext)
        TableLayouts.init(applicationContext)
        ProcColors.init(applicationContext)
        Rules.init(applicationContext)
        Apps.init(applicationContext)
        I18n.init(applicationContext)
        UpdateWorker.schedule(applicationContext)
        runCatching { SelfStartup.repair(applicationContext) }
        setContent {
            val style = Prefs.uiStyle.coerceIn(0, UiStyles.NAMES.size - 1)
            // On macOS the default theme is light; on Windows it follows the system
            val dark = Themes.isDark(Prefs.theme) ?: (style != UiStyles.MACOS && isSystemInDarkTheme())
            val win = remember(dark, Prefs.theme, style, Prefs.accent, Prefs.accentHue, LocalConfiguration.current) {
                val w = Themes.palette(style, dark, Prefs.theme)
                Accents.apply(w, Accents.pick(this, Prefs.accent, Prefs.accentHue, w))
            }
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT)
                    else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT)
                    else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
                )
            }
            val base = if (dark) darkColorScheme() else lightColorScheme()
            val scheme = base.copy(
                primary = win.accent,
                onPrimary = win.onAccent,
                background = win.content,
                surface = win.card,
                onBackground = win.text,
                onSurface = win.text,
                onSurfaceVariant = win.sub,
                surfaceContainer = win.card,
                surfaceContainerHigh = win.card,
                surfaceContainerHighest = win.card,
            )
            val dir = if (I18n.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalWin provides win, LocalLayoutDirection provides dir) {
                val typography = if (win.mac) macTypography() else Typography()
                MaterialTheme(colorScheme = scheme, typography = typography) {
                    Box(Modifier.fillMaxSize().background(win.mica)) {
                        App()
                        FeedbackHost(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 48.dp))
                        AnnouncementHost()
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // The shell is shared with game mode and the floating monitor: only closed if they are not running,
        // and off the main thread (closing waits for any command in progress)
        if (isFinishing && !Prefs.gameMode && !OverlayState.running) Thread { RootShell.close() }.start()
    }
}

/** Screen to choose how Monitor connects: with root (everything) or with Shizuku (no root). */
@Composable
private fun AccessChooser(error: String?, busy: Boolean, onRoot: () -> Unit, onShizuku: () -> Unit, onBasic: () -> Unit) {
    val win = LocalWin.current
    Column(
        Modifier.fillMaxSize().background(win.mica).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppLogo(56)
        Spacer(Modifier.height(16.dp))
        Text(tr("Elige cómo conectar Monitor"), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = win.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            tr("Puedes cambiarlo cuando quieras en Configuración."),
            fontSize = 13.sp, color = win.sub, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        AccessOption(
            icon = Ico.AdminPanelSettings,
            title = tr("Conectar con root"),
            text = tr("Magisk, KernelSU o APatch. Todas las funciones, incluidos el modo de energía y los ajustes de CPU y GPU."),
            enabled = !busy, onClick = onRoot,
        )
        Spacer(Modifier.height(12.dp))
        val shizukuOn = ShizukuShell.available()
        AccessOption(
            icon = Ico.Adb,
            title = tr("Conectar con Shizuku"),
            text = tr("Sin root. Monitor lee todo el sistema y puede finalizar apps; las funciones que cambian el sistema necesitan root."),
            note = if (shizukuOn) null else tr("Shizuku no está activo: ábrelo e inícialo primero."),
            enabled = !busy, onClick = onShizuku,
        )
        Spacer(Modifier.height(12.dp))
        AccessOption(
            icon = Ico.PhoneAndroid,
            title = tr("Continuar sin root"),
            text = tr("Batería, memoria, red, almacenamiento y estado térmico. Android no deja ver los procesos de otras apps ni los sensores."),
            enabled = !busy, onClick = onBasic,
        )
        if (busy) {
            Spacer(Modifier.height(20.dp))
            Text(tr("Conectando…"), fontSize = 13.sp, color = win.sub)
        }
        error?.let {
            Spacer(Modifier.height(20.dp))
            Text(it, fontSize = 13.sp, color = win.warn, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun AccessOption(icon: ImageVector, title: String, text: String, note: String? = null, enabled: Boolean, onClick: () -> Unit) {
    val win = LocalWin.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(corner(10))
            .background(win.card)
            .border(1.dp, win.border, corner(10))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = win.accent, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = win.text)
            Spacer(Modifier.height(4.dp))
            Text(text, fontSize = 12.5.sp, color = win.sub)
            note?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, fontSize = 12.sp, color = win.warn)
            }
        }
    }
}

@Composable
fun App() {
    val scope = rememberCoroutineScope()
    // null = connecting; true = connected; false = needs a choice (or failed)
    var connected by remember { mutableStateOf<Boolean?>(if (Prefs.accessMode == -1) false else null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    // On open: if a mode was already chosen, try to connect with it
    LaunchedEffect(Unit) {
        if (Prefs.accessMode != -1) {
            val ok = withContext(Dispatchers.IO) { RootShell.open() }
            if (!ok) error = if (Prefs.accessMode == 1) tr("No se pudo conectar con Shizuku. Comprueba que esté iniciado.")
            else tr("No se obtuvo acceso root. Dale permiso a Monitor en Magisk / KernelSU.")
            connected = ok
        }
    }

    fun connect(mode: Int) {
        busy = true; error = null
        Prefs.accessMode = mode; Prefs.save()
        scope.launch {
            // Waits for any command in progress: never on the main thread
            withContext(Dispatchers.IO) { RootShell.reset() }
            if (mode == 1) {
                if (!ShizukuShell.available()) {
                    error = tr("Shizuku no está activo: ábrelo e inícialo primero."); busy = false; return@launch
                }
                if (!ShizukuShell.hasPermission()) {
                    if (!ShizukuShell.requestPermission()) {
                        error = tr("Monitor tiene el permiso denegado en Shizuku. Ábrelo y permite Monitor en la lista de apps.")
                        busy = false; return@launch
                    }
                    // Wait for the user to grant the permission in Shizuku (up to 30 s)
                    var waited = 0
                    while (!ShizukuShell.hasPermission() && waited < 30_000) { delay(300); waited += 300 }
                }
            }
            val ok = withContext(Dispatchers.IO) {
                // Other parts (floating monitor, game mode) may have failed while permission was pending
                RootShell.clearRetryWait()
                RootShell.open()
            }
            busy = false
            if (ok) connected = true
            else error = if (mode == 1) tr("No se pudo conectar con Shizuku. Acepta el permiso en Shizuku e inténtalo de nuevo.")
            else tr("No se obtuvo acceso root. Dale permiso a Monitor en Magisk / KernelSU.")
        }
    }

    when (connected) {
        null -> CenterText(tr("Conectando…"))
        false -> AccessChooser(error, busy, onRoot = { connect(0) }, onShizuku = { connect(1) }, onBasic = { connect(2) })
        else -> Shell()
    }
}

@Composable
fun CenterText(text: String) {
    val win = LocalWin.current
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = win.text, fontSize = 14.sp)
    }
}

@Composable
fun Shell() {
    val win = LocalWin.current
    val context = LocalContext.current
    val reader = remember { SystemReader(context.applicationContext) }
    var snap by remember { mutableStateOf<Snapshot?>(null) }
    var hist by remember { mutableStateOf(History()) }
    var samples by remember { mutableIntStateOf(0) }
    // Game mode notifications open the Games page directly
    // ...and Settings comes back after its own restart (changing the text size)
    // Read once: when the style changes this is drawn again just before the restart, and would use up the request
    val askedPage = remember { (context as? android.app.Activity)?.intent?.let { i ->
        // A session summary notification opens that session's details
        i.getLongExtra("session", 0L).takeIf { it > 0 }?.let {
            GameModeState.openSession = it
            i.removeExtra("session")
        }
        i.getStringExtra("page").also { if (it == "settings") i.removeExtra("page") }
    } }
    var page by remember {
        mutableStateOf(
            when (askedPage) {
                "games" -> Page.GAMES
                "settings" -> Page.SETTINGS
                else -> Page.entries.getOrElse(Prefs.startPage) { Page.PROCESSES }
            }
        )
    }
    var navOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val go: (Page) -> Unit = { to ->
        // In Settings the box searches options, not processes: the text is not carried over
        if ((to == Page.SETTINGS) != (page == Page.SETTINGS)) query = ""
        // Tapping Settings again goes back to its list
        if (to == Page.SETTINGS) SettingsNav.section = null
        page = to
    }
    var runOpen by remember { mutableStateOf(false) }
    var focusPid by remember { mutableStateOf<Int?>(null) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }

    // Android's own notification permission dialog, once: the user decides, root is not used for it
    val askNotifications = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) {}
    LaunchedEffect(Unit) {
        val sp = context.getSharedPreferences("prefs", android.content.Context.MODE_PRIVATE)
        val permission = "android.permission.POST_NOTIFICATIONS"
        if (android.os.Build.VERSION.SDK_INT >= 33 && !sp.getBoolean("notifAsked", false) &&
            context.checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            sp.edit().putBoolean("notifAsked", true).apply()
            runCatching { askNotifications.launch(permission) }
        }
    }

    // Check on resume and once a minute while visible, only if the user left the setting on.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            // If game mode was active, make sure it keeps working
            if (Prefs.gameMode) GameMode.start(context.applicationContext)
            // If the app was killed abruptly with Diablo Mode active, thermal control is restored
            DiabloMode.recoverIfNeeded(context.applicationContext)
            if (!Prefs.gameMode) ScreenFormat.recover(context.applicationContext)
        }
        (context as LifecycleOwner).repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                // Off means off: GitHub is not contacted at all
                if (!Prefs.autoUpdate) { delay(5_000L); continue }
                when (val result = withContext(Dispatchers.IO) { Updater.fetch(context.applicationContext) }) {
                    is UpdateResult.Success -> {
                        val info = result.info
                        if (update == null && Updater.isOffered(context, info) && !Updater.isSnoozed(info.build)) {
                            update = info
                            UpdateWorker.cancelNotification(context.applicationContext)
                        }
                    }
                    is UpdateResult.Failure -> Unit
                }
                delay(60 * 1000L)
            }
        }
    }

    if (win.argus || win.mac) LaunchedEffect(Unit) {
        (context as LifecycleOwner).repeatOnLifecycle(Lifecycle.State.STARTED) { ChartClock.run() }
    }

    // Periodic reading (only while the app is on screen)
    LaunchedEffect(Unit) {
        (context as LifecycleOwner).repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val ms = Prefs.refreshMs()
                if (ms < 0 && snap != null) {
                    delay(300)
                    continue
                }
                val began = android.os.SystemClock.elapsedRealtime()
                // Every process only where they are listed; elsewhere every 5 readings (counts, history)
                val procs = page.procs || samples % 5 == 0
                val s = withContext(Dispatchers.IO) {
                    val r = reader.sample(procs)
                    // Keeps efficiency mode on new processes of those apps
                    if (procs && Prefs.efficiency.isNotEmpty()) {
                        val lagging = r.processes.filter { it.pkg != null && it.pkg in Prefs.efficiency && it.nice < 19 && Rules.all[it.pkg]?.nice == null }
                        if (lagging.isNotEmpty() && !RootShell.noRoot) Actions.setNice(lagging, 19)
                    }
                    if (procs) {
                        Rules.apply(r.processes)
                        if (win.argus) ProcTrend.add(r.processes)
                    }
                    val now = System.currentTimeMillis()
                    Timeline.init(context.applicationContext, now)
                    Timeline.add(r, now)
                    r
                }
                ChartClock.tick(android.os.SystemClock.elapsedRealtime())
                snap = s
                hist = hist.add(s)
                // Battery history and widget (at most once a minute / every 30 s)
                samples++
                if (samples % 30 == 1) {
                    withContext(Dispatchers.IO) {
                        BatteryLog.record(context.applicationContext)
                        WidgetUpdater.push(
                            context.applicationContext, s.cpuTotal.toInt(), s.mem.usedPct.toInt(),
                            s.mainTempC, s.batt.level,
                        )
                    }
                }
                // The reading itself takes time: discounted, so "every second" is every second,
                // but always leaving the phone at least half of the interval idle
                val every = if (ms < 0) 1000L else ms
                delay((every - (android.os.SystemClock.elapsedRealtime() - began)).coerceAtLeast(every / 2))
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val compact = maxWidth < 600.dp
        // Phone on its side: the top bar folds away while scrolling so the content gets the screen.
        // The keyboard doesn't count: on some phones it leaves less than SHORT_HEIGHT, and
        // switching layout while typing rebuilt the search box and closed the keyboard at once.
        val density = LocalDensity.current
        val keyboard = with(density) {
            (WindowInsets.ime.getBottom(this) - WindowInsets.navigationBars.getBottom(this)).coerceAtLeast(0).toDp()
        }
        val short = maxHeight + keyboard < SHORT_HEIGHT
        val chrome = rememberChromeCollapse()
        CompositionLocalProvider(LocalCompact provides compact, LocalShortHeight provides short) {
            val content: @Composable () -> Unit = {
                val s = snap
                if (s == null) CenterText(tr("Leyendo datos del sistema…"))
                else Column(Modifier.fillMaxSize()) {
                    BasicNotice(page)
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        PageContent(s, hist, query, page, go, focusPid, { focusPid = it }) { runOpen = true }
                    }
                }
            }
            if (win.argus) {
                ArgusShell(snap, query, { query = it }, page, go, chrome, short, content)
                return@CompositionLocalProvider
            }
            if (win.mac) {
                MacShell(snap, hist, query, { query = it }, page, go, chrome, short, content)
                MacDialogs(runOpen, { runOpen = false }, update, { update = null })
                return@CompositionLocalProvider
            }
            CollapsingChrome(chrome, collapsible = short, resetKey = page, top = { TitleBar(page, query) { query = it } }) {
                Box(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxSize()) {
                        NavRail(page, expanded = false, onMenu = { navOpen = true }, onSelect = go)
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(cornerTopStart(8))
                                .background(win.content)
                                .border(1.dp, win.border, cornerTopStart(8)),
                        ) {
                            content()
                        }
                    }
                    if (navOpen) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.25f))
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { navOpen = false },
                        )
                        NavRail(page, expanded = true, onMenu = { navOpen = false }) {
                            go(it)
                            navOpen = false
                        }
                    }
                }
            }
        }
        // Guide to what is new: greys the screen and lights the new option
        TourHost(go)
    }

    if (!win.mac) {
        if (runOpen) RunTaskDialog { runOpen = false }
        update?.let { UpdateDialog(it) { update = null } }
    }
}

/** The page itself, the same in every style. */
@Composable
private fun PageContent(
    s: Snapshot, hist: History, query: String, page: Page, onPage: (Page) -> Unit,
    focusPid: Int?, onFocusPid: (Int?) -> Unit, onRun: () -> Unit,
) {
    val goDetails: (Int) -> Unit = { onFocusPid(it); onPage(Page.DETAILS) }
    CompositionLocalProvider(LocalTable provides page.name) {
        when (page) {
            Page.PROCESSES -> ProcessesPage(s, hist, query, onRun, goDetails) { PerfTarget.res = it; onPage(Page.PERFORMANCE) }
            Page.PERFORMANCE -> PerformancePage(s, hist, onRun)
            Page.HISTORY -> HistoryPage(s, query, onRun)
            Page.STARTUP -> StartupPage(s, query, onRun)
            Page.USERS -> UsersPage(s, query, onRun)
            Page.BATTERY -> BatteryPage(s, query, onRun)
            Page.DETAILS -> DetailsPage(s, query, focusPid, { onFocusPid(null) }, onRun)
            Page.SERVICES -> ServicesPage(s, query, onRun, goDetails)
            Page.GAMES -> GamesPage(onRun)
            Page.NETWORK -> NetworkPage(query)
            Page.TIMELINE -> TimelinePage(query, onRun)
            Page.SETTINGS -> SettingsPage(s, query)
        }
    }
}

/** What the search box looks for on [page]. */
fun searchHint(page: Page): String = if (page == Page.SETTINGS) tr("Buscar un ajuste") else tr("Busca un nombre, paquete o PID…")

@Composable
private fun TitleBar(page: Page, query: String, onQuery: (String) -> Unit) {
    val win = LocalWin.current
    val compact = LocalCompact.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppLogo(20)
        Spacer(Modifier.width(10.dp))
        if (!compact) {
            Text("Monitor", fontSize = 12.sp, color = win.text)
            Spacer(Modifier.weight(1f))
        }
        Row(
            Modifier
                .then(if (compact) Modifier.weight(1f) else Modifier.width(380.dp))
                .heightIn(min = 34.dp)
                .clip(corner(4))
                .background(win.card)
                .border(1.dp, win.border, corner(4))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Ico.Search, null, tint = win.sub, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(searchHint(page), fontSize = 13.sp, color = win.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp, color = win.text),
                    cursorBrush = SolidColor(win.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Ico.Close, tr("Borrar"), tint = win.sub,
                    modifier = Modifier.size(32.dp).clip(corner(16)).clickable { onQuery("") }.padding(8.dp),
                )
            }
        }
        if (!compact) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun NavRail(page: Page, expanded: Boolean, onMenu: () -> Unit, onSelect: (Page) -> Unit) {
    val win = LocalWin.current
    // On a phone on its side the ten entries do not fit in the height: the rail scrolls
    val short = LocalShortHeight.current
    Column(
        Modifier
            .width(if (expanded) 250.dp else 52.dp)
            .fillMaxHeight()
            .then(if (expanded) Modifier.shadow(12.dp).background(win.mica) else Modifier)
            .then(if (short) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        NavItem(Ico.Menu, "", selected = false, expanded = false, onClick = onMenu, description = tr("Menú"))
        Spacer(Modifier.height(4.dp))
        Page.entries.filter { it != Page.SETTINGS }.forEach { p ->
            NavItem(if (page == p) p.filled else p.icon, tr(p.title), page == p, expanded, modifier = if (expanded) Modifier else Modifier.tourTarget("nav:${p.name}")) { onSelect(p) }
        }
        if (short) Spacer(Modifier.height(8.dp)) else Spacer(Modifier.weight(1f))
        NavItem(
            if (page == Page.SETTINGS) Page.SETTINGS.filled else Page.SETTINGS.icon, tr(Page.SETTINGS.title), page == Page.SETTINGS, expanded,
            modifier = if (expanded) Modifier else Modifier.tourTarget("nav:${Page.SETTINGS.name}"),
        ) { onSelect(Page.SETTINGS) }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun NavItem(
    icon: ImageVector, title: String, selected: Boolean, expanded: Boolean, description: String = title,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val win = LocalWin.current
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .padding(vertical = 2.dp)
            .clip(corner(4))
            .background(if (selected) win.hover else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { this.selected = selected },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(16.dp)
                .clip(corner(2))
                .background(if (selected) win.accent else Color.Transparent),
        )
        Spacer(Modifier.width(10.dp))
        Icon(icon, description, tint = if (selected) win.accent else win.text, modifier = Modifier.size(20.dp))
        if (expanded && title.isNotEmpty()) {
            Spacer(Modifier.width(14.dp))
            Text(title, fontSize = 14.sp, color = win.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
