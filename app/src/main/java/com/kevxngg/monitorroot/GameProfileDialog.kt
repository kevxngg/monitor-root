package com.kevxngg.monitorroot

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Refresh rates of the screen, fastest first. */
@Suppress("DEPRECATION")
fun screenRates(ctx: android.content.Context): List<Int> = try {
    (ctx.getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay
        .supportedModes.map { Math.round(it.refreshRate) }.filter { it >= 30 }.distinct().sortedDescending()
} catch (_: Exception) {
    emptyList()
}

/** Settings of one game: performance, refresh rate, resolution, FPS limit and screen format. */
@Composable
fun GameProfileDialog(app: AppMeta, onRemove: () -> Unit, onDismiss: () -> Unit) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var p by remember { mutableStateOf(Prefs.profile(app.pkg)) }
    var askDiablo by remember { mutableStateOf(false) }
    val rates = remember { screenRates(ctx) }
    val (sw, sh) = remember { ScreenFormat.screen(ctx) }
    val formats = remember { ScreenFormat.options(sw, sh) }
    val general = tr("Como el general")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.icon, app.label, 32.dp)
                Spacer(Modifier.width(12.dp))
                Text(app.label, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            // Size of the picture with the chosen format, which is what the resolution is a part of
            val (pw, ph) = ScreenFormat.size(sw, sh, p.format) ?: (sw to sh)
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val powers = listOf(-1, 0, 3, 2, 1, 4)
                Option(tr("Rendimiento"), if (RootShell.noRoot) tr("Solo con root") else null) {
                    WinDropdown(powers.map { if (it < 0) general else profileName(it) }, powers.indexOf(p.power), enabled = !RootShell.noRoot) { i ->
                        if (powers[i] == 4 && p.power != 4) askDiablo = true else p = p.copy(power = powers[i])
                    }
                }
                if (rates.size > 1) {
                    val hz = listOf(-1, 0) + rates
                    Option(tr("Frecuencia de pantalla"), if (RootShell.noRoot) tr("Solo con root") else null) {
                        WinDropdown(hz.map { when (it) { -1 -> general; 0 -> tr("Sin cambios"); else -> "$it Hz" } }, hz.indexOf(p.hz).coerceAtLeast(0), enabled = !RootShell.noRoot) { i -> p = p.copy(hz = hz[i]) }
                    }
                }
                Column {
                    Row {
                        Text(tr("Resolución"), fontSize = 14.sp, color = win.text, modifier = Modifier.weight(1f))
                        Text(
                            if (p.scale >= 100) tr("Sin cambios") else "${p.scale} % · ${maxOf(pw, ph) * p.scale / 100}×${minOf(pw, ph) * p.scale / 100}",
                            fontSize = 14.sp, color = win.accent,
                        )
                    }
                    // 30, 35 … 90 and, at the end, the game's own resolution
                    val steps = (GameProfile.MIN_SCALE..90 step 5).toList() + 100
                    Slider(
                        value = steps.indexOf(p.scale).coerceAtLeast(0).toFloat(), valueRange = 0f..(steps.size - 1).toFloat(), steps = steps.size - 2,
                        enabled = GameScaling.supported, onValueChange = { p = p.copy(scale = steps[Math.round(it).coerceIn(steps.indices)]) },
                        colors = SliderDefaults.colors(thumbColor = win.accent, activeTrackColor = win.accent),
                    )
                    Note(if (GameScaling.supported) tr("Menos resolución da más FPS y menos calor, pero se ve menos nítido.") else tr("Necesita Android %d o superior.", 12))
                }
                Option(tr("Límite de FPS"), when {
                    GameScaling.fpsSupported -> tr("Un límite que el teléfono aguante evita tirones y calor.")
                    GameScaling.fpsBlocked -> tr("El sistema de este teléfono no permite limitar los FPS de cada juego.")
                    else -> tr("Necesita Android %d o superior.", 13)
                }) {
                    val fps = listOf(0) + GameProfile.FPS.filter { it <= (rates.firstOrNull() ?: 60) }
                    WinDropdown(fps.map { if (it == 0) tr("Sin límite") else "$it FPS" }, fps.indexOf(p.fps).coerceAtLeast(0), enabled = GameScaling.fpsSupported) { i -> p = p.copy(fps = fps[i]) }
                }
                Option(tr("Formato de pantalla"), tr("La imagen toma esa forma mientras juegas, con franjas negras alrededor.")) {
                    val all = listOf("") + formats
                    WinDropdown(all.map { it.ifEmpty { tr("Pantalla completa") } }, all.indexOf(p.format).coerceAtLeast(0)) { i -> p = p.copy(format = all[i]) }
                }
                Note(tr("La resolución, el formato y el límite de FPS se ven bien al volver a abrir el juego. Algunos juegos con protección contra trampas podrían no permitir cambios: úsalo bajo tu responsabilidad."))
                TextButton(onClick = { onDismiss(); onRemove() }, contentPadding = PaddingValues(0.dp)) { Text(tr("Quitar de mis juegos"), color = win.warn) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Prefs.setProfile(app.pkg, p)
                val c = ctx.applicationContext
                scope.launch {
                    withContext(Dispatchers.IO) { GameScaling.sync(c, except = GameModeState.playing) }
                    onDismiss()
                }
                Feedback.show(if (Prefs.gameMode) tr("Ajustes de %s guardados", app.label) else tr("Guardado. Se usará cuando actives el modo juego."))
            }) { Text(tr("Guardar")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
    if (askDiablo) DiabloDialog(onConfirm = { Prefs.diabloAccepted = true; Prefs.save(); p = p.copy(power = 4); askDiablo = false }, onDismiss = { askDiablo = false })
}

@Composable
private fun Option(title: String, note: String?, control: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = LocalWin.current.text, lineHeight = 19.sp)
            if (note != null) Note(note)
        }
        Spacer(Modifier.width(8.dp))
        control()
    }
}

