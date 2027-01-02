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

    private fun provider(
        id: String,
        displayName: String?,
        enabled: Boolean = true,
    ) = CustomProvider(
        id = id,
        manifestUrl = "https://addon.example.com/$id/manifest.json",
        name = "Manifest name",
        displayName = displayName,
        displayLabel = displayName?.trim()?.takeIf { it.isNotEmpty() } ?: "Custom providers",
        version = "1.0.0",
        description = null,
        enabled = enabled,
        isCore = false,
        providesCatalog = true,
        providesMeta = true,
        providesStream = false,
        types = listOf("movie", "series"),
    )

    @Test
    fun customProvidersGetTheirOwnChipsAndChosenName() {
        val named = provider("addon-1", "My Add-on")
        val unnamed = provider("addon-2", null)
        val disabled = provider("addon-3", "Off Add-on", enabled = false)
        val options = providerOptions(listOf(named, unnamed, disabled))

        assertEquals(9, options.size)
        val custom = options.drop(PROVIDER_OPTIONS.size)
        assertEquals(listOf("addon:addon-1", "addon:addon-2"), custom.map { it.id })
        assertEquals(listOf("My Add-on", "Custom providers"), custom.map { it.label })
        assertEquals("My Add-on", providerLabel("addon:addon-1", listOf(named, unnamed)))
        assertEquals("Custom providers", providerLabel("addon:addon-2", listOf(named, unnamed)))
    }

    @Test
    fun customProviderSelectionFallsBackWhenDisabledOrRemoved() {
        val named = provider("addon-1", "My Add-on")
        val disabled = provider("addon-2", "Off", enabled = false)
        assertEquals("addon:addon-1", normalizeProviderId("addon:addon-1", listOf(named)))
        assertEquals(ALL_PROVIDER, normalizeProviderId("addon:addon-2", listOf(named, disabled)))
        assertEquals(ALL_PROVIDER, normalizeProviderId("addon:missing", listOf(named)))
        assertEquals("addon:addon-1", normalizeProviderId("addon:addon-1", null))
        assertEquals(ALL_PROVIDER, normalizeProviderId("addons", null))
    }

    @Test
    fun homeUsesEverySearchProviderChipIncludingNonCatalogProviders() {
        val catalog = provider("addon-1", "Catalog Add-on")
        val metaOnly = provider("addon-2", "Meta Only").copy(
            displayLabel = "Meta Only",
            providesCatalog = false,
        )
        val disabled = provider("addon-3", "Off Add-on", enabled = false)
        val options = providerOptions(listOf(catalog, metaOnly, disabled))

        assertEquals(
            listOf(
                "all",
                "moviebox",
                "netmirror",
                "fourkhdhub",
                "dramachi",
                "bdix_circleftp",
                "bdix_dhakaflix",
                "addon:addon-1",
                "addon:addon-2",
            ),
            options.map { it.id },
        )
        assertEquals(
            listOf(
                "All",
                "MovieBox",
                "NetMirror",
                "4KHDHub",
                "Dramachi",
                "CircleFTP",
                "DhakaFlix",
                "Catalog Add-on",
                "Meta Only",
            ),
            options.map { it.label },
        )
    }

    @Test
    fun homeCatalogItemsMatchSelectedProviderChip() {
        val named = provider("addon-1", "My Add-on")
        val moviebox = CatalogItem(
            id = MediaId("moviebox", "1"),
            title = "Movie",
            mediaType = "movie",
            year = "2024",
            posterUrl = null,
            seasonCount = null,
        )
        val addon = CatalogItem(
            id = MediaId("addons", "movie:2"),
            title = "Show",
            mediaType = "movie",
            year = "2023",
            posterUrl = null,
            seasonCount = null,
            sourceLabel = "My Add-on",
        )
        val cinemeta = CatalogItem(
            id = MediaId("addons", "movie:3"),
            title = "Other",
            mediaType = "movie",
            year = "2022",
            posterUrl = null,
            seasonCount = null,
            sourceLabel = "Cinemeta",
        )

        assertTrue(catalogItemMatchesProvider(moviebox, ALL_PROVIDER, listOf(named)))
        assertTrue(catalogItemMatchesProvider(addon, "moviebox", listOf(named)) == false)
        assertTrue(catalogItemMatchesProvider(moviebox, "moviebox", listOf(named)))
        assertTrue(catalogItemMatchesProvider(addon, "addon:addon-1", listOf(named)))
        assertTrue(catalogItemMatchesProvider(cinemeta, "addon:addon-1", listOf(named)) == false)
        assertTrue(catalogItemMatchesProvider(cinemeta, ALL_PROVIDER, listOf(named)))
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
