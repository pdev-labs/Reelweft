package com.reelweft.update

import android.content.Context
import com.reelweft.BuildConfig

enum class UpdateChannel(val key: String, val label: String) {
    STABLE("stable", "Stable"),
    DEV("dev", "Dev");

    companion object {
        fun fromKey(key: String?): UpdateChannel {
            val normalized = key?.trim()?.lowercase()
            return entries.firstOrNull { it.key == normalized } ?: DEV
        }
    }
}

fun releaseMatchesChannel(channel: UpdateChannel, prerelease: Boolean, tag: String): Boolean = when (channel) {
    UpdateChannel.DEV -> prerelease && tag.startsWith("dev-")
    UpdateChannel.STABLE -> !prerelease && tag.startsWith("v")
}

fun manifestAssetName(channel: UpdateChannel): String = when (channel) {
    UpdateChannel.STABLE -> "update.json"
    UpdateChannel.DEV -> "update-dev.json"
}

fun apkAssetName(channel: UpdateChannel): String = when (channel) {
    UpdateChannel.STABLE -> "reelweft.apk"
    UpdateChannel.DEV -> "reelweft-dev.apk"
}

class UpdateChannelStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("updates", Context.MODE_PRIVATE)

    fun load(): UpdateChannel =
        UpdateChannel.fromKey(prefs.getString(KEY_CHANNEL, null) ?: BuildConfig.DEFAULT_UPDATE_CHANNEL)

    fun save(channel: UpdateChannel) {
        prefs.edit().putString(KEY_CHANNEL, channel.key).apply()
    }

    private companion object {
        const val KEY_CHANNEL = "channel"
    }
}
