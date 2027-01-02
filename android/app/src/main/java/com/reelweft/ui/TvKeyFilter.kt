package com.reelweft.ui

/**
 * Freezes runaway TV D-pad repeat events. Some remotes deliver a burst of
 * repeated KEYCODE_DPAD_LEFT/RIGHT events faster than Compose's focus system
 * can settle, which makes focus race across rows and even continue after the
 * button is released. This guard lets the first press through, suppresses the
 * initial repeat burst, then permits a slow, deliberate hold-repeat.
 */
internal class TvDirectionKeyFilter(
    private val holdDelayMs: Long = 450L,
    private val repeatIntervalMs: Long = 220L,
    private val staleAfterMs: Long = 1_200L,
) {
    private val firstDownAt = mutableMapOf<Int, Long>()
    private val lastAcceptedAt = mutableMapOf<Int, Long>()
    private val lastDownAt = mutableMapOf<Int, Long>()

    fun shouldConsume(
        keyCode: Int,
        action: Int,
        repeatCount: Int,
        now: Long,
    ): Boolean {
        if (keyCode !in DIRECTION_KEYS) return false
        if (action == ACTION_UP) {
            clearKey(keyCode)
            return false
        }
        if (action != ACTION_DOWN) return false
        val first = firstDownAt[keyCode]
        val previousDown = lastDownAt[keyCode]
        if (first == null || previousDown == null || now - previousDown > staleAfterMs) {
            firstDownAt[keyCode] = now
            lastAcceptedAt[keyCode] = now
            lastDownAt[keyCode] = now
            return false
        }
        lastDownAt[keyCode] = now
        val sinceFirst = now - first
        val sinceLast = now - (lastAcceptedAt[keyCode] ?: 0L)
        if (sinceFirst < holdDelayMs) return true
        if (sinceLast < repeatIntervalMs) return true
        lastAcceptedAt[keyCode] = now
        return false
    }

    fun reset() {
        firstDownAt.clear()
        lastAcceptedAt.clear()
        lastDownAt.clear()
    }

    private fun clearKey(keyCode: Int) {
        firstDownAt.remove(keyCode)
        lastAcceptedAt.remove(keyCode)
        lastDownAt.remove(keyCode)
    }

    companion object {
        // Values mirror android.view.KeyEvent / android.view.KeyEvent actions so
        // this filter can be unit tested without Android framework stubs.
        const val KEY_DPAD_UP = 19
        const val KEY_DPAD_DOWN = 20
        const val KEY_DPAD_LEFT = 21
        const val KEY_DPAD_RIGHT = 22
        const val ACTION_DOWN = 0
        const val ACTION_UP = 1

        private val DIRECTION_KEYS = setOf(
            KEY_DPAD_UP,
            KEY_DPAD_DOWN,
            KEY_DPAD_LEFT,
            KEY_DPAD_RIGHT,
        )
    }
}
