package com.kevxngg.monitorroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemBatteryHistoryTest {
    @Test
    fun parsesLevelStateAndTemperature() {
        val e = BatteryLog.parseSystem(
            listOf("1797246188301,83,d,385", "1797334935298,4,c,325", "1797335634306,100,f,"),
        )
        assertEquals(3, e.size)
        assertEquals(83, e[0].level)
        assertFalse(e[0].charging)
        assertEquals(38.5f, e[0].tempC, 0.01f)
        assertTrue(e[1].charging)
        assertTrue(e[2].charging)          // full and still plugged in
        assertTrue(e[2].tempC.isNaN())     // no temperature known yet
    }

    @Test
    fun damagedLinesAreSkipped() {
        assertTrue(BatteryLog.parseSystem(listOf("", "abc", "1,2", "1797246188301,150,d,300")).isEmpty())
    }

    @Test
    fun mergeKeepsTimeOrder() {
        val own = listOf(BatteryLog.Entry(300, 50, 30f, false))
        val sys = listOf(BatteryLog.Entry(100, 52, 30f, false), BatteryLog.Entry(500, 49, 30f, false))
        assertEquals(listOf(100L, 300L, 500L), BatteryLog.merge(own, sys).map { it.time })
    }
}

class BatterySeriesTest {
    private val h = 3600_000L

    @Test
    fun fullDayGivesEveryPoint() {
        val now = 100 * h
        val e = listOf(BatteryLog.Entry(now - 30 * h, 90, 30f, false), BatteryLog.Entry(now - 12 * h, 50, 30f, false))
        val v = BatteryLog.daySeries(e, now, 5)   // 24, 18, 12 and 6 hours ago, and now
        assertEquals(listOf(90f, 90f, 50f, 50f, 50f), v)
    }

    @Test
    fun shortHistoryStartsLater() {
        val now = 100 * h
        val v = BatteryLog.daySeries(listOf(BatteryLog.Entry(now - 5 * h, 40, 30f, true)), now, 5)
        assertEquals(listOf(40f), v)
        assertTrue(BatteryLog.daySeries(emptyList(), now, 5).isEmpty())
    }
}

class PanelFpsTest {
    @Test
    fun fpsOnlyReadWhenShown() {
        val noFps = setOf("cpu", "ram")
        assertFalse(PanelLook.showsFps(PanelLook.STYLE_BAR, noFps))
        assertFalse(PanelLook.showsFps(PanelLook.STYLE_COMPACT, noFps))
        assertTrue(PanelLook.showsFps(PanelLook.STYLE_BAR, noFps + "fps"))
        // The full, gamer and retro styles always show the FPS
        assertTrue(PanelLook.showsFps(0, noFps))
        assertTrue(PanelLook.showsFps(2, noFps))
        assertTrue(PanelLook.showsFps(3, noFps))
    }
}

class NetSortTest {
    private fun row(uid: Int, name: String, down: Long) =
        NetRow(uid, name, null, null, down, 0, 0, 0, emptyList())

    @Test
    fun equalSpeedsKeepNameOrder() {
        // 0 and 300 B/s both show as 0 KB/s: they tie and keep the name order in both directions
        val rows = listOf(row(3, "zeta", 300), row(1, "alfa", 0), row(2, "beta", 5_000_000))
        assertEquals(listOf("beta", "alfa", "zeta"), sortNetRows(rows, "down", asc = false).map { it.name })
        assertEquals(listOf("alfa", "zeta", "beta"), sortNetRows(rows, "down", asc = true).map { it.name })
    }
}
