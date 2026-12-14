package dev.relay

import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationSearchTest {
    private fun conversation(id: String, title: String, vararg messages: String) =
        ConversationStore.Conversation(
            id = id,
            title = title,
            updatedAt = id.toLong(),
            messages = messages.map { ConversationStore.Message("user", it) }
        )

    private val items = listOf(
        conversation("1", "DSA practice", "Explain binary search"),
        conversation("2", "Project planning", "Build a reminder app"),
        conversation("3", "Weekend plans", "Practice graph algorithms")
    )

    @Test fun matchesTitlesWithoutCaseSensitivity() {
        assertEquals(listOf("1"), ConversationSearch.filter(items, "dsa").map { it.id })
    }

    @Test fun matchesMessageContent() {
        assertEquals(listOf("1", "3"), ConversationSearch.filter(items, "PRACTICE").map { it.id })
    }

    @Test fun blankQueryReturnsAllConversations() {
        assertEquals(items, ConversationSearch.filter(items, "  "))
    }

    @Test fun unmatchedQueryReturnsEmptyList() {
        assertEquals(emptyList<ConversationStore.Conversation>(), ConversationSearch.filter(items, "weather"))
    }
}
