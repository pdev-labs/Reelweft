package com.reelweft.player

import android.content.Context

data class PlayerPreferences(
    val speed: Float = 1f,
    val autoplayNext: Boolean = true,
    val subtitleSize: String = "medium",
    val subtitleBackground: String = "dark",
    val subtitlePosition: String = "bottom",
    val preferredQuality: String? = null,
)

class PlayerPreferencesStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("player_preferences", Context.MODE_PRIVATE)

    fun load(): PlayerPreferences = PlayerPreferences(
        speed = prefs.getFloat(KEY_SPEED, 1f).coerceIn(0.05f, 32f),
        autoplayNext = prefs.getBoolean(KEY_AUTOPLAY, true),
        subtitleSize = normalizeOption(
            prefs.getString(KEY_SUBTITLE_SIZE, "medium"),
            listOf("small", "medium", "large"),
            "medium",
        ),
        subtitleBackground = normalizeOption(
            prefs.getString(KEY_SUBTITLE_BACKGROUND, "dark"),
            listOf("none", "dark", "light"),
            "dark",
        ),
        subtitlePosition = normalizeOption(
            prefs.getString(KEY_SUBTITLE_POSITION, "bottom"),
            listOf("bottom", "lower", "middle"),
            "bottom",
        ),
        preferredQuality = prefs.getString(KEY_PREFERRED_QUALITY, null)?.trim()?.takeIf { it.isNotEmpty() },
    )

    fun setSpeed(speed: Float) {
        prefs.edit().putFloat(KEY_SPEED, speed.coerceIn(0.05f, 32f)).apply()
    }

    fun setAutoplayNext(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTOPLAY, enabled).apply()
    }

    fun setSubtitleSize(value: String) {
        prefs.edit().putString(KEY_SUBTITLE_SIZE, normalizeOption(value, SUBTITLE_SIZES, "medium")).apply()
    }

    fun setSubtitleBackground(value: String) {
        prefs.edit().putString(
            KEY_SUBTITLE_BACKGROUND,
            normalizeOption(value, SUBTITLE_BACKGROUNDS, "dark"),
        ).apply()
    }

    fun setSubtitlePosition(value: String) {
        prefs.edit().putString(
            KEY_SUBTITLE_POSITION,
            normalizeOption(value, SUBTITLE_POSITIONS, "bottom"),
        ).apply()
    }

    fun setPreferredQuality(value: String?) {
        val clean = value?.trim()?.takeIf { it.isNotEmpty() }
        prefs.edit().apply {
            if (clean == null) remove(KEY_PREFERRED_QUALITY) else putString(KEY_PREFERRED_QUALITY, clean)
        }.apply()
    }

    companion object {
        private const val KEY_SPEED = "speed"
        private const val KEY_AUTOPLAY = "autoplay_next"
        private const val KEY_SUBTITLE_SIZE = "subtitle_size"
        private const val KEY_SUBTITLE_BACKGROUND = "subtitle_background"
        private const val KEY_SUBTITLE_POSITION = "subtitle_position"
        private const val KEY_PREFERRED_QUALITY = "preferred_quality"

        val SUBTITLE_SIZES = listOf("small", "medium", "large")
        val SUBTITLE_BACKGROUNDS = listOf("none", "dark", "light")
        val SUBTITLE_POSITIONS = listOf("bottom", "lower", "middle")

        fun normalizeOption(value: String?, options: List<String>, fallback: String): String {
            val clean = value?.trim()?.lowercase().orEmpty()
            return if (clean in options) clean else fallback
        }

        fun subtitleSizeLabel(value: String): String = when (value) {
            "small" -> "Small"
            "large" -> "Large"
            else -> "Medium"
        }

        fun subtitleBackgroundLabel(value: String): String = when (value) {
            "none" -> "None"
            "light" -> "Light"
            else -> "Dark"
        }

        fun subtitlePositionLabel(value: String): String = when (value) {
            "lower" -> "Low"
            "middle" -> "Mid"
            else -> "Bottom"
        }

        fun normalizeSubtitleSize(value: String?): String =
            normalizeOption(value, SUBTITLE_SIZES, "medium")

        fun normalizeSubtitleBackground(value: String?): String =
            normalizeOption(value, SUBTITLE_BACKGROUNDS, "dark")

        fun normalizeSubtitlePosition(value: String?): String =
            normalizeOption(value, SUBTITLE_POSITIONS, "bottom")
    }
}
