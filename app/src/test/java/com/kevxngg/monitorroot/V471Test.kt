package com.kevxngg.monitorroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Android 11 and older. The sample follows the text layout of `dumpsys batterystats --charged`
 * in AOSP android11-release (BatteryStats.dumpLocked), as trimmed by BatteryStats.COMMAND;
 * the numbers are made up.
 */
class LegacyBatteryStatsTest {
    private fun sample() = BatteryStats.parse(
        javaClass.classLoader!!.getResource("batterystats_legacy.txt")!!.readText().lines(),
    )

    @Test fun readsFormatAndCapacity() {
        val u = sample()
        assertEquals(BatteryStats.Format.LEGACY, u.format)
        assertEquals(4000, u.capacityMah)
        assertEquals((5 * 3600 + 12 * 60 + 3) * 1000L + 400, u.onBatteryMs)
        assertTrue(u.sinceMs != null)
    }

    @Test fun readsPartsWithNewNames() {
        val parts = sample().parts.associate { it.key to it.mah }
        assertEquals(300.0, parts["screen"]!!, 0.001)
        assertEquals(40.2, parts["mobile_radio"]!!, 0.001)
        assertEquals(12.0, parts["idle"]!!, 0.001)
        assertEquals(7.5, parts["wifi"]!!, 0.001)
        // Unaccounted and over-counted are not parts of the phone
        assertEquals(4, parts.size)
    }

    @Test fun readsAppsWithForegroundTime() {
        val uids = sample().uids.associateBy { it.uidText }
        val app = uids["u0a123"]!!
        assertEquals(10123, app.uid)
        assertEquals(120.0, app.mah, 0.001)
        assertEquals(100.0, app.cpuMah, 0.001)
        assertEquals(15.0, app.screenMah, 0.001)
        assertEquals((3600 + 3 * 60 + 2) * 1000L + 100, app.fgMs)
        assertNull(app.bgMah)
        assertEquals(85.5, uids["1000"]!!.mah, 0.001)
        assertEquals(3, uids.size)
    }

    @Test fun unknownOutputHasNoFormat() {
        val u = BatteryStats.parse(listOf("Unknown option: --usage", "Battery stats (batterystats) dump options:"))
        assertNull(u.format)
        assertTrue(u.uids.isEmpty() && u.parts.isEmpty())
    }
}

class DiskRateTest {
    @Test fun formats() {
        assertEquals("—", formatDiskRate(5_000_000, available = false))
        assertEquals("0 MB/s", formatDiskRate(0))
        assertEquals("1 KB/s", formatDiskRate(1))
        assertEquals("40 KB/s", formatDiskRate(40 * 1024))
        assertEquals("%.1f MB/s".format(1.5), formatDiskRate(1_572_864))
    }
}
