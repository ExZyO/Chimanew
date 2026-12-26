package eu.kanade.tachiyomi.ui.home.chimanew.data

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class AnilistRateLimitShieldTest {

    @BeforeEach
    fun setUp() {
        AnilistCoverRepository.clearGlobalRateLimitForTest()
    }

    @AfterEach
    fun tearDown() {
        AnilistCoverRepository.clearGlobalRateLimitForTest()
    }

    @Test
    fun `global cooldown activates on mark and expires cleanly after deadline`() {
        val t0 = 1_700_000_000_000L
        assertFalse(AnilistCoverRepository.isGlobalRateLimited(nowMs = t0))

        AnilistCoverRepository.markGlobalRateLimited(delayMs = 30_000L, nowMs = t0)
        assertTrue(AnilistCoverRepository.isGlobalRateLimited(nowMs = t0))
        assertTrue(AnilistCoverRepository.isGlobalRateLimited(nowMs = t0 + 29_999L))
        assertFalse(AnilistCoverRepository.isGlobalRateLimited(nowMs = t0 + 30_000L))
    }

    @Test
    fun `shorter subsequent cooldown never shrinks an existing longer cooldown deadline`() {
        val t0 = 1_700_000_000_000L
        AnilistCoverRepository.markGlobalRateLimited(delayMs = 60_000L, nowMs = t0)

        // A shorter 10s mark arriving 5s later must not pull the 60s deadline backward to t0+15s
        AnilistCoverRepository.markGlobalRateLimited(delayMs = 10_000L, nowMs = t0 + 5_000L)
        assertTrue(AnilistCoverRepository.isGlobalRateLimited(nowMs = t0 + 55_000L))
        assertFalse(AnilistCoverRepository.isGlobalRateLimited(nowMs = t0 + 60_000L))
    }

    @Test
    fun `cooldown delay is clamped to safe bounds`() {
        val t0 = 1_700_000_000_000L

        // Excessively large delay is clamped to 65s max
        AnilistCoverRepository.markGlobalRateLimited(delayMs = 999_999L, nowMs = t0)
        assertTrue(AnilistCoverRepository.isGlobalRateLimited(nowMs = t0 + 64_999L))
        assertFalse(AnilistCoverRepository.isGlobalRateLimited(nowMs = t0 + 65_000L))

        // Tiny/negative delay is clamped to at least 1s
        AnilistCoverRepository.clearGlobalRateLimitForTest()
        AnilistCoverRepository.markGlobalRateLimited(delayMs = 10L, nowMs = t0)
        assertTrue(AnilistCoverRepository.isGlobalRateLimited(nowMs = t0 + 999L))
        assertFalse(AnilistCoverRepository.isGlobalRateLimited(nowMs = t0 + 1_000L))
    }
}
