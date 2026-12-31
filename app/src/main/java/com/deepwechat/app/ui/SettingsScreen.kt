package com.deepwechat.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepwechat.app.TestState
import com.deepwechat.app.UiSettings
import com.deepwechat.app.data.MODEL_CHAT
import com.deepwechat.app.data.MODEL_REASONER
import com.deepwechat.app.data.parseModelProfiles
import com.deepwechat.app.ui.theme.LocalWeChatColors
import com.deepwechat.app.ui.theme.WeChatGreen

@Composable
fun SettingsScreen(
    settings: UiSettings,
    test: TestState,
    rootOk: Boolean,
    accOk: Boolean,
    onChange: (UiSettings) -> Unit,
    onBack: () -> Unit,
    onTest: () -> Unit,
    onOpenTools: () -> Unit,
    onClearAll: () -> Unit,
    onAddModel: (String, String) -> Unit,
    onRemoveModel: (String) -> Unit,
    onSetDefaultModel: (String) -> Unit,
    onBackupTo: (Uri) -> Unit,
    onRestoreFrom: (Uri) -> Unit,
    onTriggerProactive: () -> Unit
) {
    val c = LocalWeChatColors.current
    var showKey by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var newModelName by remember { mutableStateOf("") }
    var newModelBase by remember { mutableStateOf("") }
    val models = parseModelProfiles(settings.modelProfiles)
    val createBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) onBackupTo(uri)
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onRestoreFrom(uri)
    }

    Column(Modifier.fillMaxSize().background(c.pageBg)) {
        WeChatTopBar(title = "设置", onBack = onBack)
        LazyColumn(Modifier.weight(1f).navigationBarsPadding()) {

            item { SectionLabel("接口") }

            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(c.cellBg)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text("API Key", color = c.textPrimary, fontSize = 15.5.sp)
                    WeChatTextField(
                        value = settings.apiKey,
                        onValueChange = { onChange(settings.copy(apiKey = it)) },
                        placeholder = "sk-...",
                        mask = !showKey,
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        trailing = {
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clickable { showKey = !showKey },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "显示/隐藏",
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                    Text(
                        text = "在 platform.deepseek.com 创建，使用 Android Keystore AES-GCM 加密保存。",
                        color = c.textSecondary,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            item { CellDivider() }

            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Text("Base URL", color = c.textPrimary, fontSize = 15.5.sp)
                    WeChatTextField(
                        value = settings.baseUrl,
                        onValueChange = { onChange(settings.copy(baseUrl = it)) },
                        placeholder = "https://api.deepseek.com",
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    Text(
                        text = "官方填 https://api.deepseek.com；中转站填它给的完整地址（含 /v1 也可以）。",
                        color = c.textSecondary,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            item { CellDivider() }

            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Text("模型（点一下设为默认）", color = c.textPrimary, fontSize = 15.5.sp)
                    models.forEach { m ->
                        val active = m.name == settings.defaultModel
                        val builtin = m.name == MODEL_CHAT || m.name == MODEL_REASONER
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetDefaultModel(m.name) }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = m.name,
                                    color = if (active) WeChatGreen else c.textPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal
                                )
                                Text(
                                    text = if (m.baseUrl.isBlank()) "使用上面的 Base URL" else m.baseUrl,
                                    color = c.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                            if (active) {
                                Text("默认", color = WeChatGreen, fontSize = 11.5.sp)
                            }
                            if (!builtin) {
                                Text(
                                    text = "  删除",
                                    color = Color(0xFFFA5151),
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .clickable { onRemoveModel(m.name) }
                                        .padding(6.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "添加自定义模型（如支持图片的中转模型）",
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        WeChatTextField(
                            value = newModelName,
                            onValueChange = { newModelName = it },
                            placeholder = "模型名",
                            fill = c.searchBg,
                            modifier = Modifier.weight(1f)
                        )
                        Box(Modifier.size(8.dp))
                        WeChatTextField(
                            value = newModelBase,
                            onValueChange = { newModelBase = it },
                            placeholder = "Base URL（可留空）",
                            fill = c.searchBg,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                    Box(
                        Modifier
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(WeChatGreen.copy(alpha = 0.12f))
                            .clickable {
                                if (newModelName.isNotBlank()) {
                                    onAddModel(newModelName, newModelBase)
                                    newModelName = ""
                                    newModelBase = ""
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text("添加模型", color = WeChatGreen, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            item { CellDivider() }

            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("温度", color = c.textPrimary, fontSize = 15.5.sp, modifier = Modifier.weight(1f))
                        Text(
                            text = String.format("%.1f", settings.temperature),
                            color = c.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                    Slider(
                        value = settings.temperature,
                        onValueChange = { onChange(settings.copy(temperature = it)) },
                        valueRange = 0f..2f,
                        steps = 19
                    )
                }
            }

            item { CellDivider() }

            item {
                SettingRow(
                    title = "流式输出",
                    subtitle = "逐字显示，关掉则等整段返回",
                    showArrow = false,
                    trailing = {
                        Switch(
                            checked = settings.streaming,
                            onCheckedChange = { onChange(settings.copy(streaming = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = WeChatGreen)
                        )
                    }
                )
            }

            item { SectionLabel("人设与提示词") }

            item {
                SettingRow(
                    title = "自然聊天（去 AI 味）",
                    subtitle = "口语短句、不列清单不写套话，像真人发微信",
                    showArrow = false,
                    trailing = {
                        Switch(
                            checked = settings.naturalChat,
                            onCheckedChange = { onChange(settings.copy(naturalChat = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = WeChatGreen)
                        )
                    }
                )
            }

            item { CellDivider() }

            item {
                SettingRow(
                    title = "拟人分条发送",
                    subtitle = "长一点的回复拆成 2-3 条气泡，间隔显示“正在输入”",
                    showArrow = false,
                    trailing = {
                        Switch(
                            checked = settings.splitReplies,
                            onCheckedChange = { onChange(settings.copy(splitReplies = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = WeChatGreen)
                        )
                    }
                )
            }

            item { CellDivider() }

            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Text("附加要求（追加到所有人设后）", color = c.textPrimary, fontSize = 15.5.sp)
                    WeChatTextField(
                        value = settings.extraPrompt,
                        onValueChange = { onChange(settings.copy(extraPrompt = it)) },
                        placeholder = "例如：回答用中文，尽量短",
                        singleLine = false,
                        maxLines = 4,
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            }

            item { CellDivider() }

            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Text("我的昵称", color = c.textPrimary, fontSize = 15.5.sp)
                    WeChatTextField(
                        value = settings.nickname,
                        onValueChange = { onChange(settings.copy(nickname = it)) },
                        placeholder = "我",
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            }

            item { SectionLabel("设备能力") }

            item {
                SettingRow(
                    title = "允许 AI 操作手机",
                    subtitle = if (settings.deviceControl) "模型可调用工具控制设备" else "只聊天，不调用任何工具",
                    showArrow = false,
                    trailing = {
                        Switch(
                            checked = settings.deviceControl,
                            onCheckedChange = { onChange(settings.copy(deviceControl = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = WeChatGreen)
                        )
                    }
                )
            }

            item { CellDivider() }

            item {
                SettingRow(
                    title = "允许 root 命令",
                    subtitle = if (rootOk) "已检测到 root" else "未检测到 root（su 不可用）",
                    value = if (rootOk) "可用" else "不可用",
                    showArrow = false
                )
            }

            item { CellDivider() }

            item {
                SettingRow(
                    title = "允许使用 root 工具",
                    subtitle = "shell / 截图 / 坐标点击",
                    showArrow = false,
                    trailing = {
                        Switch(
                            checked = settings.allowRoot,
                            onCheckedChange = { onChange(settings.copy(allowRoot = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = WeChatGreen)
                        )
                    }
                )
            }

            item { CellDivider() }

            item {
                SettingRow(
                    title = "危险操作先问我",
                    subtitle = "shell / 点击 / 输入 等工具执行前弹窗确认",
                    showArrow = false,
                    trailing = {
                        Switch(
                            checked = settings.confirmTools,
                            onCheckedChange = { onChange(settings.copy(confirmTools = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = WeChatGreen)
                        )
                    }
                )
            }

            item { CellDivider() }

            item {
                SettingRow(
                    title = "无障碍服务",
                    subtitle = if (accOk) "已开启，可读屏与点击" else "未开启，读屏/点击不可用",
                    value = if (accOk) "已开启" else "去开启",
                    onClick = onOpenTools
                )
            }

            item { SectionLabel("主动消息") }

            item {
                SettingRow(
                    title = "允许 AI 主动发消息",
                    subtitle = "空闲时按间隔主动开口，并推送通知",
                    showArrow = false,
                    trailing = {
                        Switch(
                            checked = settings.proactive,
                            onCheckedChange = { onChange(settings.copy(proactive = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = WeChatGreen)
                        )
                    }
                )
            }

            item { CellDivider() }

            item {
                SettingRow(
                    title = "立即触发一次主动消息",
                    subtitle = "忽略空闲间隔，马上让符合条件的会话发一条（测试用）",
                    onClick = onTriggerProactive
                )
            }

            item { CellDivider() }

            item {
                SettingRow(
                    title = "设备与工具日志",
                    subtitle = "查看权限状态与每次工具调用",
                    onClick = onOpenTools
                )
            }

            item { SectionLabel("外观") }

            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Text("主题", color = c.textPrimary, fontSize = 15.5.sp)
                    Segmented(
                        options = listOf("跟随系统", "深色", "浅色"),
                        selected = settings.darkMode.coerceIn(0, 2),
                        onSelect = { onChange(settings.copy(darkMode = it)) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            }

            item { SectionLabel("连接") }

            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(WeChatGreen)
                            .clickable {
                                if (!test.running) onTest()
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (test.running) "测试中…" else "测试连接",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (test.message.isNotBlank()) {
                        Text(
                            text = test.message,
                            color = if (test.ok) WeChatGreen else Color(0xFFFA5151),
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }

            item { SectionLabel("数据") }

            item {
                SettingRow(
                    title = "导出备份",
                    subtitle = "会话、人设、朋友圈、图片打包为 zip",
                    onClick = { createBackup.launch("deepwechat-backup.zip") }
                )
            }
            item { CellDivider() }
            item {
                SettingRow(
                    title = "从备份恢复",
                    subtitle = "选择之前导出的 zip，覆盖当前数据",
                    onClick = { openBackup.launch(arrayOf("application/zip", "*/*")) }
                )
            }
            item { CellDivider() }
            item {
                SettingRow(
                    title = "清空所有会话",
                    subtitle = "本地聊天记录全部删除",
                    showArrow = false,
                    onClick = { confirmClear = true }
                )
            }

            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Text(
                        text = "DeepChat 1.0.0\n仿微信界面的 DeepSeek 客户端：本地会话、人设、群聊、朋友圈、主动消息、设备工具。\n累计 Token：输入 " + settings.promptTokens + " · 输出 " + settings.completionTokens,
                        color = c.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            item { Box(Modifier.size(20.dp)) }
        }
    }

    if (confirmClear) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空所有会话？") },
            text = { Text("所有聊天记录会被删除，人设和设置保留。") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    onClearAll()
                    confirmClear = false
                }) { Text("清空", color = Color(0xFFFA5151)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmClear = false }) { Text("取消") }
            },
            containerColor = c.cellBg
        )
    }
}
