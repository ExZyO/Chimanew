package tachiyomi.data.release

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ReleaseServiceDownloadLinkTest {

    private val allFourAssets = listOf(
        GitHubAsset("app-arm64-v8a-release.apk", "https://example.com/release-arm64.apk"),
        GitHubAsset("app-armeabi-v7a-release.apk", "https://example.com/release-v7a.apk"),
        GitHubAsset("app-arm64-v8a-debug.apk", "https://example.com/debug-arm64.apk"),
        GitHubAsset("app-armeabi-v7a-debug.apk", "https://example.com/debug-v7a.apk"),
    )

    @Test
    fun `release build ignores debug APKs and selects matching arm64 ABI`() {
        val chosen = ReleaseServiceImpl.selectDownloadLink(
            assets = allFourAssets,
            isFoss = false,
            primaryAbi = "arm64-v8a",
            isDebug = false,
        )

        assertEquals("https://example.com/release-arm64.apk", chosen)
    }

    @Test
    fun `release build selects matching armeabi-v7a ABI`() {
        val chosen = ReleaseServiceImpl.selectDownloadLink(
            assets = allFourAssets,
            isFoss = false,
            primaryAbi = "armeabi-v7a",
            isDebug = false,
        )

        assertEquals("https://example.com/release-v7a.apk", chosen)
    }

    @Test
    fun `debug build ignores release APKs and selects matching arm64 debug ABI`() {
        val chosen = ReleaseServiceImpl.selectDownloadLink(
            assets = allFourAssets,
            isFoss = false,
            primaryAbi = "arm64-v8a",
            isDebug = true,
        )

        assertEquals("https://example.com/debug-arm64.apk", chosen)
    }

    @Test
    fun `debug build selects matching armeabi-v7a debug ABI`() {
        val chosen = ReleaseServiceImpl.selectDownloadLink(
            assets = allFourAssets,
            isFoss = false,
            primaryAbi = "armeabi-v7a",
            isDebug = true,
        )

        assertEquals("https://example.com/debug-v7a.apk", chosen)
    }

    @Test
    fun `release build returns null when release contains only debug APKs`() {
        val assets = listOf(
            GitHubAsset("app-arm64-v8a-debug.apk", "https://example.com/debug-arm64.apk"),
        )

        val chosen = ReleaseServiceImpl.selectDownloadLink(
            assets = assets,
            isFoss = false,
            primaryAbi = "arm64-v8a",
            isDebug = false,
        )

        assertNull(chosen)
    }

    @Test
    fun `debug build returns null when release contains only release APKs`() {
        val assets = listOf(
            GitHubAsset("app-arm64-v8a-release.apk", "https://example.com/release-arm64.apk"),
        )

        val chosen = ReleaseServiceImpl.selectDownloadLink(
            assets = assets,
            isFoss = false,
            primaryAbi = "arm64-v8a",
            isDebug = true,
        )

        assertNull(chosen)
    }
}
