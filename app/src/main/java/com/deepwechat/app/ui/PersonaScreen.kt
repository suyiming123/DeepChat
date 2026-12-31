package com.deepwechat.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepwechat.app.data.ImageStore
import com.deepwechat.app.data.Persona
import com.deepwechat.app.ui.theme.LocalWeChatColors
import com.deepwechat.app.ui.theme.WeChatGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PersonaListScreen(
    personas: List<Persona>,
    activeId: String?,
    onBack: () -> Unit,
    onEdit: (Persona?) -> Unit,
    onSelect: (String) -> Unit,
    onDelete: (Persona) -> Unit
) {
    val c = LocalWeChatColors.current
    var pendingDelete by remember { mutableStateOf<Persona?>(null) }

    Column(Modifier.fillMaxSize().background(c.pageBg)) {
        WeChatTopBar(
            title = "人设",
            subtitle = "选一个作为新对话的自己",
            onBack = onBack,
            trailing = { IconAction(Icons.Filled.Add, "新建人设") { onEdit(null) } }
        )
        LazyColumn(Modifier.weight(1f).navigationBarsPadding()) {
            items(personas) { p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.cellBg)
                        .clickable { onSelect(p.id) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(p.name, p.colorIndex, 44.dp, p.avatarUri)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = p.name,
                                color = c.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (p.id == activeId) {
                                Text(
                                    text = "  当前",
                                    color = WeChatGreen,
                                    fontSize = 11.5.sp
                                )
                            }
                            if (p.proactive) {
                                Text(
                                    text = "  · 主动",
                                    color = c.textSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        Text(
                            text = p.tagline.ifBlank { p.prompt.take(28) }.ifBlank { "还没有描述" },
                            color = c.textSecondary,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(top = 3.dp)
                        )
                    }
                    Text(
                        text = "编辑",
                        color = WeChatGreen,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onEdit(p) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                    Text(
                        text = "删除",
                        color = Color(0xFFFA5151),
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { pendingDelete = p }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
                CellDivider(startPadding = 72.dp)
            }
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.cellBg)
                        .clickable { onEdit(null) }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "+ 新建人设", color = WeChatGreen, fontSize = 15.sp)
                }
            }
        }
    }

    val target = pendingDelete
    if (target != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除人设") },
            text = { Text("确定删除「" + target.name + "」？") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(target)
                    pendingDelete = null
                }) { Text("删除", color = Color(0xFFFA5151)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
            containerColor = c.cellBg
        )
    }
}

