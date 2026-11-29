
package com.nova.ai

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.media.projection.MediaProjectionManager

class MainActivity : Activity() {

    private lateinit var projectionManager: MediaProjectionManager
    private lateinit var status: TextView

    private val screenCaptureRequestCode = 1001
    private val purple = Color.rgb(145, 90, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        projectionManager = getSystemService(
            MEDIA_PROJECTION_SERVICE
        ) as MediaProjectionManager

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.rgb(12, 12, 20))
        }

        val title = TextView(this).apply {
            text = "NOVA AI"
            textSize = 34f
            setTextColor(purple)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Your On-Screen AI Assistant"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            text = "NOVA is ready to be configured."
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 24)
        }

        val overlayButton = Button(this).apply {
            text = "Enable Floating Robot"

            setOnClickListener {
                if (Settings.canDrawOverlays(this@MainActivity)) {
                    try {
                        val serviceIntent = Intent(
                            this@MainActivity,
                            OverlayService::class.java
                        )

                        startForegroundService(serviceIntent)

                        status.text = "NOVA Robot is active!"
                        text = "NOVA Robot Active"

                    } catch (e: Exception) {
                        status.text =
                            "Unable to start NOVA: ${e.message}"
                    }
                } else {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )

                    startActivity(intent)
                }
            }
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(status)

        layout.addView(
            overlayButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        setContentView(layout)
    }

    override fun onResume() {
        super.onResume()

        if (::status.isInitialized) {
            status.text = if (Settings.canDrawOverlays(this)) {
                "Overlay permission granted"
            } else {
                "Overlay permission required"
            }
        }
    }
}
