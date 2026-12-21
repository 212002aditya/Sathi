package com.rtr.assistant

import android.content.Context
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.SpeechService
import org.vosk.android.RecognitionListener
import java.util.concurrent.Executors

class RTRVoiceToTextEngine(
    context: Context,
    private val listener: VoiceListener
) {

    interface VoiceListener {
        fun onListeningStarted()
        fun onPartialText(text: String)
        fun onFinalText(text: String)
        fun onError(message: String)
        fun onStopped()
    }

    enum class Language {
        HINDI,
        ENGLISH
    }

    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var model: Model? = null

    @Volatile
    private var recognizer: Recognizer? = null

    @Volatile
    private var speechService: SpeechService? = null

    @Volatile
    private var isRunning = false

    @Volatile
    private var isClosed = false

    private val sampleRate = 16000.0f

    /**
     * Start offline speech recognition.
     *
     * modelPath must point to an extracted Vosk model directory.
     */
    fun startListening(modelPath: String) {

        if (isClosed) {
            listener.onError("Voice Engine is closed.")
            return
        }

        if (isRunning) return

        isRunning = true

        executor.execute {

            try {
                val loadedModel = Model(modelPath)
                model = loadedModel

                val newRecognizer = Recognizer(
                    loadedModel,
                    sampleRate
                )

                recognizer = newRecognizer

                val newSpeechService = SpeechService(
                    newRecognizer,
                    sampleRate
                )

                speechService = newSpeechService

                newSpeechService.startListening(
                    recognitionListener
                )

                listener.onListeningStarted()

            } catch (e: Exception) {

                isRunning = false

                listener.onError(
                    e.message ?: "Unable to start voice recognition."
                )

                releaseResources()
            }
        }
    }

    private val recognitionListener =
        object : RecognitionListener {

            override fun onPartialResult(hypothesis: String?) {
                val text = extractText(hypothesis, "partial")

                if (text.isNotBlank()) {
                    listener.onPartialText(text)
                }
            }

            override fun onResult(hypothesis: String?) {
                val text = extractText(hypothesis, "text")

                if (text.isNotBlank()) {
                    listener.onFinalText(text)
                }
            }

            override fun onFinalResult(hypothesis: String?) {
                val text = extractText(hypothesis, "text")

                if (text.isNotBlank()) {
                    listener.onFinalText(text)
                }
            }

            override fun onError(exception: Exception?) {
                isRunning = false

                listener.onError(
                    exception?.message ?: "Voice recognition error."
                )
            }

            override fun onTimeout() {
                isRunning = false
                listener.onStopped()
            }
        }

    private fun extractText(
        json: String?,
        key: String
    ): String {

        return try {
            if (json.isNullOrBlank()) {
                ""
            } else {
                JSONObject(json).optString(key, "")
            }
        } catch (e: Exception) {
            ""
        }
    }

    /**
     * Stop listening without permanently closing the engine.
     */
    fun stopListening() {

        if (!isRunning) return

        isRunning = false

        executor.execute {
            try {
                speechService?.stop()
                releaseResources()
                listener.onStopped()
            } catch (e: Exception) {
                listener.onError(
                    e.message ?: "Unable to stop voice engine."
                )
            }
        }
    }

    private fun releaseResources() {

        try {
            speechService?.stop()
        } catch (_: Exception) {
        }

        speechService = null

        try {
            recognizer?.close()
        } catch (_: Exception) {
        }

        recognizer = null

        try {
            model?.close()
        } catch (_: Exception) {
        }

        model = null
    }

    /**
     * Permanently close the engine.
     */
    fun close() {

        isClosed = true
        isRunning = false

        executor.execute {
            releaseResources()
            executor.shutdown()
        }
    }

    fun isListening(): Boolean {
        return isRunning
    }
}
