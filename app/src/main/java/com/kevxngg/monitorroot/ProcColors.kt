package com.kevxngg.monitorroot

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Process highlighting, like System Informer: each kind of process gets a row colour, so
 * Monitor itself, suspended processes, the system and background services stand out at a glance.
 * Each kind's colour can be chosen, or turned off.
 */
object ProcColors {
    enum class Kind(val key: String, val label: String, val defaultColor: Int) {
        OWN("own", "Monitor", 0),
        SUSPENDED("susp", "Procesos suspendidos", 3),
        SYSTEM("sys", "Sistema y procesos nativos", 2),
        SERVICE("svc", "Servicios y apps en segundo plano", 1),
        APP("app", "Aplicaciones", -1),
    }

    /** Palette names (Spanish keys for [tr]) with their light and dark-theme row colours. */
    val PALETTE = listOf(
        Triple("Amarillo", Color(0xFFFFF1B0), Color(0x45FFD60A)),
        Triple("Rosa", Color(0xFFFFD9E6), Color(0x45FF5C8A)),
        Triple("Azul", Color(0xFFD7E6FF), Color(0x453D8BFF)),
        Triple("Gris", Color(0xFFE2E2E2), Color(0x40A0A0A0)),
        Triple("Verde", Color(0xFFD9F5D0), Color(0x4530C050)),
        Triple("Morado", Color(0xFFEADCFF), Color(0x45A06BFF)),
        Triple("Naranja", Color(0xFFFFE2C4), Color(0x45FF9030)),
        Triple("Cian", Color(0xFFCFF3F7), Color(0x4530C8E0)),
    )

    private var sp: SharedPreferences? = null
    var enabled by mutableStateOf(false)
    var colors by mutableStateOf(Kind.entries.associateWith { it.defaultColor })

    fun init(ctx: Context) {
        val p = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        sp = p
        enabled = p.getBoolean("procColorsOn", false)
        colors = decode(p.getString("procColors", null))
    }

    fun save() {
        sp?.edit()?.putBoolean("procColorsOn", enabled)?.putString("procColors", encode(colors))?.apply()
    }

    fun set(kind: Kind, color: Int) {
        colors = colors + (kind to color)
        save()
    }

    /** "own=0,susp=3,…"; unknown kinds and out-of-range colours fall back to the defaults. Pure, for the tests. */
    fun encode(m: Map<Kind, Int>): String = Kind.entries.joinToString(",") { "${it.key}=${m[it] ?: it.defaultColor}" }

    fun decode(s: String?): Map<Kind, Int> {
        val read = (s ?: "").split(',').mapNotNull { e ->
            val (k, v) = e.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            val kind = Kind.entries.firstOrNull { it.key == k } ?: return@mapNotNull null
            val c = v.toIntOrNull()?.takeIf { it in -1 until PALETTE.size } ?: return@mapNotNull null
            kind to c
        }.toMap()
        return Kind.entries.associateWith { read[it] ?: it.defaultColor }
    }

    /** Which kind a process or app row is; the first that applies wins. Pure, for the tests. */
    fun kindOf(pkg: String?, ownPkg: String, suspended: Boolean, systemApp: Boolean, launchable: Boolean): Kind = when {
        pkg == ownPkg -> Kind.OWN
        suspended -> Kind.SUSPENDED
        pkg == null || systemApp -> Kind.SYSTEM
        !launchable -> Kind.SERVICE
        else -> Kind.APP
    }

    fun kindOf(p: ProcInfo, ownPkg: String): Kind =
        kindOf(p.pkg, ownPkg, p.state == 'T' || p.state == 't', p.pkg?.let { Apps.meta(it)?.system } == true, p.launchable)

    /** Row colour for [kind], or null when highlighting is off or the kind has no colour. */
    fun tint(kind: Kind, dark: Boolean): Color? {
        if (!enabled) return null
        val i = colors[kind] ?: -1
        val c = PALETTE.getOrNull(i) ?: return null
        return if (dark) c.third else c.second
    }
}

/** Settings card: turn highlighting on and pick each kind's colour. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProcColorsCard() {
    val win = LocalWin.current
    SettingCard(Icons.Outlined.Palette, tr("Colores de procesos"), tr("Colorea las filas de Procesos y Detalles según el tipo de proceso.")) {
        WinSwitch(ProcColors.enabled) { ProcColors.enabled = it; ProcColors.save() }
    }
    if (!ProcColors.enabled) return
    Column(
        Modifier
            .fillMaxWidth()
            .clip(corner(6))
            .background(win.card)
            .border(1.dp, win.border, corner(6))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        ProcColors.Kind.entries.forEach { kind ->
            val chosen = ProcColors.colors[kind] ?: -1
            Column(Modifier.padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(width = 26.dp, height = 18.dp).clip(corner(3))
                            .background(ProcColors.PALETTE.getOrNull(chosen)?.let { if (win.dark) it.third else it.second } ?: Color.Transparent)
                            .border(1.dp, win.border, corner(3)),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(if (kind == ProcColors.Kind.OWN) kind.label else tr(kind.label), fontSize = 14.sp, color = win.text)
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(Modifier.padding(start = 36.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Swatch(null, chosen == -1, tr("Sin color")) { ProcColors.set(kind, -1) }
                    ProcColors.PALETTE.forEachIndexed { i, (name, light, dark) ->
                        Swatch(if (win.dark) dark else light, chosen == i, tr(name)) { ProcColors.set(kind, i) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Swatch(color: Color?, selected: Boolean, name: String, onClick: () -> Unit) {
    val win = LocalWin.current
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(color ?: win.content)
            .border(if (selected) 2.dp else 1.dp, if (selected) win.accent else win.border, CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name; this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        when {
            selected -> Icon(Icons.Outlined.Check, null, tint = if (color == null) win.sub else win.text, modifier = Modifier.size(16.dp))
            color == null -> Icon(Icons.Outlined.Block, null, tint = win.sub, modifier = Modifier.size(16.dp))
        }
    }
}
