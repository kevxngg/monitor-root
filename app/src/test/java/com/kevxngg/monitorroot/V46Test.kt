package com.kevxngg.monitorroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TableLayoutsTest {
    @Test
    fun widthsRoundTrip() {
        val m = mapOf("PROCESSES/cpu" to 80f, "DETAILS/prio" to 120f)
        assertEquals(m, TableLayouts.decodeWidths(TableLayouts.encodeWidths(m)))
    }

    @Test
    fun damagedOrOutOfRangeWidthsAreSkipped() {
        val read = TableLayouts.decodeWidths(setOf("PROCESSES/cpu=10", "x=90", "DETAILS/pid=abc", "=80", "USERS/mem=2000", "USERS/cpu=60"))
        assertEquals(mapOf("USERS/cpu" to 60f), read)
        assertTrue(TableLayouts.decodeWidths(null).isEmpty())
    }
}

class ProcColorsTest {
    private val own = "com.kevxngg.monitorroot"

    @Test
    fun kindsInOrder() {
        assertEquals(ProcColors.Kind.OWN, ProcColors.kindOf(own, own, suspended = true, systemApp = false, launchable = true))
        assertEquals(ProcColors.Kind.SUSPENDED, ProcColors.kindOf("a.b", own, suspended = true, systemApp = true, launchable = true))
        assertEquals(ProcColors.Kind.SYSTEM, ProcColors.kindOf(null, own, suspended = false, systemApp = false, launchable = false))
        assertEquals(ProcColors.Kind.SYSTEM, ProcColors.kindOf("android", own, suspended = false, systemApp = true, launchable = false))
        assertEquals(ProcColors.Kind.SERVICE, ProcColors.kindOf("a.b", own, suspended = false, systemApp = false, launchable = false))
        assertEquals(ProcColors.Kind.APP, ProcColors.kindOf("a.b", own, suspended = false, systemApp = false, launchable = true))
    }

    @Test
    fun colorsRoundTripAndFallBack() {
        val m = ProcColors.Kind.entries.associateWith { -1 }
        assertEquals(m, ProcColors.decode(ProcColors.encode(m)))
        val read = ProcColors.decode("own=7,susp=99,bogus=1,svc=x")
        assertEquals(7, read[ProcColors.Kind.OWN])
        assertEquals(ProcColors.Kind.SUSPENDED.defaultColor, read[ProcColors.Kind.SUSPENDED])
        assertEquals(ProcColors.Kind.SERVICE.defaultColor, read[ProcColors.Kind.SERVICE])
        assertEquals(ProcColors.Kind.entries.associateWith { it.defaultColor }, ProcColors.decode(null))
    }
}
