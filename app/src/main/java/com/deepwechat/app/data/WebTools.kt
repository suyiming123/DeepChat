package com.deepwechat.app.data

import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object WebTools {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private const val UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

    fun search(query: String, limit: Int = 5): String {
        val q = query.trim()
        if (q.isEmpty()) return "缺少 query"
        val ddg = runCatching { searchDdg(q, limit) }.getOrNull()
        if (!ddg.isNullOrBlank()) return ddg
        val bing = runCatching { searchBing(q, limit) }.getOrNull()
        if (!bing.isNullOrBlank()) return bing
        return "搜索失败：上游没有返回结果（可能被限流或需要代理）"
    }

    private fun searchDdg(q: String, limit: Int): String {
        val body = FormBody.Builder().add("q", q).build()
        val req = Request.Builder()
            .url("https://html.duckduckgo.com/html/")
            .header("User-Agent", UA)
            .post(body)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return ""
            val html = resp.body?.string() ?: return ""
            val re = Regex("<a[^>]*class=\"result__a\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>", RegexOption.DOT_MATCHES_ALL)
            val snippets = Regex("<a[^>]*class=\"result__snippet\"[^>]*>(.*?)</a>", RegexOption.DOT_MATCHES_ALL)
                .findAll(html).map { stripTags(it.groupValues[1]) }.toList()
            val items = re.findAll(html).take(limit).mapIndexed { i, m ->
                val title = stripTags(m.groupValues[2])
                val url = decodeDdg(m.groupValues[1])
                val snip = snippets.getOrNull(i)?.take(160).orEmpty()
                (i + 1).toString() + ". " + title + "\n" + url + (if (snip.isNotBlank()) "\n" + snip else "")
            }.toList()
            return items.joinToString("\n\n")
        }
    }

    private fun searchBing(q: String, limit: Int): String {
        val req = Request.Builder()
            .url("https://www.bing.com/search?q=" + java.net.URLEncoder.encode(q, "UTF-8") + "&setlang=zh-CN")
            .header("User-Agent", UA)
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return ""
            val html = resp.body?.string() ?: return ""
            val re = Regex("<h2[^>]*><a[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a></h2>", RegexOption.DOT_MATCHES_ALL)
            return re.findAll(html).take(limit).mapIndexed { i, m ->
                (i + 1).toString() + ". " + stripTags(m.groupValues[2]) + "\n" + m.groupValues[1]
            }.joinToString("\n\n")
        }
    }

    fun fetch(url: String, maxChars: Int = 4000): String {
        var u = url.trim()
        if (u.isEmpty()) return "缺少 url"
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u
        return try {
            val req = Request.Builder().url(u).header("User-Agent", UA).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return "抓取失败：HTTP " + resp.code
                val ct = resp.header("Content-Type").orEmpty()
                if (ct.contains("image", true) || ct.contains("audio", true) || ct.contains("video", true)) {
                    return "不支持的内容类型：" + ct
                }
                val raw = resp.body?.string() ?: ""
                val text = if (ct.contains("html", true) || raw.contains("<html", true) || raw.contains("<body", true)) {
                    htmlToText(raw)
                } else raw
                val clean = text.trim()
                if (clean.isBlank()) "页面没有可读文本" else clean.take(maxChars)
            }
        } catch (t: Throwable) {
            "抓取失败：" + (t.message ?: t.javaClass.simpleName)
        }
    }

    private fun htmlToText(html: String): String {
        var s = html
        s = s.replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("<noscript[\\s\\S]*?</noscript>", RegexOption.IGNORE_CASE), " ")
        s = s.replace(Regex("<[^>]+>"), " ")
        s = unescape(s)
        s = s.replace(Regex("[ \\t\\r\\f\\u00A0]+"), " ")
        s = s.replace(Regex("\\n\\s*\\n+"), "\n")
        return s.trim()
    }

    private fun stripTags(s: String): String =
        unescape(s.replace(Regex("<[^>]+>"), "")).replace(Regex("\\s+"), " ").trim()

    private fun unescape(s: String): String = s
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")

    private fun decodeDdg(href: String): String {
        val idx = href.indexOf("uddg=")
        if (idx < 0) {
            return if (href.startsWith("//")) "https:" + href else href
        }
        val rest = href.substring(idx + 5)
        val end = rest.indexOf('&').let { if (it < 0) rest.length else it }
        return runCatching { java.net.URLDecoder.decode(rest.substring(0, end), "UTF-8") }.getOrDefault(href)
    }
}
