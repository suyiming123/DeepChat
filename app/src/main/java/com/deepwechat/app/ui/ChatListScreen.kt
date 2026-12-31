package com.deepwechat.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepwechat.app.UiState
import com.deepwechat.app.data.Conversation
import com.deepwechat.app.data.Persona
import com.deepwechat.app.data.Role
import com.deepwechat.app.data.TimeUtil
import com.deepwechat.app.ui.theme.LocalWeChatColors
import com.deepwechat.app.ui.theme.WeChatGreen

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatListScreen(
    state: UiState,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
    onNewGroup: (String, List<String>) -> Unit,
    onPersonas: () -> Unit,
    onSettings: () -> Unit,
    onDelete: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleMute: (String) -> Unit
) {
    val c = LocalWeChatColors.current
    var menuOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Conversation?>(null) }
    var actionConv by remember { mutableStateOf<Conversation?>(null) }
    var groupOpen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.cellBg)) {
        WeChatCenterTopBar(
            title = "微信",
            background = c.cellBg,
            trailing = {
                IconAction(Icons.Filled.Search, "搜索") { searchOpen = !searchOpen }
                Box {
                    CirclePlus { menuOpen = true }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("发起新对话") },
                            onClick = { menuOpen = false; onNew() }
                        )
                        DropdownMenuItem(
                            text = { Text("发起群聊") },
                            onClick = { menuOpen = false; groupOpen = true }
                        )
                        DropdownMenuItem(
                            text = { Text("人设管理") },
                            onClick = { menuOpen = false; onPersonas() }
                        )
                        DropdownMenuItem(
                            text = { Text("设置") },
                            onClick = { menuOpen = false; onSettings() }
                        )
                    }
                }
            }
        )

        if (searchOpen) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(c.barBg)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                WeChatTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "搜索会话或聊天内容",
                    fill = c.cellBg,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        val q = query.trim()
        val filtered = if (q.isEmpty()) state.conversations else state.conversations.filter { conv ->
            conv.title.contains(q, true) ||
                (state.personas.firstOrNull { it.id == conv.personaId }?.name?.contains(q, true) == true) ||
                conv.messages.any { !it.isTool && it.content.contains(q, true) }
        }

        LazyColumn(Modifier.fillMaxSize().background(c.cellBg)) {
            if (filtered.isEmpty()) {
                item {
                    EmptyHint(if (q.isEmpty()) "还没有对话，点右上角 + 开始" else "没有匹配的会话或消息")
                }
            }
            itemsIndexed(filtered) { index, conv ->
                ConversationRow(
                    conv = conv,
                    personas = state.personas,
                    query = q,
                    onClick = { onOpen(conv.id) },
                    onLongClick = { actionConv = conv }
                )
                if (index != filtered.lastIndex) CellDivider(startPadding = 76.dp)
            }
            item { Box(Modifier.size(12.dp)) }
        }
    }

    val target = pendingDelete
    if (target != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除会话") },
            text = { Text("确定删除「" + target.title + "」？删除后不可恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(target.id)
                    pendingDelete = null
                }) { Text("删除", color = WeChatGreen) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } },
            containerColor = c.cellBg
        )
    }

    val acted = actionConv
    if (acted != null) {
        AlertDialog(
            onDismissRequest = { actionConv = null },
            title = { Text(acted.title.ifBlank { "会话操作" }, fontSize = 16.sp) },
            containerColor = c.cellBg,
            text = {
                Column {
                    RowAction(if (acted.pinned) "取消置顶" else "置顶该会话") {
                        onTogglePin(acted.id)
                        actionConv = null
                    }
                    RowAction(if (acted.muted) "取消免打扰" else "消息免打扰") {
                        onToggleMute(acted.id)
                        actionConv = null
                    }
                    RowAction("删除会话", danger = true) {
                        actionConv = null
                        pendingDelete = acted
                    }
                }
            },
            confirmButton = { TextButton(onClick = { actionConv = null }) { Text("关闭", color = WeChatGreen) } }
        )
    }

    if (groupOpen) {
        GroupCreateDialog(
            personas = state.personas,
            onDismiss = { groupOpen = false },
            onCreate = { title, ids ->
                onNewGroup(title, ids)
                groupOpen = false
            }
        )
    }
}

