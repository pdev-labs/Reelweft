package com.reelweft.data

import android.content.Context

data class ProviderOption(val id: String, val label: String)

const val ALL_PROVIDER = "all"

val PROVIDER_OPTIONS = listOf(
    ProviderOption(ALL_PROVIDER, "All"),
    ProviderOption("moviebox", "MovieBox"),
    ProviderOption("netmirror", "NetMirror"),
    ProviderOption("fourkhdhub", "4KHDHub"),
    ProviderOption("dramachi", "Dramachi"),
    ProviderOption("bdix_circleftp", "CircleFTP"),
    ProviderOption("bdix_dhakaflix", "DhakaFlix"),
)

const val CUSTOM_PROVIDER_ID = "addons"

fun normalizeProviderId(value: String?): String {
    val normalized = value?.trim()?.lowercase().orEmpty()
    val mapped = when (normalized) {
        "net_mirror", "netmirrornewtv" -> "netmirror"
        "4khdhub", "four_k_hd_hub" -> "fourkhdhub"
        "bdix_circle_ftp" -> "bdix_circleftp"
        "bdix_dhaka_flix" -> "bdix_dhakaflix"
        "addon", "custom", "custom_providers" -> CUSTOM_PROVIDER_ID
        else -> normalized
    }
    return if (mapped == CUSTOM_PROVIDER_ID) {
        CUSTOM_PROVIDER_ID
    } else {
        PROVIDER_OPTIONS.firstOrNull { it.id == mapped }?.id ?: ALL_PROVIDER
    }
}

fun providerLabel(value: String?): String {
    val normalized = normalizeProviderId(value)
    if (normalized == CUSTOM_PROVIDER_ID) return "Custom providers"
    return PROVIDER_OPTIONS.firstOrNull { it.id == normalized }?.label ?: "All"
}

fun providerOptions(includeCustom: Boolean): List<ProviderOption> =
    if (includeCustom) {
        PROVIDER_OPTIONS + ProviderOption(CUSTOM_PROVIDER_ID, "Custom providers")
    } else {
        PROVIDER_OPTIONS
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
