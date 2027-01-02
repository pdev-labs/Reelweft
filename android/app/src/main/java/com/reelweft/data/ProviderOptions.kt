package com.reelweft.data

import android.content.Context

data class ProviderOption(val id: String, val label: String)

const val ALL_PROVIDER = "all"
const val ADDON_PROVIDER_PREFIX = "addon:"

val PROVIDER_OPTIONS = listOf(
    ProviderOption(ALL_PROVIDER, "All"),
    ProviderOption("moviebox", "MovieBox"),
    ProviderOption("netmirror", "NetMirror"),
    ProviderOption("fourkhdhub", "4KHDHub"),
    ProviderOption("dramachi", "Dramachi"),
    ProviderOption("bdix_circleftp", "CircleFTP"),
    ProviderOption("bdix_dhakaflix", "DhakaFlix"),
)

fun customProviderOptionId(provider: CustomProvider): String =
    ADDON_PROVIDER_PREFIX + provider.id

fun isCustomProviderId(value: String?): Boolean =
    value?.trim()?.startsWith(ADDON_PROVIDER_PREFIX, ignoreCase = true) == true

/**
 * Resolves a stored provider id. When [customProviders] is supplied, a custom
 * provider that was removed or switched off falls back to All. Passing null
 * keeps a stored `addon:` id intact during startup before add-ons load.
 */
fun normalizeProviderId(
    value: String?,
    customProviders: List<CustomProvider>? = null,
): String {
    val raw = value?.trim().orEmpty()
    if (raw.startsWith(ADDON_PROVIDER_PREFIX, ignoreCase = true)) {
        val addonId = raw.substring(ADDON_PROVIDER_PREFIX.length).trim()
        if (addonId.isEmpty()) return ALL_PROVIDER
        if (customProviders == null) return ADDON_PROVIDER_PREFIX + addonId
        val match = customProviders.firstOrNull {
            !it.isCore && it.enabled && it.id.equals(addonId, ignoreCase = true)
        } ?: return ALL_PROVIDER
        return ADDON_PROVIDER_PREFIX + match.id
    }
    val normalized = raw.lowercase()
    val mapped = when (normalized) {
        "net_mirror", "netmirrornewtv" -> "netmirror"
        "4khdhub", "four_k_hd_hub" -> "fourkhdhub"
        "bdix_circle_ftp" -> "bdix_circleftp"
        "bdix_dhaka_flix" -> "bdix_dhakaflix"
        "addons", "addon", "custom", "custom_providers" -> ALL_PROVIDER
        else -> normalized
    }
    return PROVIDER_OPTIONS.firstOrNull { it.id == mapped }?.id ?: ALL_PROVIDER
}

fun providerLabel(
    value: String?,
    customProviders: List<CustomProvider> = emptyList(),
): String {
    val raw = value?.trim().orEmpty()
    if (raw.startsWith(ADDON_PROVIDER_PREFIX, ignoreCase = true)) {
        val addonId = raw.substring(ADDON_PROVIDER_PREFIX.length).trim()
        val match = customProviders.firstOrNull { it.id.equals(addonId, ignoreCase = true) }
        return match?.displayLabel ?: "Custom providers"
    }
    if (raw.equals("addons", true) || raw.equals("addon", true) ||
        raw.equals("custom", true) || raw.equals("custom_providers", true)
    ) {
        val enabled = customProviders.filter { !it.isCore && it.enabled }
        return enabled.singleOrNull()?.displayLabel ?: "Custom providers"
    }
    val normalized = normalizeProviderId(value)
    return PROVIDER_OPTIONS.firstOrNull { it.id == normalized }?.label ?: "All"
}

/** All provider chips: built-ins plus one chip per enabled custom provider. */
fun providerOptions(customProviders: List<CustomProvider>): List<ProviderOption> =
    PROVIDER_OPTIONS + customProviders
        .filter { !it.isCore && it.enabled }
        .map { provider ->
            ProviderOption(
                id = customProviderOptionId(provider),
                label = provider.displayLabel.ifBlank { "Custom providers" },
            )
        }

/** Provider chips that can actually contribute titles to the Home feed. */
fun homeProviderOptions(customProviders: List<CustomProvider>): List<ProviderOption> {
    val base = listOf(
        ProviderOption(ALL_PROVIDER, "All"),
        ProviderOption("moviebox", "MovieBox"),
    )
    return base + customProviders
        .filter { !it.isCore && it.enabled && it.providesCatalog }
        .map { provider ->
            ProviderOption(
                id = customProviderOptionId(provider),
                label = provider.displayLabel.ifBlank { "Custom providers" },
            )
        }
}

/** Whether a catalog item belongs to the selected Home provider chip. */
fun catalogItemMatchesProvider(
    item: CatalogItem,
    providerId: String,
    customProviders: List<CustomProvider>,
): Boolean {
    if (providerId == ALL_PROVIDER) return true
    if (providerId == "moviebox") return item.id.provider == "moviebox"
    if (isCustomProviderId(providerId)) {
        val addonId = providerId.substring(ADDON_PROVIDER_PREFIX.length).trim()
        val provider = customProviders.firstOrNull { it.id.equals(addonId, ignoreCase = true) }
            ?: return false
        val label = provider.displayLabel.trim()
        return item.id.provider == "addons" &&
            item.sourceLabel?.trim()?.equals(label, ignoreCase = true) == true
    }
    return item.id.provider == providerId
}

class SearchProviderStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("search", Context.MODE_PRIVATE)

    fun load(): String = normalizeProviderId(prefs.getString(KEY_DEFAULT_PROVIDER, null))

    fun save(providerId: String) {
        prefs.edit().putString(KEY_DEFAULT_PROVIDER, normalizeProviderId(providerId)).apply()
    }

    private companion object {
        const val KEY_DEFAULT_PROVIDER = "default_provider"
    }
}
