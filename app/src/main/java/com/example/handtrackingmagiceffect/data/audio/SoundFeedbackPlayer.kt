package com.example.handtrackingmagiceffect.data.audio

import android.media.AudioManager
import android.media.ToneGenerator
import com.example.handtrackingmagiceffect.domain.game.GameSoundEvent

/**
 * Bộ phát âm thanh phản hồi tức thời nhẹ (không cần file MP3 ngoài)
 * khi hoàn thành ấn tay, tung chưởng, ghi bàn, cứu thua, ăn đồ rơi hoặc KO.
 */
class SoundFeedbackPlayer {

    private val toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, 65)
    }.getOrNull()

    fun playStepCompleted() {
        runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 120) }
    }

    fun playUltimateActivated() {
        runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP2, 220) }
    }

    fun playGameEvent(event: GameSoundEvent) {
        val (tone, duration) = when (event) {
            GameSoundEvent.HIT -> ToneGenerator.TONE_PROP_BEEP to 85
            GameSoundEvent.KO -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD to 260
            GameSoundEvent.CHARGE_READY -> ToneGenerator.TONE_PROP_ACK to 110
            GameSoundEvent.BLAST -> ToneGenerator.TONE_PROP_BEEP2 to 240
            GameSoundEvent.SAVE, GameSoundEvent.GOAL, GameSoundEvent.EAT -> ToneGenerator.TONE_PROP_ACK to 130
            GameSoundEvent.BOMB -> ToneGenerator.TONE_PROP_NACK to 200
        }
        runCatching { toneGenerator?.startTone(tone, duration) }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
    }
}
