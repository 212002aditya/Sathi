
package com.sathiai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var voice: VoiceAssistant
    private lateinit var statusText: TextView
    private lateinit var listenButton: Button
    private lateinit var profileImage: ImageView
    private lateinit var chatMessages: LinearLayout
    private lateinit var messageInput: EditText
    private lateinit var sendButton: Button

    private val bgColor = Color.rgb(8, 13, 18)
    private val cardColor = Color.rgb(17, 25, 32)
    private val accentColor = Color.rgb(65, 190, 165)
    private val mutedColor = Color.rgb(145, 160, 170)

    companion object {
        private const val MIC_PERMISSION = 101
        private const val PROFILE_REQUEST = 102
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        voice = VoiceAssistant(this)
        createDashboard()
    }

    private fun createDashboard() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
        }

        val scrollView = ScrollView(this).apply {
            isFillViewport = false
            setBackgroundColor(bgColor)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(24), dp(22), dp(16))
        }

        // HEADER
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val brand = TextView(this).apply {
            text = "SATHI AI"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }

        val profileFrame = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = ringBackground(Color.rgb(25, 210, 125))
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }

        profileImage = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_menu_camera)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = roundedBackground(cardColor, 50)
            clipToOutline = true
            setOnClickListener { chooseProfilePhoto() }
        }

        profileFrame.addView(
            profileImage,
            LinearLayout.LayoutParams(dp(46), dp(46))
        )

        header.addView(
            brand,
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        header.addView(profileFrame)
        content.addView(header)

        val profileHint = TextView(this).apply {
            text = "Tap profile to add your photo"
            textSize = 10f
            setTextColor(mutedColor)
            gravity = Gravity.END
        }
        content.addView(profileHint)

        // HEADING
        val heading = TextView(this).apply {
            text = "Your Personal\nAI Companion"
            textSize = 29f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setLineSpacing(dp(5).toFloat(), 1f)
        }

        content.addView(
            heading,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(28)
            }
        )

        val subtitle = TextView(this).apply {
            text = "A smarter way to interact with technology"
            textSize = 13f
            setTextColor(mutedColor)
            gravity = Gravity.CENTER
        }

        content.addView(
            subtitle,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(10)
            }
        )

        // AI ORB
        val orb = TextView(this).apply {
            text = "◉"
            textSize = 76f
            gravity = Gravity.CENTER
            setTextColor(accentColor)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(15, 31, 35))
                setStroke(dp(2), accentColor)
            }
        }

        content.addView(
            orb,
            LinearLayout.LayoutParams(dp(150), dp(150)).apply {
                topMargin = dp(25)
                gravity = Gravity.CENTER
            }
        )

        val ready = TextView(this).apply {
            text = "S A T H I   I S   R E A D Y"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accentColor)
            gravity = Gravity.CENTER
        }

        content.addView(
            ready,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(18)
            }
        )

        statusText = TextView(this).apply {
            text = "Talk or type your message"
            textSize = 14f
            setTextColor(mutedColor)
            gravity = Gravity.CENTER
        }

        content.addView(
            statusText,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(10)
            }
        )

        // VOICE BUTTON
        listenButton = Button(this).apply {
            text = "🎙   TAP TO SPEAK"
            textSize = 15f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(5, 20, 20))
            background = roundedBackground(accentColor, 30)
            setOnClickListener { checkMicPermission() }
        }

        content.addView(
            listenButton,
            LinearLayout.LayoutParams(-1, dp(56)).apply {
                topMargin = dp(18)
            }
        )

        // CHAT HEADING
        val chatTitle = TextView(this).apply {
            text = "◈   CHAT WITH SATHI"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accentColor)
        }

        content.addView(
            chatTitle,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(28)
                bottomMargin = dp(12)
            }
        )

        // CHAT AREA
        val chatCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = roundedBackground(cardColor, 18)
        }

        val chatScroll = ScrollView(this).apply {
            isFillViewport = false
            isVerticalScrollBarEnabled = true
        }

        chatMessages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // FIX 1: ScrollView child LayoutParams
        chatScroll.addView(
            chatMessages,
            FrameLayout.LayoutParams(-1, -2)
        )

        chatCard.addView(
            chatScroll,
            LinearLayout.LayoutParams(-1, dp(210))
        )

        content.addView(
            chatCard,
            LinearLayout.LayoutParams(-1, -2)
        )

        addMessage(
            "नमस्ते! मैं Sathi AI हूँ। आप मुझसे बोलकर या लिखकर बात कर सकते हैं।",
            false
        )

        // FEATURES
        val features = listOf(
            "◈   VOICE ASSISTANT" to "Talk naturally with Sathi",
            "⌘   SMART AI" to "Powered by Gemini AI",
            "◉   PRIVACY FIRST" to "Your assistant, your control"
        )

        features.forEach { item ->

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(12), dp(16), dp(12))
                background = roundedBackground(cardColor, 16)
            }

            val title = TextView(this).apply {
                text = item.first
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(accentColor)
            }

            val description = TextView(this).apply {
                text = item.second
                textSize = 12f
                setTextColor(mutedColor)
            }

            card.addView(title)
            card.addView(description)

            content.addView(
                card,
                LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(10)
                }
            )
        }

        val footer = TextView(this).apply {
            text = "SATHI AI  •  YOUR DIGITAL COMPANION"
            textSize = 10f
            setTextColor(Color.rgb(90, 110, 120))
            gravity = Gravity.CENTER
        }

        content.addView(
            footer,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(20)
                bottomMargin = dp(12)
            }
        )

        // FIX 2: Main ScrollView child LayoutParams
        scrollView.addView(
            content,
            FrameLayout.LayoutParams(-1, -2)
        )

        root.addView(
            scrollView,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        // TYPING BAR
        val inputBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(cardColor)
        }

        messageInput = EditText(this).apply {
            hint = "Type a message..."
            textSize = 14f
            setTextColor(Color.WHITE)
            setHintTextColor(mutedColor)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            maxLines = 3
            minLines = 1
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = roundedBackground(bgColor, 24)

            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    sendMessage()
                    true
                } else {
                    false
                }
            }
        }

        sendButton = Button(this).apply {
            text = "SEND"
            textSize = 12f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(bgColor)
            background = roundedBackground(accentColor, 24)
            setOnClickListener { sendMessage() }
        }

        inputBar.addView(
            messageInput,
            LinearLayout.LayoutParams(0, dp(50), 1f).apply {
                marginEnd = dp(8)
            }
        )

        inputBar.addView(
            sendButton,
            LinearLayout.LayoutParams(dp(78), dp(50))
        )

        root.addView(
            inputBar,
            LinearLayout.LayoutParams(-1, -2)
        )

        setContentView(root)
    }

    // SEND TYPED MESSAGE
    private fun sendMessage() {

        val question = messageInput.text.toString().trim()

        if (question.isEmpty()) {
            messageInput.error = "Message लिखिए"
            return
        }

        messageInput.setText("")

        addMessage(question, true)
        statusText.text = "Sathi is thinking..."

        sendButton.isEnabled = false

        voice.askText(question) { answer ->

            runOnUiThread {
                addMessage(answer, false)
                statusText.text = "Sathi is ready"
                sendButton.isEnabled = true
            }
        }
    }

    // ADD CHAT MESSAGE
    private fun addMessage(
        message: String,
        isUser: Boolean
    ) {

        val bubble = TextView(this).apply {

            text = if (isUser) {
                "You\n$message"
            } else {
                "Sathi AI\n$message"
            }

            textSize = 14f

            setTextColor(
                if (isUser) Color.WHITE else accentColor
            )

            setPadding(
                dp(14), dp(11), dp(14), dp(11)
            )

            background = roundedBackground(
                if (isUser) Color.rgb(28, 52, 58)
                else Color.rgb(25, 35, 40),
                16
            )
        }

        val params = LinearLayout.LayoutParams(
            -1,
            -2
        ).apply {
            bottomMargin = dp(10)
        }

        chatMessages.addView(bubble, params)
    }

    // PROFILE PHOTO
    private fun chooseProfilePhoto() {

        val intent = Intent(
            Intent.ACTION_OPEN_DOCUMENT
        ).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }

        startActivityForResult(intent, PROFILE_REQUEST)
    }

    @Deprecated("Use Activity Result API in a future update")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (
            requestCode == PROFILE_REQUEST &&
            resultCode == RESULT_OK
        ) {
            data?.data?.let { uri ->

                try {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }

                profileImage.setImageURI(uri)
            }
        }
    }

    // MICROPHONE PERMISSION
    private fun checkMicPermission() {

        if (
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startVoice()
        } else {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                MIC_PERMISSION
            )
        }
    }

    // VOICE INPUT
    private fun startVoice() {

        statusText.text = "Listening... Speak now"
        listenButton.isEnabled = false

        try {

            voice.startListening(
                { result ->

                    runOnUiThread {
                        addMessage(result, true)
                        statusText.text = "Sathi is thinking..."
                    }
                },
                { answer ->

                    runOnUiThread {
                        addMessage(answer, false)
                        statusText.text = "Sathi is ready"
                        listenButton.isEnabled = true
                    }
                }
            )

        } catch (e: Exception) {

            statusText.text =
                "Voice error: ${e.message ?: "Please try again"}"

            listenButton.isEnabled = true
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == MIC_PERMISSION) {

            if (
                grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                startVoice()
            } else {
                statusText.text =
                    "Microphone permission is required"
            }
        }
    }

    private fun ringBackground(color: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
    }

    private fun roundedBackground(
        color: Int,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (
            value * resources.displayMetrics.density
        ).toInt()
    }

    override fun onDestroy() {
        voice.stop()
        super.onDestroy()
    }
}
