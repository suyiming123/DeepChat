package com.deepwechat.app.data

import android.content.Context
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

class RemindWorker(appContext: Context, params: WorkerParameters) : Worker(appContext, params) {
    override fun doWork(): Result {
        val text = inputData.getString("text") ?: "时间到了"
        runCatching { Notifier.notify(applicationContext, "提醒", text, null) }
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context, text: String, minutes: Int) {
            val m = minutes.coerceIn(1, 60 * 24 * 30)
            val req = OneTimeWorkRequestBuilder<RemindWorker>()
                .setInitialDelay(m.toLong(), TimeUnit.MINUTES)
                .setInputData(workDataOf("text" to text))
                .build()
            WorkManager.getInstance(ctx).enqueue(req)
        }
    }
}
