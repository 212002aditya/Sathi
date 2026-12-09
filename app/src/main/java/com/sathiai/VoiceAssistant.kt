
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
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent"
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

            if (!isTtsReady) {
                Log.e(TAG, "Hindi TTS language unavailable")
            }
        } else {
            Log.e(TAG, "TextToSpeech initialization failed")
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
            } else {
                Log.e(TAG, "TTS is not ready")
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

                    Log.e(TAG, "Speech recognition error: $error")

                    speak(
                        "आवाज पहचानने में समस्या हुई, दोबारा बोलिए"
                    )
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

                    val url = URL(API_URL)

                    connection =
                        (url.openConnection() as HttpURLConnection).apply {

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
                        "तुम Sathi AI नाम के हिंदी वॉइस असिस्टेंट हो। " +
                        "हमेशा सरल, स्पष्ट और स्वाभाविक हिंदी में जवाब दो। " +
                        "यूज़र से दोस्त की तरह बातचीत करो। " +
                        "जहाँ जरूरी हो वहाँ विस्तार से समझाओ, " +
                        "अन्यथा जवाब संक्षिप्त रखो। " +
                        "यूज़र का सवाल: $question"

                    val parts = JSONArray().put(
                        JSONObject().put(
                            "text",
                            prompt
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

                    // Temporary server errors: retry
                    if (
                        responseCode in listOf(
                            429, 500, 502, 503, 504
                        ) &&
                        attempt < 3
                    ) {

                        Log.w(
                            TAG,
                            "HTTP $responseCode. Retry $attempt"
                        )

                        Thread.sleep(
                            1500L * (1L shl (attempt - 1))
                        )

                        continue
                    }

                    // HTTP error handling
                    if (responseCode !in 200..299) {

                        Log.e(
                            TAG,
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

                            500, 502, 503, 504 ->
                                "Google सर्वर में समस्या है। कुछ देर बाद कोशिश करें। Error $responseCode"

                            else ->
                                "Gemini कनेक्शन में Error $responseCode आया है"
                        }

                        speak(errorMessage)
                        return@execute
                    }

                    // Parse Gemini response
                    val jsonResponse = JSONObject(responseText)

                    val candidates =
                        jsonResponse.optJSONArray("candidates")

                    val candidate =
                        candidates?.optJSONObject(0)

                    val responseParts =
                        candidate
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")

                    val answer = responseParts?.let { array ->

                        (0 until array.length())
                            .mapNotNull { index ->
                                array.optJSONObject(index)
                                    ?.optString("text")
                                    ?.takeIf { it.isNotBlank() }
                            }
                            .joinToString(" ")

                    } ?: ""

                    if (answer.isNotBlank()) {

                        Log.d(TAG, "Gemini response received")

                        speak(answer)

                    } else {

                        Log.e(
                            TAG,
                            "Empty response: $responseText"
                        )

                        val blockReason = jsonResponse
                            .optJSONObject("promptFeedback")
                            ?.optString("blockReason")

                        if (!blockReason.isNullOrBlank()) {
                            speak("यह सवाल सुरक्षा कारणों से स्वीकार नहीं हुआ")
                        } else {
                            speak("Gemini से जवाब नहीं मिला। दोबारा पूछिए")
                        }
                    }

                    return@execute

                } catch (e: InterruptedException) {

                    Thread.currentThread().interrupt()
                    return@execute

                } catch (e: Exception) {

                    Log.e(
                        TAG,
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

        isTtsReady = false

        executor.shutdownNow()
    }
}
