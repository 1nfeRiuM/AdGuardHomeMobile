package com.infer.adguardhome

import com.infer.adguardhome.core.updater.GitHubAssetDto
import com.infer.adguardhome.core.updater.GitHubReleaseDto
import com.infer.adguardhome.core.updater.VersionComparator
import com.infer.adguardhome.core.updater.selectAppUpdate
import org.junit.Assert.*
import org.junit.Test

class BetaUpdateChannelTest {
    private val repo = "owner/OneUI"
    private fun release(tag: String, beta: Boolean = false, draft: Boolean = false, apk: Boolean = true): GitHubReleaseDto = GitHubReleaseDto(
        tagName = tag, prerelease = beta, draft = draft, assets = if (apk) listOf(GitHubAssetDto(
            name = "AdGuardHome-OneUI-$tag.apk", size = 123456,
            downloadUrl = "https://github.com/$repo/releases/download/$tag/AdGuardHome-OneUI-$tag.apk",
            digest = "sha256:${"a".repeat(64)}",
        )) else emptyList(),
    )

    @Test
    fun stableChannelNeverOffersPrereleasesOrDrafts() {
        val candidates = listOf(release("v1.0.17", beta = true), release("v1.0.99", draft = true), release("v1.0.16-beta.3"), release("v1.0.15"))
        val stable = selectAppUpdate(candidates, "1.0.14", false, repo)!!
        assertEquals("v1.0.15", stable.tagName)
        assertFalse(stable.prerelease)
        assertEquals("a".repeat(64), stable.apkSha256)
        val beta = selectAppUpdate(candidates, "1.0.14", true, repo)!!
        assertEquals("v1.0.17", beta.tagName)
        assertTrue(beta.prerelease)
    }

    @Test
    fun betaChannelSkipsMissingApkAndSelectsHighestVersionNotPublicationOrder() {
        val candidates = listOf(release("v1.0.16-beta.2", true), release("v1.0.16-beta.10", true), release("v1.0.17", true, apk = false), release("v1.0.15"))
        val update = selectAppUpdate(candidates, "1.0.14", true, repo)!!
        assertEquals("v1.0.16-beta.10", update.tagName)
        assertEquals("1.0.16-beta.10", update.versionName)
        assertEquals("v1.0.16", selectAppUpdate(candidates + release("v1.0.16"), "1.0.14", true, repo)!!.tagName)
    }

    @Test
    fun disablingBetaDoesNotOfferDowngradeAndIgnoresUntrustedAssets() {
        assertNull(selectAppUpdate(listOf(release("v1.0.14")), "1.0.15-beta.1", false, repo))
        assertNull(selectAppUpdate(listOf(release("v1.0.15", true)), "1.0.15", true, repo))
        val wrongRepo = release("v1.0.20", true).copy(assets = listOf(GitHubAssetDto(name = "app.apk", downloadUrl = "https://github.com/other/repo/releases/download/v1.0.20/app.apk")))
        assertNull(selectAppUpdate(listOf(wrongRepo), "1.0.14", true, repo))
        val insecure = release("v1.0.20", true).copy(assets = listOf(GitHubAssetDto(name = "app.apk", downloadUrl = "http://github.com/$repo/releases/download/v1.0.20/app.apk")))
        assertNull(selectAppUpdate(listOf(insecure), "1.0.14", true, repo))
    }

    @Test
    fun versionsRespectBetaOrderAndMalformedTags() {
        assertTrue(VersionComparator.isNewer("v1.0.16-beta10", "1.0.16-beta2"))
        assertTrue(VersionComparator.isNewer("v1.0.16-rc.1", "1.0.16-beta.9"))
        assertTrue(VersionComparator.isNewer("v1.0.16", "1.0.16-rc.1"))
        assertFalse(VersionComparator.isNewer("v1.0.16-beta.1", "1.0.16"))
        assertFalse(VersionComparator.isNewer("release-999", "1.0.16"))
    }
}
