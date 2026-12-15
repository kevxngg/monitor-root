package com.kevxngg.monitorroot

/**
 * Open connections per app, from the kernel's socket tables (/proc/net/tcp, tcp6, udp, udp6).
 * Each line carries the uid of the app that owns the socket.
 */
object NetConns {
    enum class State { ESTABLISHED, CONNECTING, LISTENING, CLOSING, OPEN }

    class Conn(
        val proto: String,          // TCP or UDP
        val localIp: String,
        val localPort: Int,
        val remoteIp: String,
        val remotePort: Int,
        val state: State,
        val uid: Int,
    ) {
        /** "142.250.200.4:443" or "[2a00:1450::5]:443"; null if the socket has no remote end. */
        val remote: String? get() = if (remotePort == 0) null else endpoint(remoteIp, remotePort)
        val local: String get() = endpoint(localIp, localPort)
    }

    /** Reads the four tables, each preceded by a line "@@tcp", "@@tcp6", "@@udp" or "@@udp6". */
    const val SCRIPT = "echo @@tcp; cat /proc/net/tcp; echo @@tcp6; cat /proc/net/tcp6; " +
        "echo @@udp; cat /proc/net/udp; echo @@udp6; cat /proc/net/udp6"

    /**
     * Live bytes per app since boot (the kernel's counters, as Android's network service prints
     * them): lines "uid received sent" after "@@uidstats". Reading them writes nothing to storage,
     * unlike forcing Android to refresh its statistics.
     */
    const val UID_STATS_SCRIPT = "echo @@uidstats; dumpsys netstats 2>/dev/null | awk '" +
        "/mAppUidStatsMap:/{f=1;next} f&&\$1~/^[0-9]+\$/{print \$1\" \"\$2\" \"\$4;next} f&&\$1!=\"uid\"{f=0}'"

    /** Lines of [UID_STATS_SCRIPT] -> uid to [received, sent] bytes. */
    fun parseUidStats(lines: List<String>): Map<Int, LongArray> {
        val out = HashMap<Int, LongArray>()
        var inside = false
        for (raw in lines) {
            val line = raw.trim()
            if (line.startsWith("@@")) { inside = line == "@@uidstats"; continue }
            if (!inside) continue
            val f = line.split(WS)
            if (f.size < 3) continue
            val uid = f[0].toIntOrNull() ?: continue
            val rx = f[1].toLongOrNull() ?: continue
            val tx = f[2].toLongOrNull() ?: continue
            val cur = out[uid]
            if (cur == null) out[uid] = longArrayOf(rx, tx) else { cur[0] += rx; cur[1] += tx }
        }
        return out
    }

    private val WS = Regex("\\s+")

    fun parse(lines: List<String>): List<Conn> {
        val out = ArrayList<Conn>()
        var table = ""
        for (raw in lines) {
            val line = raw.trim()
            if (line.startsWith("@@")) { table = line.removePrefix("@@"); continue }
            if (table.isEmpty() || line.isEmpty() || line.startsWith("sl")) continue
            val f = line.split(WS)
            if (f.size < 8) continue
            val local = f[1].split(':')
            val remote = f[2].split(':')
            if (local.size != 2 || remote.size != 2) continue
            val udp = table.startsWith("udp")
            val st = f[3].toIntOrNull(16) ?: continue
            val uid = f[7].toIntOrNull() ?: continue
            val state = state(udp, st) ?: continue
            out.add(
                Conn(
                    proto = if (udp) "UDP" else "TCP",
                    localIp = ip(local[0]) ?: continue,
                    localPort = local[1].toIntOrNull(16) ?: continue,
                    remoteIp = ip(remote[0]) ?: continue,
                    remotePort = remote[1].toIntOrNull(16) ?: continue,
                    state = state,
                    uid = uid,
                )
            )
        }
        return out
    }

    /**
     * Kernel state number -> state shown. TIME_WAIT and CLOSE are dropped: the app already
     * closed them and the kernel no longer knows whose they were (they show as root).
     */
    fun state(udp: Boolean, st: Int): State? = if (udp) {
        if (st == 1) State.ESTABLISHED else State.OPEN
    } else when (st) {
        1 -> State.ESTABLISHED
        2, 3 -> State.CONNECTING
        10 -> State.LISTENING
        4, 5, 8, 9, 11 -> State.CLOSING
        else -> null   // 6 TIME_WAIT, 7 CLOSE
    }

    /** Hex address of the tables -> text. IPv4 comes as one little-endian word; IPv6 as four. */
    fun ip(hex: String): String? {
        val bytes = when (hex.length) {
            8 -> word(hex) ?: return null
            32 -> (0 until 4).flatMap { word(hex.substring(it * 8, it * 8 + 8)) ?: return null }
            else -> return null
        }
        if (bytes.size == 4) return bytes.joinToString(".")
        // IPv4 written as IPv6 (::ffff:a.b.c.d): shown as plain IPv4
        if (bytes.subList(0, 10).all { it == 0 } && bytes[10] == 255 && bytes[11] == 255) {
            return bytes.subList(12, 16).joinToString(".")
        }
        return ipv6(bytes)
    }

    private fun word(h: String): List<Int>? {
        val b = (0 until 4).map { h.substring(it * 2, it * 2 + 2).toIntOrNull(16) ?: return null }
        return b.reversed()
    }

    /** Short IPv6 form: groups without leading zeros, the longest run of zero groups as "::". */
    private fun ipv6(b: List<Int>): String {
        val g = (0 until 8).map { (b[it * 2] shl 8) or b[it * 2 + 1] }
        var bestStart = -1; var bestLen = 0; var i = 0
        while (i < 8) {
            if (g[i] == 0) {
                var j = i
                while (j < 8 && g[j] == 0) j++
                if (j - i > bestLen && j - i >= 2) { bestStart = i; bestLen = j - i }
                i = j
            } else i++
        }
        if (bestStart < 0) return g.joinToString(":") { Integer.toHexString(it) }
        val head = g.subList(0, bestStart).joinToString(":") { Integer.toHexString(it) }
        val tail = g.subList(bestStart + bestLen, 8).joinToString(":") { Integer.toHexString(it) }
        return "$head::$tail"
    }

    /**
     * IPv6 addresses longer than [max] characters keep their start and their last group
     * ("2803:1800:138f:fa01…:a1b2"), so they fit the narrow name column; IPv4 is never shortened.
     */
    fun shortIp(ip: String, max: Int = 22): String {
        if (!ip.contains(':') || ip.length <= max) return ip
        val last = ip.substringAfterLast(':')
        val head = ip.take(max - last.length - 2).trimEnd(':')
        return "$head…:$last"
    }

    fun endpoint(ip: String, port: Int) = if (ip.contains(':')) "[$ip]:$port" else "$ip:$port"

    /** Loopback (127.x, ::1): traffic inside the phone, not to the internet. */
    fun isLoopback(ip: String) = ip.startsWith("127.") || ip == "::1"

    /** Common service behind a remote port, to make the list readable. */
    fun service(proto: String, port: Int): String? = when (port) {
        443 -> if (proto == "UDP") "QUIC" else "HTTPS"
        80, 8080 -> "HTTP"
        53 -> "DNS"
        853 -> "DNS (TLS)"
        123 -> "NTP"
        5228, 5229, 5230 -> "Push"
        993 -> "IMAP"
        465, 587 -> "SMTP"
        3478, 3479, 19302 -> "STUN"
        22 -> "SSH"
        else -> null
    }
}
