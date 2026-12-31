package com.deepwechat.app.data

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.deepwechat.app.DeepShellService
import com.deepwechat.app.IDeepShell
import rikka.shizuku.Shizuku

object ShizukuShell {

    const val REQ_CODE = 1001
    private const val PKG = "moe.shizuku.privileged.api"

    @Volatile
    private var service: IDeepShell? = null

    @Volatile
    private var binding = false

    @Volatile
    var lastError: String = ""
        private set

    private var connection: ServiceConnection? = null

    fun installed(ctx: Context): Boolean = runCatching {
        ctx.packageManager.getPackageInfo(PKG, 0)
        true
    }.getOrDefault(false)

    fun running(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun granted(): Boolean = runCatching {
        running() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun request(): Boolean = runCatching {
        if (!running()) return false
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
        Shizuku.requestPermission(REQ_CODE)
        true
    }.getOrDefault(false)

    fun bind(ctx: Context) {
        if (!granted()) return
        if (service != null || binding) return
        binding = true
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                service = runCatching { IDeepShell.Stub.asInterface(binder) }.getOrNull()
                binding = false
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                service = null
                binding = false
            }
        }
        connection = conn
        runCatching {
            val args = Shizuku.UserServiceArgs(
                ComponentName(ctx.packageName, DeepShellService::class.java.name)
            )
                .daemon(false)
                .processNameSuffix("shell")
                .debuggable(false)
                .version(1)
            Shizuku.bindUserService(args, conn)
        }.onFailure {
            binding = false
            lastError = "绑定 Shizuku 服务失败：" + (it.message ?: "")
        }
    }

    fun exec(ctx: Context, cmd: String, timeoutMs: Int = 15000): String {
        if (!granted()) throw IllegalStateException("Shizuku 未授权")
        var svc = service
        if (svc == null) {
            bind(ctx)
            val deadline = System.currentTimeMillis() + 8000
            while (System.currentTimeMillis() < deadline) {
                Thread.sleep(120)
                svc = service
                if (svc != null) break
            }
        }
        val s = svc ?: throw IllegalStateException(
            if (lastError.isNotBlank()) lastError else "Shizuku 服务尚未就绪，稍后重试"
        )
        return s.exec(cmd, timeoutMs)
    }
}
