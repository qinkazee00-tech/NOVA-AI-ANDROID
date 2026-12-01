
package com.nova.ai

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.*
import android.os.*
import android.view.*
import android.widget.*
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import kotlin.math.abs
import kotlin.random.Random

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager

    private var robot: RobotView? = null
    private var homePanel: NovaHomePanel? = null
private var chatPanel: NovaChatPanel? = null
    private var animator: ValueAnimator? = null
    private var robotParams: WindowManager.LayoutParams? = null

    private var startX = 0
    private var startY = 0
    private var touchX = 0f
    private var touchY = 0f

    private val prefs by lazy {
        getSharedPreferences("nova_robot_settings", MODE_PRIVATE)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun startNovaForeground() {
        val channelId = "nova_overlay_channel"

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                channelId,
                "NOVA Assistant",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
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

        val savedSize = prefs.getString("size", "Medium") ?: "Medium"
        val initialSize = sizeDp(savedSize)

        robotParams = WindowManager.LayoutParams(
            dp(initialSize),
            dp(initialSize),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(240)
        }

        robot = RobotView(this)

        robot?.setAnimationEnabled(
            prefs.getBoolean("animation", true)
        )

        robot?.setOnTouchListener { view, event ->
            val params = robotParams ?: return@setOnTouchListener false

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchX).toInt()
                    params.y = startY + (event.rawY - touchY).toInt()

                    windowManager.updateViewLayout(view, params)
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val moved =
                        abs(event.rawX - touchX) > dp(8) ||
                        abs(event.rawY - touchY) > dp(8)

                    if (!moved) {
                        robot?.showHappy()
                        showHomePanel()
                    }
                    true
                }

                else -> false
            }
        }

        robot?.let {
            windowManager.addView(it, robotParams)
        }

        startFloatingAnimation()
    }

    private fun sizeDp(size: String): Int = when (size) {
        "Small" -> 58
        "Large" -> 96
        else -> 76
    }

    private fun startFloatingAnimation() {
        animator?.cancel()

        animator = ValueAnimator.ofFloat(-3f, 3f).apply {
            duration = 1500
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()

            addUpdateListener {
                robot?.translationY =
                    if (prefs.getBoolean("animation", true))
                        it.animatedValue as Float
                    else 0f
            }
            start()
        }
    }

    private fun applyRobotSize(size: String) {
        prefs.edit().putString("size", size).apply()

        val params = robotParams ?: return
        val pixels = dp(sizeDp(size))

        params.width = pixels
        params.height = pixels

        robot?.let {
            windowManager.updateViewLayout(it, params)
        }
    }

    private fun setRobotAnimation(enabled: Boolean) {
        prefs.edit().putBoolean("animation", enabled).apply()
        robot?.setAnimationEnabled(enabled)

        if (!enabled) {
            robot?.translationY = 0f
        }
    }

    private fun showRobotSettings() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }

        val sizeLabel = TextView(this).apply {
            text = "Robot Size"
            textSize = 16f
        }

        val sizeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@OverlayService,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("Small", "Medium", "Large")
            )

            setSelection(
                when (prefs.getString("size", "Medium")) {
                    "Small" -> 0
                    "Large" -> 2
                    else -> 1
                }
            )
        }

        val animationSwitch = Switch(this).apply {
            text = "Floating Animation"
            isChecked = prefs.getBoolean("animation", true)
        }

        val expressionButton = Button(this).apply {
            text = "Change Expression"
            setOnClickListener {
                showExpressionPicker()
            }
        }

        container.addView(sizeLabel)
        container.addView(sizeSpinner)
        container.addView(animationSwitch)
        container.addView(expressionButton)

        AlertDialog.Builder(this)
            .setTitle("NOVA Robot Settings")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                applyRobotSize(
                    sizeSpinner.selectedItem.toString()
                )
                setRobotAnimation(animationSwitch.isChecked)

                Toast.makeText(
                    this,
                    "Robot settings saved.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showExpressionPicker() {
        val expressions = arrayOf(
            "Normal",
            "Happy",
            "Thinking",
            "Surprised",
            "Sleepy"
        )

        AlertDialog.Builder(this)
            .setTitle("Robot Expression")
            .setItems(expressions) { _, which ->
                when (which) {
                    0 -> robot?.showNormal()
                    1 -> robot?.showHappy()
                    2 -> robot?.showThinking()
                    3 -> robot?.showSurprised()
                    4 -> robot?.showSleepy()
                }
            }
            .show()
    }

    
