
package com.nova.ai

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*
import android.view.View

class NovaHomePanel(
    context: Context,
    private val onClose: () -> Unit,
    private val onScan: () -> Unit,
    private val onSettings: () -> Unit,
    private val onAutoAnswer: () -> Unit = onScan,
    private val onFillAnswer: () -> Unit = onScan,
    private val onKkm: () -> Unit = onSettings,
    private val onPrivacy: () -> Unit = onSettings
) : LinearLayout(context) {
private lateinit var content: LinearLayout
    private val pink = Color.rgb(238, 65, 105)
    private val dark = Color.rgb(35, 29, 42)
    private val muted = Color.rgb(125, 117, 130)
    private val softPink = Color.rgb(255, 239, 244)

    private fun dp(v: Int) =
        (v * resources.displayMetrics.density).toInt()

    private fun rounded(
        color: Int,
        radius: Int,
        strokeColor: Int = Color.TRANSPARENT
    ) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (strokeColor != Color.TRANSPARENT) {
            setStroke(dp(1), strokeColor)
        }
    }

    private fun label(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ) = TextView(context).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
    }

    init {
    orientation = VERTICAL
    setPadding(dp(12), dp(10), dp(12), dp(10))
    background = rounded(Color.WHITE, 22)

    val scrollView = ScrollView(context).apply {
        isFillViewport = true
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
    }

     content = LinearLayout(context).apply {
        orientation = VERTICAL
    }

    scrollView.addView(content)

    addView(
        scrollView,
        LayoutParams(
            LayoutParams.MATCH_PARENT,
            0,
            1f
        )
    )

    createHeader()
    createWelcome()
    createAutoMode()
    createFeatureSection()
    createFooter()
    }

    private fun createHeader() {
        val header = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = HORIZONTAL
        }

        val brand = LinearLayout(context).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(
                0, LayoutParams.WRAP_CONTENT, 1f
            )
        }

        brand.addView(label("NOVA", 23f, pink, true))
        brand.addView(
            label("YOUR AI ASSISTANT", 9f, muted, true)
        )

        val close = TextView(context).apply {
            text = "✕"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(dark)
            background = rounded(softPink, 30)
            layoutParams = LayoutParams(dp(42), dp(42))
            setOnClickListener { onClose() }
        }

        header.addView(brand)
        header.addView(close)
        content.addView(header)
    }

    private fun createWelcome() {
        val card = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16), dp(17), dp(16), dp(17))
            background = rounded(softPink, 20)
        }

        card.addView(
            label("Halo! Aku NOVA.", 20f, dark, true)
        )

        card.addView(
            label(
                "Asisten AI siap membantu aktivitasmu.",
                13f,
                muted
            ).apply {
                setPadding(0, dp(5), 0, 0)
            }
        )

        card.addView(
            label("●  ASSISTANT READY", 10f, pink, true).apply {
                setPadding(0, dp(15), 0, 0)
            }
        )

        val p = LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.WRAP_CONTENT
        )
        p.topMargin = dp(20)
        content.addView(card, p)
    }

    private fun createAutoMode() {
        val card = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(15), dp(15), dp(15), dp(15))
            background = rounded(
                Color.rgb(250, 246, 249), 18
            )
        }

        card.addView(
            label("NOVA AUTONOMOUS MODE", 11f, pink, true)
        )

        card.addView(
            label(
                "Mode latihan otomatis",
                16f,
                dark,
                true
            ).apply {
                setPadding(0, dp(7), 0, 0)
            }
        )

        card.addView(
            label(
                "AI menganalisis soal latihan, menyusun jawaban, " +
                    "dan memberikan pembahasan.",
                11f,
                muted
            ).apply {
                setPadding(0, dp(5), 0, 0)
            }
        )

        val button = TextView(context).apply {
            text = "AKTIFKAN MODE LATIHAN  →"
            textSize = 12f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = rounded(pink, 13)
            isClickable = true
            isFocusable = true
            setOnClickListener { onAutoAnswer() }
        }

        val p = LayoutParams(
            LayoutParams.MATCH_PARENT,
            dp(45)
        )
        p.topMargin = dp(13)
        card.addView(button, p)

        val outer = LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.WRAP_CONTENT
        )
        outer.topMargin = dp(14)
        content.addView(card, outer)
    }

    private fun createFeatureSection() {
        content.addView(
            label("FITUR UTAMA", 16f, dark, true).apply {
                setPadding(0, dp(21), 0, dp(10))
            }
        )

        addFeature(
            "◎",
            "Jawab soal otomatis",
            "Analisis soal dan dapatkan jawaban AI",
            "01",
            onScan
        )

        addFeature(
            "✦",
            "Jawaban diisi AI",
            "Bantuan pengisian jawaban latihan",
            "02",
            onFillAnswer
        )

        addFeature(
            "★",
            "Auto nilai di atas KKM",
            "Target nilai dan evaluasi belajar",
            "03",
            onKkm
        )

        content.addView(
            label("FITUR LAINNYA", 14f, dark, true).apply {
                setPadding(0, dp(14), 0, dp(10))
            }
        )

        addFeature(
            "☰",
            "Penjelasan lengkap",
            "Pembahasan dan langkah penyelesaian",
            "04",
            onScan
        )
addFeature(
    "☰",
    "Penjelasan lengkap",
    "Pembahasan dan langkah penyelesaian",
    "05",
    onScan
)
        addFeature(
            "◉",
            "Mode privasi",
            "Pengaturan tampilan privasi",
            "06",
            onPrivacy
        )

        addFeature(
            "⚙",
            "Pengaturan robot",
            "Ukuran, animasi, dan ekspresi robot",
            "SET",
            onSettings
        )
    }

    private fun addFeature(
        symbol: String,
        title: String,
        description: String,
        tag: String,
        action: () -> Unit
    ) {
        val item = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(
                Color.WHITE,
                17,
                Color.rgb(240, 232, 237)
            )
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

        val icon = TextView(context).apply {
            text = symbol
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(pink)
            background = rounded(softPink, 14)
            layoutParams = LayoutParams(dp(46), dp(46))
        }

        val details = LinearLayout(context).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(
                0,
                LayoutParams.WRAP_CONTENT,
                1f
            )
            setPadding(dp(11), 0, dp(5), 0)
        }

        details.addView(
            label(title, 13f, dark, true)
        )

        details.addView(
            label(description, 10f, muted).apply {
                setPadding(0, dp(4), 0, 0)
            }
        )

        item.addView(icon)
        item.addView(details)
        item.addView(label("›", 24f, pink, true))

        val p = LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.WRAP_CONTENT
        )
        p.bottomMargin = dp(9)
        content.addView(item, p)
    }

    private fun createFooter() {
        content.addView(
            label(
                "NOVA AI  •  YOUR PERSONAL ASSISTANT",
                9f,
                muted,
                true
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(13), 0, 0)
            }
        )
    }
}
