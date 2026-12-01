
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
import android.view.inputmethod.EditorInfo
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

    private var isRequesting = false
    private var lastScannedText = ""

    private var activeMode = "Normal Assistant"

    private var autoAnswerEnabled = true
    private var privacyMode = false

    private var loadingBubble: TextView? = null

    private val purple = Color.rgb(160, 95, 255)
    private val panelColor = Color.rgb(17, 13, 28)
    private val bubbleColor = Color.rgb(42, 33, 58)
    private val userBubbleColor = Color.rgb(91, 54, 145)

    private val historyPrefs =
        context.getSharedPreferences("nova_chat_history", Context.MODE_PRIVATE)

    private val scanPrefs =
        context.getSharedPreferences("nova_scan_history", Context.MODE_PRIVATE)

    private val settingsPrefs =
        context.getSharedPreferences("nova_settings", Context.MODE_PRIVATE)

    private val scorePrefs =
        context.getSharedPreferences("nova_scores", Context.MODE_PRIVATE)

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun makeButton(
        label: String,
        color: Int,
        action: () -> Unit
    ): Button {
        return Button(context).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(color, 13)
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { action() }
        }
    }

    init {
        orientation = VERTICAL
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = rounded(panelColor, 22)

        autoAnswerEnabled =
            settingsPrefs.getBoolean("auto_answer", true)

        privacyMode =
            settingsPrefs.getBoolean("privacy_mode", false)

        activeMode =
            settingsPrefs.getString("active_mode", "Normal Assistant")
                ?: "Normal Assistant"

        createHeader()
        createChatArea()
        createInputArea()

        loadChatHistory()

        if (messages.childCount == 0) {
            addMessage(
                "NOVA",
                "Halo! Aku NOVA. Ada yang bisa aku bantu?",
                false
            )
        }

        NovaScanBridge.onResult = { result ->
            post {
                handleScanResult(result)
            }
        }
    }

    // HEADER

    private fun createHeader() {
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

        header.addView(
            title,
            LayoutParams(0, dp(46), 1f)
        )

        header.addView(
            makeButton("History", Color.rgb(55, 35, 75)) {
                showChatHistory()
            },
            LayoutParams(dp(72), dp(40))
        )

        header.addView(
            makeButton("⋮", Color.rgb(55, 35, 75)) {
                showMoreMenu()
            },
            LayoutParams(dp(42), dp(40)).apply {
                marginStart = dp(5)
            }
        )

        header.addView(
            makeButton("✕", Color.rgb(55, 35, 75)) {
                NovaScanBridge.onResult = null
                onClose()
            },
            LayoutParams(dp(42), dp(40)).apply {
                marginStart = dp(5)
            }
        )

        addView(header)
    }

    // CHAT AREA

    private fun createChatArea() {
        scrollView = ScrollView(context).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }

        messages = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(0, dp(12), 0, dp(12))
        }

