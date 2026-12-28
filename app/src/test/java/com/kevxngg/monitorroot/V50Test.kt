package com.kevxngg.monitorroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

private fun proc(pid: Int, ppid: Int, cpu: Float = 0f, rss: Long = 100, pkg: String? = null, nice: Int = 0) = ProcInfo(
    pid = pid, ppid = ppid, user = "u0_a1", androidUser = 0, name = "p$pid", state = 'S', nice = nice, cpu = cpu, cpuTicks = 0,
    startTicks = pid.toLong(), rssKb = rss, threads = 1, diskBps = 0, pkg = pkg, label = null, icon = null, launchable = false,
)

class ThermalSourcesTest {
    private val service = """
        IsStatusOverride: false
        Cached temperatures:
        	Temperature{mValue=91.0, mType=0, mName=cpu-old, mStatus=3}
        HAL Ready: true
        Current temperatures from HAL:
        	Temperature{mValue=45.3, mType=0, mName=CPU0, mStatus=0}
        	Temperature{mValue=33.1, mType=2, mName=battery, mStatus=0}
        	Temperature{mValue=3.8, mType=6, mName=vbat, mStatus=0}
        	Temperature{mValue=0.47, mType=7, mName=ibat, mStatus=0}
        	Temperature{mValue=36.0, mType=3, mName=xo-therm, mStatus=0}
        Current cooling devices from HAL:
        	CoolingDevice{mValue=0, mType=2, mName=thermal-cpufreq-0}
    """.trimIndent().lines()

    @Test fun serviceGivesOnlyCurrentRealTemperatures() {
        assertEquals(listOf("CPU0", "battery", "xo-therm"), Thermal.parseService(service).map { it.name })
        assertTrue(Thermal.parseService(listOf("nothing")).isEmpty())
    }

    @Test fun serviceCpuSensorIsUsedWhateverItsName() {
        val s = Thermal.Sensor("AP", 50f, 0)
        assertEquals(50f, Thermal.cpu(listOf(s.label to s.celsius, "battery" to 60f))!!.celsius)
    }

    @Test fun batteryZonesInTenths() {
        assertEquals(33f, Thermal.celsius(330f, "battery"))
        assertEquals(33f, Thermal.celsius(33000f, "battery"))
        assertEquals(33f, Thermal.celsius(33f, "battery"))
    }

    @Test fun filterDropsOffFixedAndImpossibleSensors() {
        val f = Thermal.Filter()
        assertNull(f.clean("z0", "cpu-0", null))
        assertNull(f.clean("z0", "cpu-0", 45000f, "disabled"))
        assertNull(f.clean("z0", "cpu-0", -40000f))
        assertNull(f.clean("z0", "cpu-0", 150000f))
        assertNull(f.clean("z1", "quiet-therm", 100000f))
        assertEquals(45f, f.clean("z0", "cpu-0", 45000f, "enabled"))
        // A processor really can reach 100 °C, but not the very same value again and again
        assertEquals(100f, f.clean("z2", "cpu-1", 100000f))
        repeat(2) { f.clean("z2", "cpu-1", 100000f) }
        assertNull(f.clean("z2", "cpu-1", 100000f))
        assertNotNull(f.clean("z3", "cpu-1", 100000f))
    }
}

class ChartClockTest {
    /** Readings that come a bit early or late: what is on screen never jumps nor stops. */
    @Test fun slidesWithoutJumpsOrStalls() {
        var from = 1f
        val gaps = listOf(1000L, 1080, 940, 1150, 900, 1000, 1200, 860, 1000, 1020, 980, 1100)
        gaps.forEachIndexed { i, gap ->
            val end = ChartClock.at(from, gap, 1000f)
            assertTrue("moves", end < from)
            if (i > 3) {
                // The new reading, and the segment it bends, are still outside the edge
                assertTrue("reading $i: $end", end >= 0.9f)
                assertTrue(end + 1f <= ChartClock.SPARE)
            }
            from = end + 1f
        }
    }

    /** One slow reading in five, as on a real phone: the curve neither steps back nor brakes. */
    @Test fun aLateReadingIsNotSeen() {
        var t = 1_000_000L
        val speeds = ArrayList<Float>()
        for (i in 0 until 60) {
            val before = ChartClock.position(t)
            ChartClock.tick(t)
            if (i > 0) assertEquals("reading $i", before + 1f, ChartClock.slide, 0.001f)
            val gap = if (i % 5 == 4) 1350L else 1000L
            val a = ChartClock.position(t + 100)
            val b = ChartClock.position(t + gap - 100)
            if (i > 15) { speeds += (a - b) / (gap - 200) * 1000f; assertTrue("edge $i", ChartClock.position(t + gap) > 0.7f) }
            t += gap
        }
        assertTrue("speeds ${speeds.min()}..${speeds.max()}", speeds.min() > speeds.max() * 0.78f)
    }
}

