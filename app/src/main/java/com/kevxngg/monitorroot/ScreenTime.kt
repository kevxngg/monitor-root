package com.kevxngg.monitorroot

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

/**
 * How long the screen has been on: since the last charge, however many days ago that was, and on
 * each of the last days. Android keeps the moments it goes on and off for about a week.
 */
object ScreenTime {
    const val DAYS = 7

    /** The screen went on or off at [t]. */
    class Event(val t: Long, val on: Boolean)

    /** Time on battery between two charges. [end] null: it is still going. */
    class Discharge(val start: Long, val end: Long?)

    class Day(val start: Long, val ms: Long)

    class Data(val discharge: Discharge?, val dischargeMs: Long, val days: List<Day>)

    // ---- Counting (pure, for the tests) ----

    /** Moments with the screen on, up to [now]. An "on" with no "off" after it lasts until the next record. */
    fun intervals(events: List<Event>, now: Long): List<LongRange> {
        val out = ArrayList<LongRange>()
        var from: Long? = null
        for (e in events.filter { it.t <= now }.sortedBy { it.t }) {
            if (e.on) { if (from == null) from = e.t }
            else { from?.let { if (e.t > it) out += it..e.t }; from = null }
        }
        from?.let { if (now > it) out += it..now }
        return out
    }

    fun between(on: List<LongRange>, from: Long, to: Long): Long =
        on.sumOf { (minOf(it.last, to) - maxOf(it.first, from)).coerceAtLeast(0) }

    /**
     * The current time on battery or, while charging, the one that just ended. Plugging the phone in
     * for a moment, without gaining [MIN_GAIN] points, does not count as a charge.
     */
    fun lastDischarge(entries: List<BatteryLog.Entry>): Discharge? {
        val runs = ArrayList<MutableList<BatteryLog.Entry>>()
        entries.sortedBy { it.time }.forEach { e ->
            if (runs.lastOrNull()?.last()?.charging == e.charging) runs.last() += e else runs += mutableListOf(e)
        }
        fun real(r: List<BatteryLog.Entry>) = r.first().charging &&
            (r.maxOf { it.level } - r.first().level >= MIN_GAIN || r.last().level >= 100)
        val last = runs.indexOfLast(::real)
        if (last < 0) return null
        runs.getOrNull(last + 1)?.let { return Discharge(it.first().time, null) }
        // Charging now: from the charge before this one
        val before = runs.take(last).indexOfLast(::real)
        val start = runs.getOrNull(before + 1)?.takeIf { before >= 0 && before + 1 < last } ?: return null
        return Discharge(start.first().time, runs[last].first().time)
    }

    private const val MIN_GAIN = 3

    /** Up to [DAYS] days, oldest first and today last. Days from before the records start are left out. */
    fun days(on: List<LongRange>, since: Long, now: Long, zone: TimeZone = TimeZone.getDefault()): List<Day> {
        val c = Calendar.getInstance(zone).apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val out = ArrayList<Day>()
        var end = now
        for (i in 0 until DAYS) {
            val start = c.timeInMillis
            if (i > 0 && start < since) break
            out += Day(start, between(on, start, end))
            end = start
            c.add(Calendar.DAY_OF_MONTH, -1)
        }
        return out.reversed()
    }

    /** Lines "time,1" or "time,0" of [SCRIPT]. */
    fun parse(lines: List<String>): List<Event> = lines.mapNotNull { l ->
        val p = l.trim().split(',')
        val t = p[0].toLongOrNull()?.takeIf { it > 1_000_000_000_000 } ?: return@mapNotNull null
        when (p.getOrNull(1)) { "1" -> Event(t, true); "0" -> Event(t, false); else -> null }
    }

    // ---- Reading ----

    /** Screen changes in the battery history, reduced on the phone. A restart turns the screen off. */
    private const val SCRIPT = "dumpsys batterystats -c --history 2>/dev/null | awk -F, '" +
        "\$2==\"h\"{d=\$3;if(index(d,\":\")>0){if(index(d,\"TIME:\")>0){n=split(d,a,\":\");t=a[n]+0}" +
        "else if(index(d,\":START\")>0||index(d,\":SHUTDOWN\")>0)printf \"%.0f,0\\n\",t+d;next};" +
        "t+=d;for(i=4;i<=NF;i++)if(\$i==\"+S\")printf \"%.0f,1\\n\",t;else if(\$i==\"-S\")printf \"%.0f,0\\n\",t}'"

    /** Android's usage records, Android 9 and newer. */
    private fun usageEvents(ctx: Context, from: Long, to: Long): List<Event> {
        if (Build.VERSION.SDK_INT < 28 || !GameMode.hasUsageAccess(ctx)) return emptyList()
        val all = runCatching { ctx.getSystemService(UsageStatsManager::class.java)?.queryEvents(from, to) }.getOrNull() ?: return emptyList()
        val e = UsageEvents.Event()
        val out = ArrayList<Event>()
        while (all.hasNextEvent()) {
            all.getNextEvent(e)
            when (e.eventType) {
                UsageEvents.Event.SCREEN_INTERACTIVE -> out += Event(e.timeStamp, true)
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.DEVICE_SHUTDOWN, UsageEvents.Event.DEVICE_STARTUP -> out += Event(e.timeStamp, false)
            }
        }
        return out
    }

