@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.kevxngg.monitorroot

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Guide to what is new, like the tutorials in games: after an update the screen goes grey, only
 * the new option stays lit and a short note next to it says what it does. Each note is shown once.
 *
 * Options mark themselves with [tourTarget]; a note waits until its option is on screen, so the
 * one about a Settings option appears when Settings is opened (or right away with "Show me").
 * A new install sees none: everything is new to it.
 */
object Tour {
    class Step(
        val id: String,
        /** Key of the option to light, as given to [tourTarget]. */
        val target: String,
        val title: String,
        val text: String,
        /** Page that "Show me" opens, when the option is reached through another one. */
        val go: Page? = null,
        /** Interface styles that have the option; null: all of them. */
        val styles: Set<Int>? = null,
        /** Section of Settings that "Show me" opens. */
        val section: SettingsSection? = null,
    )

    /** Newest last. Ids are never reused: a seen id is never shown again. */
    val STEPS = listOf(
        Step(
            "4.7-battery", "nav:BATTERY", "Batería",
            "Nuevo: cuánta batería ha gastado cada app y cada parte del teléfono desde la última carga.",
        ),
        Step(
            "4.7.1-check-nav", "nav:SETTINGS", "Comprobar ahora",
            "Nuevo en Configuración: Monitor prueba al momento qué funciones van bien en este teléfono.",
            go = Page.SETTINGS, section = SettingsSection.UPDATES,
        ),
        Step(
            "4.7.1-check", "settings:diag", "Comprobar ahora",
            "Abre el informe y toca Comprobar ahora. El resultado se guarda en el informe, para enviarlo si algo falla.",
        ),
        Step(
            "5.0-mac-tabs", "mac:tabs", "Pestañas",
            "Nuevo: todas las páginas en un solo control, como en macOS. Desliza hacia los lados para ver las demás.",
            styles = setOf(UiStyles.MACOS),
        ),
        Step(
            "5.0-mac-panel", "mac:panel", "Panel de actividad",
            "Nuevo: la carga del sistema, la del usuario y la inactiva, con su gráfico, como en el Monitor de Actividad. En Red muestra lo que recibes y envías.",
            styles = setOf(UiStyles.MACOS),
        ),
        Step(
            "5.0-views", "proc:view", "Formas de ver los procesos",
            "Nuevo: por apps, en árbol, en lista o como mapa de lo que ocupa cada una.",
        ),
        Step(
            "5.0-net", "col:net", "Red",
            "Nuevo: lo que cada app descarga y sube en este momento.",
        ),
        Step(
            "5.0-timeline", "nav:TIMELINE", "Historial del sistema",
            "Nuevo: qué hacía el teléfono en las últimas 24 horas y qué apps estaban activas en cada momento.",
        ),
        Step(
            "5.0-timeline-card", "timeline:chart", "Desliza el dedo por el gráfico",
            "Nuevo: un recuadro sigue al dedo con la lectura y las apps de ese momento. Con Monitor cerrado se usa lo que registra Android.",
        ),
        Step(
            "5.0-style-nav", "nav:SETTINGS", "Estilo Argus",
            "Nuevo en Configuración: un tercer diseño para toda la app, con tarjetas de resumen, panel de detalles y gráficos continuos.",
            go = Page.SETTINGS, section = SettingsSection.APPEARANCE,
        ),
        Step(
            "5.0-lang", "settings:lang", "Idioma",
            "Nuevo: seis idiomas más. Cada uno sale con su nombre y con el que tiene en tu idioma.",
        ),
        Step(
            "5.0-access", "settings:access", "Conexión",
            "Nuevo: el modo básico permite usar Monitor sin root ni Shizuku, con lo que Android deja ver a cualquier app.",
        ),
        Step(
            "5.0-style", "settings:style", "Estilo Argus",
            "Elige Argus aquí. Puedes volver a Windows 11 o macOS cuando quieras.",
        ),
        Step(
            "5.0-theme", "settings:theme", "Tema de la aplicación",
            "Nuevo: doce temas de color, como Medianoche, Nord, Drácula o Papel. Funcionan con los tres estilos.",
        ),
        Step(
            "5.0-accent", "settings:accent", "Color de acento",
            "Nuevo: elige el color de botones, selección y detalles de toda la app, o el de tu fondo de pantalla.",
        ),
        Step(
            "5.0-smooth", "settings:smooth", "Gráficos continuos",
            "Nuevo: las curvas avanzan sin parar entre una lectura y otra. Apágalo aquí si prefieres gastar menos batería.",
            styles = setOf(UiStyles.MACOS, UiStyles.ARGUS),
        ),
        Step(
            "5.0-rules", "settings:rules", "Reglas por app",
            "Nuevo: prioridad y núcleos propios para cada app. Mantén pulsada una app en Procesos y elige Regla; aquí se quitan todas.",
        ),
        Step(
            "5.1-games", "nav:GAMES", "Juegos",
            "Nuevo diseño: tus juegos van primero, con el perfil a un toque y el gráfico de FPS de cada partida.",
            go = Page.GAMES,
        ),
        Step(
            "5.1-screen", "battery:screen", "Pantalla encendida",
            "Nuevo: el tiempo de pantalla desde la última carga, aunque haya pasado más de un día, y el de los últimos siete días.",
        ),
        Step(
            "5.1-settings", "nav:SETTINGS", "Configuración",
            "Ahora está ordenada por secciones. El buscador de arriba encuentra cualquier ajuste y lo cambias ahí mismo.",
            go = Page.SETTINGS,
        ),
        Step(
            "5.2-games", "nav:GAMES", "Juegos",
            "Nuevo: mantén pulsado un juego para darle su propia resolución, formato, frecuencia y rendimiento. Mientras juegas, toca el monitor flotante para cambiarlos.",
            go = Page.GAMES,
        ),
    )

