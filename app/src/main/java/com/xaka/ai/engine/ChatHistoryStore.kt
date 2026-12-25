package com.xaka.ai.engine

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ChatMessage(val role: String, val text: String, val time: Long = System.currentTimeMillis())
data class ChatSession(val id: String, var title: String, val messages: MutableList<ChatMessage>, var updatedAt: Long)

class ChatHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("xaka_chats", Context.MODE_PRIVATE)
    private val key = "sessions"

    fun load(): MutableList<ChatSession> {
        val raw = prefs.getString(key, null) ?: return mutableListOf(newChat())
        return try {
            val arr = JSONArray(raw)
            MutableList(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val msgs = o.optJSONArray("messages") ?: JSONArray()
                ChatSession(o.getString("id"), o.optString("title", "Новый чат"),
                    MutableList(msgs.length()) { j -> val m = msgs.getJSONObject(j); ChatMessage(m.optString("role"), m.optString("text"), m.optLong("time")) }, o.optLong("updatedAt"))
            }.ifEmpty { mutableListOf(newChat()) }
        } catch (_: Exception) { mutableListOf(newChat()) }
    }

    fun save(chats: List<ChatSession>) {
        val arr = JSONArray()
        chats.take(50).forEach { chat ->
            val o = JSONObject().put("id", chat.id).put("title", chat.title).put("updatedAt", chat.updatedAt)
            val msgs = JSONArray()
            chat.messages.takeLast(100).forEach { msgs.put(JSONObject().put("role", it.role).put("text", it.text).put("time", it.time)) }
            o.put("messages", msgs); arr.put(o)
        }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    fun newChat() = ChatSession(UUID.randomUUID().toString(), "Новый чат", mutableListOf(), System.currentTimeMillis())

    /** Only the active chat is used. At most 10 recent messages; old chats are never mixed in. */
    fun buildContext(chat: ChatSession, prompt: String): String = buildString {
        chat.messages.takeLast(10).forEach { append(it.role).append(": ").append(it.text.take(2000)).append('\n') }
        append("user: ").append(prompt.take(4000))
    }
}
