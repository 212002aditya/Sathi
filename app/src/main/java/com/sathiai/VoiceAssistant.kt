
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
        private const val TAG = "SATHI_GEMINI"
        private const val API_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.1-flash-lite:generateContent"
    }

    private var tts: TextToSpeech? =
        TextToSpeech(context.applicationContext, this)

    private var speechRecognizer: SpeechRecognizer? = null
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isTtsReady = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("hi", "IN"))

            isTtsReady =
                result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED

            Log.d(TAG, "TTS ready: $isTtsReady")
        }
    }

    // बोलने से पहले Markdown और formatting हटाना
    private fun cleanTextForSpeech(text: String): String {
        return text
            .replace(Regex("```[\\s\\S]*?```"), "कोड")
            .replace(Regex("`+"), "")
            .replace(Regex("\\*+"), "")
            .replace(Regex("(?m)^\\s{0,3}#{1,6}\\s*"), "")
            .replace(Regex("(?m)^\\s*[-+>]\\s+"), "")
            .replace(Regex("(?m)^\\s*\\d+[.)]\\s+"), "")
            .replace(Regex("(?m)^\\s*[-*_]{3,}\\s*$"), "")
            .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
            .replace(Regex("!\\[([^\\]]*)]\\([^)]+\\)"), "$1")
            .replace(Regex("(?m)^\\s*\\|.*\\|\\s*$"), "")
            .replace(Regex("_+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun speak(message: String) {
        mainHandler.post {
            if (isTtsReady) {
                val cleanMessage = cleanTextForSpeech(message)

                if (cleanMessage.isNotBlank()) {
                    tts?.speak(
                        cleanMessage,
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "SATHI_AI"
                    )
                }
            }
        }
    }

    fun startListening(
        onResult: (String) -> Unit,
        onAnswer: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            speak("इस फोन में आवाज पहचानने की सुविधा उपलब्ध नहीं है")
            return
        }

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

                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}

                override fun onError(error: Int) {
                    Log.e(TAG, "Speech error: $error")
                    speak("आवाज पहचानने में समस्या हुई, दोबारा बोलिए")
                }
            }
        )

        speechRecognizer?.startListening(intent)
    }

    // Typing से सवाल भेजने का function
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
                "API Key नहीं मिली। बिल्ड सेटिंग चेक करें",
                onAnswer
            )
            return
        }

        speak("")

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

                    val prompt =
                        "तुम Sathi AI नाम के हिंदी AI असिस्टेंट हो। " +
                        "सरल, स्पष्ट और स्वाभाविक हिंदी में जवाब दो। " +
                        "यूज़र से दोस्त की तरह बातचीत करो। " +
                        "जहाँ जरूरी हो विस्तार से समझाओ। " +
                        "यूज़र का सवाल: $question"

                    val requestBody = JSONObject()
                        .put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(
                                        JSONObject().put("text", prompt)
                                    )
                                )
                            )
                        )
                        .put(
                            "generationConfig",
                            JSONObject().put("maxOutputTokens", 1024)
                        )

                    connection.outputStream.use {
                        it.write(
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
                    )?.bufferedReader()?.use { it.readText() } ?: ""

                    if (
                        code in listOf(429, 500, 502, 503, 504) &&
                        attempt < 3
                    ) {
                        Log.w(TAG, "HTTP $code, retry $attempt")
                        Thread.sleep(1500L * (1L shl (attempt - 1)))
                        continue
                    }

                    if (code !in 200..299) {
                        Log.e(TAG, "HTTP $code: $response")

                        val error = when (code) {
                            400 -> "रिक्वेस्ट में गलती है। Error 400"
                            401 -> "API Key सही नहीं है। Error 401"
                            403 -> "API की अनुमति नहीं मिली। Error 403"
                            404 -> "मॉडल नहीं मिला। Error 404"
                            429 -> "API की इस्तेमाल सीमा पूरी हो गई है। Error 429"
                            500, 502, 503, 504 ->
                                "Google सर्वर में समस्या है। Error $code"
                            else -> "कनेक्शन में Error $code आया है"
                        }

                        deliverAnswer(error, onAnswer)
                        return@execute
                    }

                    val json = JSONObject(response)
                    val candidates = json.optJSONArray("candidates")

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
                        deliverAnswer(
                            "जवाब नहीं मिला। दोबारा पूछिए",
                            onAnswer
                        )
                    }

                    return@execute

                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return@execute

                } catch (e: Exception) {
                    Log.e(TAG, "Attempt $attempt failed", e)

                    if (attempt < 3) {
                        try {
                            Thread.sleep(1500L * (1L shl (attempt - 1)))
                        } catch (_: InterruptedException) {
                            Thread.currentThread().interrupt()
                            return@execute
                        }
                    } else {
                        deliverAnswer(
                            "इंटरनेट या Google सर्वर में समस्या है। बाद में कोशिश करें",
                            onAnswer
                        )
                    }

                } finally {
                    connection?.disconnect()
                }
            }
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
        speechRecognizer?.destroy()
        speechRecognizer = null

        tts?.stop()
        tts?.shutdown()
        tts = null

        isTtsReady = false
        executor.shutdownNow()
    }
}
