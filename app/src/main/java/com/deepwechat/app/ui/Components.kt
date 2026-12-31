package com.deepwechat.app.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepwechat.app.ui.theme.LocalWeChatColors
import com.deepwechat.app.ui.theme.WeChatGreen
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val AvatarPalette = listOf(
    Color(0xFF4D6BFE),
    Color(0xFF07C160),
    Color(0xFFF0A048),
    Color(0xFFEE5A5A),
    Color(0xFF8A63D2),
    Color(0xFF00A5A5),
    Color(0xFF3F7DD9),
    Color(0xFFD96BA0)
)

@Composable
fun Avatar(name: String, colorIndex: Int = 0, size: Dp = 44.dp, imagePath: String? = null) {
    val color = AvatarPalette[((colorIndex % AvatarPalette.size) + AvatarPalette.size) % AvatarPalette.size]
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.12f))
            .background(
                Brush.linearGradient(
                    listOf(color, Color(color.red * 0.75f, color.green * 0.75f, color.blue * 0.75f, 1f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!imagePath.isNullOrBlank()) {
            PathImage(
                path = imagePath,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                maxSide = 320
            )
        } else {
            Text(
                text = name.trim().take(1).ifBlank { "?" },
                color = Color.White,
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

// ---------------- 个性化：图片、背景、气泡 ----------------

fun decodeSampled(path: String, maxSide: Int): android.graphics.Bitmap? {
    return try {
        val file = java.io.File(path)
        if (!file.exists()) return null
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(path, bounds)
        var s = 1
        val biggest = maxOf(bounds.outWidth, bounds.outHeight)
        while (biggest > 0 && biggest / s > maxSide) s *= 2
        android.graphics.BitmapFactory.decodeFile(
            path,
            android.graphics.BitmapFactory.Options().apply { inSampleSize = s }
        )
    } catch (t: Throwable) {
        null
    }
}

@Composable
fun PathImage(
    path: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxSide: Int = 1080
) {
    if (path.isNullOrBlank()) return
    val image by produceState<ImageBitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) { decodeSampled(path, maxSide)?.asImageBitmap() }
    }
    val bmp = image
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = modifier, contentScale = contentScale)
    }
}

data class BubbleStyle(val label: String, val color: Color, val text: Color)

val BubbleStyles: List<BubbleStyle> = listOf(
    BubbleStyle("微信绿", Color(0xFF95EC69), Color(0xFF11180D)),
    BubbleStyle("天空蓝", Color(0xFF9CC9FF), Color(0xFF0C1B2B)),
    BubbleStyle("薄荷绿", Color(0xFFA8E6CF), Color(0xFF0E241B)),
    BubbleStyle("樱花粉", Color(0xFFFFB7C9), Color(0xFF2A1220)),
    BubbleStyle("暖沙", Color(0xFFFFD79A), Color(0xFF2A1E0B)),
    BubbleStyle("石墨", Color(0xFF3B3C42), Color(0xFFF3F3F3)),
    BubbleStyle("墨绿", Color(0xFF2F6B45), Color(0xFFEDF7F0))
)

val MessageFontSizes = listOf(15f, 16.5f, 18f)

val BackgroundPresets: List<Pair<String, List<Color>>> = listOf(
    "默认" to emptyList(),
    "暖灰" to listOf(Color(0xFFF5F5F5), Color(0xFFD9D9D9)),
    "雾蓝" to listOf(Color(0xFFE2EEFB), Color(0xFFB9D1E9)),
    "抹茶" to listOf(Color(0xFFE8F3E0), Color(0xFFC7DFBB)),
    "粉樱" to listOf(Color(0xFFFFEBF1), Color(0xFFFFD0DD)),
    "暮色" to listOf(Color(0xFF30333F), Color(0xFF17181F)),
    "夜海" to listOf(Color(0xFF16324A), Color(0xFF0A1722)),
    "晨雾" to listOf(Color(0xFFF0EEE9), Color(0xFFD6D2C9))
)

@Composable
fun ChatBackground(imagePath: String?, preset: Int, dim: Float) {
    val c = LocalWeChatColors.current
    Box(Modifier.fillMaxSize()) {
        when {
            !imagePath.isNullOrBlank() ->
                PathImage(imagePath, Modifier.fillMaxSize(), ContentScale.Crop, 1440)
            preset in 1 until BackgroundPresets.size ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(BackgroundPresets[preset].second))
                )
            else -> Box(Modifier.fillMaxSize().background(c.pageBg))
        }
        if (dim > 0.01f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
        }
    }
}

