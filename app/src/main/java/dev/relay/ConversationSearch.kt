package dev.relay

internal object ConversationSearch {
    fun filter(
        conversations: List<ConversationStore.Conversation>,
        query: String
    ): List<ConversationStore.Conversation> {
        val needle = query.trim()
        if (needle.isEmpty()) return conversations
        return conversations.filter { conversation ->
            conversation.title.contains(needle, ignoreCase = true) ||
                conversation.messages.any { it.text.contains(needle, ignoreCase = true) }
        }
    }
}
