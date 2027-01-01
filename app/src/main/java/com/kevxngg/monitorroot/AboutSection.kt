package com.kevxngg.monitorroot

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ===================== PROJECT DATA =====================

private const val REPO = "https://github.com/kevxngg/monitor-root"
private const val DEV = "kevxngg"
private const val WEB = "https://kevxngg.github.io/monitor-root/"

/** People whose reports and ideas ended up in a version, newest first. */
private val THANKS = listOf("axonasif", "Ozz_Val", "PsykoRider", "drawinggh", "itsvoidrunner", "user947551", "wmyers198627-ops")

/** People who wrote code that is part of the app (merged pull requests). */
private val CONTRIBUTORS = listOf("Vladivostok1017")

/** Social network: name, username, link (null = the username is copied) and icon. */
private class Social(val name: String, val user: String, val url: String?, val icon: ImageVector)

/** The developer's social networks (generic icons, no brand logos). */
private val SOCIALS = listOf(
    Social("GitHub", "@kevxngg", "https://github.com/kevxngg", Ico.Code),
    Social("Instagram", "@kevxngg", "https://www.instagram.com/kevxngg", Ico.PhotoCamera),
    Social("Facebook", "kevxngg", "https://www.facebook.com/kevxngg", Ico.Groups),
    Social("LinkedIn", "kevxngg", "https://www.linkedin.com/in/kevxngg", Ico.Work),
    Social("TikTok", "@kevxngg", "https://www.tiktok.com/@kevxngg", Ico.MusicNote),
    Social("Telegram", "@kevxngg", "https://t.me/kevxngg", Ico.Send),
    // Discord has no public link by username: tapping it copies
    Social("Discord", "kevxngg", null, Ico.Forum),
)

private fun open(ctx: Context, url: String) {
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

private fun rootManager(): String? {
    if (RootShell.mode == RootShell.Mode.HELPER) return tr("Servicio de la ROM (sin root)")
    if (RootShell.mode == RootShell.Mode.SHIZUKU) return tr("Shizuku (sin root)")
    if (RootShell.basic) return tr("Básico (sin root)")
    val out = RootShell.run(
        "magisk -c 2>/dev/null || /data/adb/ksud -V 2>/dev/null || /data/adb/apd -V 2>/dev/null"
    ).firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when {
        out.contains("MAGISK", true) -> "Magisk " + out.substringBefore(':')
        out.startsWith("ksud", true) -> "KernelSU " + out.substringAfter(' ')
        out.startsWith("apd", true) -> "APatch " + out.substringAfter(' ')
        else -> out
    }
}

/** App logo (the same as the launcher icon). */
@Composable
fun AppLogo(size: Int) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size / 4).dp))
            .background(Brush.verticalGradient(listOf(colorResource(R.color.ic_bg), colorResource(R.color.ic_bg_end)))),
        contentAlignment = Alignment.Center,
    ) {
        // The drawing keeps the margin that launchers cut: a third of its size
        Image(painterResource(R.drawable.ic_launcher_fg), null, modifier = Modifier.requiredSize((size * 1.5f).dp))
    }
}

private fun appVersion(ctx: Context): String = try {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
} catch (e: Exception) {
    ""
}

