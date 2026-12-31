package com.deepwechat.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object Role {
    const val SYSTEM = "system"
    const val USER = "user"
    const val ASSISTANT = "assistant"
    const val TOOL = "tool"
}

enum class MessageState { DONE, STREAMING, FAILED }

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String = Role.USER,
    val content: String = "",
    val reasoning: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val state: MessageState = MessageState.DONE,
    val error: String? = null,
    val imageUri: String? = null,
    val toolName: String? = null,
    val toolOk: Boolean = true,
    val speaker: String? = null,
    val quote: String? = null
) {
    val isTool: Boolean get() = role == Role.TOOL
    val isMine: Boolean get() = role == Role.USER
    val waiting: Boolean get() = state == MessageState.STREAMING && content.isBlank() && reasoning.isBlank()

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("role", role)
        put("content", content)
        put("reasoning", reasoning)
        put("createdAt", createdAt)
        put("state", state.name)
        put("error", error ?: JSONObject.NULL)
        put("imageUri", imageUri ?: JSONObject.NULL)
        put("toolName", toolName ?: JSONObject.NULL)
        put("toolOk", toolOk)
        put("speaker", speaker ?: JSONObject.NULL)
        put("quote", quote ?: JSONObject.NULL)
    }

    companion object {
        fun fromJson(o: JSONObject): ChatMessage = ChatMessage(
            id = o.optString("id", UUID.randomUUID().toString()),
            role = o.optString("role", Role.USER),
            content = o.optString("content", ""),
            reasoning = o.optString("reasoning", ""),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            state = runCatching { MessageState.valueOf(o.optString("state", "DONE")) }
                .getOrElse { MessageState.DONE },
            error = optText(o, "error"),
            imageUri = optText(o, "imageUri"),
            toolName = optText(o, "toolName"),
            toolOk = o.optBoolean("toolOk", true),
            speaker = optText(o, "speaker"),
            quote = optText(o, "quote")
        )
    }
}

private fun optText(o: JSONObject, key: String): String? {
    if (!o.has(key) || o.isNull(key)) return null
    val v = o.optString(key, "")
    return if (v.isEmpty() || v == "null") null else v
}

data class Conversation(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "新的对话",
    val personaId: String? = null,
    val model: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
    val proactive: Boolean = false,
    val proactiveMinutes: Int = 60,
    val backgroundUri: String? = null,
    val pinned: Boolean = false,
    val muted: Boolean = false,
    val kind: String = KIND_SINGLE,
    val members: List<String> = emptyList(),
    val summarizedCount: Int = 0,
    val proactiveTriedAt: Long = 0L,
    val nextProactiveAt: Long = 0L
) {
    val isGroup: Boolean get() = kind == KIND_GROUP

    fun preview(): String {
        val last = messages.lastOrNull { it.role != Role.SYSTEM } ?: return "开始聊天吧"
        if (last.isTool) return if (last.toolOk) "已执行：${last.toolName ?: "工具"}" else "工具执行失败"
        val clean = last.content.replace("\n", " ").trim()
        return if (clean.isBlank()) "…" else clean
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("personaId", personaId ?: JSONObject.NULL)
        put("model", model)
        put("updatedAt", updatedAt)
        put("proactive", proactive)
        put("proactiveMinutes", proactiveMinutes)
        put("backgroundUri", backgroundUri ?: JSONObject.NULL)
        put("pinned", pinned)
        put("muted", muted)
        put("kind", kind)
        put("summarizedCount", summarizedCount)
        put("proactiveTriedAt", proactiveTriedAt)
        put("nextProactiveAt", nextProactiveAt)
        val mem = JSONArray()
        members.forEach { mem.put(it) }
        put("members", mem)
        val arr = JSONArray()
        messages.forEach { arr.put(it.toJson()) }
        put("messages", arr)
    }

    companion object {
        const val KIND_SINGLE = "single"
        const val KIND_GROUP = "group"

        fun fromJson(o: JSONObject): Conversation {
            val arr = o.optJSONArray("messages")
            val list = ArrayList<ChatMessage>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { list.add(ChatMessage.fromJson(it)) }
                }
            }
            val memArr = o.optJSONArray("members")
            val mem = ArrayList<String>()
            if (memArr != null) {
                for (i in 0 until memArr.length()) {
                    val s = memArr.optString(i, "")
                    if (s.isNotBlank()) mem.add(s)
                }
            }
            return Conversation(
                id = o.optString("id", UUID.randomUUID().toString()),
                title = o.optString("title", "新的对话"),
                personaId = optText(o, "personaId"),
                model = o.optString("model", ""),
                messages = list,
                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                proactive = o.optBoolean("proactive", false),
                proactiveMinutes = o.optInt("proactiveMinutes", 60),
                backgroundUri = optText(o, "backgroundUri"),
                pinned = o.optBoolean("pinned", false),
                muted = o.optBoolean("muted", false),
                kind = o.optString("kind", KIND_SINGLE),
                members = mem,
                summarizedCount = o.optInt("summarizedCount", 0),
                proactiveTriedAt = o.optLong("proactiveTriedAt", 0L),
                nextProactiveAt = o.optLong("nextProactiveAt", 0L)
            )
        }
    }
}