class ThemesTest {
    /** Every theme in every style: text, secondary text, accent and selected rows can be read. */
    @Test fun everyThemeCanBeRead() {
        for (style in 0..2) Themes.ALL.forEachIndexed { i, t ->
            val w = Themes.palette(style, t.dark, Themes.FIRST + i)
            for (back in listOf(w.card, w.content, w.mica)) {
                assertTrue("${t.name} text", Accents.contrast(w.text, back) >= 7f)
                assertTrue("${t.name} sub ${Accents.contrast(w.sub, back)}", Accents.contrast(w.sub, back) >= 4.5f)
                assertTrue("${t.name} accent ${Accents.contrast(w.accent, back)}", Accents.contrast(w.accent, back) >= 4.5f)
            }
            if (!w.mac) assertTrue("${t.name} row", Accents.contrast(w.text, w.select) >= 4.5f)
        }
    }

    @Test fun plainThemesStayAsTheyWere() {
        assertEquals(UiStyles.palette(0, true, true), Themes.palette(0, true, Themes.BLACK))
        assertEquals(null, Themes.isDark(Themes.SYSTEM))
    }
}

class AccentsTest {
    /** Any hue, in every style and theme, can be read as text on the cards; and so can what is written on it. */
    @Test fun everyAccentCanBeRead() {
        for (style in 0..2) for (dark in listOf(false, true)) for (black in if (dark) listOf(false, true) else listOf(false)) {
            val w = UiStyles.palette(style, dark, black)
            val all = (0..355 step 5).map { Accents.tone(it.toFloat(), 0.85f, dark, w.card) } + Accents.PRESETS.map { Accents.tone(it.hue, it.saturation, dark, w.card) }
            all.forEach { c ->
                val r = Accents.apply(w, c)
                assertTrue("text $style $dark $c", Accents.contrast(c, w.card) >= 4.5f)
                assertTrue("on it $style $dark $c", Accents.contrast(r.onAccent, c) >= 4.5f)
                if (w.mac) assertTrue("row $c", Accents.contrast(androidx.compose.ui.graphics.Color.White, r.select) >= 4.4f)
                else assertTrue("row $style $dark $c", Accents.contrast(w.text, r.select) >= 4.5f)
            }
        }
    }
}

class ArgusMathTest {
    @Test fun curveNeverOvershoots() {
        val xs = floatArrayOf(0f, 1f, 2f, 3f, 4f)
        val ys = floatArrayOf(0f, 0f, 10f, 10f, 3f)
        val t = Curve.tangents(xs, ys)
        assertEquals(8, t.size)
        for (i in 0 until 4) {
            val c1 = ys[i] + t[i * 2] / 3f
            val c2 = ys[i + 1] - t[i * 2 + 1] / 3f
            val lo = minOf(ys[i], ys[i + 1]) - 0.01f
            val hi = maxOf(ys[i], ys[i + 1]) + 0.01f
            assertTrue("segment $i: $c1 $c2", c1 in lo..hi && c2 in lo..hi)
        }
        assertEquals(0, Curve.tangents(floatArrayOf(1f), floatArrayOf(1f)).size)
    }

    @Test fun treemapFillsTheFrameInProportion() {
        val w = listOf(6.0, 6.0, 4.0, 3.0, 2.0, 2.0, 1.0, 0.0, Double.NaN)
        val tiles = Treemap.squarify(w, 600f, 400f)
        assertEquals(7, tiles.size)
        assertEquals(240_000f, tiles.sumOf { (it.w * it.h).toDouble() }.toFloat(), 5f)
        tiles.forEach { t ->
            assertEquals(w[t.index] * 10_000, (t.w * t.h).toDouble(), 5.0)
            assertTrue(t.x >= -0.01f && t.y >= -0.01f && t.x + t.w <= 600.1f && t.y + t.h <= 400.1f)
        }
        for (a in tiles) for (b in tiles) if (a !== b) {
            val ox = minOf(a.x + a.w, b.x + b.w) - maxOf(a.x, b.x)
            val oy = minOf(a.y + a.h, b.y + b.h) - maxOf(a.y, b.y)
            assertFalse("overlap", ox > 0.1f && oy > 0.1f)
        }
        assertTrue(Treemap.squarify(emptyList(), 10f, 10f).isEmpty())
    }

    @Test fun shadingStartsAtItsMinimumAndHasATop() {
        assertEquals(0f, ArgusTheme.heatAlpha(ArgusTheme.Heat.PERCENT, 0.9))
        assertEquals(0f, ArgusTheme.heatAlpha(ArgusTheme.Heat.RATE, 1000.0))
        assertEquals(ArgusTheme.HEAT_OPACITY, ArgusTheme.heatAlpha(ArgusTheme.Heat.PERCENT, 90.0), 1e-6f)
        assertEquals(ArgusTheme.HEAT_OPACITY / 2, ArgusTheme.heatAlpha(ArgusTheme.Heat.PERCENT, 20.0), 1e-6f)
    }

