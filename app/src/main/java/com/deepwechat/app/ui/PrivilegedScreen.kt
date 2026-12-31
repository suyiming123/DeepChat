package com.deepwechat.app.ui

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepwechat.app.data.ShizukuShell
import com.deepwechat.app.ui.theme.LocalWeChatColors
import com.deepwechat.app.ui.theme.WarnRed
import com.deepwechat.app.ui.theme.WeChatGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PrivilegedScreen(onBack: () -> Unit) {
    val c = LocalWeChatColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var installed by remember { mutableStateOf(ShizukuShell.installed(ctx)) }
    var running by remember { mutableStateOf(ShizukuShell.running()) }
    var granted by remember { mutableStateOf(ShizukuShell.granted()) }
    var cmd by remember { mutableStateOf("id; getprop ro.product.model") }
    var result by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }

    fun refresh() {
        installed = ShizukuShell.installed(ctx)
        running = ShizukuShell.running()
        granted = ShizukuShell.granted()
    }

    Column(Modifier.fillMaxSize().background(c.pageBg)) {
        WeChatTopBar(
            title = "高级权限",
            subtitle = "Shizuku：免 root 执行 shell",
            onBack = onBack,
            trailing = {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { refresh() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) { Text("刷新", color = WeChatGreen, fontSize = 14.sp) }
            }
        )
        LazyColumn(Modifier.weight(1f).navigationBarsPadding()) {

            item {
                Row(
                    Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (granted) WeChatGreen else WarnRed)
                    )
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(
                            text = when {
                                granted -> "已授权，AI 可以执行 shell"
                                !installed -> "还没安装 Shizuku"
                                !running -> "Shizuku 没在运行"
                                else -> "等待授权"
                            },
                            color = c.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Shizuku 已安装：" + (if (installed) "是" else "否") +
                                " · 服务运行：" + (if (running) "是" else "否"),
                            color = c.textSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }

            item { SectionLabel("操作") }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    Row {
                        ActionChip(if (granted) "已授权" else "请求授权", WeChatGreen) {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) { ShizukuShell.request() }
                                hint = if (ok) "已发起授权请求，请在弹窗里点允许" else "Shizuku 服务没运行，先启动它"
                                refresh()
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        ActionChip("打开 Shizuku", c.textPrimary) {
                            val intent = ctx.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                            if (intent != null) {
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { ctx.startActivity(intent) }
                            } else {
                                hint = "没找到 Shizuku，先去应用商店或 GitHub 安装"
                            }
                        }
                    }
                    if (hint.isNotBlank()) {
                        Text(
                            text = hint,
                            color = c.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                    Text(
                        text = "授权后，AI 的 shell / adb 工具会通过 Shizuku 以 shell 身份执行，" +
                            "不需要 root，也不需要电脑常连。",
                        color = c.textSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }

            item { SectionLabel("怎么让 Shizuku 跑起来") }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    listOf(
                        "1. 安装 Shizuku（应用商店 / GitHub RikkaApps/Shizuku）",
                        "2. 打开 Shizuku → 用「通过无线调试启动」，按提示配对（Android 11+，不用电脑）",
                        "3. 回到这里点「请求授权」，弹窗选「允许」",
                        "4. 之后 shell / 截图 / 点击都能直接用，重启手机后需重新启动 Shizuku"
                    ).forEach {
                        Text(
                            text = it,
                            color = c.textPrimary,
                            fontSize = 13.sp,
                            lineHeight = 22.sp
                        )
                    }
                }
            }

            item { SectionLabel("测试命令") }
            item {
                Column(Modifier.fillMaxWidth().background(c.cellBg).padding(16.dp)) {
                    WeChatTextField(
                        value = cmd,
                        onValueChange = { cmd = it },
                        placeholder = "shell 命令",
                        fill = c.searchBg,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.padding(top = 10.dp)) {
                        ActionChip("执行", WeChatGreen) {
                            scope.launch {
                                result = withContext(Dispatchers.IO) {
                                    runCatching { ShizukuShell.exec(ctx, cmd, 15000) }
                                        .getOrElse { e -> "失败：" + (e.message ?: "") }
                                }
                                refresh()
                            }
                        }
                    }
                    if (result.isNotBlank()) {
                        Text(
                            text = result.take(1500),
                            color = c.textPrimary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier
                                .padding(top = 10.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.codeBg)
                                .padding(10.dp)
                        )
                    }
                }
            }
            item { Box(Modifier.size(24.dp)) }
        }
    }
}

@Composable
private fun ActionChip(text: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.12f))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(text = text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