@Composable
private fun RowAction(label: String, danger: Boolean = false, onClick: () -> Unit) {
    val c = LocalWeChatColors.current
    Text(
        text = label,
        color = if (danger) androidx.compose.ui.graphics.Color(0xFFFA5151) else c.textPrimary,
        fontSize = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 11.dp)
    )
}

@Composable
private fun GroupCreateDialog(
    personas: List<Persona>,
    onDismiss: () -> Unit,
    onCreate: (String, List<String>) -> Unit
) {
    val c = LocalWeChatColors.current
    var name by remember { mutableStateOf("") }
    val picked = remember { androidx.compose.runtime.mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("发起群聊") },
        containerColor = c.cellBg,
        text = {
            Column {
                WeChatTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "群名称（可选）",
                    fill = c.searchBg,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "选择成员（" + picked.size + "）",
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                )
                Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    personas.forEach { p ->
                        val on = picked.contains(p.id)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (on) picked.remove(p.id) else picked.add(p.id)
                                }
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, if (on) WeChatGreen else c.textSecondary, CircleShape)
                                    .background(if (on) WeChatGreen else androidx.compose.ui.graphics.Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                if (on) Text("✓", color = androidx.compose.ui.graphics.Color.White, fontSize = 11.sp)
                            }
                            Avatar(p.name, p.colorIndex, 32.dp, p.avatarUri)
                            Text(
                                text = p.name,
                                color = c.textPrimary,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name, picked.toList()) }) {
                Text("创建", color = WeChatGreen)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 微信右上角的圆圈加号 */
@Composable
private fun CirclePlus(onClick: () -> Unit) {
    val c = LocalWeChatColors.current
    Box(
        modifier = Modifier.size(40.dp).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(23.dp)
                .clip(CircleShape)
                .border(1.6.dp, c.textPrimary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "新建",
                tint = c.textPrimary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conv: Conversation,
    personas: List<Persona>,
    query: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val c = LocalWeChatColors.current
    val persona = personas.firstOrNull { it.id == conv.personaId }
    val groupFirst = if (conv.isGroup) personas.firstOrNull { it.id == conv.members.firstOrNull() } else null
    val name = if (conv.isGroup) conv.title else (persona?.name ?: conv.title)
    val avatarName = if (conv.isGroup) (groupFirst?.name ?: conv.title) else name
    val avatarColor = if (conv.isGroup) (groupFirst?.colorIndex ?: 1) else (persona?.colorIndex ?: 0)
    val avatarImage = if (conv.isGroup) groupFirst?.avatarUri else persona?.avatarUri
    val last = conv.messages.lastOrNull { it.role != Role.SYSTEM }
    val hitMsg = if (query.isNotEmpty()) conv.messages.lastOrNull { !it.isTool && it.content.contains(query, true) } else null
    val preview = when {
        hitMsg != null -> hitMsg.content.replace("\n", " ")
        last != null && last.isTool -> if (last.toolOk) "已执行 " + (last.toolName ?: "工具") else "工具执行失败"
        else -> conv.preview()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (conv.pinned) c.searchBg else c.cellBg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(
            name = avatarName,
            colorIndex = avatarColor,
            size = 48.dp,
            imagePath = avatarImage
        )
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    color = c.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (conv.muted) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsOff,
                        contentDescription = "免打扰",
                        tint = c.textSecondary,
                        modifier = Modifier.size(13.dp).padding(end = 1.dp)
                    )
                }
                Text(
                    text = TimeUtil.listTime(conv.updatedAt),
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
            Text(
                text = preview,
                color = c.textSecondary,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