@Composable
fun WeChatTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val c = LocalWeChatColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.barBg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = c.textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = c.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null && subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = c.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
        }
        HorizontalDivider(color = c.divider, thickness = 0.6.dp)
    }
}

/** 微信风格：标题居中，左侧返回，右侧操作 */
@Composable
fun WeChatCenterTopBar(
    title: String,
    subtitle: String? = null,
    background: Color? = null,
    onBack: (() -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val c = LocalWeChatColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(background ?: c.barBg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(84.dp), contentAlignment = Alignment.CenterStart) {
                if (onBack != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = c.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(if (onTitleClick != null) Modifier.clickable { onTitleClick() } else Modifier),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    color = c.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = c.textSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Row(
                modifier = Modifier.width(84.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                content = trailing
            )
        }
    }
}

@Composable
fun IconAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    val c = LocalWeChatColors.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = c.textPrimary, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun WeChatTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    maxLines: Int = 1,
    mask: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    fill: Color? = null,
    textSize: Int = 15,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = LocalWeChatColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fill ?: c.searchBg)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = if (singleLine) 22.dp else 24.dp),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
        ) {
            if (value.isEmpty()) {
                Text(text = placeholder, color = c.textSecondary, fontSize = textSize.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = TextStyle(fontSize = textSize.sp, color = c.textPrimary),
                cursorBrush = SolidColor(WeChatGreen),
                singleLine = singleLine,
                maxLines = maxLines,
                visualTransformation = if (mask) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                modifier = Modifier.fillMaxWidth()
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun Segmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalWeChatColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(c.searchBg)
            .padding(3.dp)
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (active) c.cellBg else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    color = if (active) c.textPrimary else c.textSecondary,
                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    val c = LocalWeChatColors.current
    Text(
        text = text,
        color = c.textSecondary,
        fontSize = 12.5.sp,
        modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 6.dp)
    )
}

@Composable
fun SettingRow(
    title: String,
    subtitle: String? = null,
    value: String? = null,
    showArrow: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = LocalWeChatColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.cellBg)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(text = title, color = c.textPrimary, fontSize = 15.5.sp)
            if (subtitle != null && subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (value != null) {
            Text(
                text = value,
                color = c.textSecondary,
                fontSize = 14.sp,
                modifier = Modifier.padding(start = 8.dp),
                maxLines = 1
            )
        }
        if (trailing != null) {
            Box(Modifier.padding(start = 6.dp)) { trailing() }
        }
        if (showArrow && onClick != null) {
            Text(
                text = "›",
                color = c.textSecondary,
                fontSize = 20.sp,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

@Composable
fun CellDivider(startPadding: Dp = 16.dp) {
    val c = LocalWeChatColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = startPadding)
            .height(0.6.dp)
            .background(c.divider)
    )
}

@Composable
fun GroupCard(content: @Composable () -> Unit) {
    val c = LocalWeChatColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.cellBg)
    ) { content() }
}

@Composable
fun WaitDots(color: Color) {
    val transition = rememberInfiniteTransition(label = "dots")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "t"
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until 3) {
            val d = ((t - i + 3f) % 3f)
            val alpha = (1f - d / 3f).coerceIn(0.25f, 1f)
            Box(
                Modifier
                    .padding(horizontal = 2.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = alpha))
            )
        }
    }
}

@Composable
fun EmptyHint(text: String) {
    val c = LocalWeChatColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 80.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = c.textSecondary, fontSize = 14.sp)
    }
}

