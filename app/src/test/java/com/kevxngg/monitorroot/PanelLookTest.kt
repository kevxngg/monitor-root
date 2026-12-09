package com.kevxngg.monitorroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PanelLookTest {
    @Test
    fun togglingRemovesAndAddsItems() {
        val all = PanelLook.ITEMS.toSet()
        val noGpu = PanelLook.toggle(all, "gpu")
        assertEquals(all - "gpu", noGpu)
        assertEquals(all, PanelLook.toggle(noGpu, "gpu"))
    }

    @Test
    fun theLastItemCannotBeRemoved() {
        assertEquals(setOf("fps"), PanelLook.toggle(setOf("fps"), "fps"))
    }

    @Test
    fun savedItemsFallBackToEverything() {
        val all = PanelLook.ITEMS.toSet()
        assertEquals(all, PanelLook.parse(null))
        assertEquals(all, PanelLook.parse(emptySet()))
        // Keys from another version are dropped
        assertEquals(all, PanelLook.parse(setOf("old")))
        assertEquals(setOf("cpu", "fps"), PanelLook.parse(setOf("cpu", "fps", "old")))
    }

    @Test
    fun originalColoursHaveNoSingleAccent() {
        assertNull(PanelLook.accentColor(0, light = false))
        assertNull(PanelLook.accentColor(99, light = false))
        assertNull(PanelLook.accentColor(-1, light = true))
    }

    @Test
    fun lightBackgroundUsesDarkerShades() {
        for (i in 1 until PanelLook.accentNames.size) {
            assertNotEquals(PanelLook.accentColor(i, light = false), PanelLook.accentColor(i, light = true))
        }
    }
}

class ChromeCollapseTest {
    private fun state(max: Float) = ChromeCollapse().apply { enabled = true; updateMax(max) }

    @Test
    fun scrollingDownHidesTheBarBeforeTheList() {
        val s = state(100f)
        // Finger moves up 30 px: the bar takes all of it
        assertEquals(-30f, s.consume(-30f), 0.01f)
        assertEquals(30f, s.offsetPx, 0.01f)
        // Only what is left of the bar is used, the rest scrolls the list
        assertEquals(-70f, s.consume(-200f), 0.01f)
        assertEquals(100f, s.offsetPx, 0.01f)
        assertEquals(0f, s.consume(-50f), 0.01f)
    }

    @Test
    fun scrollingUpBringsTheBarBack() {
        val s = state(100f)
        s.consume(-100f)
        assertEquals(40f, s.consume(40f), 0.01f)
        assertEquals(60f, s.offsetPx, 0.01f)
        assertEquals(60f, s.consume(500f), 0.01f)
        assertEquals(0f, s.offsetPx, 0.01f)
    }

    @Test
    fun disabledDoesNothing() {
        val s = state(100f)
        s.enabled = false
        assertEquals(0f, s.consume(-50f), 0.01f)
        assertEquals(0f, s.offsetPx, 0.01f)
    }

    @Test
    fun halfWaySettlesToTheNearestEndOrTheFlingDirection() {
        val s = state(100f)
        s.consume(-30f)
        assertEquals(0f, s.settleTarget(0f), 0.01f)
        s.consume(-40f)
        assertEquals(100f, s.settleTarget(0f), 0.01f)
        assertEquals(0f, s.settleTarget(2000f), 0.01f)
        s.consume(50f)
        assertEquals(100f, s.settleTarget(-2000f), 0.01f)
    }

    @Test
    fun aSmallerBarKeepsTheOffsetInside() {
        val s = state(100f)
        s.consume(-100f)
        s.updateMax(40f)
        assertEquals(40f, s.offsetPx, 0.01f)
        assertEquals(1f, s.fraction, 0.01f)
    }
}
