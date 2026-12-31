package com.deepwechat.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepwechat.app.ui.theme.LocalWeChatColors
import com.deepwechat.app.ui.theme.WeChatGreen

@Composable
fun OnboardingScreen(hasKey: Boolean, onOpenSettings: () -> Unit, onDone: () -> Unit) {
    val c = LocalWeChatColors.current
    Column(
        Modifier
            .fillMaxSize()
            .background(c.pageBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        Avatar("深", 0, 64.dp)
        Text(
            text = "欢迎使用 DeepChat",
            color = c.textPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 18.dp)
        )
        Text(
            text = "DeepChat · 仿微信界面的 DeepSeek 客户端",
            color = c.textSecondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 6.dp)
        )

        val steps = listOf(
            "1" to ("填写 API Key" + (if (hasKey) "（已完成）" else "")),
            "2" to "点「测试连接」确认能用",
            "3" to "需要动手机时去「我 → 设备与工具」开权限"
        )
        Column(Modifier.padding(top = 26.dp)) {
            steps.forEach { (num, text) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 7.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.cellBg)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(WeChatGreen.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(num, color = WeChatGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = text,
                        color = c.textPrimary,
                        fontSize = 14.5.sp,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(WeChatGreen)
                .clickable { onOpenSettings() }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("去填写 API Key", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(c.cellBg)
                .clickable { onDone() }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(if (hasKey) "开始使用" else "先随便看看", color = c.textPrimary, fontSize = 15.sp)
        }
    }
}
