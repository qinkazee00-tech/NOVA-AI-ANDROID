
package com.nova.ai

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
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
    private lateinit var modeLabel: TextView

    private val purple = Color.rgb(160, 95, 255)
    private val backgroundColor = Color.rgb(17, 13, 28)

    private var activeMode = "Normal Assistant"
    private var privacyMode = false

    private val preferences =
        context.getSharedPreferences("nova_scores", Context.MODE_PRIVATE)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun makeButton(
        label: String,
        color: Int = Color.rgb(55, 35, 75),
        action: () -> Unit
    ) = Button(context).apply {
        text = label
        textSize = 11f
        isAllCaps = false
        setTextColor(Color.WHITE)
        background = rounded(color, 12)
        setPadding(dp(8), 0, dp(8), 0)
        setOnClickListener { action() }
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

        val closeButton = makeButton("✕") {
            NovaScanBridge.onResult = null
            onClose()
        }

        header.addView(title, LayoutParams(0, dp(48), 1f))
        header.addView(closeButton, LayoutParams(dp(48), dp(44)))
        addView(header)

        val subtitle = TextView(context).apply {
            text = "Your intelligent assistant"
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, dp(8))
        }
        addView(subtitle)

        modeLabel = TextView(context).apply {
            text = "Mode: Normal Assistant"
            textSize = 11f
            setTextColor(purple)
            setPadding(0, 0, 0, dp(8))
        }
        addView(modeLabel)

        val menuScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
        }

        val menu = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        menu.addView(makeButton("Practice Solver") {
            setMode("Practice Solver")
        }, menuParams())

        menu.addView(makeButton("Answer Assistant") {
            setMode("AI Answer Assistant")
        }, menuParams())

        menu.addView(makeButton("Detailed Explanation") {
            setMode("Detailed Explanation")
        }, menuParams())

        menu.addView(makeButton("Score Tracker") {
            showScoreTracker()
        }, menuParams())

        menu.addView(makeButton("Privacy Mode") {
            togglePrivacy()
        }, menuParams())

        menuScroll.addView(menu)
        addView(menuScroll)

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

        val scanButton = makeButton("Scan", Color.rgb(91, 54, 145)) {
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
                    "Unable to open scanner: ${e.message}",
                    false
                )
            }
        }

        sendButton = makeButton("Send", purple) {
            sendMessage()
        }

        inputRow.addView(input, LayoutParams(0, dp(52), 1f))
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

            if (result.contains("Teks yang terbaca")) {
                val scannedText = result.substringAfter("\n\n").trim()

                if (scannedText.isNotBlank()) {
                    addMessage(
                        "NOVA",
                        "Sedang menganalisis layar...",
                        false
                    )

                    var placeholder: View? =
                        if (messages.childCount > 0) {
                            messages.getChildAt(messages.childCount - 1)
                        } else null

                    NovaApi.sendMessage(
                        "Jelaskan isi layar berikut dengan jelas " +
                        "dan bertahap untuk belajar:\n\n$scannedText"
                    ) { success, reply ->
                        placeholder?.let { messages.removeView(it) }
                        addMessage(
                            "NOVA",
                            if (success) reply
                            else "Gagal menganalisis: $reply",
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

    private fun menuParams() =
        LayoutParams(
            LayoutParams.WRAP_CONTENT,
            dp(42)
        ).apply {
            marginEnd = dp(6)
        }

    private fun setMode(mode: String) {
        activeMode = mode
        modeLabel.text = "Mode: $mode"

        addMessage(
            "NOVA",
            "$mode activated. Silakan masukkan pertanyaanmu.",
            false
        )
    }

    private fun togglePrivacy() {
        privacyMode = !privacyMode

        if (privacyMode) {
            messages.removeAllViews()
            modeLabel.text = "Mode: Privacy ON"
            addMessage(
                "NOVA",
                "Privacy Mode aktif. Pesan baru dari pengguna akan disamarkan di panel. Pesan yang dikirim tetap diproses oleh server AI.",
                false
            )
        } else {
            modeLabel.text = "Mode: $activeMode"
            addMessage(
                "NOVA",
                "Privacy Mode nonaktif.",
                false
            )
        }
    }

    private fun showScoreTracker() {
        val savedScore = preferences.getInt("score", 0)
        val savedTarget = preferences.getInt("target", 75)

        val container = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }

        val scoreInput = EditText(context).apply {
            hint = "Your score (0-100)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(if (savedScore > 0) savedScore.toString() else "")
        }

        val targetInput = EditText(context).apply {
            hint = "Target score (default 75)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(savedTarget.toString())
        }

        container.addView(scoreInput)
        container.addView(targetInput)

        AlertDialog.Builder(context)
            .setTitle("NOVA Score Tracker")
            .setMessage("Catat nilai dan target belajarmu.")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                val score = scoreInput.text.toString().toIntOrNull()
                val target = targetInput.text.toString().toIntOrNull()

                if (score == null || target == null ||
                    score !in 0..100 || target !in 0..100
                ) {
                    addMessage(
                        "NOVA",
                        "Masukkan nilai dan target antara 0 sampai 100.",
                        false
                    )
                    return@setPositiveButton
                }

                preferences.edit()
                    .putInt("score", score)
                    .putInt("target", target)
                    .apply()

                val status = if (score >= target) {
                    "Target tercapai!"
                } else {
                    "Masih perlu ${target - score} poin untuk mencapai target."
                }

                addMessage(
                    "NOVA SCORE",
                    "Nilai: $score/100\nTarget: $target/100\n$status",
                    false
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun addMessage(
        sender: String,
        message: String,
        isUser: Boolean
    ) {
        val displayedMessage =
            if (isUser && privacyMode) "••••••••••" else message

        val bubble = TextView(context).apply {
            text = "$sender\n$displayedMessage"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(
                if (isUser) Color.rgb(91, 54, 145)
                else Color.rgb(42, 33, 58),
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

        val prompt = when (activeMode) {
            "Practice Solver" ->
                "Bantu saya memahami dan menyelesaikan latihan berikut " +
                "dengan langkah-langkah yang jelas. Jelaskan konsepnya " +
                "agar saya bisa belajar, bukan sekadar menyalin jawaban:\n\n$message"

            "AI Answer Assistant" ->
                "Bantu jawab pertanyaan berikut dengan jawaban yang " +
                "akurat, jelas, dan mudah dipahami:\n\n$message"

            "Detailed Explanation" ->
                "Berikan penjelasan mendalam dan bertahap tentang " +
                "pertanyaan berikut. Sertakan konsep dan contoh jika relevan:\n\n$message"

            else -> message
        }

        var placeholder: View? =
            if (messages.childCount > 0) {
                messages.getChildAt(messages.childCount - 1)
            } else null

        NovaApi.sendMessage(prompt) { success, reply ->
            placeholder?.let { messages.removeView(it) }

            addMessage(
                "NOVA",
                if (success) reply
                else "Maaf, terjadi masalah: $reply",
                false
            )

            sendButton.isEnabled = true
            sendButton.text = "Send"
            placeholder = null
        }
    }
}
