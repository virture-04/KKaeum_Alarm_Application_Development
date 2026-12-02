package com.example.myalarm.ui

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * 영어 문제를 소리 내어 읽어 주는 TTS 도우미.
 * TextToSpeech 는 준비(onInit)에 시간이 걸리므로, 준비 전에 speak() 가 불리면
 * 그 문장을 기억해 두었다가 준비되자마자 읽는다.
 */
class QuestionSpeaker(context: Context) : TextToSpeech.OnInitListener {

    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var pending: String? = null

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return

        tts.language = Locale.US
        tts.setSpeechRate(0.9f)
        // 알람 볼륨으로 읽어서, 미디어 볼륨을 0으로 해 둬도 들리게 한다
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        ready = true

        pending?.let { speak(it) }
        pending = null
    }

    /** 읽고 있던 것을 멈추고 새 문장을 읽는다 */
    fun speak(text: String) {
        if (!ready) {
            pending = text
            return
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "question")
    }

    fun stop() {
        pending = null
        if (ready) tts.stop()
    }

    fun shutdown() {
        stop()
        tts.shutdown()
    }
}