data class Persona(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "DeepSeek",
    val tagline: String = "",
    val prompt: String = "",
    val greeting: String = "",
    val memory: String = "",
    val proactive: Boolean = false,
    val proactiveMinutes: Int = 60,
    val colorIndex: Int = 0,
    val avatarUri: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("tagline", tagline)
        put("prompt", prompt)
        put("greeting", greeting)
        put("memory", memory)
        put("avatarUri", avatarUri ?: JSONObject.NULL)
        put("proactive", proactive)
        put("proactiveMinutes", proactiveMinutes)
        put("colorIndex", colorIndex)
        put("updatedAt", updatedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = Persona(
            id = o.optString("id", UUID.randomUUID().toString()),
            name = o.optString("name", "DeepSeek"),
            tagline = o.optString("tagline", ""),
            prompt = o.optString("prompt", ""),
            greeting = o.optString("greeting", ""),
            memory = o.optString("memory", ""),
            proactive = o.optBoolean("proactive", false),
            proactiveMinutes = o.optInt("proactiveMinutes", 60),
            colorIndex = o.optInt("colorIndex", 0),
            avatarUri = optText(o, "avatarUri"),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
        )

        fun defaultPersona() = Persona(
            name = "DeepSeek",
            tagline = "默认助手",
            prompt = "你是 DeepSeek，一个聪明、直接、有点幽默的中文助手。回答简洁，必要时才展开。你会像朋友一样说话，不端着。",
            greeting = "在的，有什么事儿？",
            proactive = false,
            proactiveMinutes = 120,
            colorIndex = 0
        )
    }
}

data class Moment(
    val id: String = UUID.randomUUID().toString(),
    val personaId: String = "",
    val text: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val liked: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("personaId", personaId)
        put("text", text)
        put("createdAt", createdAt)
        put("liked", liked)
    }

    companion object {
        fun fromJson(o: JSONObject) = Moment(
            id = o.optString("id", UUID.randomUUID().toString()),
            personaId = o.optString("personaId", ""),
            text = o.optString("text", ""),
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            liked = o.optBoolean("liked", false)
        )
    }
}

data class ToolCall(val name: String, val args: JSONObject)

data class ToolResult(val ok: Boolean, val output: String)

data class ToolLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val at: Long = System.currentTimeMillis(),
    val name: String,
    val args: String,
    val ok: Boolean,
    val output: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("at", at); put("name", name)
        put("args", args); put("ok", ok); put("output", output)
    }

    companion object {
        fun fromJson(o: JSONObject) = ToolLogEntry(
            id = o.optString("id", UUID.randomUUID().toString()),
            at = o.optLong("at", System.currentTimeMillis()),
            name = o.optString("name", ""),
            args = o.optString("args", ""),
            ok = o.optBoolean("ok", true),
            output = o.optString("output", "")
        )
    }
}
