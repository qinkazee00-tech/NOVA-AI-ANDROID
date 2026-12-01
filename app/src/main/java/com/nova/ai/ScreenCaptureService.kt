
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
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class ScreenCaptureService : Service() {

    companion object {
        const val ACTION_CAPTURE = "com.nova.ai.CAPTURE_FRAME"
        const val ACTION_STOP = "com.nova.ai.STOP_CAPTURE"

        @Volatile
        var isSessionActive = false
            private set
    }

    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null

    private val handler = Handler(Looper.getMainLooper())

    private var scanning = false
    private var attempts = 0
    private var cleanedUp = false

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            ACTION_CAPTURE -> {
                requestScan()
                return START_NOT_STICKY
            }

            ACTION_STOP -> {
                stopSession()
                return START_NOT_STICKY
            }
        }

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

            val metrics = android.util.DisplayMetrics()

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

            isSessionActive = true

            handler.postDelayed({
                requestScan()
            }, 1200)

        } catch (e: Exception) {
            reportError(
                "Gagal memulai pemindaian: ${e.message}"
            )
            stopSession()
        }
    }

    private fun requestScan() {
        if (!isSessionActive || scanning) return

        scanning = true
        attempts = 0

        handler.postDelayed({
            captureFrame()
        }, 500)
    }

    private fun captureFrame() {
        if (!isSessionActive) {
            scanning = false
            return
        }

        val image = reader?.acquireLatestImage()

        if (image == null) {
            attempts++

            if (attempts < 8) {
                handler.postDelayed({
                    captureFrame()
                }, 350)
            } else {
                scanning = false
                reportError(
                    "Gambar layar belum tersedia. Tekan Next untuk mencoba lagi."
                )
            }

            return
        }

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
            reportError(
                "Gagal memproses gambar: ${e.message}"
            )
        } finally {
            image.close()
        }

        if (bitmap != null) {
            recognizeText(bitmap)
        } else {
            scanning = false
        }
    }

    private fun recognizeText(bitmap: Bitmap) {
        val recognizer = TextRecognition.getClient(
            TextRecognizerOptions.DEFAULT_OPTIONS
        )

        try {
            val inputImage = InputImage.fromBitmap(bitmap, 0)

            recognizer.process(inputImage)
                .addOnSuccessListener { result ->

                    val text = result.text.trim()

                    if (text.isBlank()) {
                        NovaScanBridge.deliver(
                            "NOVA tidak menemukan teks soal pada layar. " +
                            "Pastikan soal terlihat jelas, lalu tekan Next."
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
                    scanning = false
                }

        } catch (e: Exception) {
            bitmap.recycle()
            recognizer.close()
            scanning = false
            reportError("Gagal membaca teks: ${e.message}")
        }
    }

    
private fun sendQuestionToAI(ocrText: String) {

    val prompt = """
Kamu adalah NOVA AI, asisten cerdas yang membantu
pengguna memahami soal dan materi.

Analisis hasil pemindaian layar berikut.

TUGAS:
1. Identifikasi pertanyaan yang terlihat.
2. Berikan jawaban yang paling tepat.
3. Jelaskan alasan dan proses penyelesaiannya.
4. Jika terdapat pilihan jawaban, identifikasi pilihan
   yang sesuai beserta isinya.
5. Jika teks tidak lengkap, jelaskan bagian yang kurang.
6. Jangan mengarang informasi yang tidak terlihat.

FORMAT JAWABAN:

SOAL
Ringkasan pertanyaan yang terdeteksi.

JAWABAN
Jawaban yang tepat.

PENJELASAN
Penjelasan langkah demi langkah.

HASIL PEMINDAIAN:
$ocrText
    """.trimIndent()

    NovaScanBridge.deliver("NOVA sedang menganalisis layar...")

    NovaApi.sendMessage(prompt) { success, response ->

        if (success) {
            NovaScanBridge.deliver(response)
        } else {
            NovaScanBridge.deliver(
                "NOVA gagal mendapatkan jawaban AI:\n$response"
            )
        }
    }
}

private fun reportError(message: String) {
    NovaScanBridge.deliver(message)
    scanning = false
}

private fun createNotification() {
    val channelId = "nova_screen_capture"

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            channelId,
            "NOVA Screen Capture",
            NotificationManager.IMPORTANCE_LOW
        )

        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    val notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Notification.Builder(this, channelId)
    } else {
        @Suppress("DEPRECATION")
        Notification.Builder(this)
    }
        .setContentTitle("NOVA AI")
        .setContentText("Screen capture sedang aktif")
        .setSmallIcon(android.R.drawable.ic_menu_camera)
        .setOngoing(true)
        .build()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        startForeground(
            1001,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        )
    } else {
        startForeground(1001, notification)
    }
}


    private fun stopSession() {
        if (cleanedUp) {
            stopSelf()
            return
        }

        try {
            projection?.stop()
        } catch (_: Exception) {
        }

        cleanup()
        stopSelf()
    }

    private fun cleanup() {
        if (cleanedUp) return
        cleanedUp = true

        isSessionActive = false
        scanning = false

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
