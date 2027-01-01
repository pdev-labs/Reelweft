package com.reelweft.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchHistoryPolicyTest {
    @Test
    fun addTrimsAndMovesExistingQueryToFrontIgnoringCase() {
        val result = SearchHistoryPolicy.add(listOf("Avatar", "Dune"), "  avatar  ")
        assertEquals(listOf("avatar", "Dune"), result)
    }

    @Test
    fun addDropsBlankQueries() {
        val existing = listOf("Avatar")
        assertEquals(existing, SearchHistoryPolicy.add(existing, "   "))
    }

    @Test
    fun normalizeRemovesBlankAndCaseInsensitiveDuplicates() {
        val result = SearchHistoryPolicy.normalize(
            listOf(" Dune ", "", "dune", "Avatar", "AVATAR", "Heat"),
        )
        assertEquals(listOf("Dune", "Avatar", "Heat"), result)
    }

    @Test
    fun addCapsHistoryAtMaximumEntries() {
        var history = emptyList<String>()
        for (index in 1..30) {
            history = SearchHistoryPolicy.add(history, "Query $index")
        }
        assertEquals(SearchHistoryPolicy.MAX_ENTRIES, history.size)
        assertEquals("Query 30", history.first())
        assertEquals("Query 11", history.last())
    }

    @Test
    fun removeDeletesOnlyMatchingQuery() {
        val result = SearchHistoryPolicy.remove(listOf("Avatar", "Dune", "Heat"), "avatar")
        assertEquals(listOf("Dune", "Heat"), result)
    }
}
