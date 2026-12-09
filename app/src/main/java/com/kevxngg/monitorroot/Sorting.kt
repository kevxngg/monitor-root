package com.kevxngg.monitorroot

import kotlin.math.roundToLong

/**
 * Sorting for the live tables (processes, details).
 *
 * The values change every second, so two rules keep the list still:
 * - rows are compared by the value as it is shown (0,0 MB/s is 0,0 MB/s), not by
 *   differences too small to see;
 * - rows with the same shown value always keep the same order ([tie], by name),
 *   in both directions, instead of swapping places on every refresh.
 */
object LiveSort {
    /** CPU as shown with one decimal ("3,4 %"). */
    fun cpu(v: Float): Long = (v * 10f).roundToLong()

    /** Disk as shown, in tenths of MB/s ("0,1 MB/s"). */
    fun disk(bps: Long): Long = (bps / 104_857.6).roundToLong()

    /**
     * Sorts by [value] ascending or descending; ties are always ordered by [tie] ascending,
     * whatever the direction.
     */
    fun <T> sort(list: List<T>, asc: Boolean, tie: Comparator<T>, value: (T) -> Comparable<*>?): List<T> {
        val byValue = Comparator<T> { a, b -> compareValues(value(a), value(b)) }
        val dir = if (asc) byValue else byValue.reversed()
        return list.sortedWith(dir.then(tie))
    }
}
