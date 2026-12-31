package com.xiaoxin.cike.domain.audio

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Reliable local TextToSpeech wrapper supporting Android 11+ visibility and fallback locales.
 */
class TtsSpeaker(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    @Volatile
    private var ready = false
    private var pendingWord: String? = null

    init {
        initEngine()
    }

    private fun initEngine() {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    engine.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    engine.setSpeechRate(0.92f)
                    val locales = listOf(Locale.US, Locale.UK, Locale.ENGLISH)
                    for (loc in locales) {
                        val res = engine.setLanguage(loc)
                        if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                            break
                        }
                    }
                    ready = true
                    pendingWord?.let {
                        pendingWord = null
                        speak(it)
                    }
                } else {
                    ready = false
                }
            }
        }
    }

    fun speak(word: String) {
        val text = word.trim()
        if (text.isEmpty()) return
        if (!ready || tts == null) {
            pendingWord = text
            if (tts == null) initEngine()
            return
        }
        val code = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cike_${System.nanoTime()}")
        if (code == TextToSpeech.ERROR) {
            ready = false
            pendingWord = text
            runCatching { tts?.shutdown() }
            tts = null
            initEngine()
        }
    }

    fun release() {
        ready = false
        runCatching { tts?.shutdown() }
        tts = null
    }
}
