package com.deepwechat.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepwechat.app.ui.theme.LocalWeChatColors
import com.deepwechat.app.ui.theme.WeChatGreen

sealed interface MdBlock {
    data class Para(val text: String) : MdBlock
    data class Head(val level: Int, val text: String) : MdBlock
    data class Bullet(val marker: String, val text: String) : MdBlock
    data class Code(val lang: String, val code: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data object Rule : MdBlock
}

private val ORDERED = Regex("^\\d{1,2}[.)]\\s+")

fun parseMarkdown(src: String): List<MdBlock> {
    val out = ArrayList<MdBlock>()
    val lines = src.replace("\r\n", "\n").split("\n")
    var i = 0
    while (i < lines.size) {
        val line = lines[i].trim()
        if (line.startsWith("```")) {
            val lang = line.removePrefix("```").trim()
            val buf = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                buf.append(lines[i]).append('\n')
                i++
            }
            if (i < lines.size) i++
            out.add(MdBlock.Code(lang, buf.toString().trimEnd('\n')))
            continue
        }
        if (line.isEmpty()) {
            i++
            continue
        }
        when {
            line == "---" || line == "***" || line == "___" -> out.add(MdBlock.Rule)
            line.startsWith("### ") -> out.add(MdBlock.Head(3, line.removePrefix("### ")))
            line.startsWith("## ") -> out.add(MdBlock.Head(2, line.removePrefix("## ")))
            line.startsWith("# ") -> out.add(MdBlock.Head(1, line.removePrefix("# ")))
            line.startsWith("> ") -> out.add(MdBlock.Quote(line.removePrefix("> ")))
            line.startsWith("- ") || line.startsWith("* ") || line.startsWith("+ ") ->
                out.add(MdBlock.Bullet("•", line.substring(2)))
            ORDERED.containsMatchIn(line) -> {
                val m = ORDERED.find(line)
                val marker = m?.value?.trim().orEmpty()
                val start = m?.range?.last?.plus(1) ?: 0
                out.add(MdBlock.Bullet(marker, line.substring(start).trim()))
            }
            else -> out.add(MdBlock.Para(line))
        }
        i++
    }
    return out
}

fun inlineMarkdown(src: String, textColor: Color): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < src.length) {
        if (src.startsWith("**", i)) {
            val end = src.indexOf("**", i + 2)
            if (end > i + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(src.substring(i + 2, end))
                }
                i = end + 2
                continue
            }
        }
        if (src.startsWith("~~", i)) {
            val end = src.indexOf("~~", i + 2)
            if (end > i + 2) {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    append(src.substring(i + 2, end))
                }
                i = end + 2
                continue
            }
        }
        if (src[i] == '`') {
            val end = src.indexOf('`', i + 1)
            if (end > i + 1) {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = textColor.copy(alpha = 0.10f),
                        color = textColor
                    )
                ) { append(src.substring(i + 1, end)) }
                i = end + 1
                continue
            }
        }
        if (src[i] == '[') {
            val close = src.indexOf("](", i)
            val end = if (close > 0) src.indexOf(')', close) else -1
            if (close > 0 && end > close) {
                withStyle(SpanStyle(color = WeChatGreen, textDecoration = TextDecoration.Underline)) {
                    append(src.substring(i + 1, close))
                }
                i = end + 1
                continue
            }
        }
        append(src[i])
        i++
    }
}

@Composable
fun MarkdownText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 16.sp
) {
    val blocks = remember(text) { parseMarkdown(text) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Para -> Text(
                    text = inlineMarkdown(block.text, color),
                    color = color,
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.42f
                )
                is MdBlock.Head -> Text(
                    text = inlineMarkdown(block.text, color),
                    color = color,
                    fontSize = (fontSize.value + when (block.level) {
                        1 -> 4f
                        2 -> 2f
                        else -> 1f
                    }).sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = fontSize * 1.35f
                )
                is MdBlock.Bullet -> Row(Modifier.fillMaxWidth()) {
                    Text(
                        text = block.marker,
                        color = color.copy(alpha = 0.65f),
                        fontSize = fontSize,
                        modifier = Modifier.padding(end = 5.dp)
                    )
                    Text(
                        text = inlineMarkdown(block.text, color),
                        color = color,
                        fontSize = fontSize,
                        lineHeight = fontSize * 1.4f
                    )
                }
                is MdBlock.Quote -> Text(
                    text = inlineMarkdown(block.text, color),
                    color = color.copy(alpha = 0.75f),
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.4f,
                    modifier = Modifier.padding(start = 8.dp)
                )
                MdBlock.Rule -> Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .size(width = 1.dp, height = 1.dp)
                        .background(color.copy(alpha = 0.2f))
                )
                is MdBlock.Code -> CodeBlock(block.lang, block.code, color)
            }
        }
    }
}

@Composable
private fun CodeBlock(lang: String, code: String, textColor: Color) {
    val c = LocalWeChatColors.current
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(c.codeBg)
            .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = lang.ifBlank { "code" },
                color = c.textSecondary,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f)
            )
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable {
                        clipboard.setText(AnnotatedString(code))
                        Toast.makeText(ctx, "代码已复制", Toast.LENGTH_SHORT).show()
                    }
                    .padding(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "复制",
                    tint = c.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Text(
            text = code,
            color = textColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            softWrap = false,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 4.dp, end = 6.dp)
        )
    }
}
