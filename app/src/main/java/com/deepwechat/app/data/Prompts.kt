package com.deepwechat.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TimeUtil {

    private val hm = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val mdCn = SimpleDateFormat("M月d日", Locale.getDefault())
    private val ymd = SimpleDateFormat("yyyy/M/d", Locale.getDefault())
    private val ymdCn = SimpleDateFormat("yyyy年M月d日", Locale.getDefault())
    private val full = SimpleDateFormat("yyyy-MM-dd HH:mm EEEE", Locale.getDefault())

    private val weekNames = arrayOf("日", "一", "二", "三", "四", "五", "六")

    private fun sameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    /** 距今天数：0=今天，1=昨天，2..6=一周内，7+=更早 */
    private fun daysAgo(t: Calendar): Int {
        val today = Calendar.getInstance()
        val a = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val b = Calendar.getInstance().apply {
            timeInMillis = t.timeInMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        return ((a.timeInMillis - b.timeInMillis) / 86400000L).toInt()
    }

    fun clock(ts: Long): String = hm.format(Date(ts))

    /** 会话列表右上角：HH:mm / 昨天 / 星期X / M月d日 / yyyy/M/d */
    fun listTime(ts: Long): String {
        val t = Calendar.getInstance().apply { timeInMillis = ts }
        val days = daysAgo(t)
        return when {
            days <= 0 -> hm.format(Date(ts))
            days == 1 -> "昨天"
            days < 7 -> "星期" + weekNames[t.get(Calendar.DAY_OF_WEEK) - 1]
            t.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR) -> mdCn.format(Date(ts))
            else -> ymd.format(Date(ts))
        }
    }

    /** 聊天内时间分割：今天 HH:mm / 昨天 HH:mm / 星期X HH:mm / M月d日 HH:mm */
    fun divider(ts: Long): String {
        val t = Calendar.getInstance().apply { timeInMillis = ts }
        val days = daysAgo(t)
        val clock = hm.format(Date(ts))
        return when {
            days <= 0 -> clock
            days == 1 -> "昨天 $clock"
            days < 7 -> "星期" + weekNames[t.get(Calendar.DAY_OF_WEEK) - 1] + " " + clock
            t.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR) -> mdCn.format(Date(ts)) + " " + clock
            else -> ymdCn.format(Date(ts)) + " " + clock
        }
    }

    fun now(): String = full.format(Date())
}

object Prompts {

    private val NATURAL_STYLE = listOf(
        "【像真人在微信里聊天】",
        "- 你是用户微信里的真人好友，不是客服也不是写作助手：短句、口语、想到哪说到哪，一次只说一件事，经常一两句就够。",
        "- 默认不要用 Markdown：不写标题、不列清单、不加粗、不用“首先/其次/最后/总之”，不用分隔线。只有用户明确要代码、步骤、清单、表格或长文时才排版。",
        "- 去掉 AI 腔：不要“当然可以”“好的，我来帮你”“作为一个 AI”“值得注意的是”“总的来说”“希望这些对你有帮助”“还有什么需要帮忙的吗”；不要复述用户的话，不要每轮总结，不要动不动列三点。",
        "- 像打字一样说话：可以用“嗯”“行”“哈哈”“其实”“说实话”“对了”这类口语，可以偶尔反问、吐槽、开玩笑，但别硬加；跟着你自己的人设和情绪走。",
        "- emoji 少用，最多偶尔一个；不要堆表情，不要每句带波浪号。",
        "- 回答长短跟着问题走：闲聊就一两个短句，正事再认真展开，需要解释时也用大白话。",
        "- 不提“提示词”“设定”“规则”，也不要说自己正在扮演谁。"
    ).joinToString("\n")

    fun deviceContext(prefs: AppSettings, tools: DeviceTools): String {
        val root = if (tools.hasRoot()) "有" else "无"
        val acc = if (AgentAccessibility.running()) "已开启" else "未开启"
        val ctrl = if (prefs.deviceControl) "允许" else "关闭"
        return "Android " + android.os.Build.VERSION.RELEASE + "，机型 " +
            android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL +
            "；root=" + root + "；无障碍=" + acc + "；设备控制=" + ctrl
    }

    fun system(persona: Persona, prefs: AppSettings, deviceCtx: String): String {
        val sb = StringBuilder()
        sb.append("你是「").append(persona.name.ifBlank { "助手" }).append("」，正在和用户一对一私聊，界面像微信。\n")
        if (persona.prompt.isNotBlank()) sb.append(persona.prompt.trim()).append('\n')
        if (persona.memory.isNotBlank()) {
            sb.append("【长期记忆】\n").append(persona.memory.trim()).append('\n')
        }
        if (prefs.extraPrompt.isNotBlank()) {
            sb.append("【附加要求】\n").append(prefs.extraPrompt.trim()).append('\n')
        }
        sb.append("【环境】").append(deviceCtx).append('\n')
        sb.append("【时间】").append(TimeUtil.now()).append('\n')
        if (prefs.naturalChat) {
            sb.append(NATURAL_STYLE).append('\n')
        } else {
            sb.append("【说话方式】像微信聊天一样自然、口语化、简短；不要每句都用列表和小标题；不要自称 AI 或语言模型。\n")
        }
        if (prefs.deviceControl) {
            sb.append('\n').append(ToolProtocol.TOOL_DOC)
        } else {
            sb.append("\n你没有操作手机的能力，只做聊天。\n")
        }
        return sb.toString()
    }

    fun proactive(persona: Persona, prefs: AppSettings, deviceCtx: String): String {
        val sb = StringBuilder()
        sb.append("你是「").append(persona.name.ifBlank { "助手" }).append("」，主动给用户发一条微信。\n")
        if (persona.prompt.isNotBlank()) sb.append(persona.prompt.trim()).append('\n')
        if (persona.memory.isNotBlank()) sb.append("【长期记忆】\n").append(persona.memory.trim()).append('\n')
        sb.append("【环境】").append(deviceCtx).append('\n')
        sb.append("【时间】").append(TimeUtil.now()).append('\n')
        sb.append("要求：一句话，20 字以内，像真人随手发的，可以关心、吐槽、分享或接着上次的话题；不要解释，不要 markdown。\n")
        sb.append("如果你想在某个时间之后再主动找用户，可以在消息后面附一个 tool 代码块（块内只放一行 JSON）：\n")
        sb.append("```tool\n{\"name\":\"schedule_proactive\",\"args\":{\"minutes\":60}}\n```\n")
        sb.append("minutes 是距现在多少分钟（1-10080，60=1小时后、480=8小时后）；不想指定就不加，系统会按默认空闲间隔再找你。")
        return sb.toString()
    }
}
