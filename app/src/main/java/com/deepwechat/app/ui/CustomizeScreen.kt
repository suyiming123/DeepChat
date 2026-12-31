package com.deepwechat.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepwechat.app.UiSettings
import com.deepwechat.app.data.ImageStore
import com.deepwechat.app.ui.theme.LocalWeChatColors
import com.deepwechat.app.ui.theme.WeChatGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CustomizeScreen(
    settings: UiSettings,
    onBack: () -> Unit,
    onChange: (UiSettings) -> Unit
) {
    val c = LocalWeChatColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf("") }

    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = "正在保存头像…"
                val saved = withContext(Dispatchers.IO) { ImageStore.save(ctx, uri, "avatar", 800) }
                busy = ""
                if (saved != null) {
                    ImageStore.delete(settings.userAvatar)
                    onChange(settings.copy(userAvatar = saved))
                }
            }
        }
    }
    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = "正在保存背景…"
                val saved = withContext(Dispatchers.IO) { ImageStore.save(ctx, uri, "chatbg", 1600) }
                busy = ""
                if (saved != null) {
                    ImageStore.delete(settings.chatBackground)
                    onChange(settings.copy(chatBackground = saved))
                }
            }
        }
    }

    val bubble = BubbleStyles[settings.bubbleStyle.coerceIn(0, BubbleStyles.lastIndex)]
    val fontSize = MessageFontSizes[settings.fontScale.coerceIn(0, 2)].sp

    Column(Modifier.fillMaxSize().background(c.pageBg)) {
        WeChatTopBar(title = "个性化", subtitle = "背景 · 头像 · 名字 · 气泡", onBack = onBack)
        LazyColumn(Modifier.weight(1f).navigationBarsPadding()) {

            item {
                Box(
                    Modifier
                        .padding(16.dp)
                        .fillMaxWidth()
                        .height(198.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(0.5.dp, c.divider, RoundedCornerShape(14.dp))
                ) {
                    ChatBackground(
                        imagePath = settings.chatBackground.ifBlank { null },
                        preset = settings.backgroundPreset,
                        dim = settings.backgroundDim
                    )
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Avatar("D", 0, 32.dp)
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(c.bubbleOther)
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "这样好看吗？",
                                    color = c.bubbleOtherText,
                                    fontSize = 14.sp
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(bubble.color)
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "就按这个来",
                                    color = bubble.text,
                                    fontSize = fontSize
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Avatar(
                                name = settings.nickname,
                                colorIndex = 2,
                                size = 32.dp,
                                imagePath = settings.userAvatar.ifBlank { null }
                            )
                        }
                    }
                }
            }

            if (busy.isNotBlank()) {
                item {
                    Text(
                        text = busy,
                        color = WeChatGreen,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
            }

            item { SectionLabel("我的头像") }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(
                            name = settings.nickname,
                            colorIndex = 2,
                            size = 64.dp,
                            imagePath = settings.userAvatar.ifBlank { null }
                        )
                        Column(Modifier.padding(start = 14.dp)) {
                            Row {
                                SmallButton("选择图片") { pickAvatar.launch("image/*") }
                                Spacer(Modifier.width(10.dp))
                                SmallButton(
                                    text = "恢复默认",
                                    color = c.textSecondary
                                ) {
                                    ImageStore.delete(settings.userAvatar)
                                    onChange(settings.copy(userAvatar = ""))
                                }
                            }
                            Text(
                                text = "图片会复制到应用私有目录，只在本地使用",
                                color = c.textSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                    Text(
                        text = "昵称",
                        color = c.textPrimary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 18.dp)
                    )
                    WeChatTextField(
                        value = settings.nickname,
                        onValueChange = { onChange(settings.copy(nickname = it)) },
                        placeholder = "我",
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            }

            item { SectionLabel("聊天背景") }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BackgroundPresets.forEachIndexed { index, item ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val active = settings.backgroundPreset == index &&
                                    settings.chatBackground.isBlank()
                                Box(
                                    Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .then(
                                            if (item.second.isEmpty()) Modifier.background(c.searchBg)
                                            else Modifier.background(Brush.verticalGradient(item.second))
                                        )
                                        .then(
                                            if (active) Modifier.border(2.dp, WeChatGreen, RoundedCornerShape(10.dp))
                                            else Modifier.border(0.5.dp, c.divider, RoundedCornerShape(10.dp))
                                        )
                                        .clickable {
                                            onChange(
                                                settings.copy(
                                                    backgroundPreset = index,
                                                    chatBackground = ""
                                                )
                                            )
                                        }
                                )
                                Text(
                                    text = item.first,
                                    color = if (active) WeChatGreen else c.textSecondary,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 5.dp)
                                )
                            }
                        }
                    }

                    Row(Modifier.padding(top = 16.dp)) {
                        SmallButton("选一张图") { pickBg.launch("image/*") }
                        if (settings.chatBackground.isNotBlank()) {
                            Spacer(Modifier.width(10.dp))
                            SmallButton(text = "清除图片", color = c.textSecondary) {
                                ImageStore.delete(settings.chatBackground)
                                onChange(settings.copy(chatBackground = ""))
                            }
                        }
                    }

                    if (settings.chatBackground.isNotBlank()) {
                        Text(
                            text = "已使用自定义图片（每个会话还可以单独换背景）",
                            color = WeChatGreen,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "压暗",
                            color = c.textPrimary,
                            fontSize = 14.sp,
                            modifier = Modifier.width(44.dp)
                        )
                        Slider(
                            value = settings.backgroundDim,
                            onValueChange = { onChange(settings.copy(backgroundDim = it)) },
                            valueRange = 0f..0.7f,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = (settings.backgroundDim * 100).toInt().toString() + "%",
                            color = c.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.width(42.dp)
                        )
                    }
                }
            }

            item { SectionLabel("我的气泡颜色") }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                        BubbleStyles.forEachIndexed { index, style ->
                            val active = settings.bubbleStyle == index
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(end = 14.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(style.color)
                                        .then(
                                            if (active) Modifier.border(2.dp, c.textPrimary, CircleShape)
                                            else Modifier
                                        )
                                        .clickable { onChange(settings.copy(bubbleStyle = index)) }
                                )
                                Text(
                                    text = style.label,
                                    color = if (active) c.textPrimary else c.textSecondary,
                                    fontSize = 10.5.sp,
                                    modifier = Modifier.padding(top = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { SectionLabel("字号") }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Segmented(
                        options = listOf("小", "标准", "大"),
                        selected = settings.fontScale.coerceIn(0, 2),
                        onSelect = { onChange(settings.copy(fontScale = it)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "只影响聊天正文，不影响按钮与标题。",
                        color = c.textSecondary,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }

            item {
                Text(
                    text = "人设头像、人设名字去「我 → 人设管理」里改；\n单个会话的背景在聊天页右上角 ··· → 聊天背景。",
                    color = c.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(16.dp)
                )
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SmallButton(
    text: String,
    color: Color = WeChatGreen,
    onClick: () -> Unit
) {
    val c = LocalWeChatColors.current
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.12f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(text = text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
