
package com.nova.ai

import android.app.Service
import android.content.Intent
import android.graphics.*
import android.os.IBinder
import android.view.*
import android.widget.Toast
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import kotlin.math.abs
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var robotView: View
    private var robot: RobotView? = null
    private var animator: ValueAnimator? = null

    private var startX = 0
    private var startY = 0
    private var touchX = 0f
    private var touchY = 0f

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

private fun startNovaForeground() {
    val channelId = "nova_overlay_channel"

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            channelId,
            "NOVA Assistant",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "NOVA floating assistant status"
        }

        val manager =
            getSystemService(NotificationManager::class.java)

        manager.createNotificationChannel(channel)
    }

    val notification = Notification.Builder(this, channelId)
        .setContentTitle("NOVA AI is active")
        .setContentText("Floating robot is running.")
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setOngoing(true)
        .build()

    if (Build.VERSION.SDK_INT >= 29) {
    startForeground(
        1001,
        notification,
        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
    )
} else {
    startForeground(1001, notification)
    }
}

    override fun onCreate() {
    super.onCreate()
    startNovaForeground()

        windowManager =
            getSystemService(WINDOW_SERVICE) as WindowManager

        val params = WindowManager.LayoutParams(
            dp(88),
            dp(88),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(240)
        }

        robot = RobotView(this)

        robot?.setOnTouchListener { view, event ->

            when (event.action) {

                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    params.x =
                        startX + (event.rawX - touchX).toInt()

                    params.y =
                        startY + (event.rawY - touchY).toInt()

                    windowManager.updateViewLayout(view, params)
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val moved =
                        abs(event.rawX - touchX) > dp(8) ||
                        abs(event.rawY - touchY) > dp(8)

                    if (!moved) {
                        Toast.makeText(
                            this,
                            "Halo! Aku NOVA 💜",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    true
                }

                else -> false
            }
        }

        robot?.let {
            windowManager.addView(it, params)
        }

        animator = ValueAnimator.ofFloat(-3f, 3f).apply {
            duration = 1400
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()

            addUpdateListener {
                robot?.translationY =
                    it.animatedValue as Float
            }

            start()
        }
    }

    override fun onDestroy() {
        animator?.cancel()
        animator = null

        robot?.let {
            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
            }
        }

        robot = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    class RobotView(context: android.content.Context) :
        View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        private val purple = Color.rgb(155, 85, 255)
        private val dark = Color.rgb(20, 12, 35)
        private val white = Color.rgb(240, 237, 255)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            val scale = minOf(width, height) / 100f

            canvas.save()
            canvas.translate(
                (width - 100 * scale) / 2,
                (height - 100 * scale) / 2
            )
            canvas.scale(scale, scale)

            // Floating ring
            paint.color = purple
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f

            canvas.drawOval(
                RectF(8f, 69f, 92f, 91f),
                paint
            )

            paint.style = Paint.Style.FILL

            // Antenna
            paint.color = white
            canvas.drawRoundRect(
                RectF(47f, 3f, 53f, 22f),
                4f, 4f, paint
            )

            paint.color = purple
            canvas.drawCircle(50f, 5f, 5f, paint)

            // Head
            paint.color = white
            canvas.drawRoundRect(
                RectF(13f, 17f, 87f, 72f),
                22f, 22f, paint
            )

            // Side headphones
            paint.color = purple
            canvas.drawRoundRect(
                RectF(5f, 31f, 22f, 58f),
                8f, 8f, paint
            )

            canvas.drawRoundRect(
                RectF(78f, 31f, 95f, 58f),
                8f, 8f, paint
            )

            // Face screen
            paint.color = dark
            canvas.drawRoundRect(
                RectF(21f, 25f, 79f, 64f),
                15f, 15f, paint
            )

            // Glowing eyes
            paint.color = purple
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 4f
            paint.strokeCap = Paint.Cap.ROUND

            canvas.drawArc(
                RectF(31f, 35f, 44f, 50f),
                200f, 140f, false, paint
            )

            canvas.drawArc(
                RectF(56f, 35f, 69f, 50f),
                200f, 140f, false, paint
            )

            paint.style = Paint.Style.FILL
            paint.strokeCap = Paint.Cap.BUTT

            // Smile
            paint.color = purple
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f

            canvas.drawArc(
                RectF(43f, 44f, 57f, 56f),
                20f, 140f, false, paint
            )

            paint.style = Paint.Style.FILL

            // Small body
            paint.color = white
            canvas.drawRoundRect(
                RectF(35f, 68f, 65f, 88f),
                10f, 10f, paint
            )

            // Chest symbol
            paint.color = purple
            val diamond = Path().apply {
                moveTo(50f, 72f)
                lineTo(57f, 79f)
                lineTo(50f, 86f)
                lineTo(43f, 79f)
                close()
            }

            canvas.drawPath(diamond, paint)

            canvas.restore()
        }
    }
        override fun onDestroy() {
    super.onDestroy()

    try {
        if (::windowManager.isInitialized && ::robotView.isInitialized) {
            windowManager.removeView(robotView)
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
        }
}