@Composable
fun LocalImage(uri: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(uri) {
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uri))?.use { input ->
                    BitmapFactory.decodeStream(input)
                }
            }.getOrNull()
        }
        if (bmp != null) bitmap = bmp.asImageBitmap()
    }
    val image = bitmap
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = "图片",
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(modifier.background(Color(0x22808080)))
    }
}

@Composable
fun BottomTabBar(selected: Int, onSelect: (Int) -> Unit, items: List<Pair<String, ImageVector>>) {
    val c = LocalWeChatColors.current
    Column(Modifier.fillMaxWidth().background(c.cellBg).navigationBarsPadding()) {
        HorizontalDivider(color = c.divider, thickness = 0.5.dp)
        Row(Modifier.fillMaxWidth().height(54.dp)) {
            items.forEachIndexed { index, item ->
                val active = index == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = item.second,
                            contentDescription = item.first,
                            tint = if (active) WeChatGreen else c.textPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = item.first,
                            color = if (active) WeChatGreen else c.textPrimary,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(top = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VSpace(height: Dp) {
    Spacer(Modifier.height(height))
}

@Composable
fun RowSpacer() {
    Spacer(Modifier.width(8.dp))
}

@Composable
fun StatusPill(text: String, ok: Boolean) {
    val bg = if (ok) Color(0x1A07C160) else Color(0x1AFA5151)
    val fg = if (ok) WeChatGreen else Color(0xFFFA5151)
    Box(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 3.dp)
    ) {
        Text(text = text, color = fg, fontSize = 11.5.sp)
    }
}



// ---------------- 微信风格底部 Tab 图标（自绘线性图标） ----------------

private fun vector24(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

private fun ImageVector.Builder.stroke(data: String, width: Float = 1.7f) {
    addPath(
        pathData = addPathNodes(data),
        fill = null,
        stroke = SolidColor(Color(0xFF000000)),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    )
}

private fun ImageVector.Builder.solid(data: String) {
    addPath(pathData = addPathNodes(data), fill = SolidColor(Color(0xFF000000)))
}

val TabChatIcon: ImageVector by lazy {
    vector24("tab_chat") {
        stroke("M12,3.6 C6.9,3.6 2.9,7.1 2.9,11.3 C2.9,13.5 4,15.5 5.8,16.9 L5,20.5 L8.9,18.5 C9.9,18.8 10.9,19 12,19 C17.1,19 21.1,15.5 21.1,11.3 C21.1,7.1 17.1,3.6 12,3.6 Z", 1.7f)
        solid("M7.6,11.2 m-1.15,0 a1.15,1.15 0 1,0 2.3,0 a1.15,1.15 0 1,0 -2.3,0")
        solid("M12,11.2 m-1.15,0 a1.15,1.15 0 1,0 2.3,0 a1.15,1.15 0 1,0 -2.3,0")
        solid("M16.4,11.2 m-1.15,0 a1.15,1.15 0 1,0 2.3,0 a1.15,1.15 0 1,0 -2.3,0")
    }
}

val TabContactsIcon: ImageVector by lazy {
    vector24("tab_contacts") {
        stroke("M9.2,11.2 m-3.6,0 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0", 1.7f)
        stroke("M2.6,20.2 C2.6,16.6 5.4,14.6 9.2,14.6 C13,14.6 15.8,16.6 15.8,20.2", 1.7f)
        stroke("M16.6,5.6 H21.2 M17.6,10.2 H21.2 M16.6,14.8 H21.2", 1.7f)
    }
}

val TabDiscoverIcon: ImageVector by lazy {
    vector24("tab_discover") {
        stroke("M12,12 m-8.6,0 a8.6,8.6 0 1,0 17.2,0 a8.6,8.6 0 1,0 -17.2,0", 1.7f)
        solid("M15.9,8.1 L13.3,13.3 L8.1,15.9 L10.7,10.7 Z")
    }
}

val TabMeIcon: ImageVector by lazy {
    vector24("tab_me") {
        stroke("M12,7.9 m-3.6,0 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0", 1.7f)
        stroke("M4.4,20.2 C4.4,16.2 7.8,14 12,14 C16.2,14 19.6,16.2 19.6,20.2", 1.7f)
    }
}
