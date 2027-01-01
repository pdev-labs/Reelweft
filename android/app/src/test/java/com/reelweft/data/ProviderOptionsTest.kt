package com.reelweft.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderOptionsTest {
    @Test
    fun allIsTheDefaultAndFirstOption() {
        assertEquals(ALL_PROVIDER, PROVIDER_OPTIONS.first().id)
        assertEquals("All", PROVIDER_OPTIONS.first().label)
        assertEquals(ALL_PROVIDER, normalizeProviderId(null))
        assertEquals(ALL_PROVIDER, normalizeProviderId(""))
        assertEquals(ALL_PROVIDER, normalizeProviderId("unknown"))
    }

    @Test
    fun knownProviderAliasesNormalizeToChipIds() {
        assertEquals("moviebox", normalizeProviderId(" MovieBox "))
        assertEquals("netmirror", normalizeProviderId("net_mirror"))
        assertEquals("fourkhdhub", normalizeProviderId("4khdhub"))
        assertEquals("bdix_circleftp", normalizeProviderId("bdix_circle_ftp"))
        assertEquals("bdix_dhakaflix", normalizeProviderId("bdix_dhaka_flix"))
        assertEquals("Dramachi", providerLabel("dramachi"))
        assertEquals("All", providerLabel("all"))
    }

    @Test
    fun allSearchableProvidersArePresentOnce() {
        val ids = PROVIDER_OPTIONS.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        listOf(
            "all",
            "moviebox",
            "netmirror",
            "fourkhdhub",
            "dramachi",
            "bdix_circleftp",
            "bdix_dhakaflix",
        ).forEach { assertTrue(ids.contains(it)) }
    }
}
