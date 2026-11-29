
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
import android.view.WindowManager
import android.util.DisplayMetrics
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class ScreenCaptureService : Service() {

    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null

    private val handler = Handler(Looper.getMainLooper())

    private var scanning = false
    private var attempts = 0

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
            intent?.getParcelableExtra<Intent>("projectionData")
        }

        if (resultCode != Activity.RESULT_OK || data == null) {
            reportError("Izin screen capture tidak tersedia.")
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
        try {
            createNotification()

            val manager = getSystemService(
                MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            projection = manager.getMediaProjection(
                resultCode,
                data
            )

            val activeProjection = projection
                ?: throw IllegalStateException(
                    "MediaProjection tidak tersedia."
                )

            activeProjection.registerCallback(
                object : MediaProjection.Callback() {
                    override fun onStop() {
                        cleanup()
                        stopSelf()
                    }
                },
                handler
            )

            val metrics = DisplayMetrics()

            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager)
                .defaultDisplay.getRealMetrics(metrics)

            reader = ImageReader.newInstance(
                metrics.widthPixels,
                metrics.heightPixels,
                android.graphics.PixelFormat.RGBA_8888,
                2
            )

            display = activeProjection.createVirtualDisplay(
                "NOVA Screen Capture",
                metrics.widthPixels,
                metrics.heightPixels,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader?.surface,
                null,
                handler
            )

            handler.postDelayed({
                captureFrame()
            }, 1200)

        } catch (e: Exception) {
            reportError("Gagal memulai pemindaian: ${e.message}")
            stopSelf()
        }
    }

    private fun captureFrame() {
        if (scanning) return

        val image = reader?.acquireLatestImage()

        if (image == null) {
            attempts++

            if (attempts < 8) {
                handler.postDelayed({
                    captureFrame()
                }, 350)
            } else {
                reportError(
                    "Tidak berhasil mengambil gambar layar."
                )
                stopSelf()
            }

            return
        }

        scanning = true

        var bitmap: Bitmap? = null

        try {
            val plane = image.planes[0]
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride

            val rowPadding =
                rowStride - pixelStride * image.width

            val paddedBitmap = Bitmap.createBitmap(
                image.width + rowPadding / pixelStride,
                image.height,
                Bitmap.Config.ARGB_8888
            )

            paddedBitmap.copyPixelsFromBuffer(buffer)

            bitmap = Bitmap.createBitmap(
                paddedBitmap,
                0,
                0,
                image.width,
                image.height
            )

            paddedBitmap.recycle()

        } catch (e: Exception) {
            reportError("Gagal memproses gambar: ${e.message}")
            stopSelf()
        } finally {
            image.close()
        }

        bitmap?.let {
            recognizeText(it)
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
                        "NOVA tidak menemukan teks soal pada layar. " +
                        "Coba posisikan soal agar terlihat jelas."
                    )
                } else {
                    sendQuestionToAI(text)
                }
            }
            .addOnFailureListener { error ->
                reportError("OCR error: ${error.message}")
            }
            .addOnCompleteListener {
                bitmap.recycle()
                recognizer.close()
                stopSelf()
            }
    }

    private fun sendQuestionToAI(ocrText: String) {

        val prompt = """
Kamu adalah NOVA AI, asisten belajar.

Tugasmu adalah membaca teks hasil pemindaian layar berikut.
Identifikasi pertanyaan, instruksi, dan pilihan jawaban jika ada.

Berikan hasil dengan format:

📘 SOAL
Tuliskan inti pertanyaan yang terdeteksi.

✅ JAWABAN
Berikan jawaban yang paling tepat berdasarkan informasi soal.

🧠 PENJELASAN
Jelaskan alasan dan langkah penyelesaiannya secara sederhana.

Jika ada pilihan A, B, C, D, atau lainnya:
- Periksa setiap pilihan.
- Sebutkan huruf dan isi pilihan yang benar.
- Jelaskan alasan pilihan tersebut.

Jika teks tidak lengkap atau tidak terbaca:
- Jangan mengarang soal atau jawaban.
- Sebutkan bagian yang perlu dipindai ulang.

Berikut hasil pemindaian layar:

$ocrText
        """.trimIndent()

        NovaScanBridge.deliver(prompt)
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
            .setContentText("Recognizing visible screen questions.")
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

    private fun reportError(message: String) {
        NovaScanBridge.deliver("NOVA: $message")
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