/** Everything about Monitor Root: drawn inside its section of Settings. */
@Composable
fun AboutContent(snap: Snapshot) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val version = remember { appVersion(ctx) }
    var root by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    var copiedUser by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { root = withContext(Dispatchers.IO) { rootManager() } }
    val hw = rememberDeviceInfo(snap)

    AboutHeader(version)

    // ---- What people come here for ----
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuickLink(Ico.News, tr("Novedades"), Modifier.weight(1f)) { open(ctx, "$REPO/releases") }
        QuickLink(Ico.Globe, tr("Sitio web"), Modifier.weight(1f)) { open(ctx, WEB) }
        QuickLink(Ico.Code, "GitHub", Modifier.weight(1f)) { open(ctx, REPO) }
        QuickLink(Ico.BugReport, tr("Informar"), Modifier.weight(1f), description = tr("Informar un problema")) {
            // The issue opens with the phone's data filled in and the diagnostics report copied
            val app = ctx.applicationContext
            Thread { reportOnGitHub(app, Diag.report(app)) }.start()
        }
    }

    // ---- The phone (useful when reporting a problem) ----
    val ram = listOfNotNull(nominalRamGb(snap.mem.totalKb)?.let { "$it GB" }, hw?.memoryType).joinToString(" · ")
    val storage = listOfNotNull(hw?.storageModel, hw?.storageType).joinToString(" · ")
    val device = listOf(
        Triple(Ico.PhoneAndroid, tr("Dispositivo"), "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"),
        Triple(Ico.Android, "Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"),
        Triple(Ico.Memory, tr("Procesador"), listOfNotNull(socName(), hw?.coreTypes).joinToString("\n")),
        Triple(Ico.DeveloperBoard, "GPU", GlInfo.renderer ?: snap.gpu.model.orEmpty()),
        Triple(Ico.Ram, tr("Memoria"), ram),
        Triple(Ico.Storage, tr("Almacenamiento"), storage),
        Triple(Ico.Wifi, "Wi-Fi", hw?.wifiChip.orEmpty()),
        Triple(Ico.SignalCellularAlt, tr("Módem"), hw?.modem.orEmpty()),
        Triple(Ico.Terminal, tr("Kernel"), System.getProperty("os.version").orEmpty()),
        Triple(Ico.AdminPanelSettings, tr("Gestor de root"), root.orEmpty()),
    ).filter { it.third.isNotBlank() }
    SectionTitle(tr("Tu teléfono"))
    AboutCard {
        device.forEachIndexed { i, (icon, title, value) ->
            if (i > 0) AboutDivider()
            SpecRow(icon, title, value)
        }
        AboutDivider()
        Row(
            Modifier.fillMaxWidth().clickable {
                val text = "Monitor $version\n" + device.joinToString("\n") { "${it.second}: ${it.third.replace("\n", " · ")}" }
                clipboard.setText(AnnotatedString(text))
                copied = true
            }.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (copied) Ico.Check else Ico.ContentCopy, null, tint = win.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(14.dp))
            Text(if (copied) tr("Información copiada") else tr("Copiar información"), fontSize = 14.sp, color = win.accent)
        }
    }

    // ---- License: what a copy may do and what it must keep ----
    SectionTitle(tr("Licencia"))
    AboutCard {
        AboutRow(Ico.Certificate, "GNU AGPL v3", tr("Código abierto y sin garantía. Puedes usarlo, estudiarlo y modificarlo si tu versión sigue siendo abierta.")) { open(ctx, "$REPO/blob/main/LICENSE") }
        AboutDivider()
        AboutRow(Ico.Handshake, tr("Respeta la autoría"), tr("Toda copia o versión modificada debe decir que se basa en Monitor Root, de kevxngg, y no presentarse como la oficial.")) { open(ctx, "$REPO/blob/main/NOTICE") }
    }

    // ---- Thanks ----
    SectionTitle(tr("Agradecimientos"))
    AboutCard {
        // The Argus style is ported from its source code (same license)
        AboutRow(Ico.Dashboard, "Argus · Ray-lea", tr("El estilo Argus viene de su código (AGPL v3).")) { open(ctx, "https://github.com/Ray-lea/Argus") }
        AboutDivider()
        AboutRow(Ico.Code, tr("Contribuidores"), CONTRIBUTORS.joinToString(", ") { "@$it" }) { open(ctx, "$REPO/graphs/contributors") }
        AboutDivider()
        AboutRow(Ico.FavoriteBorder, tr("Informes e ideas"), THANKS.joinToString(", ") { "@$it" }) { open(ctx, "$REPO/issues?q=is%3Aissue") }
        AboutDivider()
        AboutRow(Ico.Brush, "Fluent UI System Icons · Microsoft", tr("Los iconos de la app (licencia MIT).")) { open(ctx, "https://github.com/microsoft/fluentui-system-icons") }
    }

    // ---- Social networks ----
    SectionTitle(tr("Redes sociales"))
    SocialLinks(copiedUser) { sn ->
        if (sn.url != null) open(ctx, sn.url)
        else {
            clipboard.setText(AnnotatedString(sn.user))
            copiedUser = sn.name
        }
    }

    Text(
        "Monitor Root $version · © ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} $DEV",
        fontSize = 11.sp, color = win.sub, lineHeight = 16.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    )
}

