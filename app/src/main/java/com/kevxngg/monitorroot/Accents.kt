package com.kevxngg.monitorroot

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Text or icon on top of the accent: black or white, whichever reads better (always over 4.5:1). */
val Win.onAccent: Color get() = Accents.on(accent)

/**
 * Accent colour of the whole app. A choice is a hue, not a fixed colour: its lightness is worked out
 * for each theme so that text in the accent can always be read (4.5:1 against the cards).
 */
object Accents {
    /** Values of [Prefs.accent]; the presets start at [FIRST]. */
    const val STYLE = 0
    const val WALLPAPER = 1
    const val CUSTOM = 2
    const val FIRST = 3

    class Preset(val name: String, val hue: Float, val saturation: Float = 0.85f)

    val PRESETS = listOf(
        Preset("Azul", 212f), Preset("Turquesa", 184f), Preset("Verde", 145f), Preset("Lima", 82f), Preset("Ámbar", 43f),
        Preset("Naranja", 24f), Preset("Rojo", 2f), Preset("Rosa", 332f), Preset("Morado", 266f), Preset("Gris", 215f, 0.10f),
    )

    /** Colours from the wallpaper exist since Android 12. */
    val hasWallpaper: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    fun contrast(a: Color, b: Color): Float {
        val x = a.luminance() + 0.05f
        val y = b.luminance() + 0.05f
        return if (x > y) x / y else y / x
    }

    fun on(c: Color): Color = if (contrast(c, Color.Black) >= contrast(c, Color.White)) Color.Black else Color.White

    /** The colour of that hue closest to its most vivid tone that can be read on [back]. */
    fun tone(hue: Float, saturation: Float, dark: Boolean, back: Color): Color {
        var l = if (dark) 0.60f else 0.46f
        val h = ((hue % 360f) + 360f) % 360f
        repeat(50) {
            val c = Color.hsl(h, saturation, l)
            if (contrast(c, back) >= 4.6f) return c
            l = (l + if (dark) 0.01f else -0.01f).coerceIn(0.05f, 0.95f)
        }
        return Color.hsl(h, saturation, l)
    }

    private fun wallpaper(ctx: Context, dark: Boolean, back: Color): Color? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val c = Color(ctx.getColor(if (dark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600))
        return c.takeIf { contrast(it, back) >= 3f }
    }

    /** The chosen accent for this theme; null: the one of the interface style. */
    fun pick(ctx: Context, choice: Int, hue: Int, w: Win): Color? = when (choice) {
        STYLE -> null
        WALLPAPER -> wallpaper(ctx, w.dark, w.card)
        CUSTOM -> tone(hue.toFloat(), 0.85f, w.dark, w.card)
        else -> PRESETS.getOrNull(choice - FIRST)?.let { tone(it.hue, it.saturation, w.dark, w.card) }
    }

    /** The palette with that accent: selected rows and the shading of busy cells follow it. */
    fun apply(w: Win, accent: Color?): Win {
        if (accent == null) return w
        fun over(a: Float) = accent.copy(alpha = a).compositeOver(w.content)
        return w.copy(
            accent = accent,
            // macOS writes white on the selected row, so it needs a dark tone of the colour
            select = if (w.mac) darken(accent) else over(if (w.argus) 0.16f else if (w.dark) 0.28f else 0.20f),
            heatLow = if (w.argus) w.heatLow else over(0.10f),
            heatMid = if (w.argus) w.heatMid else over(0.36f),
        )
    }

    /** The same colour, as dark as white text on it needs. */
    fun darken(c: Color): Color {
        var k = 1f
        var out = c
        while (contrast(out, Color.White) < 4.5f && k > 0.1f) {
            k -= 0.03f
            out = Color(c.red * k, c.green * k, c.blue * k)
        }
        return out
    }
}

/** Current accent, as the control of its Settings row. */
@Composable
fun AccentButton(onClick: () -> Unit) {
    val win = LocalWin.current
    val name = tr("Color de acento")
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(win.accent).border(2.dp, win.border, CircleShape))
    }
}

/** Choice of accent. It is applied at once, so the app behind the dialog is the preview. */
@Composable
fun AccentDialog(onDismiss: () -> Unit) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    fun set(choice: Int) { Prefs.accent = choice; Prefs.save() }
    val base = UiStyles.palette(Prefs.uiStyle, win.dark, Prefs.theme == 3)
    // null colour: the rainbow of the custom choice
    val options = remember(base) {
        buildList<Triple<Int, String, Color?>> {
            add(Triple(Accents.STYLE, "Original", base.accent))
            Accents.pick(ctx, Accents.WALLPAPER, 0, base)?.let { add(Triple(Accents.WALLPAPER, "Fondo de pantalla", it)) }
            Accents.PRESETS.forEachIndexed { i, p -> add(Triple(Accents.FIRST + i, p.name, Accents.tone(p.hue, p.saturation, base.dark, base.card))) }
            add(Triple(Accents.CUSTOM, "A tu gusto", null))
        }
    }
    val rainbow = remember { List(13) { Color.hsl(it * 30f % 360f, 0.85f, 0.58f) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Color de acento"), fontSize = 18.sp) },
        text = {
            Column(Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                options.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                        row.forEach { (id, title, color) ->
                            val on = Prefs.accent == id
                            Column(
                                Modifier.weight(1f).clip(corner(8)).clickable(role = Role.RadioButton) { set(id) }
                                    .semantics(mergeDescendants = true) { selected = on }.padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(
                                    Modifier.size(44.dp).border(2.dp, if (on) win.text else Color.Transparent, CircleShape).padding(5.dp).clip(CircleShape)
                                        .then(if (color != null) Modifier.background(color) else Modifier.background(Brush.sweepGradient(rainbow))),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (on) Icon(
                                        Icons.Outlined.Check, null, modifier = Modifier.size(18.dp),
                                        tint = color?.let(Accents::on) ?: Color.Black,
                                    )
                                }
                                Text(tr(title), fontSize = 11.sp, lineHeight = 13.sp, color = if (on) win.text else win.sub, textAlign = TextAlign.Center, maxLines = 2)
                            }
                        }
                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (Prefs.accent == Accents.CUSTOM) {
                    val tono = tr("Tono")
                    Text(tono, fontSize = 13.sp, color = win.text)
                    Box(contentAlignment = Alignment.Center) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(10.dp).clip(CircleShape).background(Brush.horizontalGradient(rainbow)))
                        Slider(
                            value = Prefs.accentHue.toFloat(), onValueChange = { Prefs.accentHue = it.toInt() }, valueRange = 0f..359f,
                            onValueChangeFinished = { Prefs.save() },
                            modifier = Modifier.semantics { contentDescription = tono },
                            colors = SliderDefaults.colors(thumbColor = win.text, activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cerrar")) } },
    )
}
