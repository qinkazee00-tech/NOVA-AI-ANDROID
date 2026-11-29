
package com.nova.ai

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class ScreenCaptureService : Service() {

    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var scanning = false

    private val handler = Handler(Looper.getMainLooper())

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        val resultCode = intent?.getIntExtra(
            "resultCode",
            Activity.RESULT_CANCELED
        ) ?: Activity.RESULT_CANCELED

        val data = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(
                "projectionData",
                Intent::class.java
            )
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra("projectionData")
        }

        if (resultCode != Activity.RESULT_OK || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        startCapture(resultCode, data)

        return START_NOT_STICKY
    }

    private fun startCapture(
        resultCode: Int,
        data: Intent
    ) {
        createNotification()

        try {
            val manager = getSystemService(
                MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            projection = manager.getMediaProjection(
                resultCode,
                data
            )

            if (projection == null) {
                NovaScanBridge.deliver(
                    "NOVA: Tidak bisa memulai screen capture."
                )
                stopSelf()
                return
            }

            val metrics = DisplayMetrics()

            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager)
                .defaultDisplay.getRealMetrics(metrics)

            val width = metrics.widthPixels
            val height = metrics.heightPixels
            val density = metrics.densityDpi

            reader = ImageReader.newInstance(
                width,
                height,
                android.graphics.PixelFormat.RGBA_8888,
                2
            )

            display = projection?.createVirtualDisplay(
                "NOVA Screen Capture",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader?.surface,
                null,
                handler
            )

            handler.postDelayed({
                captureFrame()
            }, 900)

            projection?.registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        cleanup()
                        stopSelf()
                    }
                },
                handler
            )

        } catch (e: Exception) {
            NovaScanBridge.deliver(
                "NOVA Scan error: ${e.message}"
            )
            stopSelf()
        }
    }

    private fun captureFrame() {
        if (scanning) return
        scanning = true

        val image = reader?.acquireLatestImage()

        if (image == null) {
            scanning = false
            handler.postDelayed({
                captureFrame()
            }, 500)
            return
        }

        try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding =
                rowStride - pixelStride * image.width

            val bitmap = Bitmap.createBitmap(
                image.width + rowPadding / pixelStride,
                image.height,
                Bitmap.Config.ARGB_8888
            )

            bitmap.copyPixelsFromBuffer(buffer)
            image.close()

            val cropped = Bitmap.createBitmap(
                bitmap,
                0,
                0,
                image.width,
                image.height
            )

            bitmap.recycle()

            recognizeText(cropped)

        } catch (e: Exception) {
            image.close()
            scanning = false
            NovaScanBridge.deliver(
                "NOVA: Gagal mengambil gambar layar: ${e.message}"
            )
            stopSelf()
        }
    }

    private fun recognizeText(bitmap: Bitmap) {
        val recognizer = TextRecognition.getClient(
            TextRecognizerOptions.DEFAULT_OPTIONS
        )

        val inputImage = InputImage.fromBitmap(bitmap, 0)

        recognizer.process(inputImage)
            .addOnSuccessListener { result ->

                val text = result.text.trim()

                if (text.isBlank()) {
                    NovaScanBridge.deliver(
                        "NOVA tidak menemukan teks pada layar."
                    )
                } else {
                    NovaScanBridge.deliver(
                        "Teks yang terbaca dari layar:\n\n$text"
                    )
                }
            }
            .addOnFailureListener { error ->
                NovaScanBridge.deliver(
                    "OCR error: ${error.message}"
                )
            }
            .addOnCompleteListener {
                bitmap.recycle()
                recognizer.close()
                scanning = false
                stopSelf()
            }
    }

    private fun createNotification() {
        val channelId = "nova_scan_channel"

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                channelId,
                "NOVA Screen Scanner",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val notification = Notification.Builder(
            this,
            channelId
        )
            .setContentTitle("NOVA is scanning")
            .setContentText("Reading visible screen text.")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                2001,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(2001, notification)
        }
    }

    private fun cleanup() {
        handler.removeCallbacksAndMessages(null)
        display?.release()
        display = null
        reader?.close()
        reader = null
        projection = null
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
