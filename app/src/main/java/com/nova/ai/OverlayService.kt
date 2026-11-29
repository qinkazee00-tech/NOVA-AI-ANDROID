
package com.nova.ai

import android.app.Service
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.*
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.*
import android.widget.Toast
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import kotlin.math.abs
import kotlin.random.Random

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var robot: RobotView? = null
    private var animator: ValueAnimator? = null

    private val handler = Handler(Looper.getMainLooper())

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
            )

            val manager =
                getSystemService(NotificationManager::class.java)

            manager.createNotificationChannel(channel)
        }

        val notification = Notification.Builder(this, channelId)
            .setContentTitle("NOVA AI is active")
            .setContentText("Your floating assistant is running.")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                1001,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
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
            dp(100),
            dp(100),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(240)
        }

        robot = RobotView(this).apply {
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        }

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
                        robot?.nextExpression()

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

        animator = ValueAnimator.ofFloat(-4f, 4f).apply {
            duration = 1500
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

        handler.removeCallbacksAndMessages(null)

        robot?.let {
            if (it.isAttachedToWindow) {
                windowManager.removeView(it)
            }
        }

        robot = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        return START_NOT_STICKY
    }

    class RobotView(context: android.content.Context) :
        View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        private val purple = Color.rgb(164, 92, 255)
        private val dark = Color.rgb(17, 10, 30)
        private val white = Color.rgb(250, 248, 255)

        private enum class Expression {
            NORMAL,
            HAPPY,
            THINKING,
            SURPRISED,
            SLEEPY
        }

        private var expression = Expression.NORMAL
        private var blinking = false

        private val blinkHandler =
            Handler(Looper.getMainLooper())

        private val blinkRunnable = object : Runnable {
            override fun run() {
                blinking = true
                invalidate()

                blinkHandler.postDelayed({
                    blinking = false
                    invalidate()

                    blinkHandler.postDelayed(
                        this,
                        Random.nextLong(2500, 6000)
                    )
                }, 140)
            }
        }

        private val idleRunnable = object : Runnable {
            override fun run() {
                expression = when (Random.nextInt(4)) {
                    0 -> Expression.HAPPY
                    1 -> Expression.THINKING
                    2 -> Expression.SLEEPY
                    else -> Expression.NORMAL
                }

                invalidate()

                blinkHandler.postDelayed(
                    this,
                    Random.nextLong(6000, 10000)
                )
            }
        }

        init {
            blinkHandler.postDelayed(
                blinkRunnable,
                2500
            )

            blinkHandler.postDelayed(
                idleRunnable,
                5000
            )
        }

        fun nextExpression() {
            expression = when (expression) {
                Expression.NORMAL -> Expression.HAPPY
                Expression.HAPPY -> Expression.SURPRISED
                Expression.SURPRISED -> Expression.THINKING
                Expression.THINKING -> Expression.SLEEPY
                Expression.SLEEPY -> Expression.NORMAL
            }

            invalidate()
        }

        private fun drawGradientBody(
            canvas: Canvas,
            rect: RectF,
            radius: Float
        ) {
            paint.shader = LinearGradient(
                rect.left,
                rect.top,
                rect.right,
                rect.bottom,
                intArrayOf(
                    Color.WHITE,
                    white,
                    Color.rgb(195, 184, 225)
                ),
                null,
                Shader.TileMode.CLAMP
            )

            paint.setShadowLayer(
                9f,
                0f,
                5f,
                Color.argb(100, 100, 45, 180)
            )

            canvas.drawRoundRect(
                rect,
                radius,
                radius,
                paint
            )

            paint.shader = null
            paint.clearShadowLayer()
        }

        private fun drawEye(
            canvas: Canvas,
            x: Float,
            y: Float,
            width: Float,
            height: Float
        ) {
            paint.style = Paint.Style.FILL

            paint.color = Color.rgb(190, 120, 255)
            paint.setShadowLayer(10f, 0f, 0f, purple)

            if (blinking || expression == Expression.SLEEPY) {
                canvas.drawRoundRect(
                    RectF(
                        x - width / 2,
                        y - 2f,
                        x + width / 2,
                        y + 2f
                    ),
                    3f,
                    3f,
                    paint
                )
            } else {
                canvas.drawRoundRect(
                    RectF(
                        x - width / 2,
                        y - height / 2,
                        x + width / 2,
                        y + height / 2
                    ),
                    7f,
                    7f,
                    paint
                )
            }

            paint.clearShadowLayer()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            val scale = minOf(width, height) / 100f

            canvas.save()

            canvas.translate(
                (width - 100 * scale) / 2,
                (height - 100 * scale) / 2
            )

            canvas.scale(scale, scale)

            // Floating shadow
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(55, 130, 70, 220)

            canvas.drawOval(
                RectF(14f, 84f, 86f, 96f),
                paint
            )

            // Antenna
            paint.color = white
            canvas.drawRoundRect(
                RectF(47f, 3f, 53f, 24f),
                4f,
                4f,
                paint
            )

            paint.color = purple
            paint.setShadowLayer(9f, 0f, 0f, purple)
            canvas.drawCircle(50f, 5f, 6f, paint)
            paint.clearShadowLayer()

            // Body
            drawGradientBody(
                canvas,
                RectF(12f, 18f, 88f, 91f),
                25f
            )

            // Side ears
            paint.color = purple

            canvas.drawRoundRect(
                RectF(4f, 36f, 20f, 62f),
                8f,
                8f,
                paint
            )

            canvas.drawRoundRect(
                RectF(80f, 36f, 96f, 62f),
                8f,
                8f,
                paint
            )

            // Dark glass face
            paint.color = dark

            canvas.drawRoundRect(
                RectF(19f, 27f, 81f, 68f),
                17f,
                17f,
                paint
            )

            // Face reflection
            paint.color = Color.argb(35, 255, 255, 255)

            canvas.drawArc(
                RectF(23f, 29f, 76f, 55f),
                190f,
                150f,
                false,
                paint
            )

            // Eyes
            when (expression) {

                Expression.SURPRISED -> {
                    drawEye(canvas, 37f, 44f, 12f, 15f)
                    drawEye(canvas, 63f, 44f, 12f, 15f)
                }

                Expression.THINKING -> {
                    drawEye(canvas, 37f, 45f, 12f, 7f)
                    drawEye(canvas, 63f, 42f, 12f, 7f)
                }

                Expression.HAPPY -> {
                    paint.color = purple
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 4f
                    paint.strokeCap = Paint.Cap.ROUND

                    canvas.drawArc(
                        RectF(29f, 38f, 45f, 51f),
                        200f,
                        140f,
                        false,
                        paint
                    )

                    canvas.drawArc(
                        RectF(55f, 38f, 71f, 51f),
                        200f,
                        140f,
                        false,
                        paint
                    )

                    paint.style = Paint.Style.FILL
                }

                else -> {
                    drawEye(canvas, 37f, 44f, 12f, 13f)
                    drawEye(canvas, 63f, 44f, 12f, 13f)
                }
            }

            // Mouth
            paint.color = purple
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f
            paint.strokeCap = Paint.Cap.ROUND

            when (expression) {

                Expression.HAPPY -> {
                    canvas.drawArc(
                        RectF(42f, 49f, 58f, 62f),
                        15f,
                        150f,
                        false,
                        paint
                    )
                }

                Expression.SURPRISED -> {
                    paint.style = Paint.Style.FILL
                    canvas.drawOval(
                        RectF(45f, 51f, 55f, 61f),
                        paint
                    )
                }

                Expression.THINKING -> {
                    canvas.drawLine(
                        45f, 56f,
                        55f, 54f,
                        paint
                    )
                }

                Expression.SLEEPY -> {
                    canvas.drawLine(
                        45f, 55f,
                        55f, 55f,
                        paint
                    )
                }

                else -> {
                    canvas.drawArc(
                        RectF(43f, 48f, 57f, 60f),
                        15f,
                        150f,
                        false,
                        paint
                    )
                }
            }

            paint.style = Paint.Style.FILL

            // Chest
            paint.color = purple

            val diamond = Path().apply {
                moveTo(50f, 73f)
                lineTo(58f, 81f)
                lineTo(50f, 89f)
                lineTo(42f, 81f)
                close()
            }

            canvas.drawPath(diamond, paint)

            paint.color = Color.WHITE
            canvas.drawCircle(50f, 81f, 3f, paint)

            canvas.restore()
        }
    }
}
