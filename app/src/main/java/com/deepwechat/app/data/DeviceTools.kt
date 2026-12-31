package com.deepwechat.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class DeviceTools(private val ctx: Context) {

    var personaId: String? = null

    private var cachedRoot: Boolean? = null

    fun hasRoot(): Boolean {
        cachedRoot?.let { return it }
        val ok = runCatching { exec(listOf("su", "-c", "id"), 5000).contains("uid=0") }
            .getOrDefault(false)
        cachedRoot = ok
        return ok
    }

    fun execute(name: String, args: JSONObject): ToolResult {
        return try {
            when (name) {
                "open_app" -> openApp(
                    args.optString("app", args.optString("name", args.optString("package", "")))
                )
                "list_apps" -> listApps(args.optInt("limit", 30))
                "screen_text" -> screenText()
                "tap_text" -> tapText(args.optString("text", ""))
                "tap_point" -> tapPoint(args.optInt("x", -1), args.optInt("y", -1))
                "input_text" -> inputText(args.optString("text", ""))
                "key_event" -> keyEvent(args.optString("key", "back"))
                "scroll" -> scroll(args.optString("direction", "down"))
                "open_url" -> openUrl(args.optString("url", ""))
                "screenshot" -> screenshot()
                "shell" -> shellTool(args.optString("cmd", ""))
                "adb" -> adbTool(args.optString("cmd", ""))
                "adb_status", "shizuku_status" -> shizukuStatus()
                "device_info" -> deviceInfo()
                "notify" -> notifyUser(args.optString("text", ""))
                "remember" -> remember(args.optString("note", ""))
                "web_search" -> webSearch(args.optString("query", args.optString("q", "")))
                "web_fetch" -> webFetch(args.optString("url", ""))
                "remind" -> remind(args.optString("text", ""), args.optInt("minutes", 10))
                "notifications" -> readNotifications(args.optInt("limit", 15))
                else -> ToolResult(false, "未知工具：" + name)
            }
        } catch (t: Throwable) {
            ToolResult(false, "执行异常：" + (t.message ?: t.javaClass.simpleName))
        }
    }

    // ---------------- apps ----------------

    private fun resolveApp(query: String): String? {
        if (query.isBlank()) return null
        val pm = ctx.packageManager
        val apps = pm.getInstalledApplications(0)
        val exact = apps.firstOrNull { pm.getApplicationLabel(it).toString().equals(query, true) }
        val contains = apps.firstOrNull { pm.getApplicationLabel(it).toString().contains(query, true) }
        val pkg = apps.firstOrNull { it.packageName.contains(query, true) }
        return (exact ?: contains ?: pkg)?.packageName
    }

    private fun openApp(query: String): ToolResult {
        if (query.isBlank()) return ToolResult(false, "缺少 app 参数")
        val pkg = resolveApp(query) ?: return ToolResult(false, "没有找到应用：" + query)
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg)
            ?: return ToolResult(false, "该应用无法直接启动：" + pkg)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
        return ToolResult(true, "已启动 " + pkg)
    }

    private fun listApps(limit: Int): ToolResult {
        val pm = ctx.packageManager
        val names = pm.getInstalledApplications(0)
            .map { pm.getApplicationLabel(it).toString() }
            .distinct()
            .sorted()
        return ToolResult(true, "已安装应用(" + names.size + ")：\n" + names.take(limit.coerceIn(1, 120)).joinToString("、"))
    }

    // ---------------- accessibility ----------------

    private fun needAccess(): ToolResult =
        ToolResult(false, "无障碍服务未开启：设置 → 无障碍 → 深度聊天·设备助手")

    private fun screenText(): ToolResult {
        val svc = AgentAccessibility.instance ?: return needAccess()
        val text = svc.dumpScreen()
        return if (text.isBlank()) ToolResult(false, "当前页面没有可读文字（可能是游戏/视频等非无障碍页面）")
        else ToolResult(true, text.take(4000))
    }

    private fun tapText(text: String): ToolResult {
        if (text.isBlank()) return ToolResult(false, "缺少 text 参数")
        val svc = AgentAccessibility.instance ?: return needAccess()
        return if (svc.clickByText(text)) ToolResult(true, "已点击含「" + text + "」的控件")
        else ToolResult(false, "屏幕上没找到含「" + text + "」的可点控件，先用 screen_text 看看")
    }

    private fun tapPoint(x: Int, y: Int): ToolResult {
        if (x < 0 || y < 0) return ToolResult(false, "缺少坐标")
        val svc = AgentAccessibility.instance
        if (svc != null && svc.tap(x, y)) return ToolResult(true, "已点击 (" + x + "," + y + ")")
        return if (hasRoot()) {
            val out = exec(listOf("su", "-c", "input tap " + x + " " + y), 6000)
            ToolResult(true, "已通过 root 点击 (" + x + "," + y + ") " + out)
        } else {
            ToolResult(false, "点击失败：无障碍未开启且没有 root")
        }
    }

    private fun inputText(text: String): ToolResult {
        if (text.isEmpty()) return ToolResult(false, "缺少 text 参数")
        val svc = AgentAccessibility.instance
        if (svc != null && svc.setInputText(text)) return ToolResult(true, "已输入文字")
        if (hasRoot()) {
            val escaped = text.replace(" ", "%s").replace("'", "")
            val out = exec(listOf("su", "-c", "input text '" + escaped + "'"), 8000)
            return ToolResult(true, "已通过 root 输入 " + out)
        }
        return needAccess()
    }

    private fun keyEvent(key: String): ToolResult {
        val svc = AgentAccessibility.instance
        val action = when (key.lowercase()) {
            "back" -> 1
            "home" -> 2
            "recents", "recent" -> 3
            "notifications", "notification" -> 4
            else -> -1
        }
        if (action > 0 && svc != null) {
            return if (svc.performGlobalAction(action)) ToolResult(true, "已执行 " + key)
            else ToolResult(false, "执行 " + key + " 失败")
        }
        val code = when (key.lowercase()) {
            "back" -> 4
            "home" -> 3
            "recents" -> 187
            "notifications" -> 83
            "power" -> 26
            else -> -1
        }
        if (code < 0) return ToolResult(false, "不支持按键：" + key)
        if (!hasRoot()) return needAccess()
        exec(listOf("su", "-c", "input keyevent " + code), 6000)
        return ToolResult(true, "已执行 " + key)
    }

    private fun scroll(direction: String): ToolResult {
        val svc = AgentAccessibility.instance ?: return needAccess()
        return if (svc.swipe(direction)) ToolResult(true, "已滑动 " + direction)
        else ToolResult(false, "滑动失败")
    }

    // ---------------- misc ----------------

    private fun openUrl(url: String): ToolResult {
        if (url.isBlank()) return ToolResult(false, "缺少 url")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
        return ToolResult(true, "已打开 " + url)
    }

    private fun notifyUser(text: String): ToolResult {
        if (text.isBlank()) return ToolResult(false, "缺少 text")
        Notifier.notify(ctx, "助手", text, null)
        return ToolResult(true, "已发送通知")
    }

    private fun remember(note: String): ToolResult {
        if (note.isBlank()) return ToolResult(false, "缺少 note")
        val store = Store(ctx)
        val personas = store.loadPersonas().ifEmpty { listOf(Persona.defaultPersona()) }
        val targetId = personaId
        val updated = personas.map {
            if (targetId == null || it.id == targetId) {
                val memory = (it.memory + "\n- " + note.trim()).trim()
                it.copy(memory = memory.takeLast(4000))
            } else it
        }
        store.savePersonas(updated)
        return ToolResult(true, "已记下：" + note.take(80))
    }

    private fun webSearch(query: String): ToolResult {
        if (query.isBlank()) return ToolResult(false, "缺少 query")
        val out = WebTools.search(query, 5)
        return ToolResult(!out.startsWith("搜索失败"), out.take(3500))
    }

    private fun webFetch(url: String): ToolResult {
        if (url.isBlank()) return ToolResult(false, "缺少 url")
        val out = WebTools.fetch(url, 4000)
        return ToolResult(!out.startsWith("抓取失败"), out)
    }

    private fun remind(text: String, minutes: Int): ToolResult {
        if (text.isBlank()) return ToolResult(false, "缺少 text")
        val m = minutes.coerceIn(1, 60 * 24 * 30)
        RemindWorker.schedule(ctx, text, m)
        return ToolResult(true, "已设置提醒：" + m + " 分钟后提醒「" + text.take(60) + "」")
    }

    private fun readNotifications(limit: Int): ToolResult {
        if (!NotifListener.running()) {
            return ToolResult(false, "通知使用权未开启：设置 → 通知使用权 → 深度聊天·读取通知")
        }
        val out = NotifListener.recent(limit.coerceIn(1, 40))
        return if (out.isBlank()) ToolResult(false, "当前通知栏没有可读通知")
        else ToolResult(true, out.take(3000))
    }

    private fun deviceInfo(): ToolResult {
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val sb = StringBuilder()
        sb.append("厂商/型号：").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append('\n')
        sb.append("Android：").append(Build.VERSION.RELEASE).append("（API ").append(Build.VERSION.SDK_INT).append(")\n")
        sb.append("电量：").append(level).append("%\n")
        sb.append("root：").append(if (hasRoot()) "可用" else "不可用").append('\n')
        sb.append("无障碍：").append(if (AgentAccessibility.running()) "已开启" else "未开启").append('\n')
        sb.append("屏幕：").append(ctx.resources.displayMetrics.widthPixels).append("x")
            .append(ctx.resources.displayMetrics.heightPixels).append('\n')
        val accessibilityOn = runCatching {
            Settings.Secure.getInt(ctx.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED)
        }.getOrDefault(0)
        sb.append("系统无障碍开关：").append(if (accessibilityOn == 1) "开" else "关")
        return ToolResult(true, sb.toString())
    }

    private fun screenshot(): ToolResult {
        if (!hasRoot()) return ToolResult(false, "截图需要 root 权限")
        val ts = System.currentTimeMillis()
        val p = "/sdcard/DCIM/deepwechat_" + ts + ".png"
        val out = exec(listOf("su", "-c", "screencap -p " + p), 15000)
        if (out.contains("error", true)) return ToolResult(false, "截图失败：" + out)
        return ToolResult(true, "已截图：" + p)
    }

    private fun shellTool(cmd: String): ToolResult {
        if (cmd.isBlank()) return ToolResult(false, "缺少 cmd")
        if (ShizukuShell.granted()) {
            return try {
                ToolResult(true, "[Shizuku] " + ShizukuShell.exec(ctx, cmd, 20000).take(3000))
            } catch (t: Throwable) {
                fallbackShell(cmd, "Shizuku 执行失败：" + (t.message ?: ""))
            }
        }
        return fallbackShell(cmd, null)
    }

    private fun fallbackShell(cmd: String, prefix: String?): ToolResult {
        val rooted = hasRoot()
        val out = if (rooted) exec(listOf("su", "-c", cmd), 20000)
        else exec(listOf("sh", "-c", cmd), 20000)
        val head = if (rooted) "[root] " else "[本应用权限] "
        val note = if (prefix != null) prefix + "；已降级：" else ""
        return ToolResult(true, note + head + out.take(3000))
    }

    private fun adbTool(cmd: String): ToolResult {
        val sub = if (cmd.isBlank()) "id" else cmd
        return shellTool(sub)
    }

    private fun shizukuStatus(): ToolResult {
        val installed = ShizukuShell.installed(ctx)
        val running = ShizukuShell.running()
        val granted = ShizukuShell.granted()
        val sb = StringBuilder()
        sb.append("Shizuku 已安装：").append(if (installed) "是" else "否").append('\n')
        sb.append("Shizuku 服务运行：").append(if (running) "是" else "否").append('\n')
        sb.append("已授权本应用：").append(if (granted) "是" else "否").append('\n')
        sb.append("root：").append(if (hasRoot()) "可用" else "不可用")
        return ToolResult(granted, sb.toString())
    }

    // ---------------- process ----------------

    private fun exec(cmd: List<String>, timeoutMs: Long): String {
        val pb = ProcessBuilder(cmd)
        pb.redirectErrorStream(true)
        val p = pb.start()
        val sb = StringBuilder()
        val reader = Thread {
            runCatching {
                p.inputStream.bufferedReader().use { br ->
                    var line = br.readLine()
                    while (line != null) {
                        sb.append(line).append('\n')
                        line = br.readLine()
                    }
                }
            }
        }
        reader.isDaemon = true
        reader.start()
        val done = p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
        if (!done) p.destroy()
        runCatching { reader.join(600) }
        return sb.toString().trim()
    }
}
