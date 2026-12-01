
package com.nova.ai

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

class NovaHomePanel(
    context: Context,
    private val onClose: () -> Unit,
    private val onOpenChat: () -> Unit,
    private val onScan: () -> Unit,
    private val onSettings: () -> Unit
) : LinearLayout(context) {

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
        setPadding(dp(18), dp(16), dp(18), dp(16))
        background = rounded(Color.WHITE, 26)

        createHeader()
        createWelcome()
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
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }

        brand.addView(label("NOVA", 23f, pink, true))
        brand.addView(label("YOUR AI ASSISTANT", 9f, muted, true))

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

        addView(header)
    }

    private fun createWelcome() {
        val card = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16), dp(17), dp(16), dp(17))
            background = rounded(softPink, 20)
            layoutParams = LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(20)
            }
        }

        card.addView(label("Halo! Aku NOVA.", 20f, dark, true))

        card.addView(label(
            "Ada yang bisa aku bantu hari ini?",
            13f,
            muted
        ).apply {
            setPadding(0, dp(5), 0, 0)
        })

        val status = label("●  ASSISTANT READY", 10f, pink, true)
        status.setPadding(0, dp(15), 0, 0)
        card.addView(status)

        addView(card)
    }

    private fun createFeatureSection() {
        addView(label(
            "Pilih fitur",
            17f,
            dark,
            true
        ).apply {
            setPadding(0, dp(22), 0, dp(12))
        })

        addFeature(
            "◎",
            "Pindai layar",
            "Analisis teks yang terlihat di layar",
            "SCAN",
            onScan
        )

        addFeature(
            "✦",
            "Chat dengan NOVA",
            "Tanyakan apa saja kepada asisten AI",
            "CHAT",
            onOpenChat
        )

        addFeature(
            "⚙",
            "Pengaturan robot",
            "Atur ukuran, animasi, dan ekspresi",
            "SETTINGS",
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
            setPadding(dp(12), dp(13), dp(12), dp(13))
            background = rounded(Color.WHITE, 17, Color.rgb(240, 232, 237))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
            layoutParams = LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(10)
            }
        }

        val icon = TextView(context).apply {
            text = symbol
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(pink)
            background = rounded(softPink, 14)
            layoutParams = LayoutParams(dp(48), dp(48))
        }

        val details = LinearLayout(context).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
            setPadding(dp(12), 0, dp(5), 0)
        }

        details.addView(label(title, 14f, dark, true))
        details.addView(label(description, 11f, muted).apply {
            setPadding(0, dp(4), 0, 0)
        })

        val arrow = label("›", 25f, pink, true)

        item.addView(icon)
        item.addView(details)
        item.addView(arrow)

        addView(item)
    }

    private fun createFooter() {
        addView(label(
            "NOVA AI  •  YOUR PERSONAL ASSISTANT",
            9f,
            muted,
            true
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        })
    }
}
