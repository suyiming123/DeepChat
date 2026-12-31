package com.deepwechat.app.data

import android.app.Notification
import android.service.notification.NotificationListenerService

/** 读取通知栏（需用户在系统「通知使用权」里手动开启） */
class NotifListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        instance = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    companion object {
        @Volatile
        var instance: NotifListener? = null
            private set

        fun running(): Boolean = instance != null

        fun recent(limit: Int = 20): String {
            val svc = instance ?: return ""
            val arr = runCatching { svc.activeNotifications }.getOrNull() ?: return ""
            val sb = StringBuilder()
            var n = 0
            for (sbn in arr) {
                if (n >= limit) break
                val extras = sbn.notification?.extras ?: continue
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
                val text = (extras.getCharSequence(Notification.EXTRA_TEXT)
                    ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString()?.trim().orEmpty()
                if (title.isEmpty() && text.isEmpty()) continue
                sb.append("· [").append(sbn.packageName.substringAfterLast('.'))
                    .append("] ").append(title).append("：").append(text.replace("\n", " ").take(100)).append('\n')
                n++
            }
            return sb.toString().trim()
        }
    }
}
