package com.reelweft.data

import android.content.Context

/** Remembers whether the first-launch app tour has been completed or skipped. */
class TutorialStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("onboarding", Context.MODE_PRIVATE)

    fun isCompleted(): Boolean = prefs.getBoolean(KEY_COMPLETED, false)

    fun markCompleted() {
        prefs.edit().putBoolean(KEY_COMPLETED, true).apply()
    }

    companion object {
        private const val KEY_COMPLETED = "tour_completed_v1"
    }
}
