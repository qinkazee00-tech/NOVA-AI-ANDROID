
package com.nova.ai

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

class NovaChatPanel(
    context: Context,
    private val onClose: () -> Unit
) : LinearLayout(context) {

    private lateinit var messages: LinearLayout
    private lateinit var input: EditText
    private lateinit var sendButton: Button
    private lateinit var scrollView: ScrollView

    private val purple = Color.rgb(160, 95, 255)
    private val backgroundColor = Color.rgb(17, 13, 28)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(
        color: Int,
        radius: Int
    ) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    init {
        orientation = VERTICAL
        setPadding(dp(14), dp(14), dp(14), dp(14))
        background = rounded(backgroundColor, 22)

        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(context).apply {
            text = "NOVA AI"
            textSize = 21f
            setTypeface(null, Typeface.BOLD)
            setTextColor(purple)
        }

        val closeButton = Button(context).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            background = rounded(Color.rgb(55, 35, 75), 12)
            setOnClickListener { onClose() }
        }

        header.addView(title, LayoutParams(0, dp(48), 1f))
        header.addView(closeButton, LayoutParams(dp(48), dp(44)))
        addView(header)

        val subtitle = TextView(context).apply {
            text = "Your intelligent assistant"
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, dp(10))
        }

        addView(subtitle)

        scrollView = ScrollView(context).apply {
            isFillViewport = true
        }

        messages = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }

        scrollView.addView(messages)

        addView(
            scrollView,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val inputRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }

        input = EditText(context).apply {
            hint = "Ask NOVA anything..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 14f
            maxLines = 3
            background = rounded(Color.rgb(38, 30, 53), 14)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        val scanButton = Button(context).apply {
            text = "Scan"
            textSize = 12f
            setTextColor(Color.WHITE)
            background = rounded(Color.rgb(91, 54, 145), 14)

            setOnClickListener {
                try {
                    val intent = Intent(
                        context,
                        MainActivity::class.java
                    ).apply {
                        action = MainActivity.ACTION_SCAN
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }

                    context.startActivity(intent)

                } catch (e: Exception) {
                    addMessage(
                        "NOVA",
                        "Unable to open screen scanner: ${e.message}",
                        false
                    )
                }
            }
        }

        sendButton = Button(context).apply {
            text = "Send"
            textSize = 12f
            setTextColor(Color.WHITE)
            background = rounded(purple, 14)
            setOnClickListener { sendMessage() }
        }

        inputRow.addView(
            input,
            LayoutParams(0, dp(52), 1f)
        )

        inputRow.addView(
            scanButton,
            LayoutParams(dp(62), dp(52)).apply {
                marginStart = dp(6)
            }
        )

        inputRow.addView(
            sendButton,
            LayoutParams(dp(68), dp(52)).apply {
                marginStart = dp(6)
            }
        )

        addView(inputRow)

        NovaScanBridge.onResult = { result ->
    addMessage("NOVA SCAN", result, false)

    if (!result.startsWith("NOVA:") &&
        result.contains("Teks yang terbaca")) {

        val scannedText = result.substringAfter("\n\n").trim()

        if (scannedText.isNotBlank()) {
            addMessage("NOVA", "Sedang menganalisis layar...", false)

            NovaApi.sendMessage(
                "Jelaskan isi layar berikut dengan jelas dan bertahap untuk belajar:\n\n$scannedText"
            ) { success, reply ->

                if (messages.childCount > 0) {
                    messages.removeViewAt(messages.childCount - 1)
                }

                addMessage(
                    "NOVA",
                    if (success) reply else "Gagal menganalisis: $reply",
                    false
                )
            }
        }
    }
        }

        addMessage(
            "NOVA",
            "Halo! Aku NOVA. Ada yang bisa kubantu? 💜",
            false
        )
    }

    private fun addMessage(
        sender: String,
        message: String,
        isUser: Boolean
    ) {
        val bubble = TextView(context).apply {
            text = "$sender\n$message"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(
                if (isUser) {
                    Color.rgb(91, 54, 145)
                } else {
                    Color.rgb(42, 33, 58)
                },
                14
            )
            maxWidth = dp(270)
        }

        val params = LayoutParams(
            LayoutParams.WRAP_CONTENT,
            LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(6)
            bottomMargin = dp(6)
            gravity = if (isUser) Gravity.END else Gravity.START
        }

        messages.addView(bubble, params)

        scrollView.post {
            scrollView.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun sendMessage() {
        val message = input.text.toString().trim()

        if (message.isEmpty()) return

        addMessage("You", message, true)

        input.setText("")
        sendButton.isEnabled = false
        sendButton.text = "..."

        addMessage("NOVA", "Sedang berpikir...", false)

        NovaApi.sendMessage(message) { success, reply ->

            if (messages.childCount > 0) {
                messages.removeViewAt(messages.childCount - 1)
            }

            addMessage(
                "NOVA",
                if (success) reply
                else "Maaf, terjadi masalah: $reply",
                false
            )

            sendButton.isEnabled = true
            sendButton.text = "Send"
        }
    }
}
