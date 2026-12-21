package com.kevxngg.monitorroot

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ISSUES = "https://github.com/kevxngg/monitor-root/issues/new"

/** Copies the report and opens a new GitHub issue with the phone's data already filled in. */
fun reportOnGitHub(ctx: Context, report: String) {
    try {
        ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Monitor", report))
    } catch (_: Exception) {
    }
    // The link carries only the device summary (URLs have a size limit); the full report is pasted
    val head = report.lineSequence().takeWhile { it.isNotBlank() }.joinToString("\n")
    val body = "**Describe the problem:**\n\n\n**Device:**\n```\n$head\n```\n\n**Diagnostics report** (already copied, paste it here):\n"
    val url = ISSUES + "?title=" + Uri.encode("Problem on " + android.os.Build.MODEL) + "&body=" + Uri.encode(body)
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

/** Shows the diagnostics report, with share, copy, report on GitHub and delete. */
@Composable
fun DiagDialog(onDismiss: () -> Unit) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SelfCheck.Item>?>(null) }
    LaunchedEffect(Unit) { text = withContext(Dispatchers.IO) { Diag.report(ctx) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Informe de diagnóstico"), fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    tr("Qué funciones van bien y cuáles fallan en este teléfono. Se guarda solo aquí: no se envía nada a menos que lo compartas."),
                    fontSize = 12.sp, color = win.sub,
                )
                // Check now: tries every feature at once and keeps the result in the report
                // Always with its label (an icon alone said nothing on a phone), in the accent colour
                val onAccent = if (win.accent.luminance() > 0.45f) Color(0xFF111111) else Color.White
                Row(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (checking) win.hover else win.accent)
                        .clickable(enabled = !checking) {
                        checking = true
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { runCatching { SelfCheck.run(ctx) }.getOrNull() }
                            results = r
                            text = withContext(Dispatchers.IO) { Diag.report(ctx) }
                            checking = false
                        }
                    }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.TaskAlt, null, tint = if (checking) win.sub else onAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (checking) tr("Comprobando…") else tr("Comprobar ahora"),
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (checking) win.sub else onAccent,
                    )
                }
                results?.let { CheckResults(it) }
                Box(Modifier.heightIn(max = if (results != null) 200.dp else 360.dp).verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                    SelectionContainer {
                        Text(text ?: tr("Cargando…"), fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = win.text)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        val t = text ?: return@TextButton
                        try {
                            ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Monitor", t))
                            Feedback.show(tr("Informe copiado"))
                        } catch (_: Exception) {
                        }
                    }) { Text(tr("Copiar")) }
                    TextButton(onClick = { confirmClear = true }) { Text(tr("Borrar")) }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { text?.let { reportOnGitHub(ctx, it) } }) { Text(tr("Informar en GitHub")) }
                TextButton(onClick = {
                    val t = text ?: return@TextButton
                    try {
                        ctx.startActivity(
                            Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), null)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {
                    }
                }) { Text(tr("Compartir")) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cerrar")) } },
    )
    if (confirmClear) {
        ConfirmDialog(tr("Informe de diagnóstico"), tr("¿Borrar el informe de diagnóstico?"), tr("Borrar"), onConfirm = {
            scope.launch(Dispatchers.IO) {
                Diag.clear(ctx)
                text = Diag.report(ctx)
            }
        }, onDismiss = { confirmClear = false })
    }
}

/** Result of "Check now": one line per feature, with its state. */
@Composable
private fun CheckResults(items: List<SelfCheck.Item>) {
    val win = LocalWin.current
    val ok = Color(if (win.dark) 0xFF6CCB5F else 0xFF0F7B0F)
    val bad = Color(if (win.dark) 0xFFFF99A4 else 0xFFC42B1C)
    Column(
        Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val fails = items.count { it.state == SelfCheck.State.FAIL }
        Text(
            if (fails == 0) tr("Todo lo que este teléfono permite funciona.") else tr("%d funciones fallan.", fails),
            fontSize = 13.sp, color = if (fails == 0) ok else bad,
        )
        items.forEach { item ->
            val (icon, tint) = when (item.state) {
                SelfCheck.State.OK -> Icons.Outlined.CheckCircle to ok
                SelfCheck.State.LIMITED -> Icons.Outlined.Info to win.warn
                SelfCheck.State.UNAVAILABLE -> Icons.Outlined.RemoveCircleOutline to win.sub
                SelfCheck.State.FAIL -> Icons.Outlined.ErrorOutline to bad
            }
            Row(verticalAlignment = Alignment.Top) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(item.name, fontSize = 13.sp, color = win.text)
                    Text(item.detail, fontSize = 11.sp, color = win.sub)
                }
            }
        }
    }
}
