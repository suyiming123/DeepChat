package com.deepwechat.app

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deepwechat.app.data.AgentAccessibility
import com.deepwechat.app.data.ApiMessage
import com.deepwechat.app.data.AppSettings
import com.deepwechat.app.data.ChatMessage
import com.deepwechat.app.data.Conversation
import com.deepwechat.app.data.DeepSeekClient
import com.deepwechat.app.data.DeviceTools
import com.deepwechat.app.data.MODEL_CHAT
import com.deepwechat.app.data.MODEL_REASONER
import com.deepwechat.app.data.MessageState
import com.deepwechat.app.data.ModelProfile
import com.deepwechat.app.data.Moment
import com.deepwechat.app.data.Notifier
import com.deepwechat.app.data.Persona
import com.deepwechat.app.data.ProactiveRunner
import com.deepwechat.app.data.ProactiveWorker
import com.deepwechat.app.data.Prompts
import com.deepwechat.app.data.ReplySplitter
import com.deepwechat.app.data.Role
import com.deepwechat.app.data.Store
import com.deepwechat.app.data.StreamEvent
import com.deepwechat.app.data.ToolCall
import com.deepwechat.app.data.ToolLogEntry
import com.deepwechat.app.data.ToolProtocol
import com.deepwechat.app.data.TimeUtil
import com.deepwechat.app.data.ToolResult
import com.deepwechat.app.data.encodeModelProfiles
import com.deepwechat.app.data.modelBaseUrl
import com.deepwechat.app.data.parseModelProfiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

data class UiSettings(
    val apiKey: String = "",
    val baseUrl: String = "https://api.deepseek.com",
    val defaultModel: String = MODEL_CHAT,
    val temperature: Float = 1.0f,
    val streaming: Boolean = true,
    val extraPrompt: String = "",
    val darkMode: Int = 0,
    val deviceControl: Boolean = true,
    val allowRoot: Boolean = true,
    val proactive: Boolean = true,
    val nickname: String = "我",
    val userAvatar: String = "",
    val chatBackground: String = "",
    val backgroundPreset: Int = 0,
    val backgroundDim: Float = 0f,
    val bubbleStyle: Int = 0,
    val fontScale: Int = 1,
    val modelProfiles: String = "",
    val naturalChat: Boolean = true,
    val splitReplies: Boolean = true,
    val confirmTools: Boolean = false,
    val onboarded: Boolean = false,
    val promptTokens: Long = 0L,
    val completionTokens: Long = 0L
)

data class TestState(val running: Boolean = false, val message: String = "", val ok: Boolean = false)

data class PendingTool(val name: String, val args: String)

