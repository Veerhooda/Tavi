package dev.relay

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ConversationStoreTest{
    private fun store():ConversationStore{
        val context=RuntimeEnvironment.getApplication()
        context.getSharedPreferences("conversation_history",0).edit().clear().commit()
        return ConversationStore(context)
    }

    @Test fun savesAndRestoresConversationTurns(){
        val store=store()
        val id=store.create()
        store.appendTurn(id,"First question","First answer")
        store.appendTurn(id,"Follow-up","Follow-up answer")

        val restored=store.get(id)!!
        assertEquals("First question",restored.title)
        assertEquals(4,restored.messages.size)
        assertEquals("user",restored.messages[0].role)
        assertEquals("Follow-up answer",restored.messages[3].text)
        assertEquals(id,store.all().single().id)
    }

    @Test fun deleteAndClearRemoveLocalHistory(){
        val store=store()
        val first=store.create()
        val second=store.create()
        store.appendTurn(first,"One","Answer one")
        store.appendTurn(second,"Two","Answer two")

        store.delete(first)
        assertNull(store.get(first))
        assertEquals(1,store.all().size)

        store.clear()
        assertTrue(store.all().isEmpty())
    }
}
