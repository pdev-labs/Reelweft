package com.reelweft.download

import android.content.Context

data class DownloadPreferences(
    val wifiOnly: Boolean = false,
    val maxConcurrent: Int = 2,
    val defaultQuality: String = "auto",
)

class DownloadPreferencesStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("download_preferences", Context.MODE_PRIVATE)

    fun load(): DownloadPreferences = DownloadPreferences(
        wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, false),
        maxConcurrent = prefs.getInt(KEY_MAX_CONCURRENT, 2).coerceIn(1, 3),
        defaultQuality = normalizeQuality(prefs.getString(KEY_DEFAULT_QUALITY, "auto")),
    )

    fun setWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()
    }

    fun setMaxConcurrent(value: Int) {
        prefs.edit().putInt(KEY_MAX_CONCURRENT, value.coerceIn(1, 3)).apply()
    }

    fun setDefaultQuality(value: String) {
        prefs.edit().putString(KEY_DEFAULT_QUALITY, normalizeQuality(value)).apply()
    }

    companion object {
        private const val KEY_WIFI_ONLY = "wifi_only"
        private const val KEY_MAX_CONCURRENT = "max_concurrent"
        private const val KEY_DEFAULT_QUALITY = "default_quality"

        val QUALITY_OPTIONS = listOf(
            "auto" to "Auto",
            "1080p" to "1080p",
            "720p" to "720p",
            "480p" to "480p",
        )

        fun normalizeQuality(value: String?): String {
            val raw = value?.trim()?.lowercase().orEmpty()
            return QUALITY_OPTIONS.firstOrNull { it.first == raw }?.first ?: "auto"
        }

        fun qualityLabel(value: String): String =
            QUALITY_OPTIONS.firstOrNull { it.first == normalizeQuality(value) }?.second ?: "Auto"
    }
}
