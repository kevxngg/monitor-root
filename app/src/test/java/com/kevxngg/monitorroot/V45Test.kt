package com.kevxngg.monitorroot

import org.junit.Assert.assertEquals
import org.junit.Test

class NotesMarkupTest {
    @Test
    fun boldPartsAreMarkedAndMarkersRemoved() {
        assertEquals(
            listOf("Network tab." to true, " A new tab shows speed." to false),
            NotesMarkup.parse("**Network tab.** A new tab shows speed."),
        )
    }

    @Test
    fun severalBoldParts() {
        assertEquals(
            listOf("a " to false, "b" to true, " c " to false, "d" to true),
            NotesMarkup.parse("a **b** c **d**"),
        )
    }

    @Test
    fun unpairedMarkerStaysAsWritten() {
        assertEquals(listOf("x " to false, "y" to true, " 2**3" to false), NotesMarkup.parse("x **y** 2**3"))
    }

    @Test
    fun linksAndCodeBecomePlainText() {
        assertEquals("Thanks to @someone, see notes for ls", NotesMarkup.plain("Thanks to @someone, see [notes](https://x.y) for `ls`"))
    }

    @Test
    fun plainHasNoMarkers() {
        assertEquals("Full battery history. It covers 24 hours.", NotesMarkup.plain("**Full battery history.** It covers 24 hours."))
    }
}
