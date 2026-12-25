package eu.kanade.tachiyomi.network.interceptor

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DebugNetworkHealthTrackerTest {

    @Test
    fun `flags identical method and URL requested within duplicate window`() {
        var now = 10_000L
        val tracker = DebugNetworkHealthTracker(
            duplicateWindowMs = 2_000L,
            clockMs = { now },
        )

        val first = tracker.recordRequestStart("GET", "https://api.example.com/manga/1")
        assertFalse(first.isDuplicate)

        now += 450L
        val second = tracker.recordRequestStart("GET", "https://api.example.com/manga/1")
        assertTrue(second.isDuplicate)
        assertEquals(450L, second.deltaMs)
    }

    @Test
    fun `does not flag requests outside duplicate window or with different method or URL`() {
        var now = 10_000L
        val tracker = DebugNetworkHealthTracker(
            duplicateWindowMs = 2_000L,
            clockMs = { now },
        )

        assertFalse(tracker.recordRequestStart("GET", "https://api.example.com/a").isDuplicate)
        assertFalse(tracker.recordRequestStart("POST", "https://api.example.com/a").isDuplicate)
        assertFalse(tracker.recordRequestStart("GET", "https://api.example.com/b").isDuplicate)

        now += 2_500L
        assertFalse(tracker.recordRequestStart("GET", "https://api.example.com/a").isDuplicate)
    }

    @Test
    fun `slow threshold and stale-entry pruning behave accurately`() {
        var now = 1_000L
        val tracker = DebugNetworkHealthTracker(
            duplicateWindowMs = 1_000L,
            slowThresholdMs = 3_000L,
            maxTrackedKeys = 5,
            clockMs = { now },
        )

        assertFalse(tracker.isSlow(2_999L))
        assertTrue(tracker.isSlow(3_000L))
        assertTrue(tracker.isSlow(5_120L))

        for (i in 1..5) {
            tracker.recordRequestStart("GET", "https://api.example.com/$i")
        }
        assertEquals(5, tracker.trackedCount())

        // Advance past 2x duplicate window and trigger prune on overflow
        now += 5_000L
        tracker.recordRequestStart("GET", "https://api.example.com/fresh")
        assertEquals(1, tracker.trackedCount())
    }

    @Test
    fun `ignores DNS-over-HTTPS and GraphQL POST endpoints for duplicate detection`() {
        var now = 10_000L
        val tracker = DebugNetworkHealthTracker(
            duplicateWindowMs = 2_000L,
            clockMs = { now },
        )

        assertFalse(tracker.recordRequestStart("GET", "https://cloudflare-dns.com/dns-query?dns=abc").isDuplicate)
        now += 10L
        assertFalse(tracker.recordRequestStart("GET", "https://cloudflare-dns.com/dns-query?dns=abc").isDuplicate)

        assertFalse(tracker.recordRequestStart("POST", "https://graphql.anilist.co/").isDuplicate)
        now += 50L
        assertFalse(tracker.recordRequestStart("POST", "https://graphql.anilist.co/").isDuplicate)
    }
}
