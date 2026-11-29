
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

    private lateinit var status: TextView

    private val purple = Color.rgb(145, 90, 255)

    companion object {
        const val ACTION_SCAN =
            "com.nova.ai.ACTION_SCAN_SCREEN"

        private const val REQUEST_SCREEN_CAPTURE = 200
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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
            text = "NOVA is ready."
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 24)
        }

        val enableButton = Button(this).apply {
            text = "Enable Floating Robot"

            setOnClickListener {
                if (Settings.canDrawOverlays(this@MainActivity)) {
                    try {
                        startForegroundService(
                            Intent(
                                this@MainActivity,
                                OverlayService::class.java
                            )
                        )

                        status.text = "NOVA Robot is active!"
                    } catch (e: Exception) {
                        status.text = "Unable to start: ${e.message}"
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

        val disableButton = Button(this).apply {
            text = "Turn OFF Robot"

            setOnClickListener {
                stopService(
                    Intent(
                        this@MainActivity,
                        OverlayService::class.java
                    )
                )

                status.text = "NOVA Robot is turned OFF."
            }
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(status)

        layout.addView(
            enableButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        layout.addView(
            disableButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        setContentView(layout)

        handleScanIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleScanIntent(intent)
    }

    private fun handleScanIntent(intent: Intent?) {
        if (intent?.action != ACTION_SCAN) return

        intent.action = null

        requestScreenCapture()
    }

    private fun requestScreenCapture() {
        try {
            val manager = getSystemService(
                MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            status.text = "Waiting for screen permission..."

            startActivityForResult(
                manager.createScreenCaptureIntent(),
                REQUEST_SCREEN_CAPTURE
            )

        } catch (e: Exception) {
            status.text = "Scan error: ${e.message}"
        }
    }

    @Deprecated("Using Android activity result callback")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode != REQUEST_SCREEN_CAPTURE) return

        if (resultCode == RESULT_OK && data != null) {

            val serviceIntent = Intent(
                this,
                ScreenCaptureService::class.java
            ).apply {
                putExtra("resultCode", resultCode)
                putExtra("projectionData", data)
            }

            try {
                startForegroundService(serviceIntent)
                status.text = "NOVA is scanning your screen..."
            } catch (e: Exception) {
                status.text = "Unable to start scanner: ${e.message}"
            }

        } else {
            status.text = "Screen capture permission cancelled."
        }
    }
}
