package com.reelweft.data

import android.content.Context

class NetMirrorUrlStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("netmirror", Context.MODE_PRIVATE)

    fun load(): String = prefs.getString(KEY_BASE_URL, "").orEmpty().trim()

    fun save(baseUrl: String) {
        prefs.edit().putString(KEY_BASE_URL, baseUrl.trim()).apply()
    }

    private companion object {
        const val KEY_BASE_URL = "base_url"
    }
}