scrollView.addView(
    messages,
    ScrollView.LayoutParams(
        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
        android.view.ViewGroup.LayoutParams.WRAP_CONTENT
    )
)
            )
        )

        addView(
            scrollView,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
    }

    // INPUT AREA

    private fun createInputArea() {
        val inputRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }

        input = EditText(context).apply {
            hint = "Message NOVA..."
            setHintTextColor(Color.rgb(155, 145, 170))
            setTextColor(Color.WHITE)
            textSize = 14f

            inputType =
                InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES

            imeOptions = EditorInfo.IME_ACTION_SEND
            maxLines = 3
            minLines = 1

            background = rounded(Color.rgb(38, 30, 53), 14)
            setPadding(dp(12), dp(10), dp(12), dp(10))

            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    sendMessage()
                    true
                } else {
                    false
                }
            }
        }

        val scanButton = makeButton(
            "Scan",
            Color.rgb(91, 54, 145)
        ) {
            startScan()
        }

        sendButton = makeButton(
            "Send",
            purple
        ) {
            sendMessage()
        }

        inputRow.addView(
            input,
            LayoutParams(0, dp(50), 1f)
        )

        inputRow.addView(
            scanButton,
            LayoutParams(dp(58), dp(50)).apply {
                marginStart = dp(6)
            }
        )

        inputRow.addView(
            sendButton,
            LayoutParams(dp(65), dp(50)).apply {
                marginStart = dp(6)
            }
        )

        addView(inputRow)
    }

    // MORE MENU

    private fun showMoreMenu() {
        val options = arrayOf(
            "New Chat",
            "Change Assistant Mode",
            "Scan History",
            "Rescan",
            "Next Scan",
            if (autoAnswerEnabled) {
                "Auto Answer: ON"
            } else {
                "Auto Answer: OFF"
            },
            if (privacyMode) {
                "Privacy Mode: ON"
            } else {
                "Privacy Mode: OFF"
            },
            "Stop Scan",
            "Score Tracker",
            "Clear History"
        )

        AlertDialog.Builder(context)
            .setTitle("NOVA Menu")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> newChat()
                    1 -> showModePicker()
                    2 -> showScanHistory()

                    3 -> {
                        if (lastScannedText.isNotBlank()) {
                            processScannedText(lastScannedText)
                        } else {
                            startScan()
                        }
                    }

                    4 -> captureNextQuestion()
                    5 -> toggleAutoAnswer()
                    6 -> togglePrivacy()
                    7 -> stopScanSession()
                    8 -> showScoreTracker()
                    9 -> confirmClearHistory()
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    // ASSISTANT MODE

    private fun showModePicker() {
        val modes = arrayOf(
            "Normal Assistant",
            "Practice Solver",
            "AI Answer Assistant",
            "Detailed Explanation"
        )

        AlertDialog.Builder(context)
            .setTitle("Assistant Mode")
            .setSingleChoiceItems(
                modes,
                modes.indexOf(activeMode).coerceAtLeast(0)
            ) { dialog, which ->
                activeMode = modes[which]

                settingsPrefs.edit()
                    .putString("active_mode", activeMode)
                    .apply()

                addMessage(
                    "NOVA",
                    "$activeMode dipilih.",
                    false
                )

                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // AUTO ANSWER

    private fun toggleAutoAnswer() {
        autoAnswerEnabled = !autoAnswerEnabled

        settingsPrefs.edit()
            .putBoolean("auto_answer", autoAnswerEnabled)
            .apply()

        addMessage(
            "NOVA",
            if (autoAnswerEnabled) {
                "Auto Answer diaktifkan. Hasil scan berikutnya akan dianalisis otomatis."
            } else {
                "Auto Answer dinonaktifkan. Hasil scan hanya akan ditampilkan."
            },
            false
        )
    }

    // PRIVACY

    private fun togglePrivacy() {
        privacyMode = !privacyMode

        settingsPrefs.edit()
            .putBoolean("privacy_mode", privacyMode)
            .apply()

        addMessage(
            "NOVA",
            if (privacyMode) {
                "Privacy Mode aktif. Pesan baru tidak disimpan dalam riwayat lokal. Pesan yang dikirim ke layanan AI tetap diproses oleh server."
            } else {
                "Privacy Mode dinonaktifkan. Riwayat lokal kembali digunakan."
            },
            false
        )
    }

    // SEND MESSAGE

    private fun sendMessage() {
        val message = input.text.toString().trim()

        if (message.isEmpty() || isRequesting) return

        addMessage("You", message, true)
        input.setText("")

        val prompt = when (activeMode) {
            "Practice Solver" ->
                """
                Bantu saya memahami materi atau latihan berikut.
                Jelaskan konsep dan langkah penyelesaiannya.

                $message
                """.trimIndent()

            "AI Answer Assistant" ->
                """
                Analisis pertanyaan berikut dan berikan jawaban
                yang akurat beserta alasan dan tingkat keyakinannya.
                Jika ini penilaian aktif, bantu dengan konsep
                tanpa mengerjakan penilaian untuk pengguna.

                $message
                """.trimIndent()

            "Detailed Explanation" ->
                """
                Berikan penjelasan mendalam dan bertahap.
                Sertakan contoh jika relevan.

                $message
                """.trimIndent()

            else -> message
        }

        requestAI(prompt)
    }

    // AI REQUEST

    private fun requestAI(prompt: String) {
        if (isRequesting) return

        isRequesting = true

        sendButton.isEnabled = false
        sendButton.text = "..."

        showLoading()

        NovaApi.sendMessage(prompt) { success, reply ->

            post {
                removeLoading()

                addMessage(
                    "NOVA",
                    if (success) {
                        reply
                    } else {
                        "Gagal menghubungi AI:\n$reply"
                    },
                    false
                )

                isRequesting = false
                sendButton.isEnabled = true
                sendButton.text = "Send"
            }
        }
    }

    private fun showLoading() {
        loadingBubble = TextView(context).apply {
            text = "NOVA sedang mengetik..."
            textSize = 13f
            setTextColor(Color.LTGRAY)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(bubbleColor, 14)
        }

        messages.addView(
            loadingBubble,
            LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
                bottomMargin = dp(6)
                gravity = Gravity.START
            }
        )

        scrollToBottom()
    }

    private fun removeLoading() {
        loadingBubble?.let {
            messages.removeView(it)
        }

        loadingBubble = null
    }

    // SCAN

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

    private fun handleScanResult(result: String) {
        val errorResult =
            result.startsWith("NOVA:") ||
            result.contains("tidak menemukan teks", true) ||
            result.contains("Tidak berhasil", true) ||
            result.contains("Gagal", true) ||
            result.startsWith("ERROR:", true)

        if (errorResult) {
            addMessage("NOVA", result, false)
            return
        }

        val scannedText = result
            .substringAfter(
                "HASIL PEMINDAIAN:",
                result.substringAfter(
                    "Teks yang terbaca dari layar:",
                    result
                )
            )
            .trim()

        if (scannedText.isBlank()) {
            addMessage(
                "NOVA",
                "Tidak ada teks yang berhasil dibaca.",
                false
            )
            return
        }

        lastScannedText = scannedText

        if (!privacyMode) {
            saveScanHistory(scannedText)
        }

        addMessage(
            "NOVA SCAN",
            "Teks berhasil dibaca:\n${scannedText.take(500)}",
            false
        )

        if (autoAnswerEnabled) {
            processScannedText(scannedText)
        } else {
            addMessage(
                "NOVA",
                "Auto Answer sedang OFF. Hasil scan belum dianalisis.",
                false
            )
        }
    }

    private fun processScannedText(text: String) {
        if (text.isBlank()) return

        if (isRequesting) {
            addMessage(
                "NOVA",
                "Masih ada permintaan AI yang sedang diproses. Tunggu sebentar.",
                false
            )
            return
        }

        val prompt = """
            Kamu adalah NOVA AI, asisten yang membantu pengguna
            memahami informasi dan pertanyaan.

            Analisis teks hasil pemindaian dengan teliti.

            1. Identifikasi pertanyaan dan instruksi.
            2. Periksa apakah teks sudah lengkap.
            3. Jelaskan informasi dan konsep yang relevan.
            4. Berikan langkah penalaran yang jelas.
            5. Jangan mengarang informasi.
            6. Jelaskan jika hasil scan tidak lengkap atau ambigu.
            7. Jika konteks menunjukkan penilaian aktif,
               berikan bantuan konseptual tanpa mengerjakan
               atau mengirim jawaban untuk pengguna.

            HASIL PEMINDAIAN:
            $text
        """.trimIndent()

        requestAI(prompt)
    }

    private fun captureNextQuestion() {
        if (!ScreenCaptureService.isSessionActive) {
            addMessage(
                "NOVA",
                "Belum ada sesi scan aktif. Tekan Scan terlebih dahulu.",
                false
            )
            return
        }

        if (isRequesting) {
            addMessage(
                "NOVA",
                "Tunggu analisis sebelumnya selesai.",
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
                "Gagal memulai scan: ${e.message}",
                false
            )
        }
    }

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
                "Permintaan penghentian sesi scan dikirim.",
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

    // CHAT HISTORY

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

    // SCAN HISTORY

    private fun saveScanHistory(text: String) {
        if (privacyMode) return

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

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                items.add(
                    "Scan ${i + 1}: " +
                    item.optString("text").take(65)
                )
            }

            AlertDialog.Builder(context)
                .setTitle("Scan History")
                .setItems(items.toTypedArray()) { _, which ->

                    val item = array.getJSONObject(which)
                    val text = item.optString("text")

                    addMessage(
                        "NOVA SCAN",
                        text,
                        false
                    )
                }
                .setNegativeButton("Close", null)
                .show()

        } catch (_: Exception) {
            addMessage(
                "NOVA",
                "Riwayat scan tidak dapat dibuka.",
                false
            )
        }
    }
    
    // NEW CHAT

    private fun newChat() {
        AlertDialog.Builder(context)
            .setTitle("New Chat")
            .setMessage("Mulai percakapan baru?")
            .setPositiveButton("Start") { _, _ ->

                messages.removeAllViews()
                historyPrefs.edit().remove("messages").apply()

                addMessage(
                    "NOVA",
                    "Percakapan baru dimulai. Ada yang ingin kamu tanyakan?",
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
            .setMessage("Hapus seluruh riwayat chat dan hasil scan lokal?")
            .setPositiveButton("Delete") { _, _ ->

                historyPrefs.edit().clear().apply()
                scanPrefs.edit().clear().apply()

                messages.removeAllViews()
                lastScannedText = ""

                addMessage(
                    "NOVA",
                    "Riwayat lokal berhasil dibersihkan.",
                    false
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // SCORE TRACKER

    private fun showScoreTracker() {
        val currentScore = scorePrefs.getInt("score", 0)

        AlertDialog.Builder(context)
            .setTitle("NOVA Score Tracker")
            .setMessage(
                "Skor tersimpan: $currentScore\n\n" +
                "Fitur ini menggunakan penyimpanan skor manual."
            )
            .setPositiveButton("Add 1 Point") { _, _ ->

                val newScore = currentScore + 1

                scorePrefs.edit()
                    .putInt("score", newScore)
                    .apply()

                addMessage(
                    "NOVA",
                    "Skor diperbarui menjadi $newScore.",
                    false
                )
            }
            .setNegativeButton("Close", null)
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
            setPadding(dp(13), dp(11), dp(13), dp(11))
            setLineSpacing(dp(2).toFloat(), 1f)

            background = rounded(
                if (isUser) userBubbleColor else bubbleColor,
                15
            )

            maxWidth = dp(280)
        }

        val params = LayoutParams(
            LayoutParams.WRAP_CONTENT,
            LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(5)
            bottomMargin = dp(5)
            gravity = if (isUser) Gravity.END else Gravity.START
        }

        messages.addView(bubble, params)

        if (save) {
            saveChatMessage(sender, message, isUser)
        }

        scrollToBottom()
    }

    private fun scrollToBottom() {
        scrollView.post {
            scrollView.fullScroll(View.FOCUS_DOWN)
        }
    }
}