    @Test fun unitsAreSplit() {
        assertEquals("7.1" to "MB/s", splitUnit("7.1 MB/s"))
        assertEquals("12%" to "", splitUnit("12%"))
        assertEquals("En espera" to "", splitUnit("En espera"))
    }
}

class ProcTreeTest {
    private val byPid = compareBy<ProcInfo> { it.pid }

    @Test fun childrenGoUnderTheirParent() {
        val rows = ProcTree.rows(listOf(proc(5, 1), proc(1, 0), proc(3, 2), proc(2, 1)), emptySet(), byPid)
        assertEquals(listOf(1 to 0, 2 to 1, 3 to 2, 5 to 1), rows.map { it.proc.pid to it.depth })
    }

    @Test fun closedBranchKeepsItsFamilyForTheTotals() {
        val rows = ProcTree.rows(listOf(proc(1, 0), proc(2, 1), proc(3, 2), proc(4, 0)), setOf(1), byPid)
        assertEquals(listOf(1, 4), rows.map { it.proc.pid })
        assertEquals(setOf(1, 2, 3), rows[0].family.map { it.pid }.toSet())
    }

    @Test fun loopsDoNotHangOrLoseProcesses() {
        val rows = ProcTree.rows(listOf(proc(1, 2), proc(2, 1), proc(3, 3)), emptySet(), byPid)
        assertEquals(setOf(1, 2, 3), rows.map { it.proc.pid }.toSet())
        assertEquals(3, rows.size)
        assertEquals(3, ProcTree.rows(listOf(proc(1, 2), proc(2, 1), proc(3, 3)), setOf(1, 2, 3), byPid).sumOf { it.family.size })
    }

    @Test fun searchKeepsTheWayToTheMatch() {
        val kept = ProcTree.withParents(listOf(proc(1, 0), proc(2, 1), proc(3, 2), proc(4, 1))) { it.pid == 3 }
        assertEquals(listOf(1, 2, 3), kept.map { it.pid })
    }
}

class RulesTest {
    @Test fun savedAndReadBack() {
        val rules = listOf(Rules.Rule("a.b", -10, null), Rules.Rule("c.d", null, 0xF0), Rules.Rule("e.f", 19, 0x3))
        assertEquals(rules.associateBy { it.pkg }, Rules.decode(Rules.encode(rules)))
    }

    @Test fun damagedEntriesAreSkipped() {
        assertTrue(Rules.decode(setOf("", "a", "a||", "a|99|", "a|x|zz", "|5|", "a|1|0|3")).isEmpty())
        assertTrue(Rules.decode(null).isEmpty())
    }

    @Test fun onlyProcessesThatNeedItAreReniced() {
        val rules = mapOf("a" to Rules.Rule("a", 5, null), "b" to Rules.Rule("b", null, 1))
        val r = Rules.toRenice(rules, listOf(proc(1, 0, pkg = "a"), proc(2, 0, pkg = "a", nice = 5), proc(3, 0, pkg = "b"), proc(4, 0)))
        assertEquals(mapOf(5 to listOf(1)), r.mapValues { e -> e.value.map { it.pid } })
    }
}

class TimelineTest {
    private fun frame(t: Long, cpu: Float?) = Timeline.Frame(t, cpu, 50f, null, 41.5f, 80, 2048, null, listOf(Timeline.Top("My\tapp", 12.5f, 1000)))

    @Test fun savedAndReadBack() {
        val f = Timeline.decode(Timeline.encode(frame(1234, 7.25f)))!!
        assertEquals(1234, f.t)
        assertTrue(abs(f.cpu!! - 7.25f) < 0.06f)
        assertNull(f.gpu); assertNull(f.diskBps)
        assertEquals(41.5f, f.temp)
        assertEquals("My app", f.top.single().name)
        assertEquals(1000, f.top.single().rssKb)
        assertNull(Timeline.decode(Timeline.encode(frame(1, null)))!!.cpu)
    }

    @Test fun cutLinesAreSkipped() {
        val line = Timeline.encode(frame(1234, 7f))
        assertNull(Timeline.decode(""))
        assertNull(Timeline.decode(line.substringBeforeLast('\t')))
        assertNull(Timeline.decode("x\t1\t2\t\t\t\t0\t"))
    }

