
package com.sathiai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class VoiceAssistant(
    private val context: Context
) : TextToSpeech.OnInitListener {

    companion object {
        private const val TAG = "SATHI_AI"

        private const val API_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.1-flash-lite:generateContent"
    }

    private var tts: TextToSpeech? =
        TextToSpeech(context.applicationContext, this)

    private var speechRecognizer: SpeechRecognizer? = null

    private var executor = Executors.newSingleThreadExecutor()

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var isTtsReady = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("hi", "IN"))

            isTtsReady =
                result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED

            Log.d(TAG, "TTS ready: $isTtsReady")
        } else {
            Log.e(TAG, "Text to speech initialization failed")
        }
    }

    private fun cleanTextForSpeech(text: String): String {
        return text
            .replace(Regex("```[\\s\\S]*?```"), "कोड")
            .replace(Regex("!\\[([^\\]]*)]\\([^)]+\\)"), "$1")
            .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
            .replace(Regex("`+"), "")
            .replace(Regex("\\*+"), "")
            .replace(Regex("(?m)^\\s{0,3}#{1,6}\\s*"), "")
            .replace(Regex("(?m)^\\s*[-+>]\\s+"), "")
            .replace(Regex("(?m)^\\s*\\d+[.)]\\s+"), "")
            .replace(Regex("(?m)^\\s*[-*_]{3,}\\s*$"), "")
            .replace(Regex("(?m)^\\s*\\|.*\\|\\s*$"), "")
            .replace(Regex("_+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun speak(message: String) {
        mainHandler.post {
            val cleanMessage = cleanTextForSpeech(message)

            if (isTtsReady && cleanMessage.isNotBlank()) {
                tts?.speak(
                    cleanMessage,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "SATHI_AI"
                )
            }
        }
    }

    fun startListening(
        onResult: (String) -> Unit,
        onAnswer: (String) -> Unit
    ) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                speak("इस फोन में आवाज पहचानने की सुविधा उपलब्ध नहीं है")
                return@post
            }

            try {
                speechRecognizer?.destroy()

                speechRecognizer =
                    SpeechRecognizer.createSpeechRecognizer(context)

                val intent = Intent(
                    RecognizerIntent.ACTION_RECOGNIZE_SPEECH
                ).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE,
                        "hi-IN"
                    )

                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                        "hi-IN"
                    )

                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )

                    putExtra(
                        RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                        false
                    )

                    putExtra(
                        RecognizerIntent.EXTRA_MAX_RESULTS,
                        1
                    )
                }

                speechRecognizer?.setRecognitionListener(
                    object : RecognitionListener {

                        override fun onResults(results: Bundle?) {
                            val spokenText = results
                                ?.getStringArrayList(
                                    SpeechRecognizer.RESULTS_RECOGNITION
                                )
                                ?.firstOrNull()

                            if (!spokenText.isNullOrBlank()) {
                                onResult(spokenText)
                                requestGemini(spokenText, onAnswer)
                            } else {
                                speak("मुझे आपकी आवाज समझ नहीं आई")
                            }
                        }

                        override fun onReadyForSpeech(params: Bundle?) {
                            Log.d(TAG, "Ready for speech")
                        }

                        override fun onBeginningOfSpeech() {}

                        override fun onRmsChanged(rmsdB: Float) {}

                        override fun onBufferReceived(buffer: ByteArray?) {}

                        override fun onEndOfSpeech() {}

                        override fun onPartialResults(
                            partialResults: Bundle?
                        ) {}

                        override fun onEvent(
                            eventType: Int,
                            params: Bundle?
                        ) {}

                        override fun onError(error: Int) {
                            Log.e(TAG, "Speech recognition error: $error")

                            val message = when (error) {
                                SpeechRecognizer.ERROR_AUDIO ->
                                    "माइक्रोफोन में समस्या है"

                                SpeechRecognizer.ERROR_NETWORK,
                                SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                    "आवाज पहचानने के लिए इंटरनेट कनेक्शन की समस्या है"

                                SpeechRecognizer.ERROR_NO_MATCH,
                                SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                    "आपकी आवाज समझ नहीं आई, दोबारा बोलिए"

                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                    "माइक्रोफोन की अनुमति नहीं मिली"

                                else ->
                                    "आवाज पहचानने में समस्या हुई, दोबारा कोशिश करें"
                            }

                            speak(message)
                        }
                    }
                )

                speechRecognizer?.startListening(intent)

            } catch (e: Exception) {
                Log.e(TAG, "Speech start failed", e)
                speak("माइक्रोफोन शुरू नहीं हो पाया")
            }
        }
    }

    fun askText(
        question: String,
        onAnswer: (String) -> Unit
    ) {
        if (question.isBlank()) return

        requestGemini(question.trim(), onAnswer)
    }

    private fun requestGemini(
        question: String,
        onAnswer: (String) -> Unit
    ) {
        val apiKey = BuildConfig.GEMINI_API_KEY

        if (apiKey.isBlank()) {
            deliverAnswer(
                "API Key नहीं मिली। बिल्ड सेटिंग चेक करें।",
                onAnswer
            )
            return
        }

        try {
            if (executor.isShutdown) {
                executor = Executors.newSingleThreadExecutor()
            }

            executor.execute {
                for (attempt in 1..3) {
                    var connection: HttpURLConnection? = null

                    try {
                        connection =
                            (URL(API_URL).openConnection() as HttpURLConnection).apply {
                                requestMethod = "POST"
                                connectTimeout = 20000
                                readTimeout = 45000
                                doOutput = true

                                setRequestProperty(
                                    "Content-Type",
                                    "application/json; charset=UTF-8"
                                )

                                setRequestProperty(
                                    "x-goog-api-key",
                                    apiKey
                                )
                            }

                        val prompt = """
                            तुम Sathi AI नाम के हिंदी AI असिस्टेंट हो।
                            सरल, स्पष्ट और स्वाभाविक हिंदी में जवाब दो।
                            यूज़र से दोस्त की तरह बातचीत करो।
                            जहाँ जरूरी हो विस्तार से समझाओ।
                            बिना जरूरत बार-बार अपनी पहचान मत बताओ।
                            यूज़र का सवाल:
                            $question
                        """.trimIndent()

                        val requestBody = JSONObject()
                            .put(
                                "contents",
                                JSONArray().put(
                                    JSONObject()
                                        .put(
                                            "role",
                                            "user"
                                        )
                                        .put(
                                            "parts",
                                            JSONArray().put(
                                                JSONObject().put(
                                                    "text",
                                                    prompt
                                                )
                                            )
                                        )
                                )
                            )
                            .put(
                                "generationConfig",
                                JSONObject()
                                    .put("maxOutputTokens", 1024)
                            )

                        connection.outputStream.use { output ->
                            output.write(
                                requestBody.toString()
                                    .toByteArray(Charsets.UTF_8)
                            )
                        }

                        val code = connection.responseCode

                        val response = (
                            if (code in 200..299) {
                                connection.inputStream
                            } else {
                                connection.errorStream
                            }
                        )?.bufferedReader()?.use {
                            it.readText()
                        } ?: ""

                        if (
                            code in listOf(429, 500, 502, 503, 504) &&
                            attempt < 3
                        ) {
                            Log.w(
                                TAG,
                                "HTTP $code. Retry attempt $attempt"
                            )

                            Thread.sleep(
                                1500L * (1L shl (attempt - 1))
                            )

                            continue
                        }

                        if (code !in 200..299) {
                            Log.e(TAG, "HTTP $code: $response")

                            val errorDetails = try {
                                JSONObject(response)
                                    .optJSONObject("error")
                                    ?.optString("message")
                                    .orEmpty()
                            } catch (_: Exception) {
                                ""
                            }

                            val errorMessage = when (code) {
                                400 ->
                                    "रिक्वेस्ट में गलती है। Error 400"

                                401 ->
                                    "API Key सही नहीं है। Error 401"

                                403 ->
                                    "API की अनुमति नहीं मिली। Error 403"

                                404 ->
                                    "AI मॉडल उपलब्ध नहीं है। Error 404"

                                429 ->
                                    "API की इस्तेमाल सीमा पूरी हो गई है। कुछ देर बाद कोशिश करें।"

                                500, 502, 503, 504 ->
                                    "सर्वर में अस्थायी समस्या है। Error $code"

                                else ->
                                    "कनेक्शन में Error $code आया है"
                            }

                            val finalMessage =
                                if (errorDetails.isNotBlank()) {
                                    "$errorMessage\n$errorDetails"
                                } else {
                                    errorMessage
                                }

                            deliverAnswer(finalMessage, onAnswer)
                            return@execute
                        }

                        val json = JSONObject(response)

                        val candidates =
                            json.optJSONArray("candidates")

                        val parts = candidates
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")

                        val answer = parts?.let { array ->
                            (0 until array.length())
                                .mapNotNull { index ->
                                    array.optJSONObject(index)
                                        ?.optString("text")
                                        ?.takeIf { it.isNotBlank() }
                                }
                                .joinToString(" ")
                        } ?: ""

                        if (answer.isNotBlank()) {
                            Log.d(TAG, "AI response received")
                            deliverAnswer(answer, onAnswer)
                        } else {
                            Log.e(TAG, "Empty response: $response")

                            deliverAnswer(
                                "जवाब नहीं मिला। कृपया दोबारा पूछिए।",
                                onAnswer
                            )
                        }

                        return@execute

                    } catch (e: InterruptedException) {
                        Thread.currentThread().interrupt()
                        return@execute

                    } catch (e: Exception) {
                        Log.e(TAG, "Request attempt $attempt failed", e)

                        if (attempt < 3) {
                            try {
                                Thread.sleep(
                                    1500L * (1L shl (attempt - 1))
                                )
                            } catch (_: InterruptedException) {
                                Thread.currentThread().interrupt()
                                return@execute
                            }
                        } else {
                            deliverAnswer(
                                "इंटरनेट या सर्वर में समस्या है। बाद में कोशिश करें।",
                                onAnswer
                            )
                        }

                    } finally {
                        connection?.disconnect()
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Executor error", e)

            deliverAnswer(
                "अभी अनुरोध पूरा नहीं हो पाया। दोबारा कोशिश करें।",
                onAnswer
            )
        }
    }

    private fun deliverAnswer(
        answer: String,
        onAnswer: (String) -> Unit
    ) {
        mainHandler.post {
            onAnswer(answer)
            speak(answer)
        }
    }

    fun stop() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
            } catch (e: Exception) {
                Log.e(TAG, "Speech cleanup error", e)
            }

            speechRecognizer = null

            tts?.stop()
            tts?.shutdown()
            tts = null

            isTtsReady = false
        }

        if (!executor.isShutdown) {
            executor.shutdownNow()
        }
    }
}