    class Target(val bounds: Rect, val requester: BringIntoViewRequester)

    internal val targets = mutableStateMapOf<String, Target>()
    var seen by mutableStateOf<Set<String>>(emptySet())
        private set
    private var sp: SharedPreferences? = null

    /** Notes still to show when the app started, for the "2 of 3" counter. */
    var pendingAtStart: List<String> = emptyList()
        private set

    fun init(ctx: Context) {
        if (sp != null) return
        val p = ctx.getSharedPreferences("tour", Context.MODE_PRIVATE)
        sp = p
        if (!p.contains("seen")) {
            // A new install starts with every note seen; an update shows the ones it brings
            val fresh = runCatching {
                val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
                pi.firstInstallTime == pi.lastUpdateTime
            }.getOrDefault(false)
            p.edit().putStringSet("seen", if (fresh) STEPS.map { it.id }.toSet() else emptySet()).apply()
        }
        seen = p.getStringSet("seen", emptySet())?.toSet() ?: emptySet()
        pendingAtStart = STEPS.filter { it.id !in seen && (it.styles == null || Prefs.uiStyle in it.styles) }.map { it.id }
    }

    fun markSeen(vararg ids: String) {
        seen = seen + ids
        sp?.edit()?.putStringSet("seen", seen)?.apply()
    }

    fun skipAll() = markSeen(*STEPS.map { it.id }.toTypedArray())
}

