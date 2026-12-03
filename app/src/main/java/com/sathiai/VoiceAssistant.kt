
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
            isTtsReady = result != TextToSpeech.LANG_MISSING_DATA &&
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
            speak("Gemini API key नहीं मिली। बिल्ड सेटिंग चेक करें")
            return
        }

        speak("एक मिनट, मैं सोच रहा हूँ")

        executor.execute {
            var connection: HttpURLConnection? = null

            try {
                val url = URL(
                    "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
                )

                connection =
                    (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 20000
                        readTimeout = 30000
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
                                "जवाब संक्षिप्त और उपयोगी रखो। " +
                                "यूज़र का सवाल: $question"
                    )
                )

                val contents = JSONArray().put(
                    JSONObject().put("parts", parts)
                )

                val requestBody = JSONObject()
                    .put("contents", contents)

                connection.outputStream.use { output ->
                    output.write(
                        requestBody.toString().toByteArray(Charsets.UTF_8)
                    )
                }

                val responseCode = connection.responseCode

                val responseText = if (responseCode in 200..299) {
                    connection.inputStream.bufferedReader().use {
                        it.readText()
                    }
                } else {
                    connection.errorStream?.bufferedReader()?.use {
                        it.readText()
                    } ?: "API error: $responseCode"
                }

                if (responseCode !in 200..299) {
                    Log.e("SATHI_GEMINI", responseText)
                    mainHandler.post {
                        speak("Gemini से जवाब नहीं मिला। कृपया बाद में कोशिश करें")
                    }
                    return@execute
                }

                val jsonResponse = JSONObject(responseText)

                val answer = jsonResponse
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .optString("text", "")

                if (answer.isNotBlank()) {
                    speak(answer)
                } else {
                    speak("मुझे इस सवाल का जवाब नहीं मिला")
                }

            } catch (e: Exception) {
                Log.e("SATHI_GEMINI", "Gemini request failed", e)
                speak("इंटरनेट या सर्वर में समस्या है। फिर से कोशिश करें")
            } finally {
                connection?.disconnect()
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
