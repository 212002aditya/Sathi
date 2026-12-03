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
        }
    }

    fun speak(message: String) {
        mainHandler.post {
            if (isTtsReady) {
                tts?.speak(
                    message,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "SATHI_AI"
                )
            }
        }
    }

    fun startListening(onResult: (String) -> Unit) {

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
                        askGemini(spokenText)
                    } else {
                        speak("मुझे आपकी आवाज समझ नहीं आई")
                    }
                }

                override fun onReadyForSpeech(params: Bundle?) {}

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    Log.e(
                        "SATHI_SPEECH",
                        "Speech recognition error: $error"
                    )

                    speak("आवाज पहचानने में समस्या हुई, दोबारा बोलिए")
                }

                override fun onPartialResults(partialResults: Bundle?) {}

                override fun onEvent(eventType: Int, params: Bundle?) {}
            }
        )

        speechRecognizer?.startListening(intent)
    }

    private fun askGemini(question: String) {

        val apiKey = BuildConfig.GEMINI_API_KEY

        if (apiKey.isBlank()) {
            speak("Gemini API Key नहीं मिली। बिल्ड सेटिंग चेक करें")
            return
        }

        speak("एक मिनट, मैं सोच रहा हूँ")

        executor.execute {

            for (attempt in 1..3) {

                var connection: HttpURLConnection? = null

                try {

                    val url = URL(
                        "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"
                    )

                    connection =
                        (url.openConnection() as HttpURLConnection).apply {

                            requestMethod = "POST"

                            connectTimeout = 20000
                            readTimeout = 45000

                            doOutput = true

                            setRequestProperty(
                                "Content-Type",
                                "application/json"
                            )

                            setRequestProperty(
                                "x-goog-api-key",
                                apiKey
                            )
                        }

                    val parts = JSONArray().put(
                        JSONObject().put(
                            "text",
                            "तुम Sathi AI नाम के हिंदी वॉइस असिस्टेंट हो। " +
                            "सरल, स्पष्ट और बातचीत वाली हिंदी में जवाब दो। " +
                            "जवाब उपयोगी और संक्षिप्त रखो। " +
                            "यूज़र का सवाल: $question"
                        )
                    )

                    val contents = JSONArray().put(
                        JSONObject().put(
                            "parts",
                            parts
                        )
                    )

                    val requestBody = JSONObject()
                        .put("contents", contents)

                    connection.outputStream.use { output ->
                        output.write(
                            requestBody.toString()
                                .toByteArray(Charsets.UTF_8)
                        )
                    }

                    val responseCode = connection.responseCode

                    val responseText =
                        if (responseCode in 200..299) {

                            connection.inputStream
                                .bufferedReader()
                                .use { it.readText() }

                        } else {

                            connection.errorStream
                                ?.bufferedReader()
                                ?.use { it.readText() }
                                ?: ""
                        }

                    // Server error पर दोबारा कोशिश
                    if (
                        responseCode in listOf(500, 502, 503) &&
                        attempt < 3
                    ) {

                        Log.w(
                            "SATHI_GEMINI",
                            "Server Error $responseCode. Retry $attempt"
                        )

                        Thread.sleep(
                            1500L * (1L shl (attempt - 1))
                        )

                        continue
                    }

                    if (responseCode !in 200..299) {

                        Log.e(
                            "SATHI_GEMINI",
                            "HTTP $responseCode: $responseText"
                        )

                        val errorMessage = when (responseCode) {

                            400 ->
                                "रिक्वेस्ट में गलती है। Error 400"

                            401 ->
                                "API Key सही नहीं है। Error 401"

                            403 ->
                                "Gemini API की अनुमति नहीं मिली। Error 403"

                            404 ->
                                "Gemini मॉडल नहीं मिला। Error 404"

                            429 ->
                                "API की इस्तेमाल सीमा पूरी हो गई है। Error 429"

                            503 ->
                                "Google सर्वर अभी व्यस्त है। कुछ देर बाद कोशिश करें। Error 503"

                            500, 502 ->
                                "Google सर्वर में समस्या है। Error $responseCode"

                            else ->
                                "Gemini से कनेक्शन में Error $responseCode आया है"
                        }

                        speak(errorMessage)
                        return@execute
                    }

                    val jsonResponse = JSONObject(responseText)

                    val candidates =
                        jsonResponse.optJSONArray("candidates")

                    val answer = candidates
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.let { responseParts ->

                            (0 until responseParts.length())
                                .mapNotNull {
                                    responseParts.optJSONObject(it)
                                        ?.optString("text")
                                }
                                .filter {
                                    it.isNotBlank()
                                }
                                .joinToString(" ")
                        } ?: ""

                    if (answer.isNotBlank()) {

                        speak(answer)

                    } else {

                        Log.e(
                            "SATHI_GEMINI",
                            "Empty response: $responseText"
                        )

                        speak("Gemini से खाली जवाब मिला। दोबारा पूछिए")
                    }

                    return@execute

                } catch (e: InterruptedException) {

                    Thread.currentThread().interrupt()
                    return@execute

                } catch (e: Exception) {

                    Log.e(
                        "SATHI_GEMINI",
                        "Attempt $attempt failed",
                        e
                    )

                    if (attempt < 3) {

                        try {
                            Thread.sleep(
                                1500L * (1L shl (attempt - 1))
                            )
                        } catch (interrupted: InterruptedException) {

                            Thread.currentThread().interrupt()
                            return@execute
                        }

                    } else {

                        speak(
                            "इंटरनेट या Google सर्वर में समस्या है। बाद में फिर कोशिश करें"
                        )
                    }

                } finally {

                    connection?.disconnect()
                }
            }
        }
    }

    fun stop() {

        speechRecognizer?.destroy()
        speechRecognizer = null

        tts?.stop()
        tts?.shutdown()
        tts = null

        executor.shutdownNow()
    }
}
