
package com.sathiai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.animation.ValueAnimator
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.sin

class MainActivity : Activity() {

    private lateinit var voice: VoiceAssistant
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var chatScroll: ScrollView

    private var profileUri = ""
    private var currentScreen = "Home"
    private var currentSessionId = 0L

    private val preferences by lazy {
        getSharedPreferences("sathi_data", MODE_PRIVATE)
    }

    private val sessions = mutableListOf<ChatSession>()

    private val bg = Color.rgb(8, 13, 18)
    private val card = Color.rgb(17, 25, 32)
    private val accent = Color.rgb(65, 190, 165)
    private val muted = Color.rgb(145, 160, 170)
    private val white = Color.WHITE

    companion object {
        private const val MIC_PERMISSION = 101
        private const val PROFILE_REQUEST = 102
    }

    data class ChatMessage(
        val text: String,
        val isUser: Boolean
    )

    data class ChatSession(
        val id: Long,
        var title: String,
        val messages: MutableList<ChatMessage>
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        voice = VoiceAssistant(this)

        profileUri = preferences.getString("profile_uri", "") ?: ""

        loadHistory()
        currentSessionId = preferences.getLong("current_session", 0L)

        showScreen("Home")
    }

    // MAIN SCREEN

    private fun showScreen(screen: String) {

        currentScreen = screen

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        addHeader()

        chatScroll = ScrollView(this).apply {
            isFillViewport = false
            isVerticalScrollBarEnabled = false
        }

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(22))
        }

        chatScroll.addView(
            content,
            FrameLayout.LayoutParams(-1, -2)
        )

        root.addView(
            chatScroll,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        when (screen) {
            "Home" -> buildHome()
            "Chat" -> buildChat()
            "Voice" -> buildVoice()
            "History" -> buildHistory()
            "Profile" -> buildProfile()
            "Settings" -> buildSettings()
        }

        if (screen == "Chat") {
            addChatComposer()
            chatScroll.post {
                chatScroll.fullScroll(View.FOCUS_DOWN)
            }
        }

        addBottomNavigation()
        setContentView(root)
    }

    // HEADER

    private fun addHeader() {

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(12), dp(16), dp(12))
            setBackgroundColor(card)
        }

        val brand = TextView(this).apply {
            text = "SATHI AI"
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(white)
            letterSpacing = 0.08f
        }

        val settings = TextView(this).apply {
            text = "⚙"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(accent)
            setPadding(dp(12), dp(5), dp(5), dp(5))
            setOnClickListener {
                showScreen("Settings")
            }
        }

        header.addView(
            brand,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        header.addView(settings)

        root.addView(
            header,
            LinearLayout.LayoutParams(-1, -2)
        )
    }

    // HOME

    private fun buildHome() {

        addText(
            "Namaste!",
            29f,
            white,
            true,
            Gravity.CENTER,
            12
        )

        addText(
            "Main Sathi AI hoon, aapka digital dost.",
            13f,
            muted,
            false,
            Gravity.CENTER,
            7
        )

        val orb = IdleRobotView(this)

        content.addView(
            orb,
            LinearLayout.LayoutParams(dp(155), dp(155)).apply {
                gravity = Gravity.CENTER
                topMargin = dp(24)
                bottomMargin = dp(15)
            }
        )

        addText(
            "S A T H I   I S   R E A D Y",
            12f,
            accent,
            true,
            Gravity.CENTER,
            8
        )

        addText(
            "Your personal AI companion",
            12f,
            muted,
            false,
            Gravity.CENTER,
            6
        )

        addActionCard(
            "◈   VOICE ASSISTANT",
            "Talk naturally with Sathi"
        ) {
            showScreen("Voice")
        }

        addActionCard(
            "⌘   CHAT WITH SATHI",
            "Type a message and get an answer"
        ) {
            showScreen("Chat")
        }

        addActionCard(
            "▤   CHAT HISTORY",
            "Open your previous conversations"
        ) {
            showScreen("History")
        }

        addActionCard(
            "●   MY PROFILE",
            "Manage your profile"
        ) {
            showScreen("Profile")
        }

        addText(
            "SATHI AI  •  YOUR DIGITAL COMPANION",
            10f,
            muted,
            true,
            Gravity.CENTER,
            22
        )
    }

    // CHATGPT STYLE CHAT SCREEN

    private fun buildChat() {

        val session = getCurrentSession()

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = session.title.ifBlank { "New chat" }
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(white)
        }

        titleRow.addView(
            title,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val newChat = TextView(this).apply {
            text = "+ New"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(bg)
            setPadding(dp(14), dp(9), dp(14), dp(9))
            background = rounded(accent, 22)

            setOnClickListener {
                currentSessionId = 0L
                preferences.edit()
                    .putLong("current_session", 0L)
                    .apply()

                showScreen("Chat")
            }
        }

        titleRow.addView(newChat)
        content.addView(titleRow)

        addText(
            "Namaste! Main Sathi AI hoon. Aap kya jaana chahte hain?",
            13f,
            muted,
            false,
            Gravity.START,
            10
        )

        if (session.messages.isEmpty()) {

            val welcome = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(18), dp(26), dp(18), dp(26))
                background = rounded(card, 20)
            }

            val mark = TextView(this).apply {
                text = "✦"
                textSize = 34f
                gravity = Gravity.CENTER
                setTextColor(accent)
            }

            val welcomeText = TextView(this).apply {
                text = "Ask me anything"
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(white)
            }

            val hint = TextView(this).apply {
                text = "Type a message below or use the microphone."
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(muted)
            }

            welcome.addView(mark)
            welcome.addView(welcomeText)
            welcome.addView(hint)

            content.addView(
                welcome,
                LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(28)
                }
            )

        } else {

            session.messages.forEach {
                addMessageBubble(it)
            }
        }
    }

    // FIXED BOTTOM CHAT COMPOSER

    private fun addChatComposer() {

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(7), dp(8), dp(7))
            background = rounded(card, 24)
        }

        val input = EditText(this).apply {

            hint = "Message Sathi..."
            textSize = 14f

            setTextColor(white)
            setHintTextColor(muted)

            setPadding(dp(10), dp(8), dp(8), dp(8))
            background = rounded(bg, 18)

            minLines = 1
            maxLines = 4

            imeOptions = EditorInfo.IME_ACTION_SEND

            inputType =
                android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE

            setOnEditorActionListener { _, actionId, _ ->

                if (actionId == EditorInfo.IME_ACTION_SEND) {

                    val question = text.toString().trim()

                    if (question.isNotEmpty()) {
                        setText("")
                        sendQuestion(question)
                    }

                    true
                } else {
                    false
                }
            }
        }

        composer.addView(
            input,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val mic = TextView(this).apply {

            text = "🎙"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(accent)

            setPadding(dp(9), dp(8), dp(9), dp(8))

            setOnClickListener {
                showScreen("Voice")
                checkMicPermission()
            }
        }

        composer.addView(
            mic,
            LinearLayout.LayoutParams(dp(42), dp(46))
        )

        val send = TextView(this).apply {

            text = "➤"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(bg)
            background = rounded(accent, 50)

            setOnClickListener {

                val question = input.text.toString().trim()

                if (question.isNotEmpty()) {
                    input.setText("")
                    sendQuestion(question)
                } else {
                    input.error = "Pehle message likhiye"
                }
            }
        }

        composer.addView(
            send,
            LinearLayout.LayoutParams(dp(42), dp(42))
        )

        root.addView(
            composer,
            LinearLayout.LayoutParams(-1, -2).apply {
                leftMargin = dp(12)
                rightMargin = dp(12)
                topMargin = dp(7)
                bottomMargin = dp(7)
            }
        )
    }

    // SEND MESSAGE

    private fun sendQuestion(question: String) {

        val session = getCurrentSession()
        val sessionId = session.id

        if (session.messages.isEmpty()) {
            session.title = question.take(35)
        }

        session.messages.add(
            ChatMessage(question, true)
        )

        saveHistory()
        showScreen("Chat")

        voice.askText(question) { answer ->

            runOnUiThread {

                val target = sessions.find {
                    it.id == sessionId
                }

                if (target != null) {

                    target.messages.add(
                        ChatMessage(answer, false)
                    )

                    saveHistory()

                    if (
                        currentScreen == "Chat" &&
                        currentSessionId == sessionId
                    ) {
                        showScreen("Chat")
                    } else {
                        Toast.makeText(
                            this,
                            "Sathi ka jawab aa gaya",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    // MESSAGE BUBBLES

    private fun addMessageBubble(message: ChatMessage) {

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL

            gravity = if (message.isUser) {
                Gravity.END
            } else {
                Gravity.START
            }

            setPadding(dp(2), dp(4), dp(2), dp(4))
        }

        val bubble = TextView(this).apply {

            text = (if (message.isUser) "You" else "Sathi AI") +
                "\n" + message.text

            textSize = 14f

            setTextColor(
                if (message.isUser) white
                else Color.rgb(230, 239, 239)
            )

            setPadding(dp(14), dp(11), dp(14), dp(11))

            background = rounded(
                if (message.isUser)
                    Color.rgb(28, 65, 65)
                else
                    Color.rgb(25, 35, 42),
                18
            )
        }

        row.addView(
            bubble,
            LinearLayout.LayoutParams(
                (resources.displayMetrics.widthPixels * 0.78f).toInt(),
                -2
            )
        )

        content.addView(
            row,
            LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(5)
            }
        )
    }

    // VOICE

    private fun buildVoice() {

        addText(
            "Voice Assistant",
            24f,
            white,
            true,
            Gravity.CENTER,
            15
        )

        content.addView(
            IdleRobotView(this),
            LinearLayout.LayoutParams(dp(155), dp(155)).apply {
                gravity = Gravity.CENTER
                topMargin = dp(22)
                bottomMargin = dp(20)
            }
        )

        statusText = TextView(this).apply {
            text = "Tap below and speak"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(muted)
        }

        content.addView(statusText)

        addActionCard(
            "🎙   TAP TO SPEAK",
            "Sathi aapki baat sunega"
        ) {
            checkMicPermission()
        }

        addActionCard(
            "◈   OPEN CHAT",
            "Type karke baat karein"
        ) {
            showScreen("Chat")
        }
    }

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

    private fun startVoice() {

        statusText.text = "Listening... Speak now"

        try {

            voice.startListening(

                { result ->

                    runOnUiThread {

                        val session = getCurrentSession()

                        if (session.messages.isEmpty()) {
                            session.title = result.take(35)
                        }

                        session.messages.add(
                            ChatMessage(result, true)
                        )

                        saveHistory()
                        statusText.text = "Sathi is thinking..."
                    }
                },

                { answer ->

                    runOnUiThread {

                        getCurrentSession().messages.add(
                            ChatMessage(answer, false)
                        )

                        saveHistory()
                        statusText.text = "Sathi is ready"
                    }
                }
            )

        } catch (e: Exception) {
            statusText.text = "Voice error: ${e.message}"
        }
    }

    // HISTORY

    private fun buildHistory() {

        addText(
            "Chat History",
            24f,
            white,
            true,
            Gravity.START,
            12
        )

        if (sessions.isEmpty()) {

            addText(
                "Abhi koi purani chat nahi hai.",
                14f,
                muted,
                false,
                Gravity.CENTER,
                30
            )

        } else {

            sessions.asReversed().forEach { session ->

                addActionCard(
                    "◈   ${session.title}",
                    "${session.messages.size} messages"
                ) {
                    currentSessionId = session.id

                    preferences.edit()
                        .putLong("current_session", currentSessionId)
                        .apply()

                    showScreen("Chat")
                }
            }

            addActionCard(
                "CLEAR ALL HISTORY",
                "Delete all saved conversations"
            ) {
                clearHistory()
            }
        }
    }

    private fun clearHistory() {

        sessions.clear()
        currentSessionId = 0L
        saveHistory()

        Toast.makeText(
            this,
            "Chat history cleared",
            Toast.LENGTH_SHORT
        ).show()

        showScreen("History")
    }

    // PROFILE

    private fun buildProfile() {

        addText(
            "My Profile",
            25f,
            white,
            true,
            Gravity.CENTER,
            18
        )

        val image = ImageView(this).apply {

            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(card, 80)
            clipToOutline = true

            if (profileUri.isNotEmpty()) {
                try {
                    setImageURI(android.net.Uri.parse(profileUri))
                } catch (_: Exception) {
                    setImageResource(android.R.drawable.ic_menu_camera)
                }
            } else {
                setImageResource(android.R.drawable.ic_menu_camera)
            }

            setOnClickListener {
                chooseProfilePhoto()
            }
        }

        content.addView(
            image,
            LinearLayout.LayoutParams(dp(120), dp(120)).apply {
                gravity = Gravity.CENTER
                topMargin = dp(20)
            }
        )

        addActionCard(
            "📷   CHANGE PROFILE PHOTO",
            "Gallery se photo select karein"
        ) {
            chooseProfilePhoto()
        }

        addText(
            "Sathi AI User",
            18f,
            white,
            true,
            Gravity.CENTER,
            22
        )

        addText(
            "Your Personal AI Companion",
            13f,
            muted,
            false,
            Gravity.CENTER,
            8
        )
    }

    private fun chooseProfilePhoto() {

        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }

        startActivityForResult(intent, PROFILE_REQUEST)
    }

    @Deprecated("Legacy activity result callback")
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

                profileUri = uri.toString()

                preferences.edit()
                    .putString("profile_uri", profileUri)
                    .apply()

                showScreen("Profile")
            }
        }
    }

    // SETTINGS

    private fun buildSettings() {

        addText(
            "Settings",
            25f,
            white,
            true,
            Gravity.START,
            15
        )

        addActionCard(
            "◈   CHAT HISTORY",
            "Manage saved conversations"
        ) {
            showScreen("History")
        }

        addActionCard(
            "●   PROFILE",
            "Change your profile photo"
        ) {
            showScreen("Profile")
        }

        addActionCard(
            "ℹ   ABOUT SATHI AI",
            "Your personal digital companion"
        ) {
            Toast.makeText(
                this,
                "Sathi AI - Your Personal AI Companion",
                Toast.LENGTH_LONG
            ).show()
        }

        addActionCard(
            "PRIVACY",
            "Chat history is stored locally on this device"
        ) {
            Toast.makeText(
                this,
                "Your saved chat history is stored on this device.",
                Toast.LENGTH_LONG
            ).show()
        }

        addActionCard(
            "CLEAR CHAT HISTORY",
            "Delete all saved conversations"
        ) {
            clearHistory()
        }

        addText(
            "Version 1.0",
            12f,
            muted,
            false,
            Gravity.CENTER,
            25
        )
    }

    // BOTTOM NAVIGATION

    private fun addBottomNavigation() {

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(card)
            setPadding(dp(4), dp(5), dp(4), dp(5))
        }

        val items = listOf(
            "Home" to "⌂",
            "Chat" to "◇",
            "Voice" to "◉",
            "History" to "▤",
            "Profile" to "●"
        )

        items.forEach { item ->

            val selected = currentScreen == item.first

            val itemLayout = LinearLayout(this).apply {

                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true

                setPadding(dp(2), dp(4), dp(2), dp(4))

                setOnClickListener {
                    showScreen(item.first)
                }
            }

            val icon = TextView(this).apply {
                text = item.second
                textSize = 21f
                gravity = Gravity.CENTER
                setTextColor(if (selected) accent else muted)
                typeface = Typeface.DEFAULT_BOLD
            }

            val label = TextView(this).apply {
                text = item.first
                textSize = 10f
                gravity = Gravity.CENTER
                setTextColor(if (selected) accent else muted)

                typeface = if (selected) {
                    Typeface.DEFAULT_BOLD
                } else {
                    Typeface.DEFAULT
                }

                maxLines = 1
            }

            itemLayout.addView(
                icon,
                LinearLayout.LayoutParams(-1, dp(25))
            )

            itemLayout.addView(
                label,
                LinearLayout.LayoutParams(-1, dp(18))
            )

            nav.addView(
                itemLayout,
                LinearLayout.LayoutParams(0, dp(48), 1f)
            )
        }

        root.addView(
            nav,
            LinearLayout.LayoutParams(-1, -2)
        )
    }

    // HISTORY STORAGE

    private fun getCurrentSession(): ChatSession {

        if (currentSessionId != 0L) {

            sessions.find {
                it.id == currentSessionId
            }?.let {
                return it
            }
        }

        val session = ChatSession(
            System.currentTimeMillis(),
            "New Conversation",
            mutableListOf()
        )

        sessions.add(session)
        currentSessionId = session.id

        saveHistory()

        return session
    }

    private fun saveHistory() {

        val array = JSONArray()

        sessions.forEach { session ->

            val obj = JSONObject()

            obj.put("id", session.id)
            obj.put("title", session.title)

            val messages = JSONArray()

            session.messages.forEach { message ->

                val msg = JSONObject()

                msg.put("text", message.text)
                msg.put("user", message.isUser)

                messages.put(msg)
            }

            obj.put("messages", messages)
            array.put(obj)
        }

        preferences.edit()
            .putString("history", array.toString())
            .putLong("current_session", currentSessionId)
            .apply()
    }

    private fun loadHistory() {

        sessions.clear()

        try {

            val saved = preferences.getString("history", "[]") ?: "[]"
            val array = JSONArray(saved)

            for (i in 0 until array.length()) {

                val obj = array.getJSONObject(i)

                val messages = mutableListOf<ChatMessage>()
                val messageArray = obj.getJSONArray("messages")

                for (j in 0 until messageArray.length()) {

                    val msg = messageArray.getJSONObject(j)

                    messages.add(
                        ChatMessage(
                            msg.getString("text"),
                            msg.getBoolean("user")
                        )
                    )
                }

                sessions.add(
                    ChatSession(
                        obj.getLong("id"),
                        obj.getString("title"),
                        messages
                    )
                )
            }

        } catch (_: Exception) {
            sessions.clear()
        }
    }

    // UI HELPERS

    private fun addText(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean,
        gravity: Int,
        top: Int
    ) {

        val text = TextView(this).apply {

            this.text = value
            textSize = size
            setTextColor(color)
            this.gravity = gravity

            if (bold) {
                typeface = Typeface.DEFAULT_BOLD
            }
        }

        content.addView(
            text,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(top)
            }
        )
    }

    private fun addActionCard(
        title: String,
        description: String,
        action: () -> Unit
    ) {

        val box = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(13), dp(16), dp(13))
            background = rounded(card, 16)

            isClickable = true
            isFocusable = true

            setOnClickListener {
                action()
            }
        }

        val heading = TextView(this).apply {
            text = title
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
        }

        val detail = TextView(this).apply {
            text = description
            textSize = 12f
            setTextColor(muted)
        }

        box.addView(heading)
        box.addView(detail)

        content.addView(
            box,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(10)
            }
        )
    }

    private fun makeButton(
        title: String,
        action: () -> Unit
    ): Button {

        return Button(this).apply {

            text = title
            textSize = 13f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD

            setTextColor(bg)
            background = rounded(accent, 24)

            setOnClickListener {
                action()
            }
        }
    }

    private fun rounded(
        color: Int,
        radius: Int
    ): GradientDrawable {

        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    // PERMISSION RESULT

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

                Toast.makeText(
                    this,
                    "Microphone permission is required",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onBackPressed() {

        if (currentScreen == "Home") {
            super.onBackPressed()
        } else {
            showScreen("Home")
        }
    }

    override fun onDestroy() {

        if (::voice.isInitialized) {
            voice.stop()
        }

        super.onDestroy()
    }
}

// IDLE ROBOT ANIMATION

class IdleRobotView(
    context: android.content.Context
) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var animation = 0f

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {

        duration = 3000
        repeatCount = ValueAnimator.INFINITE

        addUpdateListener {
            animation = it.animatedValue as Float
            invalidate()
        }
    }

    private val teal = Color.rgb(65, 220, 190)
    private val dark = Color.rgb(8, 20, 25)

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()

        if (!animator.isStarted) {
            animator.start()
        }
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {

        super.onDraw(canvas)

        val cx = width / 2f
        val cy = height / 2f

        val radius = minOf(width, height) * 0.46f

        val pulse = 1f + 0.025f *
            sin(animation * PI * 2).toFloat()

        // OUTER GLOW

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.color = teal
        paint.alpha = 65

        canvas.drawCircle(
            cx,
            cy,
            radius * pulse,
            paint
        )

        paint.strokeWidth = 2f
        paint.alpha = 170

        canvas.drawCircle(
            cx,
            cy,
            radius * 0.86f,
            paint
        )

        // ROBOT HEAD

        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(18, 65, 67)

        canvas.drawRoundRect(
            cx - radius * 0.65f,
            cy - radius * 0.48f,
            cx + radius * 0.65f,
            cy + radius * 0.48f,
            radius * 0.35f,
            radius * 0.35f,
            paint
        )

        // FACE SCREEN

        paint.color = dark

        canvas.drawRoundRect(
            cx - radius * 0.53f,
            cy - radius * 0.37f,
            cx + radius * 0.53f,
            cy + radius * 0.37f,
            radius * 0.28f,
            radius * 0.28f,
            paint
        )

        // ANTENNA

        paint.color = teal
        paint.strokeWidth = 3f

        canvas.drawLine(
            cx,
            cy - radius * 0.48f,
            cx,
            cy - radius * 0.69f,
            paint
        )

        canvas.drawCircle(
            cx,
            cy - radius * 0.73f,
            radius * 0.065f,
            paint
        )

        // BLINKING EYES

        val blink = when {
            animation in 0.42f..0.49f -> 0.12f
            animation in 0.51f..0.57f -> 0.12f
            else -> 1f
        }

        val eyeY = cy - radius * 0.04f
        val eyeRadius = radius * 0.105f

        paint.color = teal

        canvas.save()
        canvas.scale(1f, blink, cx, eyeY)

        canvas.drawCircle(
            cx - radius * 0.27f,
            eyeY,
            eyeRadius,
            paint
        )

        canvas.drawCircle(
            cx + radius * 0.27f,
            eyeY,
            eyeRadius,
            paint
        )

        canvas.restore()

        // SMILING MOUTH

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3.5f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = teal

        val smile = Path().apply {

            moveTo(
                cx - radius * 0.13f,
                cy + radius * 0.19f
            )

            quadTo(
                cx,
                cy + radius * 0.34f,
                cx + radius * 0.13f,
                cy + radius * 0.19f
            )
        }

        canvas.drawPath(smile, paint)

        paint.style = Paint.Style.FILL
    }
}
