package com.kevxngg.monitorroot

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Rules per app: a CPU priority and the cores it may use, given again every time the app starts a
 * process (Android forgets both when it closes). Needs root.
 */
object Rules {
    /** [nice] or [mask] null: that part is left as Android sets it. */
    data class Rule(val pkg: String, val nice: Int?, val mask: Long?)

    private var sp: SharedPreferences? = null
    var all by mutableStateOf<Map<String, Rule>>(emptyMap())
        private set

    /** Processes that already have their cores set ("pid/start"), so it is done once. */
    private val placed = HashSet<String>()

    fun init(ctx: Context) {
        val p = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        sp = p
        all = decode(p.getStringSet("rules", null))
    }

    /** Off the main thread: what the previous rule changed and the new one does not is put back as it was. */
    fun set(rule: Rule) {
        all[rule.pkg]?.let { old -> undo(old.copy(nice = old.nice.takeIf { rule.nice == null }, mask = old.mask.takeIf { rule.mask == null })) }
        all = if (rule.nice == null && rule.mask == null) all - rule.pkg else all + (rule.pkg to rule)
        synchronized(placed) { placed.clear() }
        sp?.edit()?.putStringSet("rules", encode(all.values))?.apply()
    }

    private fun undo(r: Rule) {
        if (RootShell.noRoot) return
        if (r.nice != null) Actions.normalPriority(listOf(r.pkg))
        if (r.mask != null) {
            val full = (1L shl Runtime.getRuntime().availableProcessors()) - 1
            RootShell.run("for p in \$(pidof ${Actions.q(r.pkg)}); do taskset -ap ${full.toString(16)} \$p; done")
        }
    }

    fun clear() {
        all.values.forEach(::undo)
        all = emptyMap()
        sp?.edit()?.remove("rules")?.apply()
    }

    fun encode(rules: Collection<Rule>): Set<String> = rules.map { "${it.pkg}|${it.nice ?: ""}|${it.mask?.toString(16) ?: ""}" }.toSet()

    /** Damaged entries are skipped. */
    fun decode(set: Set<String>?): Map<String, Rule> = set.orEmpty().mapNotNull { e ->
        val f = e.split('|')
        if (f.size != 3 || f[0].isEmpty()) return@mapNotNull null
        val nice = f[1].toIntOrNull()?.takeIf { it in -20..19 }
        val mask = f[2].toLongOrNull(16)?.takeIf { it > 0 }
        if (nice == null && mask == null) null else f[0] to Rule(f[0], nice, mask)
    }.toMap()

    /** Processes whose priority is not the one of their rule, by the priority they need. */
    fun toRenice(rules: Map<String, Rule>, procs: List<ProcInfo>): Map<Int, List<ProcInfo>> =
        procs.filter { p -> rules[p.pkg]?.nice?.let { it != p.nice } == true }.groupBy { rules.getValue(it.pkg!!).nice!! }

    /** Called with every full reading, off the main thread. */
    fun apply(procs: List<ProcInfo>) {
        val rules = all
        if (rules.isEmpty() || RootShell.noRoot) return
        toRenice(rules, procs).forEach { (nice, list) -> Actions.setNice(list, nice) }
        synchronized(placed) {
            val alive = HashSet<String>()
            procs.forEach { p ->
                val mask = rules[p.pkg]?.mask ?: return@forEach
                val id = "${p.pid}/${p.startTicks}"
                alive.add(id)
                if (placed.add(id)) Actions.setAffinity(p.pid, mask)
            }
            placed.retainAll(alive)
        }
    }
}

/** Dialog to give an app its rule. */
@Composable
fun RuleDialog(name: String, pkg: String, cores: Int, onDismiss: () -> Unit) {
    val win = LocalWin.current
    val now = Rules.all[pkg]
    val full = (1L shl cores) - 1
    var nice by remember { mutableStateOf(now?.nice) }
    var mask by remember { mutableLongStateOf((now?.mask ?: full) and full) }
    val names = listOf(tr("Sin cambios")) + PRIORITIES.map { tr(it.first) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Regla para %s", name), fontSize = 18.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    tr("Monitor la vuelve a aplicar cada vez que la app se abre, mientras Monitor esté abierto."),
                    fontSize = 13.sp, color = win.sub,
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Prioridad"), fontSize = 14.sp, color = win.text, modifier = Modifier.weight(1f))
                    val at = nice?.let { n -> PRIORITIES.indexOfFirst { it.second == n } + 1 } ?: 0
                    WinDropdown(names, at) { nice = if (it == 0) null else PRIORITIES[it - 1].second }
                }
                Spacer(Modifier.height(8.dp))
                Text(tr("Núcleos que puede usar"), fontSize = 14.sp, color = win.text)
                for (row in (0 until cores).chunked(2)) {
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { i ->
                            val bit = 1L shl i
                            Row(Modifier.weight(1f).clickable { mask = mask xor bit }, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = mask and bit != 0L, onCheckedChange = { mask = mask xor bit })
                                Text("CPU $i", fontSize = 14.sp, color = win.text)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = mask != 0L, onClick = {
                val rule = Rules.Rule(pkg, nice, mask.takeIf { it != full })
                Thread { Rules.set(rule) }.start()
                Feedback.show(tr("Regla guardada: %s", name))
                onDismiss()
            }) { Text(tr("Guardar")) }
        },
        dismissButton = {
            Row {
                if (now != null) TextButton(onClick = {
                    Thread { Rules.set(Rules.Rule(pkg, null, null)) }.start()
                    onDismiss()
                }) { Text(tr("Quitar")) }
                TextButton(onClick = onDismiss) { Text(tr("Cancelar")) }
            }
        },
    )
}
