package com.example.myalarm.ui

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.myalarm.Problem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * 영어 문제를 소리 내어 읽어 주는 TTS 도우미.
 * TextToSpeech 는 준비(onInit)에 시간이 걸리므로, read() 는 준비가 끝날 때까지 기다렸다가 읽는다.
 * read() 는 문제와 보기 A/B/C 를 "다 읽을 때까지" 기다리므로, 읽기가 끝난 뒤에 답 고르기 시간을 시작할 수 있다.
 */
class QuestionSpeaker(context: Context) : TextToSpeech.OnInitListener {

    /** TTS 준비 결과 (true = 쓸 수 있음) */
    private val ready = CompletableDeferred<Boolean>()

    /** 문장마다 "다 읽었는가?"를 기다리는 상자. 읽기가 끝나면 listener 가 채운다. */
    private val pending = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private var counter = 0

    private val tts = TextToSpeech(context.applicationContext, this)

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            ready.complete(false)
            return
        }
        tts.language = Locale.US
        tts.setSpeechRate(0.9f)
        // 알람 볼륨으로 읽어서, 미디어 볼륨을 0으로 해 둬도 들리게 한다
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
                utteranceId?.let { pending.remove(it)?.complete(true) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                utteranceId?.let { pending.remove(it)?.complete(false) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                utteranceId?.let { pending.remove(it)?.complete(false) }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                utteranceId?.let { pending.remove(it)?.complete(false) }
            }
        })
        ready.complete(true)
    }

    /**
     * 문제 문장과 보기 A/B/C 를 차례로 읽고, 다 읽을 때까지 기다린다.
     * 끝까지 읽었으면 true, TTS 를 쓸 수 없거나 중간에 실패하면 false.
     * 코루틴이 취소되면 읽기를 멈춘다.
     */
    suspend fun read(problem: Problem): Boolean {
        if (!ready.await()) return false

        if (!speakAndWait(problem.text, TextToSpeech.QUEUE_FLUSH)) return false
        val choices = listOf("A" to problem.choiceA, "B" to problem.choiceB, "C" to problem.choiceC)
            .filter { it.second.isNotBlank() }
        for ((letter, text) in choices) {
            delay(400) // 문장 사이에 잠깐 쉰다
            if (!speakAndWait("$letter. $text", TextToSpeech.QUEUE_ADD)) return false
        }
        return true
    }

    private suspend fun speakAndWait(text: String, mode: Int): Boolean {
        val id = "utt${++counter}"
        val done = CompletableDeferred<Boolean>()
        pending[id] = done
        if (tts.speak(text, mode, null, id) != TextToSpeech.SUCCESS) {
            pending.remove(id)
            return false
        }
        try {
            return done.await()
        } catch (e: CancellationException) {
            // 화면을 나가는 등으로 작업이 취소됐다 → 소리를 멈추고 취소를 그대로 넘긴다
            tts.stop()
            pending.remove(id)
            throw e
        }
    }

    fun stop() {
        if (ready.isCompleted) tts.stop()
    }

    fun shutdown() {
        stop()
        tts.shutdown()
    }
}
