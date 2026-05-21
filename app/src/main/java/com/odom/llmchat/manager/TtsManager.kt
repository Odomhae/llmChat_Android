package com.odom.llmchat.manager

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

class TtsManager(context: Context) {

    private var tts: TextToSpeech? = null
    private var isInitialized = false

    var onSpeakingFinished: (() -> Unit)? = null

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                tts?.language = Locale.US
                tts?.setSpeechRate(0.95f)
                tts?.setPitch(1.05f)
            }
        }
    }

    fun speak(text: String) {
        if (!isInitialized) {
            onSpeakingFinished?.invoke()
            return
        }
        val utteranceId = UUID.randomUUID().toString()
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) {}

            override fun onDone(utteranceId: String) {
                onSpeakingFinished?.invoke()
            }

            @Deprecated("Deprecated in API 21")
            override fun onError(utteranceId: String) {
                onSpeakingFinished?.invoke()
            }

            override fun onError(utteranceId: String, errorCode: Int) {
                onSpeakingFinished?.invoke()
            }
        })
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.setOnUtteranceProgressListener(null)
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}

