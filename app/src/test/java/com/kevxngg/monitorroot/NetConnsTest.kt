package com.kevxngg.monitorroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetConnsTest {
    @Test
    fun ipv4IsLittleEndian() {
        assertEquals("127.0.0.1", NetConns.ip("0100007F"))
        assertEquals("192.168.1.22", NetConns.ip("1601A8C0"))
    }

    @Test
    fun mappedIpv4ShowsAsIpv4() {
        assertEquals("192.168.1.22", NetConns.ip("0000000000000000FFFF00001601A8C0"))
    }

    @Test
    fun ipv6IsShortened() {
        assertEquals("::", NetConns.ip("00000000000000000000000000000000"))
        assertEquals("::1", NetConns.ip("00000000000000000000000001000000"))
        // 2a00:1450:4003:80f::200e
        assertEquals("2a00:1450:4003:80f::200e", NetConns.ip("5014002A0F080340000000000E200000"))
    }

    @Test
    fun badAddressIsNull() {
        assertNull(NetConns.ip("123"))
        assertNull(NetConns.ip("ZZ00007F"))
    }

    @Test
    fun parsesTablesWithUidAndState() {
        val lines = listOf(
            "@@tcp",
            "  sl  local_address rem_address   st tx_queue rx_queue tr tm->when retrnsmt   uid  timeout inode",
            "   0: 1601A8C0:C350 04C8FA8E:01BB 01 00000000:00000000 00:00000000 00000000 10153        0 6092485 1",
            "   1: 0100007F:22A3 00000000:0000 0A 00000000:00000000 00:00000000 00000000 10358        0 6092360 1",
            "   2: 1601A8C0:C351 04C8FA8E:01BB 06 00000000:00000000 00:00000000 00000000     0        0 0 1",
            "@@udp6",
            "  sl  local_address                         remote_address                        st tx_queue rx_queue tr tm->when retrnsmt   uid  timeout inode ref pointer drops",
            "  10: 0000000000000000FFFF00001601A8C0:9C40 0000000000000000FFFF000004C8FA8E:01BB 01 00000000:00000000 00:00000000 00000000 10200        0 777 2",
        )
        val c = NetConns.parse(lines)
        assertEquals(3, c.size)   // the TIME_WAIT line is dropped
        assertEquals("TCP", c[0].proto)
        assertEquals("142.250.200.4:443", c[0].remote)
        assertEquals(NetConns.State.ESTABLISHED, c[0].state)
        assertEquals(10153, c[0].uid)
        assertEquals(NetConns.State.LISTENING, c[1].state)
        assertNull(c[1].remote)
        assertEquals("UDP", c[2].proto)
        assertEquals("142.250.200.4:443", c[2].remote)
        assertEquals(10200, c[2].uid)
    }

    @Test
    fun linesBeforeAnyTableAreIgnored() {
        assertTrue(NetConns.parse(listOf("garbage", "   0: 0100007F:22A3 00000000:0000 0A 0 0 0 1 2")).isEmpty())
    }

    @Test
    fun servicesAndLoopback() {
        assertEquals("HTTPS", NetConns.service("TCP", 443))
        assertEquals("QUIC", NetConns.service("UDP", 443))
        assertNull(NetConns.service("TCP", 40000))
        assertTrue(NetConns.isLoopback("127.0.0.1"))
        assertTrue(NetConns.isLoopback("::1"))
        assertFalse(NetConns.isLoopback("142.250.200.4"))
        assertEquals("[::1]:53", NetConns.endpoint("::1", 53))
    }

    @Test
    fun parsesLiveUidCounters() {
        val lines = listOf(
            "@@uidstats", "10300 103300745 12507633", "1073 1234346 3088610", "bad line",
            "@@tcp", "  sl  local_address rem_address   st", "10300 1 1",
        )
        val m = NetConns.parseUidStats(lines)
        assertEquals(2, m.size)
        assertEquals(103300745L, m[10300]!![0])
        assertEquals(12507633L, m[10300]!![1])
        assertEquals(3088610L, m[1073]!![1])
    }

    @Test
    fun longIpv6IsShortenedInTheMiddle() {
        val ip = "2803:1800:138f:fa01:1c2d:3e4f:5a6b:a1b2"
        val short = NetConns.shortIp(ip)
        assertTrue(short.length <= 22)
        assertTrue(short.startsWith("2803:1800:138f"))
        assertTrue(short.endsWith("…:a1b2"))
        assertEquals("142.250.200.4", NetConns.shortIp("142.250.200.4"))
        assertEquals("2a00:1450::200e", NetConns.shortIp("2a00:1450::200e"))
    }
}
