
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
import org.json.JSONArray
import org.json.JSONObject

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
    private var lastScannedText = ""

    private val preferences =
        context.getSharedPreferences("nova_scores", Context.MODE_PRIVATE)

    private val historyPrefs =
        context.getSharedPreferences("nova_chat_history", Context.MODE_PRIVATE)

    private val scanPrefs =
        context.getSharedPreferences("nova_scan_history", Context.MODE_PRIVATE)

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

    private fun menuParams() =
        LayoutParams(
            LayoutParams.WRAP_CONTENT,
            dp(42)
        ).apply {
            marginEnd = dp(6)
        }

    init {
        orientation = VERTICAL
        setPadding(dp(14), dp(14), dp(14), dp(14))
        background = rounded(backgroundColor, 22)

        // HEADER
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

        header.addView(title, LayoutParams(0, dp(48), 1f))

        header.addView(
            makeButton("History") {
                showChatHistory()
            },
            LayoutParams(dp(66), dp(42))
        )

        header.addView(
            makeButton("✕") {
                NovaScanBridge.onResult = null
                onClose()
            },
            LayoutParams(dp(44), dp(42)).apply {
                marginStart = dp(5)
            }
        )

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

        // MODES
        val menuScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
        }

        val menu = LinearLayout(context).apply {
            orientation = HORIZONTAL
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

        // SCAN TOOLS
        val toolsScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
        }

        val tools = LinearLayout(context).apply {
            orientation = HORIZONTAL
            setPadding(0, dp(7), 0, dp(5))
        }

        tools.addView(makeButton("New Chat") {
            newChat()
        }, menuParams())

        tools.addView(makeButton("Scan History") {
            showScanHistory()
        }, menuParams())

        tools.addView(makeButton("Rescan") {
            if (lastScannedText.isNotBlank()) {
                analyzeScannedQuestion(lastScannedText)
            } else {
                startScan()
            }
        }, menuParams())

        tools.addView(
            makeButton("Next Question", Color.rgb(91, 54, 145)) {
                captureNextQuestion()
            },
            menuParams()
        )

        tools.addView(
            makeButton("Stop Scan", Color.rgb(145, 45, 65)) {
                stopScanSession()
            },
            menuParams()
        )

        tools.addView(makeButton("Clear History") {
            confirmClearHistory()
        }, menuParams())

        toolsScroll.addView(tools)
        addView(toolsScroll)

        // CHAT AREA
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

        // INPUT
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

        val scanButton = makeButton(
            "Scan",
            Color.rgb(91, 54, 145)
        ) {
            startScan()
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

        // LOAD LOCAL HISTORY
        loadChatHistory()

        if (messages.childCount == 0) {
            addMessage(
                "NOVA",
                "Halo! Aku NOVA. Aku siap membantu kamu belajar. 💜",
                false
            )
        }

        // RECEIVE SCREEN SCAN RESULT
        NovaScanBridge.onResult = { result ->

            if (
                result.startsWith("NOVA:") ||
                result.contains("tidak menemukan teks") ||
                result.contains("Tidak berhasil") ||
                result.contains("Gagal")
            ) {
                addMessage("NOVA SCAN", result, false)

            } else {

                val scannedText = result
                    .substringAfter(
                        "HASIL PEMINDAIAN:",
                        result.substringAfter(
                            "Teks yang terbaca dari layar:"
                        )
                    )
                    .trim()

                if (scannedText.isBlank()) {
                    addMessage("NOVA SCAN", result, false)
                } else {
                    lastScannedText = scannedText
                    saveScanHistory(scannedText)
                    analyzeScannedQuestion(scannedText)
                }
            }
        }
    }

    // START SCREEN CAPTURE PERMISSION
    private fun startScan() {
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
                "Tidak dapat membuka scanner: ${e.message}",
                false
            )
        }
    }

    // CAPTURE NEXT SCREEN IN ACTIVE SESSION
    private fun captureNextQuestion() {
        if (!ScreenCaptureService.isSessionActive) {
            addMessage(
                "NOVA",
                "Belum ada sesi scan aktif. Tekan Scan terlebih dahulu.",
                false
            )
            return
        }

        try {
            val intent = Intent(
                context,
                ScreenCaptureService::class.java
            ).apply {
                action = ScreenCaptureService.ACTION_CAPTURE
            }

            context.startService(intent)

            addMessage(
                "NOVA",
                "Memindai tampilan layar terbaru...",
                false
            )

        } catch (e: Exception) {
            addMessage(
                "NOVA",
                "Gagal memulai scan berikutnya: ${e.message}",
                false
            )
        }
    }

    // STOP SCREEN CAPTURE SESSION
    private fun stopScanSession() {
        if (!ScreenCaptureService.isSessionActive) {
            addMessage(
                "NOVA",
                "Tidak ada sesi scan yang aktif.",
                false
            )
            return
        }

        try {
            val intent = Intent(
                context,
                ScreenCaptureService::class.java
            ).apply {
                action = ScreenCaptureService.ACTION_STOP
            }

            context.startService(intent)

            addMessage(
                "NOVA",
                "Permintaan untuk menghentikan sesi scan dikirim.",
                false
            )

        } catch (e: Exception) {
            addMessage(
                "NOVA",
                "Gagal menghentikan scan: ${e.message}",
                false
            )
        }
    }

    // MODES
    private fun setMode(mode: String) {
        activeMode = mode
        modeLabel.text = "Mode: $mode"

        addMessage(
            "NOVA",
            "$mode aktif. Silakan masukkan pertanyaan.",
            false
        )
    }

    private fun togglePrivacy() {
        privacyMode = !privacyMode

        if (privacyMode) {
            modeLabel.text = "Mode: Privacy ON"

            addMessage(
                "NOVA",
                "Privacy Mode aktif. Pesan pengguna disamarkan di panel dan pesan baru tidak disimpan ke riwayat lokal. Pesan yang dikirim tetap diproses server AI.",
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

    // AI QUESTION ANALYSIS
    private fun analyzeScannedQuestion(text: String) {
        addMessage(
            "NOVA SCAN",
            "Teks soal berhasil dibaca. NOVA sedang menganalisis...",
            false
        )

        val prompt = """
Kamu adalah NOVA AI, asisten belajar.

Analisis teks hasil pemindaian layar berikut.

1. Identifikasi pertanyaan dan instruksi.
2. Identifikasi pilihan jawaban jika tersedia.
3. Bantu pengguna memahami konsep dan langkah penyelesaian.
4. Jelaskan alasan dengan bahasa sederhana.
5. Jika teks tidak lengkap, jangan mengarang informasi.
6. Jika ini tampak seperti ujian aktif atau penilaian yang sedang berlangsung, bantu memahami konsep dan langkahnya, bukan memberikan jawaban untuk diserahkan.

Gunakan format:

SOAL
Ringkasan soal yang terbaca.

JAWABAN
Jawaban dan pilihan yang sesuai jika konteksnya latihan.

PENJELASAN
Alasan dan langkah penyelesaian.

HASIL PEMINDAIAN:
$text
        """.trimIndent()

        requestAI(prompt)
    }

    // API REQUEST
    private fun requestAI(prompt: String) {
        sendButton.isEnabled = false
        sendButton.text = "..."

        NovaApi.sendMessage(prompt) { success, reply ->

            addMessage(
                "NOVA",
                if (success) reply
                else "Gagal menghubungi AI: $reply",
                false
            )

            sendButton.isEnabled = true
            sendButton.text = "Send"
        }
    }

    // CHAT HISTORY STORAGE
    private fun saveChatMessage(
        sender: String,
        message: String,
        isUser: Boolean
    ) {
        if (privacyMode) return

        try {
            val array = JSONArray(
                historyPrefs.getString("messages", "[]")
            )

            val item = JSONObject().apply {
                put("sender", sender)
                put("message", message)
                put("user", isUser)
            }

            array.put(item)

            val trimmed = JSONArray()
            val start = maxOf(0, array.length() - 150)

            for (i in start until array.length()) {
                trimmed.put(array.getJSONObject(i))
            }

            historyPrefs.edit()
                .putString("messages", trimmed.toString())
                .apply()

        } catch (_: Exception) {
        }
    }

    private fun loadChatHistory() {
        try {
            val array = JSONArray(
                historyPrefs.getString("messages", "[]")
            )

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                addMessage(
                    item.optString("sender"),
                    item.optString("message"),
                    item.optBoolean("user"),
                    false
                )
            }

        } catch (_: Exception) {
        }
    }

    // SCAN HISTORY STORAGE
    private fun saveScanHistory(text: String) {
        try {
            val array = JSONArray(
                scanPrefs.getString("scans", "[]")
            )

            val item = JSONObject().apply {
                put("text", text)
                put("time", System.currentTimeMillis())
            }

            array.put(item)

            val trimmed = JSONArray()
            val start = maxOf(0, array.length() - 50)

            for (i in start until array.length()) {
                trimmed.put(array.getJSONObject(i))
            }

            scanPrefs.edit()
                .putString("scans", trimmed.toString())
                .apply()

        } catch (_: Exception) {
        }
    }

    // CHAT HISTORY DIALOG
    private fun showChatHistory() {
        try {
            val array = JSONArray(
                historyPrefs.getString("messages", "[]")
            )

            if (array.length() == 0) {
                addMessage(
                    "NOVA",
                    "Belum ada riwayat chat.",
                    false
                )
                return
            }

            val items = ArrayList<String>()

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                items.add(
                    item.optString("sender") + ": " +
                    item.optString("message").take(65)
                )
            }

            AlertDialog.Builder(context)
                .setTitle("Chat History")
                .setItems(items.toTypedArray()) { _, which ->

                    val item = array.getJSONObject(which)

                    addMessage(
                        item.optString("sender"),
                        item.optString("message"),
                        item.optBoolean("user")
                    )
                }
                .setNegativeButton("Close", null)
                .show()

        } catch (_: Exception) {
            addMessage(
                "NOVA",
                "Riwayat chat tidak dapat dibuka.",
                false
            )
        }
    }

    // SCAN HISTORY DIALOG
    private fun showScanHistory() {
        try {
            val array = JSONArray(
                scanPrefs.getString("scans", "[]")
            )

            if (array.length() == 0) {
                addMessage(
                    "NOVA",
                    "Belum ada riwayat scan.",
                    false
                )
                return
            }

            val items = ArrayList<String>()

            for (i in array.length() - 1 downTo 0) {
                val item = array.getJSONObject(i)

                items.add(
                    item.optString("text")
                        .replace("\n", " ")
                        .take(75)
                )
            }

            AlertDialog.Builder(context)
                .setTitle("Scan History")
                .setItems(items.toTypedArray()) { _, which ->

                    val index = array.length() - 1 - which

                    val text = array.getJSONObject(index)
                        .optString("text")

                    lastScannedText = text
                    analyzeScannedQuestion(text)
                }
                .setNegativeButton("Close", null)
                .setNeutralButton("Clear") { _, _ ->
                    scanPrefs.edit().remove("scans").apply()

                    addMessage(
                        "NOVA",
                        "Scan History dihapus.",
                        false
                    )
                }
                .show()

        } catch (_: Exception) {
            addMessage(
                "NOVA",
                "Scan History tidak dapat dibuka.",
                false
            )
        }
    }

    // NEW CHAT
    private fun newChat() {
        AlertDialog.Builder(context)
            .setTitle("New Chat")
            .setMessage(
                "Mulai percakapan baru? Riwayat lama akan dihapus dari tampilan dan penyimpanan chat."
            )
            .setPositiveButton("Start") { _, _ ->

                messages.removeAllViews()
                historyPrefs.edit().remove("messages").apply()

                addMessage(
                    "NOVA",
                    "Percakapan baru dimulai. Ada yang ingin kamu pelajari?",
                    false
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // CLEAR HISTORY
    private fun confirmClearHistory() {
        AlertDialog.Builder(context)
            .setTitle("Clear History")
            .setMessage(
                "Hapus seluruh riwayat chat dan hasil scan lokal?"
            )
            .setPositiveButton("Delete") { _, _ ->

                historyPrefs.edit().clear().apply()
                scanPrefs.edit().clear().apply()

                messages.removeAllViews()

                lastScannedText = ""

                addMessage(
                    "NOVA",
                    "Riwayat lokal sudah dibersihkan.",
                    false
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // SCORE TRACKER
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
            setText(savedScore.toString())
        }

        val targetInput = EditText(context).apply {
            hint = "Target score"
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

                val score =
                    scoreInput.text.toString().toIntOrNull()

                val target =
                    targetInput.text.toString().toIntOrNull()

                if (
                    score == null ||
                    target == null ||
                    score !in 0..100 ||
                    target !in 0..100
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
                    "Masih perlu ${target - score} poin."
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

    // MESSAGE BUBBLES
    private fun addMessage(
        sender: String,
        message: String,
        isUser: Boolean,
        save: Boolean = true
    ) {
        val displayedMessage =
            if (isUser && privacyMode) "••••••••••"
            else message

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

        if (save) {
            saveChatMessage(sender, message, isUser)
        }

        scrollView.post {
            scrollView.fullScroll(View.FOCUS_DOWN)
        }
    }

    // SEND NORMAL CHAT MESSAGE
    private fun sendMessage() {
        val message = input.text.toString().trim()

        if (message.isEmpty() || !sendButton.isEnabled) return

        addMessage("You", message, true)
        input.setText("")

        val prompt = when (activeMode) {

            "Practice Solver" ->
                "Bantu saya memahami dan menyelesaikan latihan berikut. " +
                "Jelaskan konsep dan langkahnya agar saya bisa belajar:\n\n$message"

            "AI Answer Assistant" ->
                "Bantu jawab pertanyaan berikut dengan akurat dan mudah dipahami:\n\n$message"

            "Detailed Explanation" ->
                "Berikan penjelasan mendalam dan bertahap. Sertakan contoh jika relevan:\n\n$message"

            else -> message
        }

        requestAI(prompt)
    }
}
