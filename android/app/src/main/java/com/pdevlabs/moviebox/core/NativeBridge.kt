package com.pdevlabs.moviebox.core

import android.content.Context
import org.json.JSONObject
import java.io.File

class BridgeException(message: String) : Exception(message)

/**
 * The only door into the Rust engine. Calls are synchronous and must be made from
 * Dispatchers.IO; [MovieBoxRepository] provides the suspend wrappers.
 */
object NativeBridge {
    @Volatile
    private var initialized = false

    @JvmStatic
    private external fun nativeInit(configDir: String, dataDir: String, cacheDir: String): String
    @JvmStatic
    private external fun nativeCall(method: String, argsJson: String): String

    @Synchronized
    fun ensureInitialized(context: Context) {
        if (initialized) return
        System.loadLibrary("moviebox_ffi")
        val root = context.filesDir
        val result = JSONObject(
            nativeInit(
                File(root, "config").absolutePath,
                File(root, "data").absolutePath,
                File(context.cacheDir, "moviebox-core").absolutePath,
            ),
        )
        if (!result.optBoolean("ok", false)) {
            throw BridgeException(result.optString("error", "Native engine failed to initialize"))
        }
        initialized = true
    }

    fun call(method: String, args: JSONObject = JSONObject()): JSONObject {
        val envelope = JSONObject(nativeCall(method, args.toString()))
        if (!envelope.optBoolean("ok", false)) {
            throw BridgeException(envelope.optString("error", "Unknown engine error"))
        }
        return envelope.optJSONObject("data") ?: JSONObject()
    }

    internal fun callRaw(method: String, args: JSONObject = JSONObject()): String =
        nativeCall(method, args.toString())
}
