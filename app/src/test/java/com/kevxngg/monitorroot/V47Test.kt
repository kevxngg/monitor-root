package com.kevxngg.monitorroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class BatteryStatsTest {
    private fun sample(): List<String> =
        javaClass.classLoader!!.getResourceAsStream("batterystats_usage.txt")!!.bufferedReader().readLines()

    @Test
    fun readsRealOutput() {
        val u = BatteryStats.parse(sample())
        assertEquals(5500, u.capacityMah)
        // Only the whole-period parts, not the per-state repeats
        assertEquals(8131.0, u.parts.first { it.key == "screen" }.mah, 0.01)
        assertEquals(1, u.parts.count { it.key == "cpu" })
        assertTrue(u.uids.isNotEmpty())
        val app = u.uids.first { it.uidText == "u0a316" }
        assertEquals(10316, app.uid)
        assertEquals(2709.0, app.mah, 0.01)
        assertEquals((3 * 3600 + 7 * 60 + 39) * 1000L + 969, app.fgMs)
        assertEquals(23.0 + 16.1, app.bgMah!!, 0.01)
        assertEquals(1484.0, app.screenMah, 0.01)
        assertEquals(1000.0, app.cpuMah, 0.01)
        assertEquals(1797415453654L, u.sinceMs)
        assertEquals(116598356L, u.onBatteryMs)
    }

    @Test
    fun emptyOrBrokenInput() {
        val u = BatteryStats.parse(listOf("garbage", "UID x", "##MONITOR_BT", "nothing"))
        assertTrue(u.uids.isEmpty() && u.parts.isEmpty())
        assertNull(u.sinceMs)
    }

    @Test
    fun uidsAndDurations() {
        assertEquals(1000, BatteryStats.uidOf("1000"))
        assertEquals(10316, BatteryStats.uidOf("u0a316"))
        assertEquals(1010005, BatteryStats.uidOf("u10a5"))
        assertEquals(99003, BatteryStats.uidOf("u0i3"))
        assertNull(BatteryStats.uidOf("bogus"))
        assertEquals(86_400_000L + 2 * 60_000 + 5, BatteryStats.duration("1d 2m 5ms"))
        assertEquals(0L, BatteryStats.duration(null))
    }
}

class StartupGuardTest {
    @Test
    fun hibernationStates() {
        // Error lines are not read as "awake": only a clear true/false counts
        assertEquals(
            mapOf("a.b" to true, "c.d" to false, "e.f" to true),
            StartupGuard.parseStates(listOf("a.b true", "c.d false", "", "weird line here", " e.f true ", "g.h Error: no such package")),
        )
    }

    @Test
    fun packageNames() {
        assertTrue(StartupGuard.validPackage("com.example.app_2"))
        assertTrue(!StartupGuard.validPackage("noDots"))
        assertTrue(!StartupGuard.validPackage("com.x\$(reboot)"))
        assertTrue(!StartupGuard.validPackage("com.x'y"))
        assertTrue(!StartupGuard.validPackage("1com.x"))
    }

    @Test
    fun countsRoundTrip() {
        val m = mapOf("a.b" to 2, "c.d" to 1)
        assertEquals(m, StartupGuard.decodeCounts(StartupGuard.encodeCounts(m)))
        assertEquals(mapOf("x.y" to 3), StartupGuard.decodeCounts(setOf("x.y=3", "bad", "z=0", "=4", "q=-1")))
        assertTrue(StartupGuard.encodeCounts(mapOf("a" to 0)).isEmpty())
    }
}

class AnnouncementsTest {
    private val json = """{"announcements":[
        {"id":"christmas-2026","from":"2026-12-24","until":"2026-12-26","icon":"tree",
         "title":{"es":"¡Feliz Navidad!","en":"Merry Christmas!"},"message":{"es":"Hola","en":"Hi"}},
        {"id":"new-year-2027","from":"2027-01-01","until":"2027-01-02","icon":"rocket",
         "title":{"en":"Happy New Year!"},"message":{"en":"Hi"}}]}"""

    private val cal: Calendar = Calendar.getInstance(TimeZone.getTimeZone("America/Mexico_City"))

    private fun at(y: Int, m: Int, d: Int, h: Int = 12): Long =
        (cal.clone() as Calendar).apply { clear(); set(y, m - 1, d, h, 0, 0) }.timeInMillis

    @Test
    fun showsOnlyInsideItsDays() {
        assertNull(Announcements.pick(json, at(2026, 12, 23, 23), emptySet(), "es", cal))
        assertEquals("christmas-2026", Announcements.pick(json, at(2026, 12, 24, 0), emptySet(), "es", cal)?.id)
        // "until" counts the whole day
        assertEquals("christmas-2026", Announcements.pick(json, at(2026, 12, 26, 23), emptySet(), "es", cal)?.id)
        assertNull(Announcements.pick(json, at(2026, 12, 27, 0), emptySet(), "es", cal))
        assertEquals("new-year-2027", Announcements.pick(json, at(2027, 1, 2, 20), emptySet(), "es", cal)?.id)
    }

    @Test
    fun languageSeenAndIcon() {
        val es = Announcements.pick(json, at(2026, 12, 25), emptySet(), "es", cal)
        assertEquals("¡Feliz Navidad!", es?.title)
        assertEquals("tree", es?.icon)
        // Missing language: English
        assertEquals("Merry Christmas!", Announcements.pick(json, at(2026, 12, 25), emptySet(), "ko", cal)?.title)
        assertNull(Announcements.pick(json, at(2026, 12, 25), setOf("christmas-2026"), "es", cal))
        // Unknown icon falls back to spark
        assertEquals("spark", Announcements.pick(json, at(2027, 1, 1), emptySet(), "es", cal)?.icon)
        assertNull(Announcements.pick("not json", at(2026, 12, 25), emptySet(), "es", cal))
    }

    @Test
    fun bundledFileIsValid() {
        val f = java.io.File("src/main/assets/announcements.json")
        val text = f.readText()
        val xmas = Announcements.pick(text, at(2026, 12, 25), emptySet(), "fr", cal)
        assertNotNull(xmas)
        assertEquals("Joyeux Noël !", xmas!!.title)
        assertTrue(xmas.text.endsWith("Kevin (@kevxngg)"))
        assertEquals("new-year-2027", Announcements.pick(text, at(2027, 1, 1), emptySet(), "ja", cal)?.id)
    }
}
