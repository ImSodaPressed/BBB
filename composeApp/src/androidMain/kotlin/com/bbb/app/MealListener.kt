package com.bbb.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Keeps listening while a whole meal is said. Android's speech popup stops at the first pause; this
 * restarts recognition after every pause and adds what was heard, until [stop] (the Done button) or
 * [GIVE_UP_MS] of silence. [onText] gets everything heard so far (with the words still being heard),
 * [onDone] the final text. Use from the main thread.
 */
class MealListener(
    private val context: Context,
    private val onText: (String) -> Unit,
    private val onDone: (String) -> Unit,
    private val onError: (String) -> Unit,
) {
    companion object {
        /** Stop after this long with nothing heard. */
        const val GIVE_UP_MS = 8000L
        fun available(context: Context) = SpeechRecognizer.isRecognitionAvailable(context)
    }

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private val heard = StringBuilder()
    private var lastSpeech = 0L
    var listening = false
        private set

    private val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        // ask for longer pauses (some recognizers honour these; restarting covers the rest)
        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
        .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 15000L)

    fun start(startWith: String = "") {
        stopQuietly()
        heard.clear().append(startWith.trim())
        lastSpeech = nowMillis()
        listening = true
        listenAgain()
    }

    /** Done: stop and hand over the text. */
    fun stop() {
        if (!listening) return
        listening = false
        stopQuietly()
        onDone(heard.toString().trim())
    }

    fun destroy() {
        listening = false
        stopQuietly()
    }

    private fun stopQuietly() {
        main.removeCallbacksAndMessages(null)
        recognizer?.run { runCatching { cancel() }; runCatching { destroy() } }
        recognizer = null
    }

    private fun listenAgain() {
        if (!listening) return
        recognizer?.run { runCatching { destroy() } }
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(listener)
            startListening(intent)
        }
    }

    private fun add(words: String?) {
        val w = words?.trim().orEmpty()
        if (w.isEmpty()) return
        if (heard.isNotEmpty()) heard.append(' ')
        heard.append(w)
        lastSpeech = nowMillis()
    }

    private val listener = object : RecognitionListener {
        override fun onResults(results: Bundle?) {
            add(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
            onText(heard.toString())
            if (listening) main.post { listenAgain() }   // a pause ended this part: keep going
        }

        override fun onPartialResults(partial: Bundle?) {
            val p = partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (p.isNotBlank()) {
                lastSpeech = nowMillis()
                onText((heard.toString() + " " + p).trim())
            }
        }

        override fun onError(error: Int) {
            if (!listening) return
            val quiet = nowMillis() - lastSpeech
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    if (quiet < GIVE_UP_MS) main.post { listenAgain() } else stop()
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT ->
                    main.postDelayed({ listenAgain() }, 300)
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                    listening = false; stopQuietly(); onError("Microphone permission is off for BBB.")
                }
                else -> if (heard.isNotEmpty()) stop() else {
                    listening = false; stopQuietly(); onError("Speech recognition stopped (error $error). Try again or type.")
                }
            }
        }

        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() { lastSpeech = nowMillis() }
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
