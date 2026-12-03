package com.sathiai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var voice: VoiceAssistant
    private lateinit var statusText: TextView
    private lateinit var listenButton: Button
    private lateinit var profileImage: ImageView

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
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(24), dp(22), dp(24))
            setBackgroundColor(bgColor)
        }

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

        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(profileFrame)
        root.addView(header)

        val profileHint = TextView(this).apply {
            text = "Tap profile to add your photo"
            textSize = 10f
            setTextColor(mutedColor)
            gravity = Gravity.END
        }
        root.addView(profileHint)

        val heading = TextView(this).apply {
            text = "Your Personal\nAI Companion"
            textSize = 29f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setLineSpacing(dp(5).toFloat(), 1f)
        }
        root.addView(
            heading,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(38)
            }
        )

        val subtitle = TextView(this).apply {
            text = "A smarter way to interact with technology"
            textSize = 13f
            setTextColor(mutedColor)
            gravity = Gravity.CENTER
        }
        root.addView(
            subtitle,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(12)
            }
        )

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
        root.addView(
            orb,
            LinearLayout.LayoutParams(dp(180), dp(180)).apply {
                topMargin = dp(38)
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
        root.addView(
            ready,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(22)
            }
        )

        statusText = TextView(this).apply {
            text = "Tap below and talk to Sathi"
            textSize = 14f
            setTextColor(mutedColor)
            gravity = Gravity.CENTER
        }
        root.addView(
            statusText,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(12)
            }
        )

        listenButton = Button(this).apply {
            text = "🎙   TAP TO SPEAK"
            textSize = 15f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(5, 20, 20))
            background = roundedBackground(accentColor, 30)
            setOnClickListener { checkMicPermission() }
        }
        root.addView(
            listenButton,
            LinearLayout.LayoutParams(-1, dp(58)).apply {
                topMargin = dp(25)
            }
        )

        val section = TextView(this).apply {
            text = "YOUR AI CONTROL CENTER"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(mutedColor)
            gravity = Gravity.CENTER
        }
        root.addView(
            section,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(32)
                bottomMargin = dp(14)
            }
        )

        val features = listOf(
            "◈   VOICE ASSISTANT" to "Talk naturally with Sathi",
            "⌘   SMART AI" to "Powered by Gemini AI",
            "◉   PRIVACY FIRST" to "Your assistant, your control"
        )

        features.forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(14), dp(18), dp(14))
                background = roundedBackground(cardColor, 18)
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

            root.addView(
                card,
                LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(10)
                }
            )
        }

        val footer = TextView(this).apply {
            text = "SATHI AI  •  YOUR DIGITAL COMPANION"
            textSize = 10f
            setTextColor(Color.rgb(90, 110, 120))
            gravity = Gravity.CENTER
        }
        root.addView(
            footer,
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(12)
            }
        )

        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(bgColor)
            addView(
                root,
                android.view.ViewGroup.LayoutParams(-1, -2)
            )
        }

        setContentView(scrollView)
    }

    private fun chooseProfilePhoto() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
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

        if (requestCode == PROFILE_REQUEST &&
            resultCode == RESULT_OK
        ) {
            data?.data?.let { uri: Uri ->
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

    private fun checkMicPermission() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED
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
        listenButton.isEnabled = false

        try {
            voice.startListening { result ->
                runOnUiThread {
                    statusText.text = result
                    listenButton.isEnabled = true
                }
            }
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
            if (grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                startVoice()
            } else {
                statusText.text = "Microphone permission is required"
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
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        voice.stop()
        super.onDestroy()
    }
}
