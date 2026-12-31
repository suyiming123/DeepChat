package com.deepwechat.app.data

import org.json.JSONObject

object ToolProtocol {

    private val FENCE = Regex("```tool\\s*([\\s\\S]*?)```")
    private val OPEN = Regex("```tool")

    /** 把流式文本拆成 (可显示文本, 第一个工具载荷) */
    fun split(text: String): Pair<String, String?> {
        val m = FENCE.find(text)
        if (m != null) {
            val visible = text.substring(0, m.range.first)
            val payload = m.groupValues[1].trim()
            return visible to payload.ifBlank { null }
        }
        val open = OPEN.find(text)
        if (open != null) return text.substring(0, open.range.first) to null
        return text to null
    }

    fun parse(payload: String): ToolCall? {
        val start = payload.indexOf('{')
        val end = payload.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val json = try {
            JSONObject(payload.substring(start, end + 1))
        } catch (t: Throwable) {
            return null
        }
        val name = json.optString("name", json.optString("tool", "")).trim()
        if (name.isEmpty()) return null
        val args = json.optJSONObject("args") ?: json.optJSONObject("arguments") ?: JSONObject()
        return ToolCall(name, args)
    }

    val TOOL_DOC: String = """
你有能力直接操作这台手机（用户已授权）。需要动手时，在回复里放一个 tool 代码块，块内只写一行 JSON：

```tool
{"name":"open_app","args":{"app":"微信"}}
```

可用工具：
open_app        {"app":"微信"}                 打开已安装应用
list_apps       {"limit":30}                    列出已安装应用
screen_text     {}                              读取当前屏幕文字（无障碍）
tap_text        {"text":"确定"}                 点击屏幕上含该文字的控件
tap_point       {"x":540,"y":1200}              点击屏幕坐标（px）
input_text      {"text":"你好"}                 向当前输入框输入文字
key_event       {"key":"back"}                  back / home / recents / notifications
scroll          {"direction":"down"}            down / up
open_url        {"url":"https://example.com"}   用浏览器打开链接
screenshot      {}                              截图（需 root 或 Shizuku）
shell           {"cmd":"pm list packages"}      执行 shell：优先 Shizuku，其次 root
adb             {"cmd":"pm list packages"}      同 shell（兼容写法）
shizuku_status  {}                              查看 Shizuku 安装/运行/授权状态
device_info     {}                              机型、电量、root、无障碍状态
notify          {"text":"该喝水了"}             给用户发一条系统通知
remember        {"note":"用户叫小王，喜欢简洁"} 写入人设的长期记忆
web_search      {"query":"今天的新闻"}           联网搜索（DuckDuckGo / Bing）
web_fetch       {"url":"https://..."}           抓取网页正文
remind          {"text":"该喝水了","minutes":30} 定时提醒用户（系统通知）
notifications   {"limit":15}                    读取当前通知栏内容（需通知使用权）
schedule_proactive {"minutes":60,"reason":"等你下班"} 约定下次主动发消息的时间（不调用则按空闲间隔）

硬性要求：
1. 只输出一个 tool 代码块，块外不要解释 JSON。
2. 一次只调用一个工具；拿到结果再决定下一步。
3. 不需要操作手机时绝对不要输出 tool 代码块，正常聊天即可。
4. 工具失败就换方法或如实告诉用户，不要假装成功。
""".trimIndent()
}
