package eu.kanade.tachiyomi.network

import okhttp3.Dns
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.net.InetAddress
import java.net.UnknownHostException

class ResilientDohDnsTest {

    private val dohAddr = InetAddress.getByAddress("api.github.com", byteArrayOf(140.toByte(), 82, 121, 6))
    private val sysAddr = InetAddress.getByAddress("api.github.com", byteArrayOf(140.toByte(), 82, 121, 5))

    @Test
    fun `falls back to system DNS when DoH fails and engages cooldown after threshold`() {
        var nowMs = 1_000_000L
        var dohCalls = 0
        var dohShouldFail = true

        val primary = Dns {
            dohCalls++
            if (dohShouldFail) throw UnknownHostException("DoH unreachable")
            listOf(dohAddr)
        }
        val fallback = Dns { listOf(sysAddr) }

        val dns = ResilientDohDns(
            primary = primary,
            fallback = fallback,
            failureThreshold = 2,
            cooldownMs = 120_000L,
            clockMs = { nowMs },
        )

        // 1st failure -> falls back to system DNS
        assertEquals(listOf(sysAddr), dns.lookup("api.github.com"))
        assertEquals(1, dohCalls)

        // 2nd consecutive failure -> falls back and trips 2-minute cooldown
        assertEquals(listOf(sysAddr), dns.lookup("api.github.com"))
        assertEquals(2, dohCalls)

        // During cooldown -> skips primary DoH completely and returns system DNS immediately
        nowMs += 30_000L
        assertEquals(listOf(sysAddr), dns.lookup("api.github.com"))
        assertEquals(2, dohCalls)

        // After cooldown expires and DoH recovers -> uses primary DoH again
        nowMs += 100_000L
        dohShouldFail = false
        assertEquals(listOf(dohAddr), dns.lookup("api.github.com"))
        assertEquals(3, dohCalls)
    }
}
