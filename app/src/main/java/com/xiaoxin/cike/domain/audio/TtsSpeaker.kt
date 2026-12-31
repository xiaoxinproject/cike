package com.xiaoxin.cike.domain.audio

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import java.util.Locale

class TtsSpeaker(context: Context) : TextToSpeech.OnInitListener {
    private var ready = false
    private var pendingText: String? = null
    private var pendingUs: Boolean = true
    private var pendingRate: Float = 1.0f
    private val tts = TextToSpeech(context.applicationContext, this)

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            ready = true
            pendingText?.let {
                speak(it, pendingUs, pendingRate)
                pendingText = null
            }
        }
    }

    fun speak(text: String, isUs: Boolean = true, rate: Float = 1.0f) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (!ready) {
            pendingText = clean
            pendingUs = isUs
            pendingRate = rate
            return
        }
        val locale = if (isUs) Locale.US else Locale.UK
        val res = tts.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.ENGLISH)
        }
        tts.setSpeechRate(rate.coerceIn(0.6f, 1.5f))
        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "cike_${System.nanoTime()}")
    }

    fun speakZh(text: String, rate: Float = 1.0f) {
        val clean = text.trim()
        if (clean.isEmpty() || !ready) return
        val res = tts.setLanguage(Locale.SIMPLIFIED_CHINESE)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) return
        tts.setSpeechRate(rate.coerceIn(0.6f, 1.5f))
        tts.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "cike_zh_${System.nanoTime()}")
    }

    fun release() {
        runCatching {
            tts.stop()
            tts.shutdown()
        }
    }
}
