package com.deepwechat.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepwechat.app.data.TimeUtil
import com.deepwechat.app.data.ToolLogEntry
import com.deepwechat.app.ui.theme.LocalWeChatColors
import com.deepwechat.app.ui.theme.WarnRed
import com.deepwechat.app.ui.theme.WeChatGreen

@Composable
fun ToolsScreen(
    rootOk: Boolean,
    accOk: Boolean,
    notifyOk: Boolean,
    notifAccess: Boolean,
    log: List<ToolLogEntry>,
    onBack: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenNotification: () -> Unit,
    onOpenWireless: () -> Unit,
    onRefresh: () -> Unit,
    onClearLog: () -> Unit
) {
    val c = LocalWeChatColors.current
    val ctx = androidx.compose.ui.platform.LocalContext.current

    Column(Modifier.fillMaxSize().background(c.pageBg)) {
        WeChatTopBar(
            title = "设备与工具",
            subtitle = "AI 操作手机需要这些权限",
            onBack = onBack,
            trailing = {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onRefresh() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(text = "刷新", color = WeChatGreen, fontSize = 14.sp)
                }
            }
        )
        LazyColumn(Modifier.weight(1f).navigationBarsPadding()) {

            item { SectionLabel("权限状态") }

            item {
                SettingRow(
                    title = "root（su）",
                    subtitle = if (rootOk) "可用于 shell、截图、坐标点击" else "未检测到 su，仅能用无障碍完成操作",
                    showArrow = false,
                    trailing = { StatusPill(if (rootOk) "可用" else "不可用", rootOk) }
                )
            }
            item { CellDivider() }
            item {
                SettingRow(
                    title = "无障碍服务",
                    subtitle = if (accOk) "可读屏、按文字点击、返回/主页" else "未开启（设置 → 无障碍 → 深度聊天·设备助手）",
                    value = if (accOk) "已开启" else "去开启",
                    onClick = onOpenAccessibility
                )
            }
            item { CellDivider() }
            item {
                SettingRow(
                    title = "高级权限（Shizuku）",
                    subtitle = "免 root 执行 shell：装 Shizuku 后请求授权即可",
                    value = "去设置",
                    onClick = onOpenWireless
                )
            }
            item { CellDivider() }
            item {
                SettingRow(
                    title = "通知使用权（读取通知栏）",
                    subtitle = if (notifAccess) "已开启，AI 可以读取当前通知" else "未开启（设置 → 通知使用权 → 深度聊天·读取通知）",
                    value = if (notifAccess) "已开启" else "去开启",
                    onClick = {
                        runCatching {
                            ctx.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )
            }
            item { CellDivider() }
            item {
                SettingRow(
                    title = "通知权限",
                    subtitle = if (notifyOk) "主动消息可以推送" else "未授权，主动消息只在 App 内可见",
                    value = if (notifyOk) "已授权" else "去设置",
                    onClick = onOpenNotification
                )
            }

            item { SectionLabel("可以这样命令 AI") }

            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(c.cellBg)
                        .padding(16.dp)
                ) {
                    listOf(
                        "帮我打开微信，给「妈妈」发一句我晚点到",
                        "看看现在屏幕上有什么，帮我点掉那个弹窗",
                        "把刚才的截图存到相册",
                        "查一下我手机还剩多少电",
                        "回到主屏幕"
                    ).forEach {
                        Text(
                            text = "·  " + it,
                            color = c.textPrimary,
                            fontSize = 13.5.sp,
                            lineHeight = 22.sp
                        )
                    }
                    Text(
                        text = "AI 会先读屏再动手，每一步都会在下面留下日志。",
                        color = c.textSecondary,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.cellBg)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "工具日志（" + log.size + "）",
                        color = c.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "清空",
                        color = WarnRed,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onClearLog() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (log.isEmpty()) {
                item { EmptyHint("还没有调用过工具") }
            }

            items(log) { entry ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(c.cellBg)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (entry.ok) WeChatGreen else WarnRed)
                        )
                        Text(
                            text = "  " + entry.name,
                            color = c.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(text = TimeUtil.clock(entry.at), color = c.textSecondary, fontSize = 11.sp)
                    }
                    Text(
                        text = entry.args,
                        color = c.textSecondary,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                    Text(
                        text = entry.output.take(300),
                        color = c.textPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                CellDivider()
            }

            item { Box(Modifier.size(24.dp)) }
        }
    }
}
