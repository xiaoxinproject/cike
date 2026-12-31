package com.xiaoxin.cike.domain.audio

import android.media.AudioManager
import android.media.ToneGenerator

/**
 * Lightweight zero-asset native sound cues for answer feedback.
 */
class FeedbackEffects {
    private var toneGen: ToneGenerator? = null

    private fun getTone(): ToneGenerator? {
        if (toneGen == null) {
            toneGen = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 48) }.getOrNull()
        }
        return toneGen
    }

    fun playCorrect() {
        runCatching { getTone()?.startTone(ToneGenerator.TONE_PROP_ACK, 85) }
    }

    fun playWrong() {
        runCatching { getTone()?.startTone(ToneGenerator.TONE_PROP_NACK, 120) }
    }

    fun playComplete() {
        runCatching { getTone()?.startTone(ToneGenerator.TONE_PROP_BEEP2, 160) }
    }

    fun release() {
        runCatching { toneGen?.release() }
        toneGen = null
    }
}
