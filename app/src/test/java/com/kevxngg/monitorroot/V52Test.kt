package com.kevxngg.monitorroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V52Test {
    // ---- Resolution ----
    @Test fun scaleOnlyTakesWhatAndroidAccepts() {
        assertEquals(listOf(30, 30, 45, 50, 90, 100, 100), listOf(5, 30, 44, 50, 90, 95, 100).map(GameProfile::cleanScale))
        assertEquals(listOf("0.3", "0.45", "0.5", "0.9"), listOf(30, 45, 50, 90).map(GameScaling::ratioText))
    }

    @Test fun eachAndroidGetsItsOwnOrders() {
        assertEquals(listOf("cmd game set --downscale 0.45 --fps 60 'a.b'"), GameScaling.gameCommands(36, "a.b", 45, 60))
        assertEquals(listOf("cmd game set --mode 2 --downscale 0.5 --fps disable 'a.b'", "cmd game mode 2 'a.b'"), GameScaling.gameCommands(33, "a.b", 50, 0))
        assertEquals(listOf("cmd game downscale 0.5 'a.b'"), GameScaling.gameCommands(31, "a.b", 50, 60))
        assertEquals(emptyList<String>(), GameScaling.gameCommands(30, "a.b", 50, 60))
    }

    /** What the user had set with another tool is kept to put it back. */
    @Test fun readsTheScalingAnAppAlreadyHad() {
        val dump = listOf(
            "ChangeId(176926741; name=DOWNSCALE_50; disabled; packageOverrides={a.b=true}; rawOverrides={x.y=false, a.b=true}; overridable)",
            "ChangeId(168419799; name=DOWNSCALED; disabled; packageOverrides={a.b=true}; rawOverrides={a.b=true}; overridable)",
            "ChangeId(176926753; name=DOWNSCALE_80; disabled; overridable)",
        )
        assertEquals(mapOf("DOWNSCALE_50" to "true", "DOWNSCALED" to "true"), GameScaling.compatOf(dump, "a.b"))
        assertEquals(emptyMap<String, String>(), GameScaling.compatOf(dump, "b"))
    }

    @Test fun appliedSettingsSurviveOnDisk() {
        val a = GameScaling.parse("a.b|50|60|game;c.d|45|0|compat:DOWNSCALED=true,DOWNSCALE_50=true")
        assertEquals(listOf("a.b|50|60|game", "c.d|45|0|compat:DOWNSCALED=true,DOWNSCALE_50=true"), a.map { it.toString() })
        assertEquals(0, GameScaling.parse(null).size)
    }

    // ---- Screen format ----
    @Test fun formatsCutTheRightSide() {
        assertEquals(1080 to 1920, ScreenFormat.size(1080, 2400, "16:9"))
        assertEquals(1440 to 1080, ScreenFormat.size(2400, 1080, "4:3"))
        assertEquals(1028 to 2400, ScreenFormat.size(1080, 2400, "21:9"))
        assertNull(ScreenFormat.size(1080, 2400, "20:9"))   // already that shape
        assertNull(ScreenFormat.size(1080, 2400, "hello"))
        assertFalse("20:9" in ScreenFormat.options(1080, 2400))
    }

    @Test fun readsTheScreenSize() {
        assertEquals("1080x2400" to null, ScreenFormat.parse(listOf("Physical size: 1080x2400")))
        assertEquals("1440x3200" to "1080x2400", ScreenFormat.parse(listOf("Physical size: 1440x3200", "Override size: 1080x2400")))
    }

    @Test fun readsHowLongAGameHasBeenOpen() {
        assertEquals(listOf(5, 65, 7265, 93665, null, null), listOf("00:05", " 01:05", "02:01:05", "1-02:01:05", "", null).map(GameModeService::elapsed))
    }

    // ---- Diablo Mode ----
    @Test fun onlyTheEmergencyShutdownIsLeftOn() {
        assertTrue(DiabloMode.canLift(listOf("passive", "passive")))
        assertFalse(DiabloMode.canLift(listOf("passive", "critical")))
        assertFalse(DiabloMode.canLift(listOf("hot")))
        assertFalse(DiabloMode.canLift(emptyList()))
    }

    // ---- GPU overclock ----
    private val v2 = GpuOverclock.parse("f", listOf(
        "[00] freq: 1100000, volt: 90000, vsram: 90000, posdiv: 2, vaging: 0, power: 1",
        "[01] freq: 1000000, volt: 85000, vsram: 85000, posdiv: 2, vaging: 0, power: 1",
        "[02] freq: 900000, volt: 80000, vsram: 80000, posdiv: 2, vaging: 0, power: 1",
    ))!!

    @Test fun overclockFollowsThePhonesTableWithinLimits() {
        assertEquals(listOf(50, 100, 150, 200, 250, 300), v2.steps)
        assertEquals(1150000 to 92500, GpuOverclock.target(v2, 50))
        // Never above +30 % frequency nor +10 % voltage, whatever is asked for
        val (f, v) = GpuOverclock.target(v2, 5000)
        assertEquals(1430000, f)
        assertTrue(v <= 99000 && v % 625 == 0)
    }

    @Test fun overclockReadsTheOldDriverToo() {
        val t = GpuOverclock.parse("f", (0..3).map { "[0$it] freq = ${806000 - it * 50000}, volt = ${70000 - it * 1250}, vsram = 80000, gpufreq_power = 5" })!!
        assertEquals(806000, t.topKhz)
        assertNull(GpuOverclock.parse("f", listOf("[GPUFREQ-DEBUG] fixed freq and volt are disabled")))
    }
}
