package com.kiralcodes.daftar

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * 1.30.4: the phone's own recogniser, so the clip never has to leave the device.
 *
 * Sending a few seconds of audio to the model was the slow part: the same request took 1.6s to 41s depending on the
 * service. The phone can turn the sentence into text in about a second, and then only that short text goes out, which
 * makes the request small and fast. This wraps the platform recogniser and reports one of three outcomes: a transcript,
 * a failure, or nothing at all.
 *
 * It is used only when the device actually has a recogniser for Arabic. When it does not, or when it errors, the caller
 * falls back to the audio path that already works, so nothing breaks on a phone without the service.
 */
internal class DeviceSpeech(private val context: Context) {
    /** A transcript arrived. */
    var onText: ((String) -> Unit)? = null

    /** The recogniser could not do it: no service, no match, no permission. The caller falls back to audio. */
    var onFail: (() -> Unit)? = null

    private var rec: SpeechRecognizer? = null

    companion object {
        /** Whether this phone can listen in Arabic at all. */
        fun available(context: Context): Boolean = runCatching {
            SpeechRecognizer.isRecognitionAvailable(context) &&
                SpeechRecognizer.createSpeechRecognizer(context) != null
        }.getOrDefault(false)

        /** The intent the recogniser needs: free-form Arabic, one result. */
        fun intent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
    }

    /** Starts listening. Must be called on the main thread. */
    fun start() {
        stop()
        runCatching {
            val r = SpeechRecognizer.createSpeechRecognizer(context)
            r.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}

                override fun onError(error: Int) {
                    release()
                    onFail?.invoke()
                }

                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    release()
                    if (text.isBlank()) onFail?.invoke() else onText?.invoke(text)
                }
            })
            rec = r
            r.startListening(intent())
        }.onFailure { release(); onFail?.invoke() }
    }

    /** Stops listening and keeps what was heard. */
    fun stop() {
        runCatching { rec?.stopListening() }
    }

    /** Stops and throws away whatever was heard. */
    fun cancel() {
        runCatching { rec?.cancel() }
        release()
    }

    private fun release() {
        runCatching { rec?.destroy() }
        rec = null
    }

    /** The language this phone will be asked for, for the line the sheet shows. */
    fun locale(): Locale = Locale.forLanguageTag("ar")
}
