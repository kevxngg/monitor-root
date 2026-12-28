package com.kevxngg.monitorroot

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToLong

/** Processes as a tree: each one under the process that started it. */
object ProcTree {
    /** [family]: the process and everything it started, for the totals of a closed branch. */
    class Node(val proc: ProcInfo, val depth: Int, val children: Int, val family: List<ProcInfo>)

    /**
     * Rows of the tree, top to bottom. A process whose parent is not in [procs] is a root.
     * The branches of [closed] PIDs are skipped. Brothers follow [order].
     */
    fun rows(procs: List<ProcInfo>, closed: Set<Int>, order: Comparator<ProcInfo>): List<Node> {
        val pids = procs.mapTo(HashSet()) { it.pid }
        val children = procs.filter { it.ppid in pids && it.ppid != it.pid }.groupBy { it.ppid }
        val out = ArrayList<Node>(procs.size)
        val seen = HashSet<Int>()

        fun family(p: ProcInfo, into: ArrayList<ProcInfo>, visited: HashSet<Int>) {
            if (!visited.add(p.pid)) return
            into.add(p)
            children[p.pid]?.forEach { family(it, into, visited) }
        }

        fun visit(p: ProcInfo, depth: Int) {
            if (!seen.add(p.pid)) return
            val kids = children[p.pid].orEmpty()
            val shut = p.pid in closed && kids.isNotEmpty()
            val fam = if (shut) ArrayList<ProcInfo>().also { family(p, it, HashSet()) } else listOf(p)
            out.add(Node(p, depth, kids.size, fam))
            if (shut) fam.forEach { seen.add(it.pid) } else kids.sortedWith(order).forEach { visit(it, depth + 1) }
        }
        procs.filter { it.ppid !in pids || it.ppid == it.pid }.sortedWith(order).forEach { visit(it, 0) }
        // Two processes that name each other as parent (a reused PID): still listed
        procs.filter { it.pid !in seen }.forEach { visit(it, 0) }
        return out
    }

    /** Each PID with its process and everything it started, itself first. */
    fun families(procs: List<ProcInfo>): Map<Int, List<ProcInfo>> {
        val children = procs.groupBy { it.ppid }
        return procs.associate { root ->
            val out = LinkedHashMap<Int, ProcInfo>()
            val stack = ArrayDeque(listOf(root))
            while (stack.isNotEmpty()) {
                val p = stack.removeLast()
                if (out.put(p.pid, p) == null) children[p.pid]?.let(stack::addAll)
            }
            root.pid to out.values.toList()
        }
    }

    /** The processes that match and their ancestors, so a search keeps the branch that leads to them. */
    fun withParents(all: List<ProcInfo>, match: (ProcInfo) -> Boolean): List<ProcInfo> {
        val byPid = all.associateBy { it.pid }
        val keep = HashSet<Int>()
        all.filter(match).forEach { p ->
            var cur: ProcInfo? = p
            while (cur != null && keep.add(cur.pid)) cur = byPid[cur.ppid]
        }
        return all.filter { it.pid in keep }
    }
}

/** Network speed of each app right now, from the kernel's counters per user id. */
object AppNet {
    /** uid → bytes per second (received + sent); null while there is no data. */
    var rates by mutableStateOf<Map<Int, Long>?>(null)
        private set
    private var prev: Map<Int, LongArray> = emptyMap()
    private var prevAt = 0L

    @Synchronized
    fun read() {
        if (RootShell.basic) return
        val live = NetConns.parseUidStats(RootShell.run(NetConns.UID_STATS_SCRIPT))
        val now = SystemClock.elapsedRealtime()
        if (live.isEmpty()) {
            rates = null
            return
        }
        // After a long pause the average would not be "right now"
        if (prevAt > 0 && now - prevAt in 500..15_000) rates = speeds(prev, live, now - prevAt)
        prev = live
        prevAt = now
    }

    /** Pure, for the unit tests. A counter that went back (app updated, reboot) counts as nothing. */
    fun speeds(before: Map<Int, LongArray>, after: Map<Int, LongArray>, ms: Long): Map<Int, Long> =
        if (ms <= 0) emptyMap() else after.mapValues { (uid, v) ->
            val b = before[uid] ?: return@mapValues 0L
            val bytes = (v[0] - b[0]).coerceAtLeast(0) + (v[1] - b[1]).coerceAtLeast(0)
            (bytes * 1000.0 / ms).roundToLong()
        }

    /** Speed of an app row; null when it is not known (a process alone, or no data). */
    fun of(r: TaskRow): Long? {
        val pkg = r.pkg ?: return null
        val all = rates ?: return null
        val uid = Apps.meta(pkg)?.uid ?: return null
        val users = r.procs.mapNotNull { it.androidUser }.distinct().ifEmpty { listOf(0) }
        return users.sumOf { all[it * 100_000 + uid % 100_000] ?: 0L }
    }
}