    @Test fun aNewRecordDoesNotReshapeTheCurve() {
        val before = (0..40).map { frame(it * 10_000L, (it * 37 % 100).toFloat()) }
        val a = Timeline.averages(before, 15_000) { it.cpu }
        val b = Timeline.averages(before + frame(410_000, 5f), 15_000) { it.cpu }
        assertEquals(a.values.dropLast(1), b.values.take(a.values.size - 1))
        assertEquals(a.times.toList().dropLast(1), b.times.toList().take(a.times.size - 1))
    }

    @Test fun aShortHistoryFillsTheChart() {
        val day = 24 * 3_600_000L
        val end = 10 * day
        assertEquals(end - 3_600_000, Timeline.start(end - 3_600_000, end, day))
        assertEquals(end - 180_000, Timeline.start(end - 5_000, end, day))
        assertEquals(end - day, Timeline.start(null, end, day))
        assertEquals(listOf(15_000L, 30_000L, 180_000L, 720_000L), listOf(900_000L, 3_600_000L, 6 * 3_600_000L, day).map(Timeline::slot))
    }

    @Test fun androidFillsWhatMonitorDidNotRecord() {
        val now = 1_798_432_000_000L
        val h = 3_600_000L
        val start = (now - 2 * h) / 1000
        val d = AndroidHistory.parse(
            listOf(
                "C,${now - 3 * h},10,100", "C,${now - 2 * h},30,120", "C,${now - h},30,120", "C,$now,60,100", "C,5,1", "junk",
                "N,$start,3600,3600000", "N,$start,3600,3600000", "N,${now / 1000 - 600},3600,600000", "N,1,3600,99",
            ),
            listOf(BatteryLog.Entry(now - h, 55, 30f, false), BatteryLog.Entry(1L, 10, 30f, false)), now,
        )
        // The first line only marks where the count starts, and a repeated one is skipped
        assertEquals(listOf(25f, 60f), d.cpu.map { it.value })
        assertEquals(now - 5 * h / 2, d.cpu.first().t)
        assertEquals(listOf(2000f, 1000f), d.net.map { it.value })
        assertEquals(listOf(55f), d.battery.map { it.value })
        // Only where Monitor has nothing within the given distance
        val s = Timeline.averages(listOf(frame(now, 9f)), 15_000, d.cpu, 70 * 60_000L) { it.cpu }
        assertEquals(listOf(25f, 9f), s.values)
        assertTrue(s.fromAndroid(0) && !s.fromAndroid(1))
        assertTrue(!Timeline.hasGap(s, 60_000))
    }

    @Test fun aRecordWithoutNetworkSurvivesTheFile() {
        val f = Timeline.Frame(5, null, 40f, null, null, 70, null, null, emptyList())
        assertNull(Timeline.decode(Timeline.encode(f))!!.netBps)
        assertEquals(40f, Timeline.decode(Timeline.encode(f))!!.mem, 0.1f)
    }

    @Test fun missingReadingsDoNotCutTheCurve() {
        val s = Timeline.averages(listOf(frame(0, 1f), frame(15_000, null), frame(30_000, 3f), frame(300_000, 4f)), 15_000) { it.cpu }
        assertEquals(listOf(0L, 30_000L, 300_000L), s.times.toList())
        assertEquals(listOf(1f, 3f, 4f), s.values)
        assertTrue(Timeline.hasGap(s, 60_000))
        assertTrue(!Timeline.hasGap(s, 270_000))
    }
}

class OpenFilesTest {
    @Test fun linksAreReadAndGrouped() {
        val e = OpenFiles.parse(
            """
            total 0
            lrwx------ 1 u0_a1 u0_a1 64 2026-01-01 10:00 0 -> /dev/null
            lrwx------ 1 u0_a1 u0_a1 64 2026-01-01 10:00 1 -> /dev/null
            lrwx------ 1 u0_a1 u0_a1 64 2026-01-01 10:00 33 -> socket:[123]
            lrwx------ 1 u0_a1 u0_a1 64 2026-01-01 10:00 34 -> socket:[456]
            lr-x------ 1 u0_a1 u0_a1 64 2026-01-01 10:00 40 -> /data/app/a b/base.apk
            lrwx------ 1 u0_a1 u0_a1 64 2026-01-01 10:00 41 -> anon_inode:[eventpoll]
            """.trimIndent().lines(),
        )
        assertEquals(
            listOf("/data/app/a b/base.apk" to 1, "/dev/null" to 2, "socket" to 2, "anon_inode:[eventpoll]" to 1),
            e.map { it.path to it.count },
        )
    }
}

class AppNetTest {
    @Test fun speedPerSecond() {
        val r = AppNet.speeds(mapOf(1 to longArrayOf(1000, 0), 2 to longArrayOf(500, 500)), mapOf(1 to longArrayOf(3000, 1000), 2 to longArrayOf(0, 0), 3 to longArrayOf(9, 9)), 2000)
        assertEquals(mapOf(1 to 1500L, 2 to 0L, 3 to 0L), r)
    }
}