/** Marks an option the guide can light. [key] matches [Tour.Step.target]. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tourTarget(key: String): Modifier = composed {
    val req = remember { BringIntoViewRequester() }
    DisposableEffect(key) { onDispose { Tour.targets.remove(key) } }
    bringIntoViewRequester(req).onGloballyPositioned { c ->
        val b = c.boundsInRoot()
        val old = Tour.targets[key]
        if (old == null || old.bounds != b) Tour.targets[key] = Tour.Target(b, req)
    }
}

private val EASE_OUT = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

/** Draws the guide over the whole screen. [onGo] opens a page ("Show me"). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TourHost(onGo: (Page) -> Unit) {
    val ctx = LocalContext.current
    remember { Tour.init(ctx.applicationContext); true }
    val step = Tour.STEPS.firstOrNull { it.id !in Tour.seen && Tour.targets.containsKey(it.target) } ?: return
    val target = Tour.targets[step.target] ?: return
    val win = LocalWin.current
    val density = LocalDensity.current

    var ready by remember(step.id) { mutableStateOf(false) }
    LaunchedEffect(step.id) {
        // Give the screen a moment to settle (first reading, page change), then bring the option into view
        delay(700)
        runCatching { Tour.targets[step.target]?.requester?.bringIntoView() }
        delay(250)
        ready = true
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var hostSize by remember { mutableStateOf(Size.Zero) }
    val pad = with(density) { 6.dp.toPx() }
    val raw = target.bounds.translate(-origin).inflate(pad)
    // Kept inside the screen so the lit frame is never cut at an edge
    val edge = with(density) { 2.dp.toPx() }
    val hole = if (hostSize == Size.Zero) raw else Rect(
        raw.left.coerceAtLeast(edge), raw.top.coerceAtLeast(edge),
        raw.right.coerceAtMost(hostSize.width - edge), raw.bottom.coerceAtMost(hostSize.height - edge),
    )
    // An option that is still off screen (or too small to see) is not lit yet
    val visible = ready && hole.width > pad * 3 && hole.height > pad * 3 &&
        hole.top >= -pad && hole.bottom <= hostSize.height + pad && hostSize != Size.Zero
    val fade by animateFloatAsState(if (visible) 1f else 0f, tween(220, easing = EASE_OUT), label = "tourFade")
    // The lit hole glides to the next option instead of jumping
    val l = remember { Animatable(hole.left) }
    val t = remember { Animatable(hole.top) }
    val r = remember { Animatable(hole.right) }
    val b = remember { Animatable(hole.bottom) }
    LaunchedEffect(hole) {
        val spec = tween<Float>(if (fade > 0f) 320 else 0, easing = EASE_OUT)
        kotlinx.coroutines.coroutineScope {
            launch { l.animateTo(hole.left, spec) }
            launch { t.animateTo(hole.top, spec) }
            launch { r.animateTo(hole.right, spec) }
            launch { b.animateTo(hole.bottom, spec) }
        }
    }
    if (!visible && fade == 0f) {
        // Still measure the host so the hole lands in the right place when it appears
        Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot(); hostSize = it.size.let { s -> Size(s.width.toFloat(), s.height.toFloat()) } })
        return
    }

    val lit = Rect(l.value, t.value, r.value, b.value)
    val radius = with(density) { 10.dp.toPx() }
    val ring = with(density) { 2.dp.toPx() }
    val total = Tour.pendingAtStart.size
    val index = Tour.pendingAtStart.indexOf(step.id) + 1

    fun primary() {
        Tour.markSeen(step.id)
        step.go?.let(onGo)
        step.section?.let { SettingsNav.section = it }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot(); hostSize = Size(it.size.width.toFloat(), it.size.height.toFloat()) }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = fade }
            .drawBehind {
                drawRect(Color.Black.copy(alpha = 0.62f))
                drawRoundRect(Color.Transparent, lit.topLeft, lit.size, CornerRadius(radius), blendMode = BlendMode.Clear)
                drawRoundRect(win.accent, lit.topLeft, lit.size, CornerRadius(radius), style = Stroke(ring))
            }
            // The grey covers the app: only the note's buttons and the lit option respond
            .pointerInput(step.id) {
                detectTapGestures { p -> if (lit.contains(p)) primary() }
            },
    ) {
        TourCard(
            hole = lit, step = step, counter = if (total > 1 && index > 0) tr("%d de %d", index, total) else null,
            onSkip = { Tour.skipAll() }, onPrimary = { primary() },
        )
    }
}

/** The note: next to the lit option if it is in the side rail, otherwise below it (or above). */
@Composable
private fun TourCard(hole: Rect, step: Tour.Step, counter: String?, onSkip: () -> Unit, onPrimary: () -> Unit) {
    val win = LocalWin.current
    val density = LocalDensity.current
    val onAccent = win.onAccent
    Layout(
        content = {
            Column(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(win.card)
                    .border(1.dp, win.border, RoundedCornerShape(12.dp))
                    .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 6.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tr("NUEVO"), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = onAccent, letterSpacing = 0.6.sp,
                        modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(win.accent).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(tr(step.title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = win.text)
                }
                Spacer(Modifier.height(6.dp))
                Text(tr(step.text), fontSize = 13.sp, color = win.sub, lineHeight = 18.sp, modifier = Modifier.padding(end = 8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    counter?.let { Text(it, fontSize = 12.sp, color = win.sub) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onSkip) { Text(tr("Saltar"), color = win.sub) }
                    Text(
                        tr(if (step.go != null) "Llévame" else "Entendido"),
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = onAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(win.accent)
                            .clickable(onClick = onPrimary)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val margin = with(density) { 12.dp.roundToPx() }
        val maxW = with(density) { 320.dp.roundToPx() }
        val w = minOf(maxW, constraints.maxWidth - margin * 2)
        val card = measurables.first().measure(Constraints(minWidth = w, maxWidth = w))
        val W = constraints.maxWidth
        val H = constraints.maxHeight
        // A tall, narrow option on the left (the side rail): the note goes to its right
        val beside = hole.right + margin + card.width <= W && hole.width < W / 3f && hole.left < W / 3f
        val (x, y) = if (beside) {
            (hole.right + margin).roundToInt() to (hole.center.y - card.height / 2f).roundToInt()
        } else {
            val below = hole.bottom + margin + card.height <= H
            ((hole.center.x - card.width / 2f).roundToInt()) to
                (if (below) (hole.bottom + margin).roundToInt() else (hole.top - margin - card.height).roundToInt())
        }
        layout(W, H) {
            card.place(x.coerceIn(margin, (W - card.width - margin).coerceAtLeast(margin)), y.coerceIn(margin, (H - card.height - margin).coerceAtLeast(margin)))
        }
    }
}