private fun showHomePanel() {
    if (homePanel != null) return

    val metrics = resources.displayMetrics

    val panelWidth = minOf(
        dp(380),
        metrics.widthPixels - dp(24)
    )

    val panelHeight = minOf(
        dp(620),
        metrics.heightPixels - dp(70)
    )

    val panel = NovaHomePanel(
        context = this,
        onClose = { closeHomePanel() },
        onOpenChat = {
            closeHomePanel()
            showChatPanelForFeature()
        },
        onScan = {
            closeHomePanel()
            val intent = Intent(
                this,
                MainActivity::class.java
            ).apply {
                action = MainActivity.ACTION_SCAN
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        },
        onSettings = {
            showRobotSettings()
        }
    )

    val params = WindowManager.LayoutParams(
        panelWidth,
        panelHeight,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.CENTER
        softInputMode =
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    }

    try {
        windowManager.addView(panel, params)
        homePanel = panel
        robot?.showHappy()
    } catch (e: Exception) {
        Toast.makeText(
            this,
            "Cannot open NOVA menu: ${e.message}",
            Toast.LENGTH_SHORT
        ).show()
    }
}

private fun closeHomePanel() {
    homePanel?.let {
        if (it.isAttachedToWindow) {
            windowManager.removeView(it)
        }
    }

    homePanel = null
    robot?.showNormal()
}

private fun showChatPanelForFeature() {
    if (chatPanel != null) return

    val panelWidth = minOf(
        dp(360),
        resources.displayMetrics.widthPixels - dp(24)
    )

    val panelHeight = minOf(
        dp(520),
        resources.displayMetrics.heightPixels - dp(100)
    )

    val panel = NovaChatPanel(this) {
        closeChatPanel()
    }

    val params = WindowManager.LayoutParams(
        panelWidth,
        panelHeight,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.CENTER
        softInputMode =
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    }

    try {
        windowManager.addView(panel, params)
        chatPanel = panel
        robot?.showThinking()
    } catch (e: Exception) {
        Toast.makeText(
            this,
            "Cannot open NOVA chat: ${e.message}",
            Toast.LENGTH_SHORT
        ).show()
    }
}

private fun closeChatPanel() {
    chatPanel?.let {
        if (it.isAttachedToWindow) {
            windowManager.removeView(it)
        }
    }

    chatPanel = null
    robot?.showNormal()
}


        chatPanel = null
        robot?.showNormal()
    }

    override fun onDestroy() {
        animator?.cancel()
        animator = null

        closeHomePanel()
        closeChatPanel()
        
        robot?.dispose()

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
    ): Int = START_NOT_STICKY

    class RobotView(context: Context) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        private val purple = Color.rgb(164, 92, 255)
        private val dark = Color.rgb(17, 10, 30)
        private val white = Color.rgb(250, 248, 255)

        private enum class Expression {
            NORMAL, HAPPY, THINKING, SURPRISED, SLEEPY
        }

        private var expression = Expression.NORMAL
        private var blinking = false
        private var animationEnabled = true

        private val handler = Handler(Looper.getMainLooper())

        private val blinkRunnable = object : Runnable {
            override fun run() {
                if (animationEnabled) {
                    blinking = true
                    invalidate()

                    handler.postDelayed({
                        blinking = false
                        invalidate()
                        handler.postDelayed(
                            this,
                            Random.nextLong(2500, 6000)
                        )
                    }, 140)
                } else {
                    handler.postDelayed(this, 1500)
                }
            }
        }

        private val idleRunnable = object : Runnable {
            override fun run() {
                if (animationEnabled &&
                    expression == Expression.NORMAL
                ) {
                    expression = when (Random.nextInt(4)) {
                        0 -> Expression.HAPPY
                        1 -> Expression.THINKING
                        2 -> Expression.SURPRISED
                        else -> Expression.NORMAL
                    }
                    invalidate()
                }

                handler.postDelayed(
                    this,
                    Random.nextLong(7000, 11000)
                )
            }
        }

        init {
            handler.postDelayed(blinkRunnable, 2500)
            handler.postDelayed(idleRunnable, 5000)
        }

        fun setAnimationEnabled(enabled: Boolean) {
            animationEnabled = enabled
            if (!enabled) {
                blinking = false
            }
            invalidate()
        }

        fun showHappy() {
            expression = Expression.HAPPY
            invalidate()
        }

        fun showThinking() {
            expression = Expression.THINKING
            invalidate()
        }

        fun showNormal() {
            expression = Expression.NORMAL
            invalidate()
        }

        fun showSurprised() {
            expression = Expression.SURPRISED
            invalidate()
        }

        fun showSleepy() {
            expression = Expression.SLEEPY
            invalidate()
        }

        fun dispose() {
            handler.removeCallbacksAndMessages(null)
        }

        private fun gradient(
            canvas: Canvas,
            rect: RectF,
            radius: Float
        ) {
            paint.style = Paint.Style.FILL
            paint.shader = LinearGradient(
                rect.left,
                rect.top,
                rect.right,
                rect.bottom,
                intArrayOf(
                    Color.WHITE,
                    white,
                    Color.rgb(190, 177, 225)
                ),
                null,
                Shader.TileMode.CLAMP
            )

            paint.setShadowLayer(
                5f, 0f, 3f,
                Color.argb(100, 100, 45, 180)
            )

            canvas.drawRoundRect(
                rect, radius, radius, paint
            )

            paint.shader = null
            paint.clearShadowLayer()
        }

        private fun drawEye(
            canvas: Canvas,
            x: Float,
            y: Float,
            w: Float,
            h: Float
        ) {
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(195, 130, 255)
            paint.setShadowLayer(7f, 0f, 0f, purple)

            if (blinking || expression == Expression.SLEEPY) {
                canvas.drawRoundRect(
                    RectF(x - w / 2, y - 2f, x + w / 2, y + 2f),
                    3f, 3f, paint
                )
            } else {
                canvas.drawRoundRect(
                    RectF(
                        x - w / 2, y - h / 2,
                        x + w / 2, y + h / 2
                    ),
                    7f, 7f, paint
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

            paint.color = Color.argb(55, 120, 65, 190)
            paint.style = Paint.Style.FILL
            canvas.drawOval(
                RectF(25f, 91f, 75f, 98f), paint
            )

            paint.color = white
            canvas.drawRoundRect(
                RectF(48f, 4f, 52f, 20f),
                3f, 3f, paint
            )

            paint.color = purple
            paint.setShadowLayer(7f, 0f, 0f, purple)
            canvas.drawCircle(50f, 5f, 5f, paint)
            paint.clearShadowLayer()

            gradient(canvas, RectF(38f, 79f, 47f, 94f), 5f)
            gradient(canvas, RectF(53f, 79f, 62f, 94f), 5f)
            gradient(canvas, RectF(33f, 89f, 48f, 96f), 4f)
            gradient(canvas, RectF(52f, 89f, 67f, 96f), 4f)

            gradient(canvas, RectF(17f, 57f, 31f, 76f), 7f)
            gradient(canvas, RectF(69f, 57f, 83f, 76f), 7f)
            gradient(canvas, RectF(30f, 64f, 70f, 87f), 12f)

            paint.color = purple
            val diamond = Path().apply {
                moveTo(50f, 68f)
                lineTo(57f, 76f)
                lineTo(50f, 83f)
                lineTo(43f, 76f)
                close()
            }
            canvas.drawPath(diamond, paint)

            paint.color = Color.WHITE
            canvas.drawCircle(50f, 76f, 2.5f, paint)

            gradient(canvas, RectF(11f, 17f, 89f, 73f), 23f)

            paint.color = purple
            canvas.drawRoundRect(
                RectF(5f, 39f, 19f, 58f),
                7f, 7f, paint
            )
            canvas.drawRoundRect(
                RectF(81f, 39f, 95f, 58f),
                7f, 7f, paint
            )

            paint.color = dark
            canvas.drawRoundRect(
                RectF(19f, 27f, 81f, 65f),
                15f, 15f, paint
            )

            paint.color = Color.argb(35, 255, 255, 255)
            canvas.drawArc(
                RectF(23f, 28f, 76f, 53f),
                190f, 145f, false, paint
            )

            when (expression) {
                Expression.HAPPY -> {
                    paint.color = purple
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 3.5f
                    paint.strokeCap = Paint.Cap.ROUND

                    canvas.drawArc(
                        RectF(29f, 37f, 45f, 51f),
                        200f, 140f, false, paint
                    )
                    canvas.drawArc(
                        RectF(55f, 37f, 71f, 51f),
                        200f, 140f, false, paint
                    )
                }

                Expression.SURPRISED -> {
                    drawEye(canvas, 37f, 44f, 12f, 15f)
                    drawEye(canvas, 63f, 44f, 12f, 15f)
                }

                Expression.THINKING -> {
                    drawEye(canvas, 37f, 44f, 12f, 7f)
                    drawEye(canvas, 63f, 42f, 12f, 7f)
                }

                else -> {
                    drawEye(canvas, 37f, 44f, 12f, 13f)
                    drawEye(canvas, 63f, 44f, 12f, 13f)
                }
            }

            paint.color = purple
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f
            paint.strokeCap = Paint.Cap.ROUND

            when (expression) {
                Expression.HAPPY -> canvas.drawArc(
                    RectF(42f, 48f, 58f, 61f),
                    15f, 150f, false, paint
                )

                Expression.SURPRISED -> {
                    paint.style = Paint.Style.FILL
                    canvas.drawOval(
                        RectF(45f, 51f, 55f, 61f), paint
                    )
                }

                Expression.THINKING -> canvas.drawLine(
                    45f, 55f, 55f, 53f, paint
                )

                else -> canvas.drawArc(
                    RectF(43f, 49f, 57f, 60f),
                    15f, 150f, false, paint
                )
            }

            canvas.restore()
        }
    }
}