@Composable
private fun Note(text: String) = Text(text, fontSize = 12.sp, color = LocalWin.current.sub, lineHeight = 16.sp)

/** Apps the user never wants closed while playing. */
@Composable
fun KeepAppsDialog(onDismiss: () -> Unit) {
    val win = LocalWin.current
    var apps by remember { mutableStateOf<List<AppMeta>?>(null) }
    var selected by remember { mutableStateOf(Prefs.gameKeep) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val first = Prefs.gameKeep
        apps = withContext(Dispatchers.IO) {
            Apps.launchablePackages().filter { it !in Prefs.games }.mapNotNull { Apps.meta(it) }
                .sortedWith(compareBy({ it.pkg !in first }, { it.label.lowercase() }))
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Apps que no se cierran"), fontSize = 18.sp) },
        text = {
            Column {
                OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, label = { Text(tr("Buscar")) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                val list = apps
                if (list == null) Text(tr("Cargando…"), fontSize = 13.sp, color = win.sub)
                else LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(list.filter { matches(query, it.label, it.pkg) }, key = { it.pkg }) { a ->
                        val on = a.pkg in selected
                        Row(
                            Modifier.fillMaxWidth().clickable { selected = if (on) selected - a.pkg else selected + a.pkg }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = on, onCheckedChange = { selected = if (it) selected + a.pkg else selected - a.pkg })
                            AppIcon(a.icon, a.label, 24.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(a.label, fontSize = 14.sp, color = win.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { Prefs.gameKeep = selected; Prefs.save(); onDismiss() }) { Text(tr("Aceptar")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancelar")) } },
    )
}

/** Extra GPU frequency in Diablo Mode; only shown on phones whose driver accepts it. */
@Composable
fun OverclockRow() {
    val win = LocalWin.current
    var table by remember { mutableStateOf<GpuOverclock.Table?>(null) }
    var active by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var hot by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { table = withContext(Dispatchers.IO) { runCatching { GpuOverclock.read() }.getOrNull() } }
    RepeatWhileVisible(2000) { active = GpuOverclock.active; failed = GpuOverclock.failed; hot = GpuOverclock.hot }
    val t = table ?: return
    if (t.steps.isEmpty()) return
    val steps = listOf(0) + t.steps
    Column(Modifier.fillMaxWidth().padding(top = 4.dp).background(win.card, corner(8)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Option(tr("Overclock de la GPU (experimental)"), tr("Máxima de fábrica: %d MHz", t.topKhz / 1000)) {
            WinDropdown(steps.map { if (it == 0) tr("Desactivado") else "+$it MHz" }, steps.indexOf(Prefs.gameOc).coerceAtLeast(0)) { i -> Prefs.gameOc = steps[i]; Prefs.save() }
        }
        Note(tr("Sube de 50 en 50 y prueba cada paso: si es demasiado, el juego se cierra o el teléfono se reinicia. Si se reinicia, el overclock se desactiva solo."))
        when {
            active > 0 -> Text(tr("Funcionando: %d MHz", GpuOverclock.target(t, active).first / 1000), fontSize = 12.sp, color = win.accent)
            hot -> Text(tr("El overclock se quitó en esta partida porque la GPU se calentó demasiado."), fontSize = 12.sp, color = win.warn, lineHeight = 16.sp)
            failed -> Text(tr("El controlador de este teléfono no aceptó esa frecuencia: la GPU sigue en su máxima normal."), fontSize = 12.sp, color = win.warn, lineHeight = 16.sp)
        }
    }
}
