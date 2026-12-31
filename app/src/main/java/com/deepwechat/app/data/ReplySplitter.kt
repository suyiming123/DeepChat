package com.deepwechat.app.data

/**
 * 把一条 AI 回复拆成几条短消息，模拟真人分条发微信。
 * 只拆闲聊类短回复；带代码块、列表、太长或只有一句话的不拆。
 */
object ReplySplitter {

    private val listLine = Regex("^\\s*([-*•]|\\d+[.、)])\\s+")
    private val sentence = Regex("[^。！？!?…~\\n]+[。！？!?…~]+|[^。！？!?…~\\n]+$")

    fun split(raw: String, maxParts: Int = 3): List<String> {
        val t = raw.trim()
        if (t.isEmpty()) return listOf(t)
        if (t.contains("```") || t.contains("`") || t.length > 420) return listOf(t)
        val hasList = t.lines().any { listLine.containsMatchIn(it) }

        var parts: List<String> = t.split(Regex("\\n\\s*\\n"))
            .map { it.trim() }.filter { it.isNotEmpty() }

        if (parts.size <= 1 && !hasList) {
            val lines = t.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size in 2..4 && lines.all { it.length <= 120 }) parts = lines
        }

        if (parts.size <= 1 && !hasList && t.length <= 90) {
            val sents = sentence.findAll(t).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()
            if (sents.size in 2..5) parts = sents
        }

        if (parts.size <= 1) return listOf(t)

        val out: List<String> = if (parts.size <= maxParts) {
            parts
        } else {
            val per = kotlin.math.ceil(parts.size.toDouble() / maxParts).toInt().coerceAtLeast(1)
            parts.chunked(per).map { it.joinToString("\n") }
        }
        val clean = out.map { it.trim() }.filter { it.isNotEmpty() }
        return if (clean.size > 1) clean else listOf(t)
    }
}
