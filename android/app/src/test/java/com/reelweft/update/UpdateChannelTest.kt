package com.reelweft.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateChannelTest {
    @Test
    fun devChannelOnlyMatchesPrereleaseDevTags() {
        assertTrue(releaseMatchesChannel(UpdateChannel.DEV, prerelease = true, tag = "dev-42"))
        assertFalse(releaseMatchesChannel(UpdateChannel.DEV, prerelease = false, tag = "dev-42"))
        assertFalse(releaseMatchesChannel(UpdateChannel.DEV, prerelease = true, tag = "v1.0.0"))
        assertFalse(releaseMatchesChannel(UpdateChannel.DEV, prerelease = true, tag = "nightly-1"))
    }

    @Test
    fun stableChannelOnlyMatchesVersionedReleaseTags() {
        assertTrue(releaseMatchesChannel(UpdateChannel.STABLE, prerelease = false, tag = "v1.0.0"))
        assertFalse(releaseMatchesChannel(UpdateChannel.STABLE, prerelease = true, tag = "v1.0.0"))
        assertFalse(releaseMatchesChannel(UpdateChannel.STABLE, prerelease = false, tag = "dev-42"))
        assertFalse(releaseMatchesChannel(UpdateChannel.STABLE, prerelease = false, tag = "nightly-1"))
    }

    @Test
    fun assetNamesFollowTheChannel() {
        assertEquals("update.json", manifestAssetName(UpdateChannel.STABLE))
        assertEquals("update-dev.json", manifestAssetName(UpdateChannel.DEV))
        assertEquals("reelweft.apk", apkAssetName(UpdateChannel.STABLE))
        assertEquals("reelweft-dev.apk", apkAssetName(UpdateChannel.DEV))
    }

    @Test
    fun channelKeysParseAndUnknownValuesFallBackToDev() {
        assertEquals(UpdateChannel.STABLE, UpdateChannel.fromKey("stable"))
        assertEquals(UpdateChannel.STABLE, UpdateChannel.fromKey(" Stable "))
        assertEquals(UpdateChannel.DEV, UpdateChannel.fromKey("dev"))
        assertEquals(UpdateChannel.DEV, UpdateChannel.fromKey(null))
        assertEquals(UpdateChannel.DEV, UpdateChannel.fromKey("beta"))
    }
}
