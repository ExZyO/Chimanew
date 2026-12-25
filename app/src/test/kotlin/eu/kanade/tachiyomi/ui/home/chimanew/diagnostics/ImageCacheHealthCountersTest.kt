package eu.kanade.tachiyomi.ui.home.chimanew.diagnostics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ImageCacheHealthCountersTest {

    @Test
    fun `tracks RAM, disk, network, and error counts accurately`() {
        val counters = ImageCacheHealthCounters()

        counters.recordHit("RAM_HIT")
        counters.recordHit("RAM_HIT")
        counters.recordHit("RAM_HIT")
        counters.recordHit("DISK_HIT")
        counters.recordHit("NET_FETCH")
        counters.recordError()

        assertEquals(3, counters.ramHits())
        assertEquals(1, counters.diskHits())
        assertEquals(1, counters.networkFetches())
        assertEquals(1, counters.errors())
        assertTrue(counters.summary().contains("RAM=3 (60%)"))
        assertTrue(counters.summary().contains("DISK=1"))
        assertTrue(counters.summary().contains("NET=1"))
        assertTrue(counters.summary().contains("ERR=1"))

        counters.reset()
        assertEquals(0, counters.ramHits())
        assertEquals(0, counters.errors())
    }
}
