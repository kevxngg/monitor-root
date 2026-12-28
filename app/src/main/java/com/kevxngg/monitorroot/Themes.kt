package com.kevxngg.monitorroot

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Colour themes. Each one recolours the chosen interface style (Windows 11, macOS or Argus) without
 * changing its shapes; the accent is the theme's own until one is picked in Settings.
 */
object Themes {
    /** Values of [Prefs.theme]: the first four are the plain ones, the coloured themes start at [FIRST]. */
    const val SYSTEM = 0
    const val LIGHT = 1
    const val DARK = 2
    const val BLACK = 3
    const val FIRST = 4
    val PLAIN = listOf("Usar configuración del sistema", "Claro", "Oscuro", "Negro puro")

    class Theme(val name: String, val dark: Boolean, back: Long, card: Long, text: Long, sub: Long, accent: Long) {
        val back = Color(back)
        val card = Color(card)
        val text = Color(text)
        val sub = Color(sub)
        val accent = Color(accent)
    }

    /** Saved by position: new ones go at the end. */
    val ALL = listOf(
        Theme("Medianoche", true, 0xFF0B1220, 0xFF141E33, 0xFFE8EEF9, 0xFF9DADC8, 0xFF6EA8FF),
        Theme("Nord", true, 0xFF2E3440, 0xFF3B4252, 0xFFECEFF4, 0xFFB6C0D1, 0xFF88C0D0),
        Theme("Drácula", true, 0xFF21222C, 0xFF282A36, 0xFFF8F8F2, 0xFFA9B0CC, 0xFFBD93F9),
        Theme("Bosque", true, 0xFF0F1A14, 0xFF18261D, 0xFFE6F0E8, 0xFF9DB3A3, 0xFF7BCB8B),
        Theme("Café", true, 0xFF1E1714, 0xFF2A211C, 0xFFF3E9E0, 0xFFBBA99A, 0xFFE0A46C),
        Theme("Gruvbox", true, 0xFF282828, 0xFF32302F, 0xFFEBDBB2, 0xFFBDAE93, 0xFFFABD2F),
        Theme("Solarized oscuro", true, 0xFF002B36, 0xFF073642, 0xFFEEE8D5, 0xFF9AACAD, 0xFF3DBDB3),
        Theme("Alto contraste", true, 0xFF000000, 0xFF000000, 0xFFFFFFFF, 0xFFE0E0E0, 0xFFFFE000),
        Theme("Solarized claro", false, 0xFFEEE8D5, 0xFFFDF6E3, 0xFF073642, 0xFF526A72, 0xFF1A639A),
        Theme("Papel", false, 0xFFEFE6D6, 0xFFFAF4E8, 0xFF33291F, 0xFF6B5D4C, 0xFF8A4B1F),
        Theme("Lavanda", false, 0xFFE9E6F5, 0xFFF7F5FD, 0xFF241F38, 0xFF5E5779, 0xFF6246C9),
        Theme("Menta", false, 0xFFE0EFE9, 0xFFF3FAF7, 0xFF15302A, 0xFF4B665E, 0xFF0B6E55),
    )

    fun of(choice: Int): Theme? = ALL.getOrNull(choice - FIRST)

    /** Light or dark; null: whatever the system says (macOS is light unless told otherwise). */
    fun isDark(choice: Int): Boolean? = of(choice)?.dark ?: when (choice) {
        LIGHT -> false
        DARK, BLACK -> true
        else -> null
    }

    fun palette(style: Int, dark: Boolean, choice: Int): Win {
        val w = UiStyles.palette(style, dark, pureBlack = choice == BLACK)
        val t = of(choice) ?: return w
        val high = t.card == t.back
        fun ink(a: Float) = t.text.copy(alpha = a).compositeOver(t.card)
        return Accents.apply(
            w.copy(
                mica = t.back, card = t.card, content = lerp(t.back, t.card, 0.5f),
                text = t.text, sub = t.sub, faint = lerp(t.sub, t.card, 0.3f),
                border = ink(if (high) 0.55f else 0.16f), divider = ink(if (high) 0.35f else 0.09f),
                hover = ink(0.12f), control = ink(0.06f),
            ),
            t.accent,
        )
    }

    fun name(choice: Int): String = tr(of(choice)?.name ?: PLAIN[choice.coerceIn(0, PLAIN.size - 1)])
}

/** Choice of theme, each with a small drawing of the app in its colours. Applied at once. */
@Composable
fun ThemeDialog(systemDark: Boolean, onDismiss: () -> Unit) {
    val win = LocalWin.current
    val all = Themes.PLAIN.indices + Themes.ALL.indices.map { it + Themes.FIRST }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Tema de la aplicación"), fontSize = 18.sp) },
        text = {
            Column(Modifier.widthIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                all.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { id ->
                            val on = Prefs.theme == id
                            Column(
                                Modifier.weight(1f).clip(corner(8)).clickable(role = Role.RadioButton) { Prefs.theme = id; Prefs.save() }
                                    .semantics(mergeDescendants = true) { selected = on },
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                ThemePreview(Themes.palette(Prefs.uiStyle, Themes.isDark(id) ?: systemDark, id), on)
                                Text(Themes.name(id), fontSize = 12.sp, lineHeight = 15.sp, color = if (on) win.text else win.sub, modifier = Modifier.padding(horizontal = 2.dp))
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cerrar")) } },
    )
}

@Composable
private fun ThemePreview(w: Win, on: Boolean) {
    val win = LocalWin.current
    val shape = corner(8)
    Column(
        Modifier.fillMaxWidth().height(74.dp).border(if (on) 2.dp else 1.dp, if (on) win.accent else win.border, shape).clip(shape).background(w.mica).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.fillMaxWidth(0.34f).height(6.dp).clip(CircleShape).background(w.text))
            Box(Modifier.fillMaxWidth(0.4f).height(6.dp).clip(CircleShape).background(w.sub))
        }
        Row(
            Modifier.fillMaxWidth().weight(1f).clip(corner(5)).background(w.card).border(1.dp, w.border, corner(5)).padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(0.35f, 0.6f, 0.45f, 1f, 0.7f, 0.5f).forEachIndexed { i, f ->
                Box(Modifier.weight(1f).fillMaxHeight(f).background(if (i == 3) w.accent else w.accent.copy(alpha = 0.35f)))
            }
        }
    }
}
