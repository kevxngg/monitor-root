package com.kevxngg.monitorroot

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Files, connections and pipes a process has open (the links of /proc/PID/fd). Needs root. */
object OpenFiles {
    enum class Kind(val title: String) { FILE("Archivos"), DEVICE("Dispositivos"), SOCKET("Conexiones"), OTHER("Otros") }

    class Entry(val kind: Kind, val path: String, val count: Int)

    fun kindOf(target: String): Kind = when {
        target.startsWith("/dev/") -> Kind.DEVICE
        target.startsWith("socket:") -> Kind.SOCKET
        target.startsWith("/memfd:") || target.startsWith("/dmabuf:") -> Kind.OTHER
        target.startsWith("/") -> Kind.FILE
        else -> Kind.OTHER
    }

    /** Lines of `ls -l` → what each link points to. Sockets, pipes and events are grouped by type. */
    fun parse(lines: List<String>): List<Entry> = lines
        .mapNotNull { l -> l.indexOf(" -> ").takeIf { it > 0 }?.let { l.substring(it + 4).trim() } }
        .filter { it.isNotEmpty() }
        .map { t -> if (t.startsWith("socket:") || t.startsWith("pipe:")) t.substringBefore(':') else t }
        .groupingBy { it }.eachCount()
        .map { (path, n) -> Entry(if (path == "socket") Kind.SOCKET else kindOf(path), path, n) }
        .sortedWith(compareBy({ it.kind }, { it.path }))

    fun read(pids: List<Int>): List<Entry> = parse(RootShell.run(pids.joinToString("; ") { "ls -l /proc/$it/fd 2>/dev/null" }))
}

@Composable
fun OpenFilesDialog(name: String, pids: List<Int>, onDismiss: () -> Unit) {
    val win = LocalWin.current
    val list by produceState<List<OpenFiles.Entry>?>(null, pids) { value = withContext(Dispatchers.IO) { OpenFiles.read(pids) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Archivos abiertos: %s", name), fontSize = 18.sp) },
        text = {
            val l = list
            when {
                l == null -> Text(tr("Cargando…"), fontSize = 13.sp, color = win.sub)
                l.isEmpty() -> Text(tr("No hay archivos abiertos, o el proceso ya terminó."), fontSize = 13.sp, color = win.sub)
                else -> SelectionContainer {
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        l.groupBy { it.kind }.forEach { (kind, entries) ->
                            item {
                                Text(
                                    "${tr(kind.title)} (${entries.sumOf { it.count }})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                    color = win.text, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                                )
                            }
                            items(entries) { e ->
                                Text(
                                    if (e.count > 1) "${e.path}  ×${e.count}" else e.path,
                                    fontSize = 11.5.sp, lineHeight = 15.sp, fontFamily = FontFamily.Monospace, color = win.sub, modifier = Modifier.padding(vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cerrar")) } },
    )
}
