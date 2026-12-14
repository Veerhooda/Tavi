package dev.relay

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Small, offline-only conversation store. Messages stay in app-private preferences
 * and are never uploaded or shared with external services.
 */
class ConversationStore(context:Context){
    data class Message(val role:String,val text:String)
    data class Conversation(
        val id:String,
        val title:String,
        val updatedAt:Long,
        val messages:List<Message>
    )

    private val preferences=context.getSharedPreferences("conversation_history",Context.MODE_PRIVATE)

    fun create():String=UUID.randomUUID().toString()

    fun all():List<Conversation> = preferences.all.keys.mapNotNull(::get)
        .sortedByDescending{it.updatedAt}

    fun get(id:String):Conversation?{
        val raw=preferences.getString(id,null)?:return null
        return runCatching{
            val json=JSONObject(raw)
            val array=json.optJSONArray("messages")?:JSONArray()
            val messages=List(array.length()){index->
                val item=array.getJSONObject(index)
                Message(item.getString("role"),item.getString("text"))
            }
            Conversation(
                id=json.optString("id",id),
                title=json.optString("title","Conversation"),
                updatedAt=json.optLong("updatedAt",0L),
                messages=messages
            )
        }.getOrNull()
    }

    fun appendTurn(id:String,userText:String,assistantText:String){
        val existing=get(id)
        val messages=JSONArray()
        existing?.messages.orEmpty().forEach{message->
            messages.put(JSONObject().put("role",message.role).put("text",message.text))
        }
        messages.put(JSONObject().put("role","user").put("text",userText))
        messages.put(JSONObject().put("role","assistant").put("text",assistantText))
        val title=existing?.title?:userText.replace(Regex("\\s+")," ").trim().take(52).ifBlank{"Voice conversation"}
        val json=JSONObject()
            .put("id",id)
            .put("title",title)
            .put("updatedAt",System.currentTimeMillis())
            .put("messages",messages)
        preferences.edit().putString(id,json.toString()).apply()
    }

    fun delete(id:String){preferences.edit().remove(id).apply()}

    fun clear(){preferences.edit().clear().apply()}
}