    private var events: List<Event> = emptyList()
    private var readAt = 0L
    private var fromUsage = false

    /** null if Android gives no records. Off the main thread. */
    @Synchronized
    fun read(ctx: Context, now: Long = System.currentTimeMillis()): Data? {
        val oldest = now - (DAYS + 1) * 86_400_000L
        if (Build.VERSION.SDK_INT >= 28 && GameMode.hasUsageAccess(ctx)) {
            // A week of records takes a while: later on only what is new is asked for
            val again = fromUsage && events.isNotEmpty() && readAt <= now
            val from = if (again) readAt - 60_000 else oldest
            val kept = if (again) events.filter { it.t in oldest until from } else emptyList()
            events = kept + usageEvents(ctx, from, now)
            fromUsage = true
            readAt = now
        }
        // No usage access, or a phone that does not note the screen there
        if ((events.isEmpty() || !fromUsage) && now - readAt !in 1 until 5 * 60_000L && RootShell.open() && !RootShell.basic) {
            events = parse(RootShell.run(SCRIPT)).filter { it.t in oldest..now }
            fromUsage = false
            readAt = now
        }
        if (events.isEmpty()) return null
        val on = intervals(events, now)
        val since = events.minOf { it.t }
        // The records have to reach back to the start of the time on battery, or it would come up short
        val d = lastDischarge(BatteryLog.withSystem(BatteryLog.read(ctx)))?.takeIf { it.start >= since }
        return Data(d, d?.let { between(on, it.start, it.end ?: now) } ?: 0L, days(on, since, now))
    }
}

/** Screen time since the last charge, with a bar for each of the last days. Tapping a day shows its time. */
@Composable
fun ScreenTimeCard() {
    val win = LocalWin.current
    val ctx = LocalContext.current
    var data by remember { mutableStateOf<ScreenTime.Data?>(null) }
    var missing by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Long?>(null) }
    RepeatWhileVisible(60_000L) {
        data = withContext(Dispatchers.IO) { ScreenTime.read(ctx.applicationContext) }
        missing = data == null
    }
    val d = data
    if (d == null) {
        if (missing && Build.VERSION.SDK_INT >= 28 && !GameMode.hasUsageAccess(ctx)) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Concede el acceso de uso para ver el tiempo de pantalla."), fontSize = 12.sp, lineHeight = 16.sp, color = win.sub, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Text(tr("Conceder")) }
            }
        }
        return
    }
    val day = d.days.firstOrNull { it.start == picked } ?: if (d.discharge == null) d.days.last() else null
    val value = formatHoursMinutes(((day?.ms ?: d.dischargeMs) / 60_000).toInt())
    val dates = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, I18n.locale())
    val period = when {
        day != null -> SimpleDateFormat("EEEE d", I18n.locale()).format(Date(day.start))
        d.discharge?.end != null -> dates.format(Date(d.discharge.start)) + " – " + dates.format(Date(d.discharge.end))
        else -> tr("Desde la última carga (%s)", dates.format(Date(d.discharge!!.start)))
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp).tourTarget("battery:screen").height(IntrinsicSize.Min)
            .clip(corner(10)).background(win.card).border(1.dp, win.border, corner(10)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).then(if (picked != null && d.discharge != null) Modifier.clickable { picked = null } else Modifier)) {
            Text(tr("Pantalla encendida"), fontSize = 12.sp, lineHeight = 16.sp, color = win.sub)
            Text(value, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = win.text, style = TabularStyle)
            Text(period, fontSize = 11.5.sp, lineHeight = 15.sp, color = win.sub)
        }
        Spacer(Modifier.width(10.dp))
        val top = d.days.maxOf { it.ms }.coerceAtLeast(1)
        val letter = SimpleDateFormat("EEEEE", I18n.locale())
        val full = SimpleDateFormat("EEEE d", I18n.locale())
        d.days.forEach { x ->
            val on = x.start == day?.start
            Column(
                Modifier.width(20.dp).height(72.dp).clip(corner(4)).clickable { picked = if (picked == x.start) null else x.start }
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${full.format(Date(x.start))}: ${formatHoursMinutes((x.ms / 60_000).toInt())}"
                        selected = on
                    },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
            ) {
                Box(
                    Modifier.width(11.dp).height((52f * x.ms / top).coerceAtLeast(2f).dp).clip(corner(3))
                        .background(if (on) win.accent else win.accent.copy(alpha = 0.45f)),
                )
                Text(letter.format(Date(x.start)), fontSize = 10.sp, lineHeight = 14.sp, color = if (on) win.text else win.sub)
            }
        }
    }
}
