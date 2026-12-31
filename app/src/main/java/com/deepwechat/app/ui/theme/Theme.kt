package com.deepwechat.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// 微信 8.x 浅色配色
val WeChatGreen = Color(0xFF07C160)
val DeepSeekBlue = Color(0xFF4D6BFE)
val WarnRed = Color(0xFFFA5151)
val BubbleText = Color(0xFF191919)
val BubbleTextDark = Color(0xFFEDEDED)

@Immutable
data class WeChatColors(
    val pageBg: Color,
    val barBg: Color,
    val cellBg: Color,
    val bubbleOther: Color,
    val bubbleSelf: Color,
    val bubbleSelfText: Color,
    val bubbleOtherText: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val inputBg: Color,
    val inputBarBg: Color,
    val searchBg: Color,
    val codeBg: Color,
    val isDark: Boolean
)

private val LightScheme = WeChatColors(
    pageBg = Color(0xFFEDEDED),
    barBg = Color(0xFFEDEDED),
    cellBg = Color(0xFFFFFFFF),
    bubbleOther = Color(0xFFFFFFFF),
    bubbleSelf = Color(0xFF95EC69),
    bubbleSelfText = BubbleText,
    bubbleOtherText = BubbleText,
    textPrimary = Color(0xFF191919),
    textSecondary = Color(0xFF9E9E9E),
    divider = Color(0xFFE5E5E5),
    inputBg = Color(0xFFFFFFFF),
    inputBarBg = Color(0xFFF7F7F7),
    searchBg = Color(0xFFF2F2F2),
    codeBg = Color(0xFFF7F7F7),
    isDark = false
)

private val DarkScheme = WeChatColors(
    pageBg = Color(0xFF111111),
    barBg = Color(0xFF191919),
    cellBg = Color(0xFF191919),
    bubbleOther = Color(0xFF2C2C2C),
    bubbleSelf = Color(0xFF3EB575),
    bubbleSelfText = BubbleTextDark,
    bubbleOtherText = BubbleTextDark,
    textPrimary = Color(0xFFEDEDED),
    textSecondary = Color(0xFF8A8A8A),
    divider = Color(0xFF2A2A2A),
    inputBg = Color(0xFF2C2C2C),
    inputBarBg = Color(0xFF1E1E1E),
    searchBg = Color(0xFF2C2C2C),
    codeBg = Color(0xFF232323),
    isDark = true
)

val LocalWeChatColors = staticCompositionLocalOf { LightScheme }

fun weChatColors(dark: Boolean): WeChatColors = if (dark) DarkScheme else LightScheme

@Composable
fun DeepWeChatTheme(dark: Boolean, content: @Composable () -> Unit) {
    val wc = weChatColors(dark)
    val scheme = if (dark) {
        darkColorScheme(
            primary = WeChatGreen,
            background = wc.pageBg,
            surface = wc.cellBg,
            onSurface = wc.textPrimary,
            onBackground = wc.textPrimary,
            error = WarnRed
        )
    } else {
        lightColorScheme(
            primary = WeChatGreen,
            background = wc.pageBg,
            surface = wc.cellBg,
            onSurface = wc.textPrimary,
            onBackground = wc.textPrimary,
            error = WarnRed
        )
    }
    CompositionLocalProvider(LocalWeChatColors provides wc) {
        MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
    }
}
