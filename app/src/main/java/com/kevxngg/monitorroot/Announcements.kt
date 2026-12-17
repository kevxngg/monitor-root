package com.kevxngg.monitorroot

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Calendar

/**
 * Dated messages from the author (Christmas, New Year…), in assets/announcements.json.
 * When Monitor opens on a day inside a message's dates, it shows once per phone.
 * Dates use the phone's own clock and time zone, so a message starts at local midnight everywhere.
 */
object Announcements {
    class Message(val id: String, val title: String, val text: String, val icon: String)

    private const val KEY_SEEN = "annSeen"
    private val DAY = Regex("""^(\d{4})-(\d{2})-(\d{2})$""")
    private val ID = Regex("""^[\w.-]{1,64}$""")

    /** Local midnight of "YYYY-MM-DD", or null. */
    fun dayStart(s: String, cal: Calendar = Calendar.getInstance()): Long? {
        val m = DAY.find(s) ?: return null
        val c = cal.clone() as Calendar
        c.clear()
        c.set(m.groupValues[1].toInt(), m.groupValues[2].toInt() - 1, m.groupValues[3].toInt(), 0, 0, 0)
        return c.timeInMillis
    }

    private fun textOf(o: JSONObject?, lang: String): String {
        if (o == null) return ""
        val base = lang.substringBefore('-')
        return listOf(lang, base, "en").firstNotNullOfOrNull { k -> o.optString(k).takeIf { it.isNotBlank() } }
            ?: o.keys().asSequence().map { o.optString(it) }.firstOrNull { it.isNotBlank() } ?: ""
    }

    /** The first message for today the phone has not seen, in [lang]. Pure, for the tests. */
    fun pick(json: String, now: Long, seen: Set<String>, lang: String, cal: Calendar = Calendar.getInstance()): Message? {
        val list = runCatching { JSONObject(json).optJSONArray("announcements") }.getOrNull() ?: return null
        for (i in 0 until list.length()) {
            val a = list.optJSONObject(i) ?: continue
            val id = a.optString("id")
            if (!ID.matches(id) || id in seen) continue
            val from = dayStart(a.optString("from"), cal) ?: continue
            val untilDay = dayStart(a.optString("until"), cal) ?: continue
            // "until" counts the whole day (a day is not always 24 h when the clocks change)
            val until = (cal.clone() as Calendar).apply { timeInMillis = untilDay; add(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
            if (from >= until || now < from || now >= until) continue
            val title = textOf(a.optJSONObject("title"), lang).trim().take(80)
            val text = textOf(a.optJSONObject("message"), lang).trim().take(700)
            if (title.isEmpty() && text.isEmpty()) continue
            val icon = a.optString("icon").takeIf { it in setOf("tree", "spark", "heart") } ?: "spark"
            return Message(id, title, text, icon)
        }
        return null
    }

    fun seen(ctx: Context): Set<String> =
        ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE).getStringSet(KEY_SEEN, null)?.toSet() ?: emptySet()

    fun markSeen(ctx: Context, id: String) {
        val p = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
        p.edit().putStringSet(KEY_SEEN, (seen(ctx) + id).toList().takeLast(50).toSet()).apply()
    }

    fun today(ctx: Context): Message? = runCatching {
        val json = ctx.assets.open("announcements.json").bufferedReader().use { it.readText() }
        pick(json, System.currentTimeMillis(), seen(ctx), I18n.lang)
    }.getOrNull()
}

/** Shows today's message once, a moment after Monitor opens. */
@Composable
fun AnnouncementHost() {
    val ctx = LocalContext.current
    val win = LocalWin.current
    var msg by remember { mutableStateOf<Announcements.Message?>(null) }
    LaunchedEffect(Unit) {
        delay(1500)
        val m = withContext(Dispatchers.IO) { Announcements.today(ctx) } ?: return@LaunchedEffect
        // Once per phone, even if it is closed without tapping the button
        Announcements.markSeen(ctx, m.id)
        msg = m
    }
    val m = msg ?: return
    AlertDialog(
        onDismissRequest = { msg = null },
        icon = {
            Icon(
                when (m.icon) {
                    "tree" -> Icons.Outlined.Park
                    "heart" -> Icons.Outlined.FavoriteBorder
                    else -> Icons.Outlined.AutoAwesome
                },
                null, tint = win.accent, modifier = Modifier.size(32.dp),
            )
        },
        title = { Text(m.title, fontSize = 20.sp, textAlign = TextAlign.Center) },
        text = {
            Box(Modifier.verticalScroll(rememberScrollState())) {
                Text(m.text, fontSize = 14.sp, lineHeight = 20.sp, color = win.text)
            }
        },
        confirmButton = { TextButton(onClick = { msg = null }) { Text(tr("Gracias")) } },
    )
}