@Composable
private fun AboutHeader(version: String) {
    val win = LocalWin.current
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxWidth().clip(corner(12))
            .background(win.card)
            .background(Brush.verticalGradient(listOf(win.accent.copy(alpha = if (win.dark) 0.20f else 0.13f), Color.Transparent)))
            .border(1.dp, win.border, corner(12))
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppLogo(72)
        Spacer(Modifier.height(12.dp))
        Text("Monitor Root", fontSize = 21.sp, fontWeight = FontWeight.SemiBold, color = win.text)
        Spacer(Modifier.height(2.dp))
        Text(tr("Monitor del sistema para Android, con root o sin él"), fontSize = 13.sp, lineHeight = 18.sp, color = win.sub, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill("${tr("Versión")} $version", null, null)
            Pill(isolated("@$DEV"), Ico.Person) { open(ctx, "https://github.com/$DEV") }
        }
    }
}

@Composable
private fun Pill(text: String, icon: ImageVector?, onClick: (() -> Unit)?) {
    val win = LocalWin.current
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.clip(shape).background(win.content.copy(alpha = 0.7f)).border(1.dp, win.border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 34.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = win.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontSize = 13.sp, color = win.text, maxLines = 1)
    }
}

@Composable
private fun QuickLink(icon: ImageVector, text: String, modifier: Modifier, description: String = text, onClick: () -> Unit) {
    val win = LocalWin.current
    Column(
        modifier.fillMaxHeight().clip(corner(10)).background(win.card).border(1.dp, win.border, corner(10))
            .clickable(onClickLabel = description, onClick = onClick).padding(horizontal = 4.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, tint = win.accent, modifier = Modifier.size(22.dp))
        Text(text, fontSize = 11.5.sp, color = win.text, maxLines = 2, textAlign = TextAlign.Center, lineHeight = 14.sp, overflow = TextOverflow.Ellipsis)
    }
}

/** Keeps the order of names such as "8 GB · LPDDR5" or "@user" in languages written right to left. */
private fun isolated(s: String) = s.lines().joinToString("\n") { "\u2068$it\u2069" }

/** A piece of hardware: its name on the left and which one it is on the right. */
@Composable
private fun SpecRow(icon: ImageVector, title: String, value: String) {
    val win = LocalWin.current
    Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = win.sub, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, fontSize = 13.sp, color = win.sub, lineHeight = 19.sp, maxLines = 1)
        Spacer(Modifier.width(14.dp))
        Text(isolated(value), fontSize = 13.sp, color = win.text, lineHeight = 19.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SocialLinks(copied: String?, onOpen: (Social) -> Unit) {
    val win = LocalWin.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SOCIALS.forEach { sn ->
            val shape = RoundedCornerShape(50)
            Row(
                Modifier.clip(shape).background(win.card).border(1.dp, win.border, shape)
                    .clickable(onClickLabel = sn.user) { onOpen(sn) }.heightIn(min = 40.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(sn.icon, null, tint = win.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (copied == sn.name) tr("Usuario copiado") else sn.name, fontSize = 13.sp, color = win.text, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LocalWin.current.text,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun AboutCard(content: @Composable ColumnScope.() -> Unit) {
    val win = LocalWin.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(corner(8))
            .background(win.card)
            .border(1.dp, win.border, corner(8)),
        content = content,
    )
}

@Composable
private fun AboutDivider() {
    Box(Modifier.padding(start = 52.dp).fillMaxWidth().height(1.dp).background(LocalWin.current.divider))
}

@Composable
private fun AboutRow(icon: ImageVector, title: String, value: String, copyIcon: Boolean = false, onClick: (() -> Unit)? = null) {
    val win = LocalWin.current
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = win.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = win.text, lineHeight = 19.sp)
            Text(value, fontSize = 12.sp, color = win.sub, lineHeight = 16.sp)
        }
        if (onClick != null) {
            Spacer(Modifier.width(12.dp))
            Icon(if (copyIcon) Ico.ContentCopy else Ico.OpenInNew, null, tint = win.sub, modifier = Modifier.size(16.dp))
        }
    }
}
