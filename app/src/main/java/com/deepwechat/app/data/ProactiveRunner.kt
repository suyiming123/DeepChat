package com.deepwechat.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ProactiveRunner(private val ctx: Context) {

    /**
     * 扫描空闲会话并让 AI 主动发一条。
     * force = true 时忽略空闲时间、重试冷却和全局空闲判定（用于「立即触发一次」测试）。
     */
    suspend fun tick(force: Boolean = false): Int = withContext(Dispatchers.IO) {
        // VM 每 45 秒 tick 一次、WorkManager 每 15 分钟一次，用 Mutex 串行化避免并发重复发送
        mutex.withLock { runTick(force) }
    }

    private suspend fun runTick(force: Boolean): Int {
        val prefs = AppSettings(ctx)
        if (!prefs.hasKey()) return 0
        if (!prefs.proactive && !force) return 0
        val store = Store(ctx)
        val personas = store.loadPersonas().ifEmpty { listOf(Persona.defaultPersona()) }
        val convs = store.loadConversations()
        if (convs.isEmpty()) return 0

        val tools = DeviceTools(ctx)
        val deviceCtx = Prompts.deviceContext(prefs, tools)
        val client = DeepSeekClient()
        val now = System.currentTimeMillis()
        val profiles = parseModelProfiles(prefs.modelProfiles)
        var sent = 0
        var changed = false
        val result = ArrayList<Conversation>(convs.size)

        for (c in convs) {
            val persona = personas.firstOrNull { it.id == c.personaId }
                ?: personas.firstOrNull { it.id == c.members.firstOrNull() }
                ?: personas.first()
            // 修复：以前要求「会话开关 && 人设开关」同时打开，导致在聊天页打开主动消息不生效
            val enabled = c.proactive || persona.proactive
            // 模型约定了下次时间就按约定时间；没约定则按空闲间隔
            val scheduledDue = c.nextProactiveAt > 0L && now >= c.nextProactiveAt
            val idle = force || scheduledDue || now - c.updatedAt > c.proactiveMinutes * 60_000L
            val retryOk = force || now - c.proactiveTriedAt > RETRY_COOLDOWN_MS
            val due = enabled && idle && retryOk && c.messages.isNotEmpty()
            if (!due) {
                result.add(c)
                continue
            }

            val sys = Prompts.proactive(persona, prefs, deviceCtx)
            val history = ArrayList<ApiMessage>()
            history.add(ApiMessage(Role.SYSTEM, sys))
            c.messages.takeLast(10).forEach { m ->
                when {
                    m.role == Role.USER -> history.add(ApiMessage(Role.USER, m.content))
                    m.role == Role.ASSISTANT && m.content.isNotBlank() ->
                        history.add(ApiMessage(Role.ASSISTANT, m.content))
                }
            }
            history.add(ApiMessage(Role.USER, "（沉默了一会儿，现在轮到你主动开口。只发一条消息。）"))

            val model = if (c.model.isNotBlank()) c.model else prefs.defaultModel
            val base = modelBaseUrl(profiles, prefs.baseUrl, model)
            val text = runCatching {
                client.complete(prefs.apiKey, base, model, history, 300)
            }.getOrNull()

            if (text.isNullOrBlank()) {
                // 记录尝试时间，失败后 10 分钟内不再反复请求
                result.add(c.copy(proactiveTriedAt = now))
                changed = true
                continue
            }
            // 模型可以顺手用 schedule_proactive 约定下一次主动消息的时间
            val split = ToolProtocol.split(text.trim())
            var nextMinutes = 0
            split.second?.let { payload ->
                val call = ToolProtocol.parse(payload)
                if (call != null && call.name == "schedule_proactive") {
                    nextMinutes = call.args.optInt("minutes", 0)
                    if (nextMinutes <= 0) nextMinutes = call.args.optInt("min", 0)
                }
            }
            val clean = split.first.trim().trim('"')
            if (clean.isBlank() && nextMinutes <= 0) {
                result.add(c.copy(proactiveTriedAt = now))
                changed = true
                continue
            }
            val nextAt = if (nextMinutes > 0) now + nextMinutes.coerceIn(1, 10080) * 60_000L else 0L
            val msg = ChatMessage(
                role = Role.ASSISTANT,
                content = clean,
                createdAt = now,
                speaker = if (c.isGroup) persona.id else null
            )
            result.add(
                c.copy(
                    messages = if (clean.isBlank()) c.messages else c.messages + msg,
                    updatedAt = now,
                    proactiveTriedAt = now,
                    nextProactiveAt = nextAt
                )
            )
            changed = true
            if (clean.isNotBlank()) {
                sent++
                if (!c.muted) Notifier.notify(ctx, persona.name, clean, c.id)
            }
        }

        if (changed) store.saveConversations(result)
        return sent
    }

    companion object {
        private val mutex = Mutex()
        private const val RETRY_COOLDOWN_MS = 10 * 60_000L
    }
}
