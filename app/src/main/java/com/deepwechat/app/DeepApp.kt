package com.deepwechat.app

import android.app.Application
import com.deepwechat.app.data.Notifier

class DeepApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // 只做通知渠道；WorkManager 的初始化由 androidx.startup 在 onCreate 之后完成，
        // 定时任务的注册放到 ViewModel（见 ChatViewModel.init）。
        runCatching { Notifier.ensureChannel(this) }
    }
}
