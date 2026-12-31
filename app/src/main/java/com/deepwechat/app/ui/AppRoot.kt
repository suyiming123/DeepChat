package com.deepwechat.app.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.deepwechat.app.ChatViewModel
import com.deepwechat.app.UiState
import com.deepwechat.app.data.Persona
import com.deepwechat.app.data.TimeUtil
import com.deepwechat.app.ui.theme.DeepWeChatTheme
import com.deepwechat.app.ui.theme.LocalWeChatColors
import com.deepwechat.app.ui.theme.WeChatGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface Screen {
    data object Home : Screen
    data object Chat : Screen
    data object Settings : Screen
    data object Personas : Screen
    data class PersonaEdit(val id: String?) : Screen
    data object Tools : Screen
    data object Customize : Screen
    data object Privileged : Screen
}

@Composable
fun AppRoot(vm: ChatViewModel) {
    val state by vm.state.collectAsState()
    val dark = when (state.settings.darkMode) {
        1 -> true
        2 -> false
        else -> isSystemInDarkTheme()
    }
    DeepWeChatTheme(dark) {
        RootContent(vm, state, dark)
    }
}

@Composable
private fun RootContent(vm: ChatViewModel, state: UiState, dark: Boolean) {
    val c = LocalWeChatColors.current
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val nav = remember { mutableStateListOf<Screen>(Screen.Home) }
    var tab by rememberSaveable { mutableStateOf(0) }
    var refreshTick by remember { mutableStateOf(0) }
    val snackbar = remember { SnackbarHostState() }

    SideEffect {
        val window = activity?.window ?: return@SideEffect
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }

    BackHandler(enabled = nav.size > 1) {
        nav.removeAt(nav.lastIndex)
    }

    LaunchedEffect(state.toast) {
        val msg = state.toast
        if (msg != null) {
            snackbar.showSnackbar(msg)
            vm.consumeToast()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(45_000)
            vm.proactiveTick()
        }
    }

    LaunchedEffect(Unit) {
        val launchIntent = activity?.intent
        val id = launchIntent?.getStringExtra("conversation_id")
        if (launchIntent != null && id != null) {
            vm.openConversation(id)
            nav.add(Screen.Chat)
            launchIntent.removeExtra("conversation_id")
        }
    }

    val rootOk = remember(refreshTick) { vm.hasRoot() }
    val accOk = remember(refreshTick) { vm.accessibilityOn() }
    val notifAccess = remember(refreshTick) { com.deepwechat.app.data.NotifListener.running() }

    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) vm.reloadIfIdle()
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    val backupTo: (Uri) -> Unit = { uri ->
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = File(ctx.cacheDir, "deepwechat-backup.zip")
                    if (!vm.exportBackupTo(tmp)) return@runCatching false
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        tmp.inputStream().use { it.copyTo(out) }
                    }
                    true
                }.getOrDefault(false)
            }
            vm.postToast(if (ok) "备份已保存" else "备份失败")
        }
    }
    val restoreFrom: (Uri) -> Unit = { uri ->
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = File(ctx.cacheDir, "deepwechat-restore.zip")
                    ctx.contentResolver.openInputStream(uri)?.use { input ->
                        tmp.outputStream().use { input.copyTo(it) }
                    }
                    vm.importBackupFrom(tmp)
                }.getOrDefault(false)
            }
            vm.postToast(if (ok) "已恢复备份" else "恢复失败：文件格式不对")
        }
    }

    Box(Modifier.fillMaxSize().background(c.pageBg)) {
        if (!state.settings.onboarded) {
            OnboardingScreen(
                hasKey = state.settings.apiKey.isNotBlank(),
                onOpenSettings = {
                    vm.completeOnboarding()
                    nav.add(Screen.Settings)
                },
                onDone = { vm.completeOnboarding() }
            )
        } else {
            when (val top = nav.last()) {

                Screen.Home -> HomeScaffold(
                    state = state,
                    tab = tab,
                    onTab = { tab = it },
                    onOpenConversation = { id -> vm.openConversation(id); nav.add(Screen.Chat) },
                    onNewChat = { vm.newConversation(); nav.add(Screen.Chat) },
                    onNewGroup = { title, ids -> vm.createGroup(title, ids); nav.add(Screen.Chat) },
                    onNewChatWith = { pid -> vm.selectPersona(pid); vm.newConversation(pid); nav.add(Screen.Chat) },
                    onPersonas = { nav.add(Screen.Personas) },
                    onSettings = { nav.add(Screen.Settings) },
                    onTools = { nav.add(Screen.Tools) },
                    onCustomize = { nav.add(Screen.Customize) },
                    onDeleteConversation = { vm.deleteConversation(it) },
                    onTogglePin = { vm.togglePin(it) },
                    onToggleMute = { vm.toggleMute(it) },
                    onRefreshMoments = { vm.generateMoments() },
                    onLikeMoment = { vm.toggleMomentLike(it) }
                )

                Screen.Chat -> ChatScreen(
                    state = state,
                    onBack = { nav.removeAt(nav.lastIndex) },
                    onSend = { text, uri, quote, editId -> vm.send(text, uri, quote, editId) },
                    onStop = { vm.stop() },
                    onConfirmTool = { vm.confirmTool(it) },
                    onRetry = { vm.retry() },
                    onClear = { state.currentId?.let { vm.clearConversation(it) } },
                    onDelete = {
                        state.currentId?.let { vm.deleteConversation(it) }
                        nav.removeAt(nav.lastIndex)
                    },
                    onRename = { title -> state.currentId?.let { vm.renameConversation(it, title) } },
                    onSetModel = { model -> state.currentId?.let { vm.setConversationModel(it, model) } },
                    onManagePersona = { nav.add(Screen.Personas) },
                    onOpenPersonaProfile = {
                        if (!state.current?.isGroup.orTrue()) {
                            state.activePersona?.id?.let { nav.add(Screen.PersonaEdit(it)) }
                        }
                    },
                    onToggleProactive = { on -> state.currentId?.let { vm.toggleProactive(it, on) } },
                    onSetBackground = { path -> state.currentId?.let { vm.setConversationBackground(it, path) } },
                    onDeleteMessage = { id -> state.currentId?.let { vm.deleteMessage(it, id) } },
                    onForwardMessages = { ids, pid -> state.currentId?.let { vm.forwardMessages(it, ids, pid) } },
                    onAddGroupMember = { pid -> state.currentId?.let { vm.addGroupMember(it, pid) } },
                    onRemoveGroupMember = { pid -> state.currentId?.let { vm.removeGroupMember(it, pid) } }
                )

                Screen.Settings -> SettingsScreen(
                    settings = state.settings,
                    test = state.test,
                    rootOk = rootOk,
                    accOk = accOk,
                    onChange = { vm.saveSettings(it) },
                    onBack = { nav.removeAt(nav.lastIndex) },
                    onTest = { vm.testConnection() },
                    onOpenTools = { nav.add(Screen.Tools) },
                    onClearAll = { vm.clearAll() },
                    onAddModel = { n, b -> vm.addModel(n, b) },
                    onRemoveModel = { vm.removeModel(it) },
                    onSetDefaultModel = { vm.setDefaultModel(it) },
                    onBackupTo = backupTo,
                    onRestoreFrom = restoreFrom,
                    onTriggerProactive = { vm.triggerProactiveNow() }
                )

                Screen.Personas -> PersonaListScreen(
                    personas = state.personas,
                    activeId = state.activePersonaId,
                    onBack = { nav.removeAt(nav.lastIndex) },
                    onEdit = { p -> nav.add(Screen.PersonaEdit(p?.id)) },
                    onSelect = { id -> vm.selectPersona(id); vm.postToast("已切换当前人设") },
                    onDelete = { vm.deletePersona(it.id) }
                )

                is Screen.PersonaEdit -> {
                    val persona = top.id?.let { vm.personaById(it) }
                    val fresh = remember(top.id) {
                        Persona(name = "", tagline = "", prompt = "", greeting = "")
                    }
                    PersonaEditScreen(
                        initial = persona ?: fresh,
                        isNew = persona == null,
                        onBack = { nav.removeAt(nav.lastIndex) },
                        onSave = {
                            vm.savePersona(it)
                            nav.removeAt(nav.lastIndex)
                        },
                        onExport = { json -> sharePlainText(ctx, "人设", json) },
                        onImport = { raw ->
                            if (vm.importPersonaFromJson(raw)) {
                                vm.postToast("已导入人设")
                                nav.removeAt(nav.lastIndex)
                            } else {
                                vm.postToast("JSON 格式不对")
                            }
                        }
                    )
                }

                Screen.Customize -> CustomizeScreen(
                    settings = state.settings,
                    onBack = { nav.removeAt(nav.lastIndex) },
                    onChange = { vm.saveSettings(it) }
                )

                Screen.Privileged -> PrivilegedScreen(
                    onBack = { nav.removeAt(nav.lastIndex) }
                )

                Screen.Tools -> ToolsScreen(
                    rootOk = rootOk,
                    accOk = accOk,
                    notifyOk = vm.hasNotificationPermission(),
                    notifAccess = notifAccess,
                    log = state.toolLog,
                    onBack = { nav.removeAt(nav.lastIndex) },
                    onOpenAccessibility = {
                        runCatching {
                            ctx.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    onOpenNotification = {
                        runCatching {
                            ctx.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:" + ctx.packageName)
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    onOpenWireless = { nav.add(Screen.Privileged) },
                    onRefresh = { refreshTick++ },
                    onClearLog = { vm.clearToolLog() }
                )
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
        )
    }
}

private fun Boolean?.orTrue(): Boolean = this ?: true

@Composable
private fun HomeScaffold(
    state: UiState,
    tab: Int,
    onTab: (Int) -> Unit,
    onOpenConversation: (String) -> Unit,
    onNewChat: () -> Unit,
    onNewGroup: (String, List<String>) -> Unit,
    onNewChatWith: (String) -> Unit,
    onPersonas: () -> Unit,
    onSettings: () -> Unit,
    onTools: () -> Unit,
    onCustomize: () -> Unit,
    onDeleteConversation: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onRefreshMoments: () -> Unit,
    onLikeMoment: (String) -> Unit
) {
    val c = LocalWeChatColors.current
    Column(Modifier.fillMaxSize().background(c.pageBg)) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                1 -> ContactsTab(state, onNewChatWith, onPersonas)
                2 -> MomentsTab(state, onRefreshMoments, onLikeMoment)
                3 -> MeTab(state, onPersonas, onTools, onSettings, onCustomize)
                else -> ChatListScreen(
                    state = state,
                    onOpen = onOpenConversation,
                    onNew = onNewChat,
                    onNewGroup = onNewGroup,
                    onPersonas = onPersonas,
                    onSettings = onSettings,
                    onDelete = onDeleteConversation,
                    onTogglePin = onTogglePin,
                    onToggleMute = onToggleMute
                )
            }
        }
        BottomTabBar(
            selected = tab,
            onSelect = onTab,
            items = listOf(
                "微信" to TabChatIcon,
                "通讯录" to TabContactsIcon,
                "发现" to TabDiscoverIcon,
                "我" to TabMeIcon
            )
        )
    }
}

@Composable
private fun ContactsTab(
    state: UiState,
    onNewChatWith: (String) -> Unit,
    onPersonas: () -> Unit
) {
    val c = LocalWeChatColors.current
    Column(Modifier.fillMaxSize().background(c.pageBg)) {
        WeChatTopBar(
            title = "通讯录",
            trailing = { IconAction(Icons.Filled.Add, "人设管理") { onPersonas() } }
        )
        LazyColumn(Modifier.fillMaxSize().background(c.cellBg)) {
            item { EmptyHintSmall("人设就是你的“联系人”，点一个开始新对话") }
            items(state.personas) { p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.cellBg)
                        .clickable { onNewChatWith(p.id) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(p.name, p.colorIndex, 44.dp, p.avatarUri)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(text = p.name, color = c.textPrimary, fontSize = 15.5.sp)
                        Text(
                            text = p.tagline.ifBlank { p.prompt.take(24) }.ifBlank { "未设置简介" },
                            color = c.textSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                    if (p.proactive) StatusPill("主动", true)
                }
                CellDivider(startPadding = 72.dp)
            }
            item { Box(Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun EmptyHintSmall(text: String) {
    val c = LocalWeChatColors.current
    Box(Modifier.fillMaxWidth().padding(16.dp)) {
        Text(text = text, color = c.textSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun MomentsTab(
    state: UiState,
    onRefresh: () -> Unit,
    onLike: (String) -> Unit
) {
    val c = LocalWeChatColors.current
    Column(Modifier.fillMaxSize().background(c.pageBg)) {
        WeChatCenterTopBar(
            title = "朋友圈",
            background = c.cellBg,
            trailing = {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { if (!state.momentsBusy) onRefresh() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (state.momentsBusy) "生成中…" else "刷新动态",
                        color = WeChatGreen,
                        fontSize = 13.sp
                    )
                }
            }
        )
        if (state.moments.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (state.momentsBusy) "正在让人设发动态…" else "还没有动态",
                        color = c.textSecondary,
                        fontSize = 14.sp
                    )
                    if (!state.momentsBusy) {
                        Box(
                            Modifier
                                .padding(top = 14.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(WeChatGreen)
                                .clickable { onRefresh() }
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Text("让 AI 发一条", color = androidx.compose.ui.graphics.Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().background(c.cellBg)) {
                items(state.moments) { m ->
                    val p = state.personas.firstOrNull { it.id == m.personaId }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Avatar(p?.name ?: "?", p?.colorIndex ?: 0, 44.dp, p?.avatarUri)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = p?.name ?: "AI",
                                    color = c.textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = TimeUtil.listTime(m.createdAt),
                                    color = c.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = m.text,
                                color = c.textPrimary,
                                fontSize = 14.5.sp,
                                lineHeight = 21.sp,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            Row(
                                Modifier.padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (m.liked) "♥ 已赞" else "♡ 赞",
                                    color = if (m.liked) WeChatGreen else c.textSecondary,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onLike(m.id) }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    CellDivider(startPadding = 72.dp)
                }
                item { Box(Modifier.size(16.dp)) }
            }
        }
    }
}

@Composable
private fun MeTab(
    state: UiState,
    onPersonas: () -> Unit,
    onTools: () -> Unit,
    onSettings: () -> Unit,
    onCustomize: () -> Unit
) {
    val c = LocalWeChatColors.current
    Column(Modifier.fillMaxSize().background(c.pageBg)) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Box(Modifier.fillMaxWidth().background(c.barBg).padding(vertical = 26.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(
                            name = state.settings.nickname,
                            colorIndex = 2,
                            size = 62.dp,
                            imagePath = state.settings.userAvatar.ifBlank { null }
                        )
                        Column(Modifier.padding(start = 16.dp)) {
                            Text(
                                text = state.settings.nickname,
                                color = c.textPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "当前人设：" + (state.activePersona?.name ?: "未选择"),
                                color = c.textSecondary,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
            item { Box(Modifier.size(10.dp)) }
            item {
                SettingRow(
                    title = "个性化",
                    subtitle = "聊天背景、我的头像、昵称、气泡颜色、字号",
                    onClick = onCustomize
                )
            }
            item { CellDivider() }
            item {
                SettingRow(
                    title = "人设管理",
                    subtitle = state.personas.size.toString() + " 个人设 · 可导入导出",
                    onClick = onPersonas
                )
            }
            item { CellDivider() }
            item {
                SettingRow(
                    title = "设备与工具",
                    subtitle = "Shizuku / 无障碍 / 调用日志",
                    onClick = onTools
                )
            }
            item { CellDivider() }
            item {
                SettingRow(title = "设置", subtitle = "API Key、模型、主题、备份", onClick = onSettings)
            }
            item { CellDivider() }
            item {
                SettingRow(
                    title = "Token 用量",
                    subtitle = "累计输入 " + state.settings.promptTokens + " · 输出 " + state.settings.completionTokens,
                    showArrow = false
                )
            }
            item { Box(Modifier.size(10.dp)) }
            item {
                Row(
                    Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = c.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "DeepChat 1.0.0 · 仿微信 DeepSeek 客户端",
                        color = c.textSecondary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        }
    }
}
