package com.deepwechat.app.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepwechat.app.PendingTool
import com.deepwechat.app.UiState
import com.deepwechat.app.data.ChatMessage
import com.deepwechat.app.data.ImageStore
import com.deepwechat.app.data.MessageState
import com.deepwechat.app.data.Persona
import com.deepwechat.app.data.Role
import com.deepwechat.app.data.Speaker
import com.deepwechat.app.data.TimeUtil
import com.deepwechat.app.ui.theme.LocalWeChatColors
import com.deepwechat.app.ui.theme.WarnRed
import com.deepwechat.app.ui.theme.WeChatGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val FIVE_MINUTES = 5 * 60 * 1000L

private val EMOJIS = listOf(
    "😀", "😂", "😊", "😍", "😭", "😡", "😱", "🤔",
    "😅", "🙃", "😴", "🤗", "😎", "🥳", "😇", "🤝",
    "👍", "👌", "🙏", "💪", "❤️", "🔥", "✨", "🎉",
    "🌟", "☕", "🍜", "🐶", "🐱", "🌙", "☀️", "🤣"
)

fun sharePlainText(ctx: android.content.Context, title: String, text: String) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        ctx.startActivity(Intent.createChooser(send, "分享").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun ChatScreen(
    state: UiState,
    onBack: () -> Unit,
    onSend: (String, Uri?, String?, String?) -> Unit,
    onStop: () -> Unit,
    onConfirmTool: (Boolean) -> Unit,
    onRetry: () -> Unit,
    onClear: () -> Unit,
    onDelete: () -> Unit,
    onRename: (String) -> Unit,
    onSetModel: (String) -> Unit,
    onManagePersona: () -> Unit,
    onOpenPersonaProfile: () -> Unit,
    onToggleProactive: (Boolean) -> Unit,
    onSetBackground: (String?) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onForwardMessages: (List<String>, String) -> Unit,
    onAddGroupMember: (String) -> Unit,
    onRemoveGroupMember: (String) -> Unit
) {
    val conv = state.current ?: return
    val c = LocalWeChatColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val speaker = remember { Speaker(ctx) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }

    val persona = state.activePersona
    val settings = state.settings
    val bubble = BubbleStyles[settings.bubbleStyle.coerceIn(0, BubbleStyles.lastIndex)]
    val fontSize = MessageFontSizes[settings.fontScale.coerceIn(0, 2)].sp
    val bgImage = conv.backgroundUri ?: settings.chatBackground.ifBlank { null }
    val listState = rememberLazyListState()

    var menuOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var bgOpen by remember { mutableStateOf(false) }
    var modelOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var groupOpen by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf(conv.title) }

    var inputText by rememberSaveable { mutableStateOf("") }
    var inputImage by remember { mutableStateOf<Uri?>(null) }
    var quoteText by remember { mutableStateOf<String?>(null) }
    var editId by remember { mutableStateOf<String?>(null) }
    var actionMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardOpen by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }
    var selectionMode by remember { mutableStateOf(false) }

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { ImageStore.save(ctx, uri, "chatbg", 1600) }
                if (saved != null) {
                    ImageStore.delete(conv.backgroundUri)
                    onSetBackground(saved)
                } else {
                    Toast.makeText(ctx, "图片读取失败", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val lastMsg = conv.messages.lastOrNull()
    LaunchedEffect(conv.messages.size, lastMsg?.content?.length, lastMsg?.reasoning?.length) {
        if (conv.messages.isNotEmpty()) {
            runCatching { listState.scrollToItem(conv.messages.lastIndex) }
        }
    }

    val title = if (conv.isGroup) conv.title else (persona?.name ?: conv.title)
    val typingSubtitle = when {
        state.typingName == null -> null
        conv.isGroup -> state.typingName + " 正在输入…"
        else -> "对方正在输入…"
    }

    Box(Modifier.fillMaxSize()) {
        ChatBackground(imagePath = bgImage, preset = settings.backgroundPreset, dim = settings.backgroundDim)

        Column(Modifier.fillMaxSize()) {
            WeChatCenterTopBar(
                title = title,
                subtitle = typingSubtitle ?: if (selectionMode) "已选择 " + selected.size + " 条" else null,
                onBack = {
                    if (selectionMode) { selectionMode = false; selected.clear() } else onBack()
                },
                onTitleClick = if (selectionMode) null else (if (conv.isGroup) ({ groupOpen = true }) else onOpenPersonaProfile),
                trailing = {
                    if (selectionMode) {
                        Text(
                            text = "转发",
                            color = WeChatGreen,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    if (selected.isNotEmpty()) forwardOpen = true
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    } else {
                        Box {
                            IconAction(Icons.Filled.MoreHoriz, "更多") { menuOpen = true }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("选择模型（" + (if (conv.model.isBlank()) settings.defaultModel else conv.model) + "）") },
                                    onClick = { menuOpen = false; modelOpen = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("查找聊天记录") },
                                    onClick = { menuOpen = false; searchQuery = ""; searchOpen = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("导出为 Markdown") },
                                    onClick = {
                                        menuOpen = false
                                        sharePlainText(ctx, conv.title, shareExport(state, conv.id, ctx))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("聊天背景") },
                                    onClick = { menuOpen = false; bgOpen = true }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (conv.proactive) "关闭主动消息" else "开启主动消息") },
                                    onClick = { menuOpen = false; onToggleProactive(!conv.proactive) }
                                )
                                if (conv.nextProactiveAt > System.currentTimeMillis()) {
                                    DropdownMenuItem(
                                        text = { Text("下次主动消息：" + TimeUtil.divider(conv.nextProactiveAt)) },
                                        onClick = { menuOpen = false }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(if (conv.isGroup) "群成员" else "管理人设") },
                                    onClick = {
                                        menuOpen = false
                                        if (conv.isGroup) groupOpen = true else onManagePersona()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("重命名会话") },
                                    onClick = { menuOpen = false; renameText = conv.title; renameOpen = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("清空聊天记录") },
                                    onClick = { menuOpen = false; onClear() }
                                )
                                DropdownMenuItem(
                                    text = { Text("删除会话") },
                                    onClick = { menuOpen = false; onDelete() }
                                )
                            }
                        }
                    }
                }
            )

            if (conv.messages.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Avatar(
                            name = if (conv.isGroup) conv.title else (persona?.name ?: "D"),
                            colorIndex = if (conv.isGroup) 1 else (persona?.colorIndex ?: 0),
                            size = 64.dp,
                            imagePath = if (conv.isGroup) null else persona?.avatarUri
                        )
                        Text(
                            text = if (conv.isGroup) "群聊 · " + conv.members.size + " 位成员"
                            else (persona?.tagline?.ifBlank { "开始聊天吧" } ?: "开始聊天吧"),
                            color = c.textSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 10.dp)
                ) {
                    itemsIndexed(conv.messages) { index, msg ->
                        val prev = conv.messages.getOrNull(index - 1)
                        if (prev == null || msg.createdAt - prev.createdAt > FIVE_MINUTES) {
                            Box(
                                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = TimeUtil.divider(msg.createdAt),
                                    color = c.textSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        val speakerPersona: Persona? = when {
                            conv.isGroup && msg.speaker != null ->
                                state.personas.firstOrNull { it.id == msg.speaker }
                            conv.isGroup -> null
                            else -> persona
                        }
                        MessageRow(
                            msg = msg,
                            persona = speakerPersona,
                            group = conv.isGroup,
                            nickname = settings.nickname,
                            userAvatar = settings.userAvatar.ifBlank { null },
                            bubble = bubble,
                            fontSize = fontSize,
                            selectionMode = selectionMode,
                            selected = selected.contains(msg.id),
                            onToggleSelect = {
                                if (selected.contains(msg.id)) selected.remove(msg.id) else selected.add(msg.id)
                            },
                            onLongPress = {
                                if (selectionMode) {
                                    if (selected.contains(msg.id)) selected.remove(msg.id) else selected.add(msg.id)
                                } else {
                                    actionMsg = msg
                                }
                            },
                            onRetry = onRetry,
                            onOpenProfile = onOpenPersonaProfile
                        )
                    }
                }
            }

            ChatInputBar(
                text = inputText,
                onTextChange = { inputText = it },
                imageUri = inputImage,
                onImageChange = { inputImage = it },
                quote = quoteText,
                onClearQuote = { quoteText = null },
                editing = editId != null,
                onCancelEdit = { editId = null; inputText = "" },
                busy = state.busy,
                pendingTool = state.pendingTool,
                onConfirmTool = onConfirmTool,
                onSend = {
                    onSend(inputText, inputImage, quoteText, editId)
                    inputText = ""
                    inputImage = null
                    quoteText = null
                    editId = null
                },
                onStop = onStop
            )
        }
    }

    // ---------- 长按消息菜单 ----------
    val acted = actionMsg
    if (acted != null) {
        AlertDialog(
            onDismissRequest = { actionMsg = null },
            containerColor = c.cellBg,
            title = { Text("消息操作", fontSize = 16.sp) },
            text = {
                Column {
                    MsgAction("复制") {
                        val clipboard = ctx.getSystemService(android.content.ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("message", acted.content))
                        Toast.makeText(ctx, "已复制", Toast.LENGTH_SHORT).show()
                        actionMsg = null
                    }
                    if (acted.content.isNotBlank()) {
                        MsgAction("引用") {
                            quoteText = acted.content.take(100)
                            editId = null
                            actionMsg = null
                        }
                        MsgAction("朗读") {
                            speaker.speak(acted.content)
                            actionMsg = null
                        }
                    }
                    if (acted.isMine && acted.content.isNotBlank() && !state.busy) {
                        MsgAction("编辑重发") {
                            editId = acted.id
                            quoteText = null
                            inputText = acted.content
                            actionMsg = null
                        }
                    }
                    if (!acted.isTool) {
                        MsgAction("多选 / 转发") {
                            selectionMode = true
                            selected.clear()
                            selected.add(acted.id)
                            actionMsg = null
                        }
                    }
                    if (!acted.isTool) {
                        MsgAction("删除这条") {
                            onDeleteMessage(acted.id)
                            actionMsg = null
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionMsg = null }) { Text("关闭", color = WeChatGreen) }
            }
        )
    }

    // ---------- 重命名 ----------
    if (renameOpen) {
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text("重命名") },
            text = {
                WeChatTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    placeholder = "会话名称",
                    modifier = Modifier.fillMaxWidth(),
                    fill = c.searchBg
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRename(renameText)
                    renameOpen = false
                }) { Text("保存", color = WeChatGreen) }
            },
            dismissButton = { TextButton(onClick = { renameOpen = false }) { Text("取消") } },
            containerColor = c.cellBg
        )
    }

    // ---------- 聊天背景 ----------
    if (bgOpen) {
        AlertDialog(
            onDismissRequest = { bgOpen = false },
            title = { Text("聊天背景") },
            text = {
                Column {
                    Text(
                        text = if (conv.backgroundUri != null) "这个会话使用独立背景" else "这个会话跟随全局背景",
                        color = c.textSecondary,
                        fontSize = 12.5.sp
                    )
                    Text(
                        text = "选一张图只作用于当前会话；全局背景在「个性化」里改。",
                        color = c.textSecondary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    bgOpen = false
                    bgPicker.launch("image/*")
                }) { Text("选择图片", color = WeChatGreen) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onSetBackground(null)
                        bgOpen = false
                    }) { Text("跟随全局", color = c.textPrimary) }
                    TextButton(onClick = { bgOpen = false }) { Text("取消") }
                }
            },
            containerColor = c.cellBg
        )
    }

    // ---------- 模型选择 ----------
    if (modelOpen) {
        val current = if (conv.model.isBlank()) settings.defaultModel else conv.model
        AlertDialog(
            onDismissRequest = { modelOpen = false },
            title = { Text("选择模型") },
            text = {
                Column {
                    state.models.forEach { m ->
                        val active = m.name == current
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetModel(m.name)
                                    modelOpen = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = m.name,
                                color = if (active) WeChatGreen else c.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (active) Text("当前", color = WeChatGreen, fontSize = 11.5.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { modelOpen = false }) { Text("关闭", color = WeChatGreen) }
            },
            containerColor = c.cellBg
        )
    }

    // ---------- 查找聊天记录 ----------
    if (searchOpen) {
        val q = searchQuery.trim()
        val hits = if (q.isEmpty()) emptyList() else conv.messages.mapIndexedNotNull { i, m ->
            if (!m.isTool && m.content.contains(q, true)) i to m else null
        }
        AlertDialog(
            onDismissRequest = { searchOpen = false },
            title = { Text("查找聊天记录") },
            text = {
                Column {
                    WeChatTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "输入关键词",
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (q.isNotEmpty()) {
                        Text(
                            text = "命中 " + hits.size + " 条",
                            color = c.textSecondary,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        Column(Modifier.heightIn(max = 300.dp).padding(top = 6.dp)) {
                            hits.take(50).forEach { (idx, m) ->
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            searchOpen = false
                                            scope.launch { runCatching { listState.scrollToItem(idx) } }
                                        }
                                        .padding(vertical = 7.dp)
                                ) {
                                    Text(
                                        text = if (m.isMine) "我" else (if (conv.isGroup) state.personaName(m.speaker) else title),
                                        color = c.textSecondary,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = m.content.replace("\n", " ").take(60),
                                        color = c.textPrimary,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { searchOpen = false }) { Text("关闭", color = WeChatGreen) } },
            containerColor = c.cellBg
        )
    }

    // ---------- 群成员 ----------
    if (groupOpen && conv.isGroup) {
        val inside = state.personas.filter { conv.members.contains(it.id) }
        val outside = state.personas.filter { !conv.members.contains(it.id) }
        AlertDialog(
            onDismissRequest = { groupOpen = false },
            title = { Text("群成员（" + conv.members.size + "）") },
            text = {
                Column(Modifier.heightIn(max = 340.dp)) {
                    inside.forEach { p ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(p.name, p.colorIndex, 34.dp, p.avatarUri)
                            Text(
                                text = p.name,
                                color = c.textPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f).padding(start = 10.dp)
                            )
                            if (conv.members.size > 1) {
                                Text(
                                    text = "移出",
                                    color = WarnRed,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .clickable { onRemoveGroupMember(p.id) }
                                        .padding(6.dp)
                                )
                            }
                        }
                    }
                    if (outside.isNotEmpty()) {
                        Text(
                            text = "添加成员",
                            color = c.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                        )
                        outside.forEach { p ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onAddGroupMember(p.id) }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Avatar(p.name, p.colorIndex, 30.dp, p.avatarUri)
                                Text(
                                    text = p.name,
                                    color = c.textPrimary,
                                    fontSize = 13.5.sp,
                                    modifier = Modifier.weight(1f).padding(start = 10.dp)
                                )
                                Text("＋", color = WeChatGreen, fontSize = 18.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { groupOpen = false }) { Text("完成", color = WeChatGreen) } },
            containerColor = c.cellBg
        )
    }

    // ---------- 转发 ----------
    if (forwardOpen) {
        AlertDialog(
            onDismissRequest = { forwardOpen = false },
            title = { Text("转发给（已选 " + selected.size + " 条）") },
            text = {
                Column(Modifier.heightIn(max = 340.dp)) {
                    state.personas.forEach { p ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onForwardMessages(selected.toList(), p.id)
                                    forwardOpen = false
                                    selectionMode = false
                                    selected.clear()
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Avatar(p.name, p.colorIndex, 34.dp, p.avatarUri)
                            Text(
                                text = p.name,
                                color = c.textPrimary,
                                fontSize = 14.5.sp,
                                modifier = Modifier.padding(start = 10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { forwardOpen = false }) { Text("取消", color = c.textPrimary) } },
            containerColor = c.cellBg
        )
    }
}

private fun shareExport(state: UiState, convId: String, ctx: android.content.Context): String {
    val conv = state.conversations.firstOrNull { it.id == convId } ?: return ""
    val sb = StringBuilder()
    sb.append("# ").append(conv.title).append("\n\n")
    conv.messages.forEach { m ->
        when {
            m.isTool -> sb.append("> 🔧 ").append(m.toolName).append(" → ")
                .append(m.content.replace("\n", " ").take(200)).append("\n\n")
            m.role == Role.USER -> {
                if (!m.quote.isNullOrBlank()) sb.append("> 引用：").append(m.quote.replace("\n", " ")).append("\n\n")
                sb.append("**").append(state.settings.nickname).append("**：\n").append(m.content).append("\n\n")
            }
            m.role == Role.ASSISTANT && m.content.isNotBlank() -> {
                val who = if (conv.isGroup) state.personaName(m.speaker)
                else state.personaName(conv.personaId).ifBlank { "AI" }
                sb.append("**").append(who).append("**：\n").append(m.content).append("\n\n")
            }
        }
    }
    return sb.toString()
}

@Composable
private fun MsgAction(label: String, onClick: () -> Unit) {
    val c = LocalWeChatColors.current
    Text(
        text = label,
        color = c.textPrimary,
        fontSize = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(
    msg: ChatMessage,
    persona: Persona?,
    group: Boolean,
    nickname: String,
    userAvatar: String?,
    bubble: BubbleStyle,
    fontSize: TextUnit,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
    onRetry: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val c = LocalWeChatColors.current

    if (msg.isTool) {
        ToolChip(msg)
        return
    }

    val mine = msg.isMine
    val bubbleColor = if (mine) bubble.color else c.bubbleOther
    val textColor = if (mine) bubble.text else c.bubbleOtherText

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (selectionMode) {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, end = 6.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, if (selected) WeChatGreen else c.textSecondary, CircleShape)
                    .background(if (selected) WeChatGreen else Color.Transparent)
                    .clickable { onToggleSelect() },
                contentAlignment = Alignment.Center
            ) {
                if (selected) Text("✓", color = Color.White, fontSize = 11.sp)
            }
        }
        if (!mine) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = !selectionMode) { onOpenProfile() }
            ) {
                Avatar(
                    name = persona?.name ?: "D",
                    colorIndex = persona?.colorIndex ?: 0,
                    size = 40.dp,
                    imagePath = persona?.avatarUri
                )
            }
            Box(Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            if (group && !mine && persona != null) {
                Text(
                    text = persona.name,
                    color = c.textSecondary,
                    fontSize = 10.5.sp,
                    modifier = Modifier.padding(bottom = 2.dp, start = 2.dp)
                )
            }
            if (msg.reasoning.isNotBlank()) ReasoningBlock(msg.reasoning)
            Row(verticalAlignment = Alignment.Top) {
                if (!mine) BubbleTail(color = bubbleColor, pointingLeft = true)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(bubbleColor)
                        .combinedClickable(
                            onClick = { if (selectionMode) onToggleSelect() },
                            onLongClick = { onLongPress() }
                        )
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                Column {
                    if (!msg.quote.isNullOrBlank()) {
                        Row(
                            Modifier
                                .padding(bottom = 5.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0x14000000))
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Box(
                                Modifier
                                    .width(3.dp)
                                    .heightIn(min = 14.dp)
                                    .background(c.textSecondary)
                            )
                            Text(
                                text = msg.quote.replace("\n", " ").take(80),
                                color = textColor.copy(alpha = 0.7f),
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 6.dp)
                            )
                        }
                    }
                    if (msg.imageUri != null) {
                        LocalImage(
                            uri = msg.imageUri,
                            modifier = Modifier
                                .padding(bottom = if (msg.content.isBlank()) 0.dp else 6.dp)
                                .size(140.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                    when {
                        msg.waiting -> WaitDots(textColor)
                        msg.content.isNotBlank() -> MarkdownText(
                            text = msg.content,
                            color = textColor,
                            fontSize = fontSize
                        )
                    }
                }
                }
                if (mine) BubbleTail(color = bubbleColor, pointingLeft = false)
            }
            if (msg.state == MessageState.FAILED) {
                Column(Modifier.padding(top = 4.dp)) {
                    Text(text = msg.error ?: "发送失败", color = WarnRed, fontSize = 11.5.sp)
                    Text(
                        text = "重试",
                        color = WeChatGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable { onRetry() }
                    )
                }
            }
        }
        if (mine) {
            Box(Modifier.width(8.dp))
            Avatar(name = nickname, colorIndex = 2, size = 40.dp, imagePath = userAvatar)
        }
    }
}

/** 微信气泡小尾巴 */
@Composable
private fun BubbleTail(color: Color, pointingLeft: Boolean) {
    Canvas(
        modifier = Modifier
            .padding(top = 11.dp)
            .size(width = 6.dp, height = 10.dp)
    ) {
        val path = Path()
        if (pointingLeft) {
            path.moveTo(size.width, 0f)
            path.lineTo(0f, size.height / 2f)
            path.lineTo(size.width, size.height)
        } else {
            path.moveTo(0f, 0f)
            path.lineTo(size.width, size.height / 2f)
            path.lineTo(0f, size.height)
        }
        path.close()
        drawPath(path, color)
    }
}

@Composable
private fun ReasoningBlock(text: String) {
    val c = LocalWeChatColors.current
    var open by remember { mutableStateOf(false) }
    Column(Modifier.padding(bottom = 4.dp)) {
        Text(
            text = if (open) "▼ 思考过程" else "▶ 思考过程",
            color = c.textSecondary,
            fontSize = 11.5.sp,
            modifier = Modifier.clickable { open = !open }
        )
        if (open) {
            Text(
                text = text,
                color = c.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(c.cellBg.copy(alpha = 0.75f))
                    .padding(8.dp)
            )
        }
    }
}

@Composable
private fun ToolChip(msg: ChatMessage) {
    val c = LocalWeChatColors.current
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (msg.toolOk) Color(0x1407C160) else Color(0x14FA5151))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (msg.toolOk) "✓" else "✕",
                    color = if (msg.toolOk) WeChatGreen else WarnRed,
                    fontSize = 12.sp
                )
                Text(text = "  " + (msg.toolName ?: "工具"), color = c.textSecondary, fontSize = 12.sp)
            }
            if (!msg.toolOk && msg.content.isNotBlank()) {
                Text(
                    text = msg.content.take(120),
                    color = c.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatInputBar(
    text: String,
    onTextChange: (String) -> Unit,
    imageUri: Uri?,
    onImageChange: (Uri?) -> Unit,
    quote: String?,
    onClearQuote: () -> Unit,
    editing: Boolean,
    onCancelEdit: () -> Unit,
    busy: Boolean,
    pendingTool: PendingTool?,
    onConfirmTool: (Boolean) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val c = LocalWeChatColors.current
    val ctx = LocalContext.current
    var showEmoji by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) onImageChange(uri)
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(c.inputBarBg)
            .imePadding()
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = c.divider, thickness = 0.6.dp)

        pendingTool?.let { pt ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color(0x14FA5151))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("AI 想执行 " + pt.name, color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(pt.args.take(120), color = c.textSecondary, fontSize = 11.sp, maxLines = 2)
                }
                Text(
                    text = "拒绝",
                    color = c.textSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onConfirmTool(false) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
                Text(
                    text = "允许",
                    color = WeChatGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onConfirmTool(true) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        if (quote != null || editing) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(c.cellBg.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editing) "正在编辑消息" else "引用：" + (quote ?: "").replace("\n", " ").take(48),
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .size(24.dp)
                        .clickable { if (editing) onCancelEdit() else onClearQuote() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Close, "取消", tint = c.textSecondary, modifier = Modifier.size(14.dp))
                }
            }
        }

        imageUri?.let { picked ->
            Row(Modifier.padding(start = 10.dp, top = 8.dp, bottom = 2.dp)) {
                Box(Modifier.size(56.dp)) {
                    LocalImage(
                        uri = picked.toString(),
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(0x99000000))
                            .clickable { onImageChange(null) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Close, "移除图片", tint = Color.White, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            WeChatTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = "输入消息…",
                singleLine = false,
                maxLines = 4,
                fill = c.inputBg,
                textSize = 16,
                modifier = Modifier.weight(1f)
            )
            IconAction(Icons.Filled.EmojiEmotions, "表情") {
                showEmoji = !showEmoji
            }
            if (!busy && text.isBlank() && imageUri == null) {
                CirclePlusButton { picker.launch("image/*") }
            } else if (!busy) {
                SendButton(onClick = onSend)
            } else {
                StopButton(onStop)
            }
        }

        if (showEmoji) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(c.cellBg)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                EMOJIS.chunked(8).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { e ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onTextChange(text + e) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(e, fontSize = 21.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CirclePlusButton(onClick: () -> Unit) {
    val c = LocalWeChatColors.current
    Box(
        modifier = Modifier.size(40.dp).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .border(1.6.dp, c.textPrimary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "图片",
                tint = c.textPrimary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun SendButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(start = 4.dp, bottom = 1.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(WeChatGreen)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = "发送", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun StopButton(onStop: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(start = 4.dp, bottom = 1.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(WarnRed)
            .clickable { onStop() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Stop,
                contentDescription = "停止",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Box(Modifier.width(4.dp))
            Text(text = "停止", color = Color.White, fontSize = 13.sp)
        }
    }
}
