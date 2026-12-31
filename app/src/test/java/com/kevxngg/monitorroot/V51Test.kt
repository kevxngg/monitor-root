package com.kevxngg.monitorroot

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V51Test {
    private fun item(section: SettingsSection, title: String, words: String = "") = SettingItem(section, title, words, null) {}
    private val items = listOf(
        item(SettingsSection.ALERTS, "Límite de carga", "Avisa cuando la batería llega a este nivel"),
        item(SettingsSection.APPEARANCE, "Color de acento", "Botones y selección"),
        item(SettingsSection.FLOATING, "Color del monitor flotante"),
    )
    private fun find(q: String) = findSettings(items, q) { it.title }.map { it.title }

    @Test fun findsWithAndWithoutAccents() {
        assertEquals(listOf("Límite de carga"), find("limite"))
        assertEquals(listOf("Límite de carga"), find(" BATERÍA  nivel "))
    }

    @Test fun theOnesFoundByNameGoFirst() {
        val list = listOf(item(SettingsSection.FLOATING, "Widget", "CPU y batería"), item(SettingsSection.ALERTS, "Batería"))
        assertEquals(listOf("Batería", "Widget"), findSettings(list, "bateria") { it.title }.map { it.title })
    }

    @Test fun everyWordHasToBeThere() {
        assertEquals(listOf("Color de acento", "Color del monitor flotante"), find("color"))
        assertEquals(listOf("Color del monitor flotante"), find("monitor color"))
        assertEquals(emptyList<String>(), find("color carga"))
    }

    @Test fun theSectionNameAlsoFindsItsOptions() = assertEquals(listOf("Color de acento"), find("apariencia"))

    @Test fun anEmptySearchFindsNothing() = assertEquals(emptyList<String>(), find("  "))

    /** Section names reach tr() through a variable. */
    @Test fun sectionsAreTranslated() {
        val known = File("src/main/assets/i18n.tsv").readLines().map { it.substringBefore('\t') }.toSet()
        assertEquals(emptyList<String>(), SettingsSection.entries.flatMap { listOf(it.title, it.about) }.filter { it !in known })
    }

    /** Every icon has a path that can be read (a broken one would only fail when drawn). */
    @Test fun everyIconCanBeDrawn() {
        val broken = listOf(Ico, Ico.Filled).flatMap { set ->
            set.javaClass.methods.filter { it.returnType.simpleName == "ImageVector" }.filter {
                runCatching { (it.invoke(set) as androidx.compose.ui.graphics.vector.ImageVector).root.size == 1 }.getOrDefault(false).not()
            }.map { it.name }
        }
        assertEquals(emptyList<String>(), broken)
        assertTrue(Ico.javaClass.methods.count { it.returnType.simpleName == "ImageVector" } > 100)
    }

    /** Settings the guide points at, all still marked in the page. */
    @Test fun theGuideFindsItsSettings() {
        val page = File("src/main/java/com/kevxngg/monitorroot/SettingsPage.kt").readText()
        val lost = Tour.STEPS.map { it.target }.filter { it.startsWith("settings:") }.filter { "tour = \"${it.removePrefix("settings:")}\"" !in page }
        assertEquals(emptyList<String>(), lost)
    }

    // ---- Screen time ----

    private val hour = 3_600_000L
    private val utc = java.util.TimeZone.getTimeZone("UTC")
    private val midnight = 1_798_329_600_000L / 86_400_000L * 86_400_000L
    private fun battery(h: Double, level: Int, charging: Boolean) = BatteryLog.Entry(midnight + (h * hour).toLong(), level, 30f, charging)

    @Test fun screenTimeCrossesMidnight() {
        // On from 23:00 to 1:00 and, still on, since 9:00
        val on = ScreenTime.intervals(listOf(ScreenTime.Event(midnight - hour, true), ScreenTime.Event(midnight + hour, false), ScreenTime.Event(midnight + 9 * hour, true)), midnight + 10 * hour)
        assertEquals(3 * hour, ScreenTime.between(on, midnight - 5 * hour, midnight + 10 * hour))
        val days = ScreenTime.days(on, midnight - 30 * hour, midnight + 10 * hour, utc)
        assertEquals(listOf(hour, 2 * hour), days.map { it.ms })
    }

    @Test fun repeatedAndLostScreenRecords() {
        val e = listOf(ScreenTime.Event(100, false), ScreenTime.Event(200, true), ScreenTime.Event(250, true), ScreenTime.Event(300, false), ScreenTime.Event(400, false))
        assertEquals(100L, ScreenTime.between(ScreenTime.intervals(e, 1000), 0, 1000))
    }

    @Test fun timeOnBatteryCanLastDays() {
        val d = ScreenTime.lastDischarge(listOf(battery(-60.0, 40, true), battery(-58.0, 100, true), battery(-57.0, 99, false), battery(-10.0, 50, false), battery(5.0, 20, false)))!!
        assertEquals(midnight - 57 * hour, d.start)
        assertEquals(null, d.end)
    }

    @Test fun aMomentPluggedInIsNotACharge() {
        val d = ScreenTime.lastDischarge(listOf(battery(-9.0, 80, true), battery(-8.0, 90, true), battery(-7.0, 90, false), battery(-3.0, 70, true), battery(-2.9, 71, true), battery(-2.0, 70, false)))!!
        assertEquals(midnight - 7 * hour, d.start)
    }

    @Test fun whileChargingItShowsTheTimeThatEnded() {
        val d = ScreenTime.lastDischarge(listOf(battery(-9.0, 80, true), battery(-8.0, 90, true), battery(-7.0, 90, false), battery(-1.0, 30, true), battery(0.0, 60, true)))!!
        assertEquals(midnight - 7 * hour, d.start)
        assertEquals(midnight - hour, d.end)
    }

    @Test fun screenRecordsFromTheBatteryHistory() =
        assertEquals(listOf(true, false), ScreenTime.parse(listOf("1798331354783,1", "12,1", "x", "1798331355000,0")).map { it.on })

    /** The credit asked for by the license stays in the repository and in the app. */
    @Test fun theNoticeKeepsTheCredit() {
        assertTrue("Based on Monitor Root, by kevxngg" in File("../NOTICE").readText())
        assertTrue("Copyright (c) 2020 Microsoft Corporation" in File("../THIRD_PARTY.md").readText())
    }

    /** Android 10 draws relative steps in the wrong place (#24): the icons only have absolute ones. */
    @Test fun iconsHaveOnlyAbsoluteSteps() {
        val source = File("src/main/java/com/kevxngg/monitorroot/Ico.kt").readText()
        val paths = Regex("by icon\\(\\d+, \"([^\"]+)\"").findAll(source).map { it.groupValues[1] }.toList()
        assertTrue("${paths.size} icons", paths.size > 100)
        assertEquals(emptyList<String>(), paths.filter { p -> p.any { it.isLowerCase() } })
    }
}
