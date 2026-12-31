package com.deepwechat.app.data

import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 通知栏直接回复：后台补一轮对话并重新推送回答 */
class ReplyReceiver : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent) {
        val reply = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence("reply_text")?.toString()?.trim().orEmpty()
        if (reply.isEmpty()) return
        val convId = intent.getStringExtra("conversation_id") ?: ""
        val pending = goAsync()
        Thread {
            try {
                val store = Store(ctx)
                val prefs = AppSettings(ctx)
                if (!prefs.hasKey()) return@Thread
                val convs = store.loadConversations().toMutableList()
                val idx = convs.indexOfFirst { it.id == convId }
                if (idx < 0) return@Thread
                val conv = convs[idx]
                val personas = store.loadPersonas()
                val persona = personas.firstOrNull { it.id == conv.personaId } ?: personas.firstOrNull()
                val userMsg = ChatMessage(role = Role.USER, content = reply)
                val msgs = conv.messages + userMsg
                val sys = Prompts.system(persona ?: Persona.defaultPersona(), prefs, "Android（通知栏快捷回复）")
                val api = ArrayList<ApiMessage>()
                api.add(ApiMessage(Role.SYSTEM, sys))
                msgs.takeLast(20).forEach { m ->
                    when {
                        m.role == Role.USER -> api.add(ApiMessage(Role.USER, m.content))
                        m.role == Role.ASSISTANT && m.content.isNotBlank() ->
                            api.add(ApiMessage(Role.ASSISTANT, m.content))
                        m.isTool -> api.add(ApiMessage(Role.USER, "（工具 " + (m.toolName ?: "") + " 结果）" + m.content))
                    }
                }
                val model = if (conv.model.isNotBlank()) conv.model else prefs.defaultModel
                val base = modelBaseUrl(parseModelProfiles(prefs.modelProfiles), prefs.baseUrl, model)
                val client = DeepSeekClient()
                val out = kotlinx.coroutines.runBlocking {
                    runCatching { client.complete(prefs.apiKey, base, model, api, 600) }.getOrNull()
                }?.trim()
                val assistant = ChatMessage(
                    role = Role.ASSISTANT,
                    content = if (out.isNullOrBlank()) "（网络没连上，稍后在 App 里重试）" else out
                )
                convs[idx] = conv.copy(messages = msgs + assistant, updatedAt = System.currentTimeMillis())
                store.saveConversations(convs)
                Notifier.notify(ctx, persona?.name ?: "助手", assistant.content, conv.id)
            } catch (t: Throwable) {
                // ignore
            } finally {
                pending.finish()
            }
        }.start()
    }
}
