package com.kevxngg.monitorroot

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveSortTest {
    private class Row(val name: String, val disk: Long)

    private val tie = compareBy<Row> { it.name }
    private fun names(l: List<Row>) = l.map { it.name }

    @Test
    fun equalValuesKeepTheSameOrderWhateverTheInputOrder() {
        val a = listOf(Row("c", 0), Row("a", 0), Row("b", 0))
        val b = a.reversed()
        // The process list arrives in a different order every second: the result must not change
        assertEquals(names(LiveSort.sort(a, false, tie) { it.disk }), names(LiveSort.sort(b, false, tie) { it.disk }))
        assertEquals(listOf("a", "b", "c"), names(LiveSort.sort(a, false, tie) { it.disk }))
    }

    @Test
    fun descendingPutsTheLargestFirstAndTiesStayByName() {
        val rows = listOf(Row("z", 0), Row("game", 4_300_000), Row("b", 0), Row("rec", 100_000), Row("a", 0))
        assertEquals(listOf("game", "rec", "a", "b", "z"), names(LiveSort.sort(rows, false, tie) { LiveSort.disk(it.disk) }))
        assertEquals(listOf("a", "b", "z", "rec", "game"), names(LiveSort.sort(rows, true, tie) { LiveSort.disk(it.disk) }))
    }

    @Test
    fun differencesTooSmallToSeeDoNotReorder() {
        // 0.01 MB/s and 0.03 MB/s are both shown as 0,0 MB/s
        val rows = listOf(Row("b", 30_000), Row("a", 10_000))
        assertEquals(listOf("a", "b"), names(LiveSort.sort(rows, false, tie) { LiveSort.disk(it.disk) }))
        assertEquals(0L, LiveSort.disk(30_000))
        assertEquals(1L, LiveSort.disk(104_858))
    }

    @Test
    fun cpuIsComparedWithOneDecimal() {
        assertEquals(LiveSort.cpu(3.41f), LiveSort.cpu(3.44f))
        assertEquals(34L, LiveSort.cpu(3.4f))
    }
}

class ProcessNameTest {
    @Test
    fun programsLoseTheirFolder() {
        assertEquals("surfaceflinger", shortProcessName("/system/bin/surfaceflinger"))
        assertEquals("logd", shortProcessName("logd"))
    }

    @Test
    fun kernelThreadsKeepTheirWholeName() {
        assertEquals("[kworker/1:3-mm_percpu_wq]", shortProcessName("[kworker/1:3-mm_percpu_wq]"))
        assertEquals("[ksoftirqd/0]", shortProcessName("[ksoftirqd/0]"))
        assertEquals("[kswapd0]", shortProcessName("[kswapd0]"))
    }
}
