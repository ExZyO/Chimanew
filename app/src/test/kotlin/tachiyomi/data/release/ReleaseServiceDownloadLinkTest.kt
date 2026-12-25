package tachiyomi.data.release

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ReleaseServiceDownloadLinkTest {

    @Test
    fun `ignores debug APKs and selects matching release ABI`() {
        val assets = listOf(
            GitHubAsset("app-arm64-v8a-release.apk", "https://example.com/release-arm64.apk"),
            GitHubAsset("app-arm64-v8a-debug.apk", "https://example.com/debug-arm64.apk"),
            GitHubAsset("chimanew-dev-debug.apk", "https://example.com/dev-debug.apk"),
        )

        val chosen = ReleaseServiceImpl.selectDownloadLink(
            assets = assets,
            isFoss = false,
            primaryAbi = "arm64-v8a",
        )

        assertEquals("https://example.com/release-arm64.apk", chosen)
    }

    @Test
    fun `returns null when release contains only debug APKs`() {
        val assets = listOf(
            GitHubAsset("app-arm64-v8a-debug.apk", "https://example.com/debug-arm64.apk"),
        )

        val chosen = ReleaseServiceImpl.selectDownloadLink(
            assets = assets,
            isFoss = false,
            primaryAbi = "arm64-v8a",
        )

        assertNull(chosen)
    }
}
