package com.deepwechat.app.data

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** 简单 TTS 朗读封装（长按气泡 → 朗读） */
class Speaker(context: Context) {

    private var tts: TextToSpeech? = null

    @Volatile
    private var ready = false

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                ready = status == TextToSpeech.SUCCESS
                if (ready) {
                    runCatching {
                        val r = tts?.setLanguage(Locale.CHINA)
                        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                            tts?.setLanguage(Locale.getDefault())
                        }
                    }
                }
            }
        }
    }

    fun speak(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (!ready) return
        runCatching {
            tts?.stop()
            tts?.speak(clean.take(1200), TextToSpeech.QUEUE_FLUSH, null, "deepwechat-tts")
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
        ready = false
    }
}