@Composable
fun PersonaEditScreen(
    initial: Persona,
    isNew: Boolean,
    onBack: () -> Unit,
    onSave: (Persona) -> Unit,
    onExport: (String) -> Unit = {},
    onImport: (String) -> Unit = {}
) {
    val c = LocalWeChatColors.current
    var name by remember { mutableStateOf(initial.name) }
    var tagline by remember { mutableStateOf(initial.tagline) }
    var prompt by remember { mutableStateOf(initial.prompt) }
    var greeting by remember { mutableStateOf(initial.greeting) }
    var memory by remember { mutableStateOf(initial.memory) }
    var proactive by remember { mutableStateOf(initial.proactive) }
    var minutes by remember { mutableStateOf(initial.proactiveMinutes) }
    var colorIndex by remember { mutableStateOf(initial.colorIndex) }
    var avatarPath by remember { mutableStateOf(initial.avatarUri) }
    var importOpen by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    val pickCtx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { ImageStore.save(pickCtx, uri, "persona", 800) }
                if (saved != null) {
                    ImageStore.delete(avatarPath)
                    avatarPath = saved
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(c.pageBg)) {
        WeChatTopBar(
            title = if (isNew) "新建人设" else "编辑人设",
            onBack = onBack,
            trailing = {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            onSave(
                                initial.copy(
                                    name = name.ifBlank { "助手" },
                                    tagline = tagline,
                                    prompt = prompt,
                                    greeting = greeting,
                                    memory = memory,
                                    proactive = proactive,
                                    proactiveMinutes = minutes.coerceIn(1, 10080),
                                    colorIndex = colorIndex,
                                    avatarUri = avatarPath
                                )
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(text = "保存", color = WeChatGreen, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
        )
        LazyColumn(Modifier.weight(1f).navigationBarsPadding()) {
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(name.ifBlank { "?" }, colorIndex, 62.dp, avatarPath)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Row {
                                PersonaButton("换头像") { pickAvatar.launch("image/*") }
                                if (!avatarPath.isNullOrBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    PersonaButton("恢复字母头像", c.textSecondary) {
                                        ImageStore.delete(avatarPath)
                                        avatarPath = null
                                    }
                                }
                            }
                            Text(
                                text = if (avatarPath.isNullOrBlank()) "没选图时用名字首字 + 底色" else "已使用自定义头像",
                                color = c.textSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                    Text(
                        text = "头像底色（没有图片时生效）",
                        color = c.textPrimary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                    Row(Modifier.padding(top = 8.dp)) {
                        AvatarPalette.forEachIndexed { index, color ->
                            Box(
                                Modifier
                                    .padding(end = 8.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .then(
                                        if (index == colorIndex) Modifier.border(2.dp, c.textPrimary, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { colorIndex = index }
                            )
                        }
                    }
                }
            }
            item { CellDivider() }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Text("名字", color = c.textPrimary, fontSize = 14.sp)
                    WeChatTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = "例如 小深",
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    Text("一句话简介", color = c.textPrimary, fontSize = 14.sp, modifier = Modifier.padding(top = 14.dp))
                    WeChatTextField(
                        value = tagline,
                        onValueChange = { tagline = it },
                        placeholder = "例如 住在手机里的朋友",
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            }
            item { CellDivider() }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Text("人设描述（system prompt）", color = c.textPrimary, fontSize = 14.sp)
                    WeChatTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = "性格、说话方式、身份、禁忌…",
                        singleLine = false,
                        maxLines = 10,
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            }
            item { CellDivider() }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Text("开场白", color = c.textPrimary, fontSize = 14.sp)
                    WeChatTextField(
                        value = greeting,
                        onValueChange = { greeting = it },
                        placeholder = "新建对话时自动发出的第一条消息",
                        singleLine = false,
                        maxLines = 3,
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    Text(
                        "长期记忆（AI 用 remember 工具写入的内容也会存在这里）",
                        color = c.textPrimary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                    WeChatTextField(
                        value = memory,
                        onValueChange = { memory = it },
                        placeholder = "例如：用户叫小王，程序员，喜欢简洁",
                        singleLine = false,
                        maxLines = 8,
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            }
            item { SectionLabel("主动消息") }
            item {
                SettingRow(
                    title = "这个人设可以主动找我",
                    showArrow = false,
                    trailing = {
                        Switch(
                            checked = proactive,
                            onCheckedChange = { proactive = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = WeChatGreen
                            )
                        )
                    }
                )
            }
            item { CellDivider() }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Text(
                        text = "沉默多久后主动开口：" + if (minutes >= 1440) (minutes / 1440).toString() + " 天" else if (minutes >= 60) (minutes / 60).toString() + " 小时" else minutes.toString() + " 分钟",
                        color = c.textPrimary,
                        fontSize = 14.sp
                    )
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        StepButton("-") { minutes = (minutes - 30).coerceAtLeast(5) }
                        Text(
                            text = minutes.toString() + " 分钟",
                            color = c.textSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        StepButton("+") { minutes = (minutes + 30).coerceAtMost(10080) }
                    }
                    Text(
                        text = "后台每 15 分钟检查一次；App 打开时每 45 秒检查一次。",
                        color = c.textSecondary,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Text("记忆条目（点 ✕ 删除）", color = c.textPrimary, fontSize = 14.sp)
                    val lines = memory.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    if (lines.isEmpty()) {
                        Text(
                            text = "还没有记忆。聊多了会自动总结进这里，也可以在上面手动写。",
                            color = c.textSecondary,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    } else {
                        lines.forEachIndexed { idx, line ->
                            Row(
                                Modifier.fillMaxWidth().padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = line,
                                    color = c.textPrimary,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "✕",
                                    color = c.textSecondary,
                                    fontSize = 13.sp,
                                    modifier = Modifier
                                        .padding(start = 8.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            val remaining = lines.toMutableList()
                                            remaining.removeAt(idx)
                                            memory = remaining.joinToString("\n")
                                        }
                                        .padding(6.dp)
                                )
                            }
                        }
                    }
                    Row(Modifier.padding(top = 12.dp)) {
                        PersonaButton("导出人设 JSON") {
                            val draft = initial.copy(
                                name = name.ifBlank { "助手" },
                                tagline = tagline,
                                prompt = prompt,
                                greeting = greeting,
                                memory = memory,
                                proactive = proactive,
                                proactiveMinutes = minutes.coerceIn(1, 10080),
                                colorIndex = colorIndex,
                                avatarUri = avatarPath
                            )
                            onExport(draft.toJson().toString(2))
                        }
                        Spacer(Modifier.width(8.dp))
                        PersonaButton("导入人设", c.textSecondary) { importOpen = true }
                    }
                }
            }
            item { Box(Modifier.size(24.dp)) }
        }
    }

    if (importOpen) {
        AlertDialog(
            onDismissRequest = { importOpen = false },
            title = { Text("导入人设") },
            text = {
                Column {
                    Text("粘贴之前导出的 JSON", color = c.textSecondary, fontSize = 12.sp)
                    WeChatTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        placeholder = "{...}",
                        singleLine = false,
                        maxLines = 8,
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onImport(importText)
                    importOpen = false
                }) { Text("导入", color = WeChatGreen) }
            },
            dismissButton = { TextButton(onClick = { importOpen = false }) { Text("取消") } },
            containerColor = c.cellBg
        )
    }
}

@Composable
private fun PersonaButton(
    label: String,
    color: Color = WeChatGreen,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.12f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(text = label, color = color, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    val c = LocalWeChatColors.current
    Box(
        Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(c.searchBg)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = c.textPrimary, fontSize = 18.sp)
    }
}