data class UiState(
    val conversations: List<Conversation> = emptyList(),
    val personas: List<Persona> = emptyList(),
    val currentId: String? = null,
    val activePersonaId: String? = null,
    val settings: UiSettings = UiSettings(),
    val busy: Boolean = false,
    val toast: String? = null,
    val test: TestState = TestState(),
    val toolLog: List<ToolLogEntry> = emptyList(),
    val pendingTool: PendingTool? = null,
    val typingName: String? = null,
    val moments: List<Moment> = emptyList(),
    val momentsBusy: Boolean = false
) {
    val current: Conversation? get() = conversations.firstOrNull { it.id == currentId }
    val activePersona: Persona?
        get() {
            val pid = current?.personaId ?: activePersonaId
            return personas.firstOrNull { it.id == pid } ?: personas.firstOrNull()
        }
    val models: List<ModelProfile> get() = parseModelProfiles(settings.modelProfiles)

    fun personaName(id: String?): String =
        personas.firstOrNull { it.id == id }?.name ?: if (id == null) "" else "成员"
}

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx: Context = app.applicationContext
    private val prefs = AppSettings(ctx)
    private val store = Store(ctx)
    private val client = DeepSeekClient()
    private val tools = DeviceTools(ctx)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var job: Job? = null
    private var saveJob: Job? = null
    private var toolGate: CompletableDeferred<Boolean>? = null
    private val imageB64 = HashMap<String, String>()

    init {
        val convs = store.loadConversations()
        var personas = store.loadPersonas()
        if (personas.isEmpty()) {
            personas = listOf(Persona.defaultPersona())
            store.savePersonas(personas)
        }
        _state.value = UiState(
            conversations = convs,
            personas = personas,
            activePersonaId = personas.first().id,
            settings = readSettings(),
            toolLog = store.loadToolLog(),
            moments = store.loadMoments()
        )
        runCatching {
            if (_state.value.settings.proactive) ProactiveWorker.schedule(ctx)
            else ProactiveWorker.cancel(ctx)
        }
    }

    // ------------------------------------------------ settings

    private fun readSettings() = UiSettings(
        apiKey = prefs.apiKey,
        baseUrl = prefs.baseUrl,
        defaultModel = prefs.defaultModel,
        temperature = prefs.temperature,
        streaming = prefs.streaming,
        extraPrompt = prefs.extraPrompt,
        darkMode = prefs.darkMode,
        deviceControl = prefs.deviceControl,
        allowRoot = prefs.allowRoot,
        proactive = prefs.proactive,
        nickname = prefs.nickname,
        userAvatar = prefs.userAvatar,
        chatBackground = prefs.chatBackground,
        backgroundPreset = prefs.backgroundPreset,
        backgroundDim = prefs.backgroundDim,
        bubbleStyle = prefs.bubbleStyle,
        fontScale = prefs.fontScale,
        modelProfiles = prefs.modelProfiles,
        naturalChat = prefs.naturalChat,
        splitReplies = prefs.splitReplies,
        confirmTools = prefs.confirmTools,
        onboarded = prefs.onboarded,
        promptTokens = prefs.totalPromptTokens,
        completionTokens = prefs.totalCompletionTokens
    )

    fun saveSettings(next: UiSettings) {
        prefs.apiKey = next.apiKey
        prefs.baseUrl = next.baseUrl
        prefs.defaultModel = next.defaultModel
        prefs.temperature = next.temperature
        prefs.streaming = next.streaming
        prefs.extraPrompt = next.extraPrompt
        prefs.darkMode = next.darkMode
        prefs.deviceControl = next.deviceControl
        prefs.allowRoot = next.allowRoot
        prefs.proactive = next.proactive
        prefs.nickname = next.nickname
        prefs.userAvatar = next.userAvatar
        prefs.chatBackground = next.chatBackground
        prefs.backgroundPreset = next.backgroundPreset
        prefs.backgroundDim = next.backgroundDim
        prefs.bubbleStyle = next.bubbleStyle
        prefs.fontScale = next.fontScale
        prefs.modelProfiles = next.modelProfiles
        prefs.naturalChat = next.naturalChat
        prefs.splitReplies = next.splitReplies
        prefs.confirmTools = next.confirmTools
        prefs.onboarded = next.onboarded
        if (next.proactive) ProactiveWorker.schedule(ctx) else ProactiveWorker.cancel(ctx)
        _state.update { it.copy(settings = next) }
    }

    fun addModel(name: String, baseUrl: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        val list = _state.value.models.toMutableList()
        val idx = list.indexOfFirst { it.name == n }
        val item = ModelProfile(n, baseUrl.trim())
        if (idx >= 0) list[idx] = item else list.add(item)
        saveSettings(_state.value.settings.copy(modelProfiles = encodeModelProfiles(list)))
    }

    fun removeModel(name: String) {
        if (name == MODEL_CHAT || name == MODEL_REASONER) {
            postToast("内置模型保留")
            return
        }
        val list = _state.value.models.filterNot { it.name == name }
        val s = _state.value.settings
        val dm = if (s.defaultModel == name) MODEL_CHAT else s.defaultModel
        saveSettings(s.copy(modelProfiles = encodeModelProfiles(list), defaultModel = dm))
    }

    fun setDefaultModel(name: String) {
        saveSettings(_state.value.settings.copy(defaultModel = name))
    }

    fun testConnection() {
        val s = _state.value.settings
        if (_state.value.test.running) return
        if (s.apiKey.isBlank()) {
            _state.update { it.copy(test = TestState(false, "请先填写 API Key", false)) }
            return
        }
        _state.update { it.copy(test = TestState(true, "正在连接…", false)) }
        viewModelScope.launch {
            val msgs = listOf(
                ApiMessage(Role.SYSTEM, "只回复两个字：可用"),
                ApiMessage(Role.USER, "ping")
            )
            val base = modelBaseUrl(_state.value.models, s.baseUrl, s.defaultModel)
            var ok = false
            var msg = "连接失败"
            client.chat(s.apiKey, base, s.defaultModel, null, false, msgs, 16).collect { ev ->
                when (ev) {
                    is StreamEvent.Delta -> {
                        ok = true
                        msg = "连接成功，模型回复：" + ev.text.trim().take(30)
                    }
                    is StreamEvent.Failed -> {
                        ok = false
                        msg = ev.message
                    }
                    else -> Unit
                }
            }
            _state.update { it.copy(test = TestState(false, msg, ok)) }
        }
    }

    // ------------------------------------------------ conversations

    fun openConversation(id: String) {
        _state.update { it.copy(currentId = id) }
    }

    fun newConversation(personaId: String? = null) {
        val pid = personaId ?: _state.value.activePersona?.id
        val conv = Conversation(personaId = pid, model = _state.value.settings.defaultModel)
        val persona = _state.value.personas.firstOrNull { it.id == pid }
        val greeting = persona?.greeting.orEmpty()
        val seed = if (greeting.isBlank()) emptyList() else listOf(
            ChatMessage(role = Role.ASSISTANT, content = greeting)
        )
        val withGreeting = conv.copy(messages = seed)
        _state.update {
            it.copy(conversations = sortConvs(listOf(withGreeting) + it.conversations), currentId = withGreeting.id)
        }
        persist()
    }

    fun createGroup(title: String, memberIds: List<String>) {
        if (memberIds.isEmpty()) {
            postToast("至少选一个人设")
            return
        }
        val conv = Conversation(
            title = title.ifBlank { "群聊" },
            personaId = memberIds.first(),
            kind = Conversation.KIND_GROUP,
            members = memberIds,
            model = _state.value.settings.defaultModel
        )
        _state.update {
            it.copy(conversations = sortConvs(listOf(conv) + it.conversations), currentId = conv.id)
        }
        persist()
    }

    fun addGroupMember(convId: String, personaId: String) {
        mutate(convId) { if (it.members.contains(personaId)) it else it.copy(members = it.members + personaId) }
        persist()
    }

    fun removeGroupMember(convId: String, personaId: String) {
        mutate(convId) { it.copy(members = it.members.filterNot { x -> x == personaId }) }
        persist()
    }

    fun deleteConversation(id: String) {
        if (_state.value.busy && _state.value.currentId == id) stop()
        _state.update { st ->
            st.copy(
                conversations = st.conversations.filterNot { it.id == id },
                currentId = if (st.currentId == id) null else st.currentId
            )
        }
        persist()
    }

    fun clearConversation(id: String) {
        if (_state.value.busy) return
        mutate(id) { it.copy(messages = emptyList(), summarizedCount = 0, updatedAt = now()) }
        persist()
    }

    fun renameConversation(id: String, title: String) {
        mutate(id) { it.copy(title = title.ifBlank { "新的对话" }) }
        persist()
    }

    fun togglePin(id: String) {
        mutate(id) { it.copy(pinned = !it.pinned) }
        persist()
    }

    fun toggleMute(id: String) {
        mutate(id) { it.copy(muted = !it.muted) }
        persist()
    }

    fun setConversationModel(id: String, model: String) {
        mutate(id) { it.copy(model = model) }
        persist()
    }

    fun setConversationBackground(id: String, path: String?) {
        mutate(id) { it.copy(backgroundUri = path) }
        persist()
    }

    fun toggleProactive(id: String, on: Boolean) {
        mutate(id) {
            it.copy(proactive = on, nextProactiveAt = if (on) it.nextProactiveAt else 0L)
        }
        persist()
    }

    fun setProactiveMinutes(id: String, minutes: Int) {
        mutate(id) { it.copy(proactiveMinutes = minutes.coerceIn(1, 10080)) }
        persist()
    }

    fun deleteMessage(convId: String, msgId: String) {
        if (_state.value.busy) return
        mutate(convId) { c ->
            c.copy(messages = c.messages.filterNot { it.id == msgId }, updatedAt = now())
        }
        persist()
    }

    fun selectPersona(id: String) {
        _state.update { it.copy(activePersonaId = id) }
    }

    // ------------------------------------------------ personas

    fun savePersona(persona: Persona) {
        val list = _state.value.personas.toMutableList()
        val idx = list.indexOfFirst { it.id == persona.id }
        val stamped = persona.copy(updatedAt = now())
        if (idx >= 0) list[idx] = stamped else list.add(stamped)
        _state.update { it.copy(personas = list, activePersonaId = it.activePersonaId ?: stamped.id) }
        store.savePersonas(list)
    }

    fun deletePersona(id: String) {
        if (_state.value.personas.size <= 1) {
            postToast("至少保留一个人设")
            return
        }
        val list = _state.value.personas.filterNot { it.id == id }
        _state.update {
            it.copy(
                personas = list,
                activePersonaId = if (it.activePersonaId == id) list.first().id else it.activePersonaId
            )
        }
        store.savePersonas(list)
    }

    fun personaById(id: String): Persona? = _state.value.personas.firstOrNull { it.id == id }

    fun exportPersonaJson(p: Persona): String = p.toJson().toString(2)

    fun importPersonaFromJson(raw: String): Boolean {
        return runCatching {
            val o = JSONObject(raw.trim())
            val p = Persona.fromJson(o).copy(id = UUID.randomUUID().toString(), updatedAt = now())
            savePersona(p)
            true
        }.getOrDefault(false)
    }

    // ------------------------------------------------ sending

    fun send(text: String, imageUri: Uri? = null, quote: String? = null, editId: String? = null) {
        val input = text.trim()
        if (input.isEmpty() && imageUri == null) return
        if (_state.value.busy) return
        if (_state.value.settings.apiKey.isBlank()) {
            postToast("请先到「设置」填写 DeepSeek API Key")
            return
        }
        viewModelScope.launch {
            val b64 = if (imageUri != null) withContext(Dispatchers.IO) { encodeImage(imageUri) } else null
            val convId = ensureConversation()
            val msg = ChatMessage(
                role = Role.USER,
                content = input,
                imageUri = imageUri?.toString(),
                quote = quote?.trim()?.takeIf { it.isNotEmpty() }
            )
            if (b64 != null) imageB64[msg.id] = b64
            mutate(convId) { c ->
                val baseMsgs = if (editId != null) {
                    val idx = c.messages.indexOfFirst { it.id == editId }
                    if (idx >= 0) ArrayList(c.messages.subList(0, idx)) else c.messages
                } else c.messages
                val first = baseMsgs.none { it.role == Role.USER }
                c.copy(
                    messages = baseMsgs + msg,
                    updatedAt = now(),
                    title = if (first) titleFrom(if (input.isBlank()) "[图片]" else input) else c.title
                )
            }
            persist()
            launchAgent(convId)
        }
    }

    fun retry() {
        val conv = _state.value.current ?: return
        if (_state.value.busy) return
        var list = conv.messages
        list = list.dropLastWhile { it.role != Role.USER }
        val target = list
        mutate(conv.id) { it.copy(messages = target, updatedAt = now()) }
        persist()
        launchAgent(conv.id)
    }

    fun stop() {
        val g = toolGate
        if (g != null && !g.isCompleted) g.complete(false)
        client.cancel()
        job?.cancel()
        _state.update { it.copy(busy = false, pendingTool = null, typingName = null) }
        finalizeStreaming(_state.value.currentId)
    }

    fun confirmTool(allow: Boolean) {
        val g = toolGate ?: return
        if (!g.isCompleted) g.complete(allow)
    }

    private fun launchAgent(convId: String) {
        job?.cancel()
        job = viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            var completedNormally = false
            try {
                agentLoop(convId)
                completedNormally = true
            } catch (ce: CancellationException) {
                finalizeStreaming(convId)
                throw ce
            } catch (t: Throwable) {
                finalizeStreaming(convId)
                postToast("出错了：" + (t.message ?: "未知错误"))
            } finally {
                _state.update { it.copy(busy = false, typingName = null, pendingTool = null) }
                persist()
            }
            if (completedNormally) launchSummary(convId)
        }
    }

    private suspend fun agentLoop(convId: String) {
        val initial = convById(convId) ?: return
        val group = initial.isGroup
        val singlePersona = personaOf(initial)
        val memberPersonas: List<Persona> = if (group) {
            initial.members.mapNotNull { id -> _state.value.personas.firstOrNull { it.id == id } }
                .ifEmpty { listOf(singlePersona) }
        } else listOf(singlePersona)
        var speakerIdx = 0
        var round = 0
        val maxRounds = if (group) 2 + memberPersonas.size * 2 else MAX_ROUNDS

        while (round < maxRounds) {
            round++
            val conv = convById(convId) ?: return
            val persona = if (group) memberPersonas[speakerIdx % memberPersonas.size] else singlePersona
            val s = _state.value.settings
            tools.personaId = persona.id
            val deviceCtx = Prompts.deviceContext(prefs, tools)
            val systemSb = StringBuilder(Prompts.system(persona, prefs, deviceCtx))
            if (group) {
                val names = memberPersonas.joinToString("、") { it.name }
                systemSb.append("\n【群聊】你现在在微信群「").append(conv.title).append("」里，群成员：")
                    .append(names).append("。只以「").append(persona.name)
                    .append("」自己的身份和口吻发言，简短口语化；不要替别人说话，不要输出名字前缀。")
            }
            val api = buildApiMessages(conv, systemSb.toString(), group)
            val model = if (conv.model.isNotBlank()) conv.model else s.defaultModel
            val base = modelBaseUrl(_state.value.models, s.baseUrl, model)
            val temp = if (model.contains("reasoner")) null else s.temperature.toDouble()

            val draft = ChatMessage(
                role = Role.ASSISTANT,
                content = "",
                state = MessageState.STREAMING,
                speaker = if (group) persona.id else null
            )
            mutate(convId) { it.copy(messages = it.messages + draft, updatedAt = now()) }
            _state.update { it.copy(typingName = persona.name) }

            val sb = StringBuilder()
            val rb = StringBuilder()
            var failure: String? = null
            client.chat(s.apiKey, base, model, temp, s.streaming, api).collect { ev ->
                when (ev) {
                    is StreamEvent.Delta -> {
                        sb.append(ev.text)
                        val visible = ToolProtocol.split(sb.toString()).first
                        updateMessage(convId, draft.id) { it.copy(content = visible) }
                    }
                    is StreamEvent.Reasoning -> {
                        rb.append(ev.text)
                        updateMessage(convId, draft.id) { it.copy(reasoning = rb.toString()) }
                    }
                    is StreamEvent.Usage -> recordUsage(ev.promptTokens, ev.completionTokens)
                    is StreamEvent.Failed -> failure = ev.message
                    is StreamEvent.Completed -> Unit
                }
            }
            _state.update { it.copy(typingName = null) }

            val err = failure
            if (err != null) {
                val cancelled = err.contains("取消")
                updateMessage(convId, draft.id) {
                    it.copy(
                        state = if (cancelled) MessageState.DONE else MessageState.FAILED,
                        error = if (cancelled) null else err
                    )
                }
                if (!cancelled) postToast(err)
                return
            }

            val split = ToolProtocol.split(sb.toString())
            val finalText = split.first.trim()
            updateMessage(convId, draft.id) { it.copy(content = finalText, state = MessageState.DONE) }
            if (split.second == null) {
                deliverHumanBubbles(convId, draft.id, finalText, persona.name, draft.speaker)
            }
            persist()

            val toolPayload = split.second
            if (toolPayload == null) {
                if (group && speakerIdx < memberPersonas.size - 1) {
                    speakerIdx++
                    continue
                }
                return
            }
            val call = ToolProtocol.parse(toolPayload)
            if (call == null) {
                appendTool(convId, ToolCall("unknown", JSONObject()), ToolResult(false, "工具调用格式无法解析"))
                return
            }
            val result = executeToolWithConfirm(call, convId)
            appendTool(convId, call, result)
            persist()
        }
    }

    /** 把一条回复拆成 2-3 个气泡陆续发出，中间显示「对方正在输入…」，更像真人聊天 */
    private suspend fun deliverHumanBubbles(convId: String, draftId: String, full: String, speakerName: String, speakerId: String?) {
        val s = _state.value.settings
        if (!s.naturalChat || !s.splitReplies) return
        val chunks = ReplySplitter.split(full)
        if (chunks.size <= 1) return
        updateMessage(convId, draftId) { it.copy(content = chunks[0]) }
        for (i in 1 until chunks.size) {
            _state.update { it.copy(typingName = speakerName) }
            val pause = (320L + chunks[i].length * 28L).coerceIn(450L, 1600L)
            delay(pause)
            _state.update { it.copy(typingName = null) }
            val extra = ChatMessage(
                role = Role.ASSISTANT,
                content = chunks[i],
                state = MessageState.DONE,
                speaker = speakerId
            )
            mutate(convId) { it.copy(messages = it.messages + extra, updatedAt = now()) }
        }
    }

    private suspend fun executeToolWithConfirm(call: ToolCall, convId: String): ToolResult {
        val s = _state.value.settings
        if (call.name == "schedule_proactive") return scheduleProactive(convId, call)
        if (!s.deviceControl) return ToolResult(false, "设备控制已在设置中关闭，只能聊天")
        if (!s.allowRoot && (call.name == "shell" || call.name == "adb" || call.name == "screenshot")) {
            return ToolResult(false, "root 能力已在设置中关闭")
        }
        if (s.confirmTools && call.name in DANGEROUS_TOOLS) {
            val gate = CompletableDeferred<Boolean>()
            toolGate = gate
            _state.update { it.copy(pendingTool = PendingTool(call.name, call.args.toString())) }
            val allowed = withTimeoutOrNull(120_000L) { gate.await() }
            _state.update { it.copy(pendingTool = null) }
            toolGate = null
            if (allowed != true) return ToolResult(false, "用户拒绝或超时，未执行")
        }
        return withContext(Dispatchers.IO) { tools.execute(call.name, call.args) }
    }

    private fun scheduleProactive(convId: String, call: ToolCall): ToolResult {
        var minutes = call.args.optInt("minutes", 0)
        if (minutes <= 0) minutes = call.args.optInt("min", 0)
        if (minutes <= 0) return ToolResult(false, "minutes 需要是 1-10080 的整数")
        val m = minutes.coerceIn(1, 10080)
        val at = now() + m * 60_000L
        mutate(convId) { it.copy(proactive = true, nextProactiveAt = at) }
        persist()
        return ToolResult(true, "已约定 " + m + " 分钟后再主动发消息（" + TimeUtil.divider(at) + "）")
    }

    private fun appendTool(convId: String, call: ToolCall, result: ToolResult) {
        val msg = ChatMessage(
            role = Role.TOOL,
            content = result.output,
            toolName = call.name,
            toolOk = result.ok
        )
        mutate(convId) { it.copy(messages = it.messages + msg, updatedAt = now()) }
        val entry = ToolLogEntry(
            name = call.name,
            args = call.args.toString(),
            ok = result.ok,
            output = result.output
        )
        _state.update { it.copy(toolLog = (listOf(entry) + it.toolLog).take(200)) }
        store.saveToolLog(_state.value.toolLog)
    }

    private fun buildApiMessages(conv: Conversation, system: String, group: Boolean): List<ApiMessage> {
        val out = ArrayList<ApiMessage>()
        out.add(ApiMessage(Role.SYSTEM, system))
        conv.messages.takeLast(30).forEach { m ->
            when {
                m.role == Role.USER -> {
                    val images = imageB64[m.id]?.let { listOf(it) } ?: emptyList()
                    out.add(ApiMessage(Role.USER, m.content.ifBlank { "[图片]" }, images))
                }
                m.role == Role.ASSISTANT && m.content.isNotBlank() -> {
                    val prefix = if (group) "（" + _state.value.personaName(m.speaker) + "）：" else ""
                    out.add(ApiMessage(Role.ASSISTANT, prefix + m.content))
                }
                m.isTool ->
                    out.add(ApiMessage(Role.USER, "（工具 " + (m.toolName ?: "") + " 的执行结果）" + m.content))
            }
        }
        return out
    }

    private fun recordUsage(prompt: Int, completion: Int) {
        if (prompt <= 0 && completion <= 0) return
        prefs.totalPromptTokens = prefs.totalPromptTokens + prompt
        prefs.totalCompletionTokens = prefs.totalCompletionTokens + completion
        _state.update {
            it.copy(
                settings = it.settings.copy(
                    promptTokens = prefs.totalPromptTokens,
                    completionTokens = prefs.totalCompletionTokens
                )
            )
        }
    }

    private fun launchSummary(convId: String) {
        viewModelScope.launch {
            runCatching { summarizeIfNeeded(convId) }
        }
    }

    private suspend fun summarizeIfNeeded(convId: String) {
        val conv = convById(convId) ?: return
        val persona = personaOf(conv)
        val msgs = conv.messages.filter { it.role == Role.USER || it.role == Role.ASSISTANT }
        val upto = msgs.size - 8
        if (upto - conv.summarizedCount < 12) return
        val chunk = msgs.subList(conv.summarizedCount.coerceIn(0, msgs.size), upto.coerceAtMost(msgs.size))
        if (chunk.isEmpty()) return
        val s = _state.value.settings
        if (s.apiKey.isBlank()) return
        val text = chunk.joinToString("\n") {
            (if (it.role == Role.USER) "用户：" else "我：") + it.content.replace("\n", " ").take(240)
        }
        val model = if (conv.model.isNotBlank()) conv.model else s.defaultModel
        val base = modelBaseUrl(_state.value.models, s.baseUrl, model)
        val api = listOf(
            ApiMessage(Role.SYSTEM, "把下面的聊天压缩成 2-4 条关于用户的长期记忆，每条一行、以「- 」开头，只写值得长期记住的事实或偏好，不要寒暄和解释。"),
            ApiMessage(Role.USER, text.take(6000))
        )
        val useModel = if (model.contains("reasoner")) MODEL_CHAT else model
        val out = runCatching { client.complete(s.apiKey, base, useModel, api, 300) }.getOrNull()
        if (out.isNullOrBlank()) return
        val current = _state.value.personas.firstOrNull { it.id == persona.id } ?: return
        val lines = out.trim().lines().filter { it.isNotBlank() }.joinToString("\n")
        val memory = (current.memory + "\n" + lines).trim().takeLast(4000)
        if (memory != current.memory) savePersona(current.copy(memory = memory))
        mutate(convId) { it.copy(summarizedCount = upto) }
        persist()
    }

    private fun finalizeStreaming(convId: String?) {
        val id = convId ?: return
        val conv = convById(id) ?: return
        val fixed = conv.messages.map {
            if (it.state == MessageState.STREAMING) it.copy(state = MessageState.DONE) else it
        }
        mutate(id) { it.copy(messages = fixed) }
        persist()
    }

    // ------------------------------------------------ 转发 / 导出 / 备份

    fun forwardMessages(convId: String, msgIds: List<String>, targetPersonaId: String) {
        val conv = convById(convId) ?: return
        val picked = conv.messages.filter { msgIds.contains(it.id) }
        if (picked.isEmpty()) return
        val persona = _state.value.personas.firstOrNull { it.id == targetPersonaId }
        val newConv = Conversation(
            personaId = targetPersonaId,
            model = _state.value.settings.defaultModel,
            title = "转发 · " + (persona?.name ?: "对话"),
            messages = picked.map { it.copy(createdAt = now()) }
        )
        _state.update {
            it.copy(conversations = sortConvs(listOf(newConv) + it.conversations), currentId = newConv.id)
        }
        persist()
        postToast("已转发给 " + (persona?.name ?: "对话"))
    }

    fun exportMarkdown(convId: String): String {
        val conv = convById(convId) ?: return ""
        val sb = StringBuilder()
        sb.append("# ").append(conv.title).append("\n\n")
        conv.messages.forEach { m ->
            when {
                m.isTool -> sb.append("> 🔧 ").append(m.toolName).append(" → ")
                    .append(m.content.replace("\n", " ").take(200)).append("\n\n")
                m.role == Role.USER -> {
                    if (!m.quote.isNullOrBlank()) sb.append("> 引用：").append(m.quote.replace("\n", " ")).append("\n\n")
                    sb.append("**").append(_state.value.settings.nickname).append("**：\n")
                        .append(m.content).append("\n\n")
                }
                m.role == Role.ASSISTANT && m.content.isNotBlank() -> {
                    val who = if (conv.isGroup) _state.value.personaName(m.speaker)
                    else _state.value.personaName(conv.personaId).ifBlank { "AI" }
                    sb.append("**").append(who).append("**：\n").append(m.content).append("\n\n")
                }
            }
        }
        return sb.toString()
    }

    fun exportBackupTo(dest: File): Boolean = store.exportBackup(dest)

    fun importBackupFrom(file: File): Boolean {
        val ok = store.importBackup(file)
        if (ok) reload()
        return ok
    }

    fun reloadIfIdle() {
        if (!_state.value.busy) reload()
    }

    fun reload() {
        val convs = store.loadConversations()
        val personas = store.loadPersonas().ifEmpty { listOf(Persona.defaultPersona()) }
        store.savePersonas(personas)
        _state.update {
            it.copy(
                conversations = convs,
                personas = personas,
                settings = readSettings(),
                toolLog = store.loadToolLog(),
                moments = store.loadMoments(),
                currentId = it.currentId?.takeIf { id -> convs.any { c -> c.id == id } },
                activePersonaId = it.activePersonaId?.takeIf { id -> personas.any { p -> p.id == id } }
                    ?: personas.first().id
            )
        }
    }

    // ------------------------------------------------ 朋友圈

    fun generateMoments() {
        val s = _state.value.settings
        if (s.apiKey.isBlank()) {
            postToast("先到设置填 API Key")
            return
        }
        if (_state.value.momentsBusy) return
        _state.update { it.copy(momentsBusy = true) }
        viewModelScope.launch {
            val personas = _state.value.personas.take(6)
            val fresh = ArrayList<Moment>()
            val base = modelBaseUrl(_state.value.models, s.baseUrl, MODEL_CHAT)
            for (p in personas) {
                val sys = buildString {
                    append("你现在扮演「").append(p.name).append("」。")
                    if (p.prompt.isNotBlank()) append(p.prompt.take(400))
                    append("\n请写一条微信朋友圈动态：30-60 字，口语化、有生活气息，可以吐槽、感慨或分享小发现；不要 emoji 堆砌、不要解释、不要引号。")
                }
                val api = listOf(ApiMessage(Role.SYSTEM, sys), ApiMessage(Role.USER, "写一条动态"))
                val out = runCatching { client.complete(s.apiKey, base, MODEL_CHAT, api, 200) }.getOrNull()
                    ?.trim()?.trim('"')
                if (!out.isNullOrBlank()) fresh.add(Moment(personaId = p.id, text = out.take(240)))
                delay(120)
            }
            if (fresh.isNotEmpty()) {
                val merged = (fresh + _state.value.moments).take(80)
                _state.update { it.copy(moments = merged, momentsBusy = false) }
                store.saveMoments(merged)
            } else {
                _state.update { it.copy(momentsBusy = false) }
                postToast("生成失败：检查网络 / API Key")
            }
        }
    }

    fun toggleMomentLike(id: String) {
        val list = _state.value.moments.map { if (it.id == id) it.copy(liked = !it.liked) else it }
        _state.update { it.copy(moments = list) }
        store.saveMoments(list)
    }

    fun completeOnboarding() {
        saveSettings(_state.value.settings.copy(onboarded = true))
    }

    // ------------------------------------------------ proactive

    fun proactiveTick() {
        if (_state.value.busy) return
        if (!_state.value.settings.proactive) return
        viewModelScope.launch {
            runCatching { ProactiveRunner(ctx).tick() }
            mergeFromStore()
        }
    }

    /** 设置页「立即触发一次」：忽略空闲间隔立刻为符合条件的会话生成一条 */
    fun triggerProactiveNow() {
        if (_state.value.busy) {
            postToast("正在回复中，稍后再试")
            return
        }
        if (_state.value.settings.apiKey.isBlank()) {
            postToast("请先填写 API Key")
            return
        }
        if (!_state.value.settings.proactive) {
            postToast("请先打开「允许 AI 主动发消息」")
            return
        }
        viewModelScope.launch {
            postToast("正在触发主动消息…")
            val n = runCatching { ProactiveRunner(ctx).tick(force = true) }.getOrDefault(0)
            mergeFromStore()
            postToast(
                if (n > 0) "已触发 " + n + " 条主动消息"
                else "没有可触发的会话：请在聊天页 ··· 里打开该会话的主动消息"
            )
        }
    }

    /** 把磁盘上更新的会话（例如后台主动消息）合并进内存，不覆盖本地更新的修改 */
    private suspend fun mergeFromStore() {
        if (_state.value.busy) return
        val fresh = withContext(Dispatchers.IO) { store.loadConversations() }
        _state.update { st ->
            val merged = st.conversations.map { c ->
                val f = fresh.firstOrNull { it.id == c.id }
                if (f != null && (f.updatedAt > c.updatedAt ||
                        (f.updatedAt == c.updatedAt && f.messages.size > c.messages.size))) f else c
            }
            val known = merged.map { it.id }.toSet()
            val extra = fresh.filter { it.id !in known }
            if (merged == st.conversations && extra.isEmpty()) st
            else st.copy(conversations = sortConvs(merged + extra))
        }
    }

    fun clearToolLog() {
        _state.update { it.copy(toolLog = emptyList()) }
        store.saveToolLog(emptyList())
    }

    fun clearAll() {
        if (_state.value.busy) return
        _state.update { it.copy(conversations = emptyList(), currentId = null) }
        store.saveConversations(emptyList())
    }

    // ------------------------------------------------ helpers

    fun postToast(message: String) {
        _state.update { it.copy(toast = message) }
    }

    fun consumeToast() {
        _state.update { it.copy(toast = null) }
    }

    fun hasRoot(): Boolean = tools.hasRoot()

    fun accessibilityOn(): Boolean = AgentAccessibility.running()

    fun hasNotificationPermission(): Boolean = Notifier.allowed(ctx)

    private fun now(): Long = System.currentTimeMillis()

    private fun sortConvs(list: List<Conversation>) =
        list.sortedWith(compareByDescending<Conversation> { it.pinned }.thenByDescending { it.updatedAt })

    private fun convById(id: String): Conversation? =
        _state.value.conversations.firstOrNull { it.id == id }

    private fun personaOf(conv: Conversation): Persona {
        val list = _state.value.personas
        val pid = conv.personaId ?: conv.members.firstOrNull()
        return list.firstOrNull { it.id == pid } ?: list.firstOrNull() ?: Persona.defaultPersona()
    }

    private fun ensureConversation(): String {
        val cur = _state.value.current
        if (cur != null) return cur.id
        val persona = _state.value.activePersona
        val conv = Conversation(personaId = persona?.id, model = _state.value.settings.defaultModel)
        _state.update {
            it.copy(conversations = sortConvs(listOf(conv) + it.conversations), currentId = conv.id)
        }
        return conv.id
    }

    private fun mutate(id: String, transform: (Conversation) -> Conversation) {
        _state.update { st ->
            st.copy(conversations = sortConvs(st.conversations.map { if (it.id == id) transform(it) else it }))
        }
    }

    private fun updateMessage(convId: String, msgId: String, transform: (ChatMessage) -> ChatMessage) {
        _state.update { st ->
            st.copy(
                conversations = st.conversations.map { c ->
                    if (c.id != convId) c
                    else c.copy(messages = c.messages.map { m -> if (m.id == msgId) transform(m) else m })
                }
            )
        }
    }

    private fun titleFrom(text: String): String {
        val clean = text.replace("\n", " ").trim()
        return if (clean.length <= 14) clean else clean.substring(0, 14) + "…"
    }

    private fun persist() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(300)
            val snapshot = _state.value.conversations
            // 防止覆盖后台主动消息刚写进磁盘的新消息
            val disk = runCatching { store.loadConversations() }.getOrDefault(emptyList())
            val merged = snapshot.map { c ->
                val d = disk.firstOrNull { it.id == c.id }
                if (d != null && (d.updatedAt > c.updatedAt ||
                        (d.updatedAt == c.updatedAt && d.messages.size > c.messages.size))) d else c
            }
            store.saveConversations(merged)
            if (merged != snapshot) {
                _state.update { st ->
                    if (st.busy) st else st.copy(conversations = sortConvs(merged))
                }
            }
        }
    }

    private fun encodeImage(uri: Uri): String? {
        return try {
            val bounds = BitmapFactory.Options()
            bounds.inJustDecodeBounds = true
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var scale = 1
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxSide / scale > 1024) scale *= 2
            val opts = BitmapFactory.Options()
            opts.inSampleSize = scale
            val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null
            val bos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, bos)
            bmp.recycle()
            "data:image/jpeg;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
        } catch (t: Throwable) {
            null
        }
    }

    companion object {
        private const val MAX_ROUNDS = 4
        val DANGEROUS_TOOLS = setOf(
            "shell", "adb", "screenshot", "tap_point", "open_url", "input_text",
            "key_event", "scroll", "tap_text", "open_app"
        )
    }
}
