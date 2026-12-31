package com.deepwechat.app

import android.app.Service
import android.content.Intent
import android.os.IBinder
import java.util.concurrent.TimeUnit

/** 由 Shizuku 在 shell/root 进程里启动，用来执行任意命令。 */
class DeepShellService : Service() {

    private val binder = object : IDeepShell.Stub() {
        override fun exec(cmd: String, timeoutMs: Int): String = runCmd(cmd, timeoutMs)
        override fun info(): String =
            "uid=" + android.os.Process.myUid() + " pid=" + android.os.Process.myPid()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    private fun runCmd(cmd: String, timeoutMs: Int): String {
        return try {
            val p = ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start()
            val sb = StringBuilder()
            val reader = Thread {
                runCatching {
                    p.inputStream.bufferedReader().use { br ->
                        var line = br.readLine()
                        while (line != null) {
                            sb.append(line).append('\n')
                            if (sb.length > 300_000) break
                            line = br.readLine()
                        }
                    }
                }
            }
            reader.isDaemon = true
            reader.start()
            val watchdog = Thread {
                runCatching {
                    Thread.sleep(timeoutMs.toLong().coerceAtLeast(1000))
                    p.destroy()
                }
            }
            watchdog.isDaemon = true
            watchdog.start()
            p.waitFor()
            runCatching { reader.join(800) }
            sb.toString().trim()
        } catch (t: Throwable) {
            "错误：" + (t.message ?: t.javaClass.simpleName)
        }
    }
}
