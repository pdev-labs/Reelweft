package com.reelweft.data

import android.content.Context
import org.json.JSONArray

/** Pure list rules for recent searches, kept separate so they are unit-testable. */
object SearchHistoryPolicy {
    const val MAX_ENTRIES = 20

    fun normalize(raw: List<String>): List<String> {
        val seen = HashSet<String>()
        val result = ArrayList<String>()
        for (entry in raw) {
            val clean = entry.trim()
            if (clean.isEmpty()) continue
            if (!seen.add(clean.lowercase())) continue
            result.add(clean)
            if (result.size >= MAX_ENTRIES) break
        }
        return result
    }

    fun add(current: List<String>, query: String): List<String> {
        val clean = query.trim()
        if (clean.isEmpty()) return normalize(current)
        return normalize(listOf(clean) + current)
    }

    fun remove(current: List<String>, query: String): List<String> =
        normalize(current.filterNot { it.equals(query.trim(), ignoreCase = true) })
}

/** Small SharedPreferences-backed list of recent search queries. */
class SearchHistoryStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("search_history", Context.MODE_PRIVATE)

    fun load(): List<String> = SearchHistoryPolicy.normalize(readRaw())

    @Synchronized
    fun add(query: String): List<String> {
        val updated = SearchHistoryPolicy.add(readRaw(), query)
        write(updated)
        return updated
    }

    @Synchronized
    fun remove(query: String): List<String> {
        val updated = SearchHistoryPolicy.remove(readRaw(), query)
        write(updated)
        return updated
    }

    @Synchronized
    fun clear(): List<String> {
        write(emptyList())
        return emptyList()
    }

    @Synchronized
    fun restore(items: List<String>): List<String> {
        val normalized = SearchHistoryPolicy.normalize(items)
        write(normalized)
        return normalized
    }

    private fun readRaw(): List<String> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                array.optString(index).trim().takeIf { it.isNotEmpty() }
            }
        }.getOrDefault(emptyList())
    }

    private fun write(items: List<String>) {
        val array = JSONArray()
        items.forEach { array.put(it) }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    companion object {
        private const val KEY = "queries"
    }
}
