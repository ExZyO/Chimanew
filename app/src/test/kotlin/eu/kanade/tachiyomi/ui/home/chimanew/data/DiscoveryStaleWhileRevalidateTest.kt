package eu.kanade.tachiyomi.ui.home.chimanew.data

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DiscoveryStaleWhileRevalidateTest {

    @Test
    fun `skips network fetch when cached snapshot is fresh or in failure cooldown or AniList rate limited`() {
        val t0 = 1_700_000_000_000L

        // Fresh cache within 2-hour TTL -> skip
        assertTrue(
            DiscoveryRepository.shouldSkipNetworkFetch(
                nowMs = t0 + 30 * 60 * 1000L,
                lastFetchedAtMs = t0,
                lastFailureAtMs = 0L,
                hasCachedData = true,
                forceRefresh = false,
                isAniListRateLimited = false,
            ),
        )

        // Stale cache past 2-hour TTL -> allow background refresh
        assertFalse(
            DiscoveryRepository.shouldSkipNetworkFetch(
                nowMs = t0 + DiscoveryRepository.CACHE_TTL_MS + 1_000L,
                lastFetchedAtMs = t0,
                lastFailureAtMs = 0L,
                hasCachedData = true,
                forceRefresh = false,
                isAniListRateLimited = false,
            ),
        )

        // Recent failure within 60s backoff -> skip (avoid repeated 30s stalls when offline)
        assertTrue(
            DiscoveryRepository.shouldSkipNetworkFetch(
                nowMs = t0 + 20_000L,
                lastFetchedAtMs = 0L,
                lastFailureAtMs = t0,
                hasCachedData = false,
                forceRefresh = false,
                isAniListRateLimited = false,
            ),
        )

        // Explicit forceRefresh bypasses TTL and failure cooldown (unless AniList is globally rate-limited)
        assertFalse(
            DiscoveryRepository.shouldSkipNetworkFetch(
                nowMs = t0 + 10_000L,
                lastFetchedAtMs = t0,
                lastFailureAtMs = t0,
                hasCachedData = true,
                forceRefresh = true,
                isAniListRateLimited = false,
            ),
        )

        // Global AniList rate limit always skips discovery fetch
        assertTrue(
            DiscoveryRepository.shouldSkipNetworkFetch(
                nowMs = t0 + DiscoveryRepository.CACHE_TTL_MS + 1_000L,
                lastFetchedAtMs = 0L,
                lastFailureAtMs = 0L,
                hasCachedData = false,
                forceRefresh = true,
                isAniListRateLimited = true,
            ),
        )
    }
}
