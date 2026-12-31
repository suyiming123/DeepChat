package com.deepwechat.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/** 把相册选中的图片复制进应用私有目录，避免 content:// 授权失效。 */
object ImageStore {

    fun save(ctx: Context, uri: Uri, prefix: String, maxSide: Int = 1600): String? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var scale = 1
            val biggest = maxOf(bounds.outWidth, bounds.outHeight)
            while (biggest > 0 && biggest / scale > maxSide) scale *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = scale }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null
            val dir = File(ctx.filesDir, "media")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, prefix + "_" + System.currentTimeMillis() + ".jpg")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            bmp.recycle()
            file.absolutePath
        } catch (t: Throwable) {
            null
        }
    }

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }
}
