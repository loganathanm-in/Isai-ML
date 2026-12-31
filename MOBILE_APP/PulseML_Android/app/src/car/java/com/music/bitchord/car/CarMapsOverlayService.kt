package com.music.bitchord.car

import android.annotation.SuppressLint
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.music.bitchord.R
import com.music.bitchord.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Lightweight draggable Liquid-Glass floating mini-controller shown over Google Maps
 * (and other apps) while driving so Dad can tap ONCE to return to Isai ML Car,
 * skip Next/Prev, Play/Pause, or trigger Voice Mic without leaving navigation!
 *
 * Uses pure Android Views (zero Compose lifecycle overhead, <1MB RAM on myTVS AP-92).
 */
class CarMapsOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var controller: MediaController? = null
    private var expanded = false
    private var autoCollapseRunnable: Runnable? = null

    private var playPauseBtn: TextView? = null
    private var actionsRow: LinearLayout? = null
    private var badgeView: ImageView? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updatePlayIcon(isPlaying)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        CarPreferences.init(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_HIDE) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this) || !CarPreferences.mapsOverlayEnabled.value) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (rootView == null) {
            attachOverlay()
        }
        if (controller == null) {
            connectController()
        }
        return START_NOT_STICKY
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun connectController() {
        scope.launch {
            runCatching {
                val token = SessionToken(this@CarMapsOverlayService, ComponentName(this@CarMapsOverlayService, PlaybackService::class.java))
                val c = MediaController.Builder(this@CarMapsOverlayService, token).buildAsync().await()
                controller = c
                c.addListener(playerListener)
                updatePlayIcon(c.isPlaying)
            }
        }
    }

    private fun updatePlayIcon(isPlaying: Boolean) {
        playPauseBtn?.text = if (isPlaying) "⏸" else "▶"
    }

    private fun returnToCarApp(triggerVoice: Boolean = false) {
        val i = Intent(this, CarMainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            if (triggerVoice) putExtra(CarMainActivity.EXTRA_TRIGGER_VOICE, true)
        }
        runCatching { startActivity(i) }
        stopSelf()
    }

    private fun scheduleAutoCollapse() {
        autoCollapseRunnable?.let { handler.removeCallbacks(it) }
        val r = Runnable {
            if (expanded) setExpanded(false)
        }
        autoCollapseRunnable = r
        handler.postDelayed(r, 5_500L)
    }

    private fun setExpanded(expand: Boolean) {
        expanded = expand
        actionsRow?.visibility = if (expand) View.VISIBLE else View.GONE
        val bg = rootView?.background as? GradientDrawable
        bg?.cornerRadius = dp(if (expand) 30 else 28).toFloat()
        if (expand) {
            scheduleAutoCollapse()
        } else {
            autoCollapseRunnable?.let { handler.removeCallbacks(it) }
        }
        rootView?.let { v ->
            params?.let { p ->
                runCatching { windowManager?.updateViewLayout(v, p) }
            }
        }
    }

    private fun makeGlassAction(label: String, sizeSp: Float = 16f, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            gravity = Gravity.CENTER
            val sz = dp(42)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                marginStart = dp(4)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(46, 255, 255, 255))
                setStroke(dp(1), Color.argb(72, 255, 255, 255))
            }
            setOnClickListener {
                onClick()
                if (expanded) scheduleAutoCollapse()
            }
        }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOverlay() {
        val wm = windowManager ?: return
        val dm = resources.displayMetrics
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dm.widthPixels - dp(76)
            y = (dm.heightPixels * 0.34f).toInt()
        }
        params = lp

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            elevation = dp(10).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(28).toFloat()
                setColor(Color.argb(218, 22, 12, 18))
                setStroke(dp(1), Color.argb(120, 255, 55, 95))
            }
        }

        // Main ML Car floating badge (tap -> toggle controls; double-tap/open -> return to app!)
        val badge = ImageView(this).apply {
            setImageResource(R.drawable.isaiml_white_note)
            scaleType = ImageView.ScaleType.FIT_CENTER
            val pad = dp(9)
            setPadding(pad, pad, pad, pad)
            val sz = dp(44)
            layoutParams = LinearLayout.LayoutParams(sz, sz)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(Color.rgb(255, 55, 95), Color.rgb(190, 18, 60))
                orientation = GradientDrawable.Orientation.TL_BR
                setStroke(dp(1), Color.argb(110, 255, 255, 255))
            }
        }
        badgeView = badge

        // Drag + tap handler on main badge
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        badge.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startX = lp.x
                    startY = lp.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downX).toInt()
                    val dy = (ev.rawY - downY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) {
                        lp.x = (startX + dx).coerceIn(dp(6), dm.widthPixels - dp(60))
                        lp.y = (startY + dy).coerceIn(dp(24), dm.heightPixels - dp(120))
                        runCatching { wm.updateViewLayout(container, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        setExpanded(!expanded)
                    } else {
                        // Snap neatly to closest horizontal edge
                        val mid = dm.widthPixels / 2
                        lp.x = if (lp.x + dp(28) < mid) dp(8) else dm.widthPixels - dp(64)
                        runCatching { wm.updateViewLayout(container, lp) }
                    }
                    true
                }
                else -> false
            }
        }

        // Expandable controls pill
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(4), 0, dp(4), 0)
        }
        val prevBtn = makeGlassAction("⏮", 15f) {
            controller?.let { it.seekToPrevious(); it.playWhenReady = true; it.play() }
        }
        val ppBtn = makeGlassAction(if (controller?.isPlaying == true) "⏸" else "▶", 16f) {
            controller?.let { if (it.isPlaying) it.pause() else { it.playWhenReady = true; it.play() } }
        }
        playPauseBtn = ppBtn
        val nextBtn = makeGlassAction("⏭", 15f) {
            controller?.let { it.seekToNextMediaItem(); it.playWhenReady = true; it.play() }
        }
        val micBtn = makeGlassAction("🎤", 15f) {
            returnToCarApp(triggerVoice = true)
        }
        val openAppBtn = TextView(this).apply {
            text = "Open"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            paint.isFakeBoldText = true
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(38),
            ).apply { marginStart = dp(6) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(19).toFloat()
                setColor(Color.rgb(255, 55, 95))
            }
            setOnClickListener { returnToCarApp(triggerVoice = false) }
        }
        row.addView(prevBtn)
        row.addView(ppBtn)
        row.addView(nextBtn)
        row.addView(micBtn)
        row.addView(openAppBtn)
        actionsRow = row

        container.addView(badge)
        container.addView(row)
        rootView = container

        runCatching { wm.addView(container, lp) }.onFailure { stopSelf() }
    }

    override fun onDestroy() {
        autoCollapseRunnable?.let { handler.removeCallbacks(it) }
        rootView?.let { v -> runCatching { windowManager?.removeView(v) } }
        rootView = null
        controller?.removeListener(playerListener)
        runCatching { controller?.release() }
        controller = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SHOW = "com.music.bitchord.car.OVERLAY_SHOW"
        const val ACTION_HIDE = "com.music.bitchord.car.OVERLAY_HIDE"

        fun canDraw(context: Context): Boolean = Settings.canDrawOverlays(context)

        fun show(context: Context) {
            if (!canDraw(context) || !CarPreferences.mapsOverlayEnabled.value) return
            val i = Intent(context, CarMapsOverlayService::class.java).setAction(ACTION_SHOW)
            runCatching { context.startService(i) }
        }

        fun hide(context: Context) {
            runCatching { context.stopService(Intent(context, CarMapsOverlayService::class.java)) }
        }
    }
}
