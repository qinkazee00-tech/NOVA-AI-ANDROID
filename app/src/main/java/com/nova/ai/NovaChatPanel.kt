
package com.nova.ai

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
    private lateinit var autoAnswerButton: Button

    private val purple = Color.rgb(160, 95, 255)
    private val backgroundColor = Color.rgb(17, 13, 28)

    private var activeMode = "Normal Assistant"
    private var privacyMode = false
    private var autoAnswerEnabled = true
    private var isRequesting = false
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

        menu.addView(makeButton("Normal Assistant") {
            setMode("Normal Assistant")
        }, menuParams())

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

        // TOOLS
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
                processScannedText(lastScannedText)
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

        // AUTO ANSWER
        autoAnswerButton = makeButton(
            "Auto Answer: ON",
            Color.rgb(91, 54, 145)
        ) {
            toggleAutoAnswer()
        }

        addView(
            autoAnswerButton,
            LayoutParams(
                LayoutParams.MATCH_PARENT,
                dp(42)
            ).apply {
                topMargin = dp(4)
                bottomMargin = dp(5)
            }
        )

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

        // LOAD HISTORY
        loadChatHistory()

        if (messages.childCount == 0) {
            addMessage(
                "NOVA",
                "Halo! Aku NOVA. Aku siap membantu kamu. Auto Answer sedang aktif.",
                false
            )
        }

        // RECEIVE SCAN RESULT
        NovaScanBridge.onResult = { result ->
            post {
                handleScanResult(result)
            }
        }
    }

    // HANDLE SCAN RESULT
    private fun handleScanResult(result: String) {
        val errorResult =
            result.startsWith("NOVA:") ||
            result.contains("tidak menemukan teks", true) ||
            result.contains("Tidak berhasil", true) ||
            result.contains("Gagal", true) ||
            result.startsWith("ERROR:", true)

        if (errorResult) {
            addMessage("NOVA SCAN", result, false)
        } else {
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
                    "NOVA SCAN",
                    "Tidak ada teks yang berhasil dibaca.",
                    false
                )
            } else {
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
                        "Auto Answer sedang OFF.",
                        false
                    )
                }
            }
        }
    }

    // AUTO ANSWER
    private fun toggleAutoAnswer() {
        autoAnswerEnabled = !autoAnswerEnabled

        autoAnswerButton.text =
            if (autoAnswerEnabled) "Auto Answer: ON"
            else "Auto Answer: OFF"

        autoAnswerButton.background = rounded(
            if (autoAnswerEnabled) Color.rgb(91, 54, 145)
            else Color.rgb(65, 55, 75),
            12
        )

        addMessage(
            "NOVA",
            if (autoAnswerEnabled)
                "Auto Answer aktif. Hasil scan berikutnya akan langsung dianalisis."
            else
                "Auto Answer nonaktif. Hasil scan hanya akan ditampilkan.",
            false
        )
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

        addMessage(
            "NOVA",
            "Auto Answer berjalan. NOVA sedang memahami teks...",
            false
        )

        val prompt = """
Kamu adalah NOVA AI, asisten cerdas yang membantu pengguna memahami informasi dan pertanyaan.

Analisis teks hasil pemindaian berikut dengan teliti.

TUGAS:
1. Kenali pertanyaan dan instruksinya.
2. Identifikasi pilihan jawaban jika tersedia.
3. Periksa apakah teks yang terbaca sudah lengkap.
4. Berikan jawaban yang akurat berdasarkan informasi yang tersedia.
5. Jelaskan alasan dan langkah penyelesaian.
6. Jangan mengarang informasi jika teks tidak lengkap.
7. Jika ada beberapa kemungkinan jawaban, jelaskan perbedaannya.
8. Jika konteks menunjukkan penilaian atau ujian aktif, berikan bantuan konseptual tanpa mengerjakan atau mengirim jawaban untuk pengguna.

FORMAT JAWABAN:

IDENTIFIKASI
Ringkasan pertanyaan yang terbaca.

JAWABAN
Jawaban yang paling sesuai jika informasi mencukupi.

PENJELASAN
Alasan dan langkah penyelesaian.

TINGKAT KEYAKINAN
Tinggi, sedang, atau rendah, disertai alasan singkat.

HASIL PEMINDAIAN:
$text
        """.trimIndent()

        requestAI(prompt)
    }

    // START SCREEN SCAN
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

    // NEXT SCAN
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
                "Gagal memulai scan berikutnya: ${e.message}",
                false
            )
        }
    }

    // STOP SCAN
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

    // MODE
    private fun setMode(mode: String) {
        activeMode = mode
        modeLabel.text = "Mode: $mode"

        addMessage(
            "NOVA",
            "$mode aktif.",
            false
        )
    }

    // PRIVACY
    private fun togglePrivacy() {
        privacyMode = !privacyMode

        modeLabel.text =
            if (privacyMode) "Mode: Privacy ON"
            else "Mode: $activeMode"

        addMessage(
            "NOVA",
            if (privacyMode) {
                "Privacy Mode aktif. Pesan baru dan hasil scan tidak disimpan dalam riwayat lokal. Data yang dikirim ke server tetap diproses oleh layanan AI."
            } else {
                "Privacy Mode nonaktif. Riwayat lokal kembali digunakan."
            },
            false
        )
    }

    // AI REQUEST
    private fun requestAI(prompt: String) {
        if (isRequesting) return

        isRequesting = true
        sendButton.isEnabled = false
        sendButton.text = "Wait..."

        NovaApi.sendMessage(prompt) { success, reply ->

            addMessage(
                "NOVA",
                if (success) reply
                else "Gagal menghubungi AI:\n$reply",
                false
            )

            isRequesting = false
            sendButton.isEnabled = true
            sendButton.text = "Send"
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
                    processScannedText(text)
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
            .setMessage("Mulai percakapan baru dan hapus riwayat chat lokal?")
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
                    "Riwayat lokal sudah dibersihkan.",
                    false
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // SCORE TRACKER
    private fun showScoreTracker() {
        val currentScore = preferences.getInt("score", 0)

        AlertDialog.Builder(context)
            .setTitle("NOVA Score Tracker")
            .setMessage(
                "Skor tersimpan: $currentScore\n\n" +
                "Fitur ini masih berupa penyimpanan skor manual."
            )
            .setPositiveButton("Add 1 Point") { _, _ ->

                val newScore = currentScore + 1

                preferences.edit()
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
    
    // SEND MESSAGE
    private fun sendMessage() {
        val message = input.text.toString().trim()

        if (message.isEmpty() || isRequesting) return

        addMessage("You", message, true)
        input.setText("")

        val prompt = when (activeMode) {

            "Practice Solver" ->
                "Bantu saya memahami latihan berikut. Jelaskan konsep dan langkah penyelesaiannya:\n\n$message"

            "AI Answer Assistant" ->
                "Analisis pertanyaan berikut dan berikan jawaban akurat beserta alasan. Jika ini penilaian aktif, bantu dengan konsep tanpa mengerjakan untuk pengguna:\n\n$message"

            "Detailed Explanation" ->
                "Berikan penjelasan mendalam dan bertahap. Sertakan contoh jika relevan:\n\n$message"

            else -> message
        }

        requestAI(prompt)
    }
}
