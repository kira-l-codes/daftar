package com.kiralcodes.daftar

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * 1.26.0: what the phone's own recogniser could not do, in the words the sheet shows. Every one of these is a state
 * the sheet can explain and recover from, so nothing here ever blocks the app: the mic simply stops and says why.
 */
internal enum class SpeechProblem {
    NO_RECOGNISER,
    ARABIC_UNAVAILABLE,
    PERMISSION,
    NETWORK,
    SILENCE,
    BUSY,
    OTHER;

    val text: String
        get() = when (this) {
            NO_RECOGNISER -> "هذا الهاتف لا يحتوي على خدمة تعرّف صوتي، فيك تضيفها من إعدادات الجهاز."
            ARABIC_UNAVAILABLE -> "العربية غير متوفرة في خدمة التعرّف على هذا الهاتف."
            PERMISSION -> "دفتر يحتاج إذن الميكروفون ليسمعك."
            NETWORK -> "خدمة التعرّف على هذا الهاتف تحتاج اتصالاً بالإنترنت."
            SILENCE -> "لم أسمع شيئاً. جرّب مرة أخرى."
            BUSY -> "خدمة التعرّف مشغولة الآن. جرّب بعد لحظة."
            OTHER -> "تعذّر الاستماع. جرّب مرة أخرى."
        }
}

/**
 * 1.26.0: a thin cover over Android's [SpeechRecognizer]. Nothing of the recogniser ships with the app and no audio
 * leaves the device through Daftar itself: the phone's own service does the listening and hands back words.
 *
 * It asks for Arabic, prefers the on-device recogniser when the phone has one, and asks for partial results so the sheet
 * can show the sentence while the user is still talking. If the on-device recogniser says it needs the network, it tries
 * once more with the network allowed instead of failing the sentence.
 */
internal class Speech(private val context: Context) {
    var onText: (String) -> Unit = {}
    var onLevel: (Float) -> Unit = {}
    var onProblem: (SpeechProblem) -> Unit = {}
    var onDone: () -> Unit = {}

    private var rec: SpeechRecognizer? = null
    private var live = false
    private var triedOnline = false

    val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)

    /** Starts a fresh sentence. Safe to call when one is already running: the old one is dropped first. */
    fun start() {
        triedOnline = false
        listen(preferOffline = true)
    }

    /** The user pressed stop: keep what was heard so far instead of throwing it away. */
    fun stop() {
        val r = rec ?: return
        if (live) r.stopListening()
    }

    /** The user cancelled: nothing of this sentence is wanted. */
    fun cancel() {
        live = false
        rec?.cancel()
        release()
    }

    /** Called when the screen goes away. */
    fun release() {
        val r = rec
        rec = null
        live = false
        if (r != null) {
            runCatching { r.cancel() }
            runCatching { r.destroy() }
        }
    }

    private fun listen(preferOffline: Boolean) {
        release()
        if (!available) { onProblem(SpeechProblem.NO_RECOGNISER); onDone(); return }
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        rec = r
        live = true
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onEndOfSpeech() {}

            // -2..10 dB, the range the recogniser reports, as the sheet's level meter wants it: 0 to 1.
            override fun onRmsChanged(rmsdB: Float) { onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f)) }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onError(error: Int) {
                if (!live) return
                val problem = problemOf(error)
                // The on-device recogniser may want the network for a word it does not have: try once with it allowed.
                if (problem == SpeechProblem.NETWORK && !triedOnline && preferOffline) {
                    triedOnline = true
                    listen(preferOffline = false)
                    return
                }
                live = false
                onProblem(problem)
                onDone()
            }

            override fun onResults(results: Bundle?) {
                if (!live) return
                live = false
                val said = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (said.isBlank()) onProblem(SpeechProblem.SILENCE) else onText(said)
                onDone()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (!live) return
                val said = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (said.isNotBlank()) onText(said)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            // Lebanese Arabic first: it is what Kira speaks, and a recogniser that has it reads the sentence better.
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-LB")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-LB")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        runCatching { r.startListening(i) }.onFailure {
            live = false
            onProblem(SpeechProblem.OTHER)
            onDone()
        }
    }

    private fun problemOf(error: Int): SpeechProblem = when (error) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SpeechProblem.PERMISSION
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> SpeechProblem.NETWORK
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechProblem.SILENCE
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> SpeechProblem.BUSY
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> SpeechProblem.ARABIC_UNAVAILABLE
        else -> SpeechProblem.OTHER
    }
}
