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
 * Upgraded v5 Draggable Floating Liquid-Glass Controller over Google Maps!
 *
 * Key v5 improvements:
 *  - BIGGER driver-safe touch targets (62dp ML badge, 52dp Prev/Play/Next/Mic buttons!).
 *  - IN-PLACE VOICE MIC: tapping Mic runs silent one-shot HelloMLVoiceService recognition
 *    RIGHT OVER Google Maps so navigation stays 100% open on screen while songs change!
 *  - Live status text inside expanded pill ("Listening…", "Playing…")!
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
    private var statusLine: TextView? = null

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
            observeVoiceStatus()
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
                controller?.let {
                    if (it.isConnected) return@launch
                    it.removeListener(playerListener)
                    it.release()
                }
                controller = null
                val token = SessionToken(this@CarMapsOverlayService, ComponentName(this@CarMapsOverlayService, PlaybackService::class.java))
                val c = MediaController.Builder(this@CarMapsOverlayService, token).buildAsync().await()
                controller = c
                c.addListener(playerListener)
                updatePlayIcon(c.isPlaying)
            }
        }
    }

    private fun withActiveController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null && c.isConnected) {
            runCatching { block(c) }
        } else {
            connectController()
        }
    }

    private fun observeVoiceStatus() {
        scope.launch {
            CarVoiceStateBus.status.collect { st ->
                val label = when {
                    st.awakeListening -> "Listening… speak song"
                    st.busy -> "Finding Tamil song…"
                    st.lastReply.isNotBlank() && expanded -> st.lastReply.take(22)
                    else -> ""
                }
                statusLine?.let { tv ->
                    if (label.isNotEmpty() && expanded) {
                        tv.text = label
                        tv.visibility = View.VISIBLE
                    } else {
                        tv.visibility = View.GONE
                    }
                }
                if (st.awakeListening || st.busy) {
                    scheduleAutoCollapse(12_000L)
                }
            }
        }
    }

    private fun updatePlayIcon(isPlaying: Boolean) {
        playPauseBtn?.text = if (isPlaying) "⏸" else "▶"
    }

    private fun returnToCarApp() {
        val i = Intent(this, CarMainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        runCatching { startActivity(i) }
        stopSelf()
    }

    private fun scheduleAutoCollapse(delayMs: Long = 7_000L) {
        autoCollapseRunnable?.let { handler.removeCallbacks(it) }
        val r = Runnable {
            if (expanded) setExpanded(false)
        }
        autoCollapseRunnable = r
        handler.postDelayed(r, delayMs)
    }

    private fun setExpanded(expand: Boolean) {
        expanded = expand
        actionsRow?.visibility = if (expand) View.VISIBLE else View.GONE
        if (!expand) statusLine?.visibility = View.GONE
        val bg = rootView?.background as? GradientDrawable
        bg?.cornerRadius = dp(if (expand) 34 else 32).toFloat()
        if (expand) {
            scheduleAutoCollapse()
        } else {
            autoCollapseRunnable?.let { handler.removeCallbacks(it) }
        }
        rootView?.let { v ->
            params?.let { p -> runCatching { windowManager?.updateViewLayout(v, p) } }
        }
    }

    private fun makeGlassAction(label: String, sizeSp: Float = 20f, isAccent: Boolean = false, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            gravity = Gravity.CENTER
            val sz = dp(52)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                marginStart = dp(6)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (isAccent) {
                    colors = intArrayOf(Color.rgb(255, 55, 95), Color.rgb(190, 18, 60))
                    orientation = GradientDrawable.Orientation.TL_BR
                    setStroke(dp(1), Color.argb(150, 255, 255, 255))
                } else {
                    setColor(Color.argb(56, 255, 255, 255))
                    setStroke(dp(1), Color.argb(95, 255, 255, 255))
                }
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
            x = dm.widthPixels - dp(82)
            y = (dm.heightPixels * 0.30f).toInt()
        }
        params = lp

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(7), dp(7), dp(7), dp(7))
            elevation = dp(12).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(32).toFloat()
                setColor(Color.argb(222, 18, 12, 16))
                setStroke(dp(1), Color.argb(130, 255, 255, 255))
            }
        }

        val mainRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val badge = ImageView(this).apply {
            setImageResource(R.drawable.isaiml_white_note)
            scaleType = ImageView.ScaleType.FIT_CENTER
            val pad = dp(11)
            setPadding(pad, pad, pad, pad)
            val sz = dp(52)
            layoutParams = LinearLayout.LayoutParams(sz, sz)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                colors = intArrayOf(Color.rgb(255, 55, 95), Color.rgb(190, 18, 60))
                orientation = GradientDrawable.Orientation.TL_BR
                setStroke(dp(1), Color.argb(140, 255, 255, 255))
            }
        }

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        badge.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY
                    startX = lp.x; startY = lp.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downX).toInt()
                    val dy = (ev.rawY - downY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) {
                        lp.x = (startX + dx).coerceIn(dp(8), dm.widthPixels - dp(72))
                        lp.y = (startY + dy).coerceIn(dp(24), dm.heightPixels - dp(128))
                        runCatching { wm.updateViewLayout(container, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        setExpanded(!expanded)
                    } else {
                        val mid = dm.widthPixels / 2
                        lp.x = if (lp.x + dp(30) < mid) dp(8) else dm.widthPixels - dp(74)
                        runCatching { wm.updateViewLayout(container, lp) }
                    }
                    true
                }
                else -> false
            }
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(4), 0, dp(4), 0)
        }
        val prevBtn = makeGlassAction("⏮", 20f) {
            withActiveController { it.seekToPrevious(); it.playWhenReady = true; it.play() }
        }
        val ppBtn = makeGlassAction(if (controller?.isPlaying == true) "⏸" else "▶", 22f) {
            withActiveController { if (it.isPlaying) it.pause() else { it.playWhenReady = true; it.play() } }
        }
        playPauseBtn = ppBtn
        val nextBtn = makeGlassAction("⏭", 20f) {
            withActiveController { it.seekToNextMediaItem(); it.playWhenReady = true; it.play() }
        }
        // IN-PLACE Voice Mic RIGHT OVER Google Maps (never leaves navigation!)
        val micBtn = makeGlassAction("🎤", 20f, isAccent = true) {
            if (HelloMLVoiceService.hasMicPermission(this)) {
                statusLine?.text = "Listening… speak song"
                statusLine?.visibility = View.VISIBLE
                HelloMLVoiceService.triggerOneShotOverMaps(this)
                scheduleAutoCollapse(12_000L)
            } else {
                returnToCarApp()
            }
        }
        val openAppBtn = TextView(this).apply {
            text = "Open"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            paint.isFakeBoldText = true
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(48),
            ).apply { marginStart = dp(8) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.rgb(255, 55, 95))
            }
            setOnClickListener { returnToCarApp() }
        }
        row.addView(prevBtn)
        row.addView(ppBtn)
        row.addView(nextBtn)
        row.addView(micBtn)
        row.addView(openAppBtn)
        actionsRow = row

        val statusTv = TextView(this).apply {
            text = ""
            setTextColor(Color.argb(235, 255, 255, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(10), dp(4), dp(10), dp(2))
        }
        statusLine = statusTv

        mainRow.addView(badge)
        mainRow.addView(row)
        container.addView(mainRow)
        container.addView(statusTv)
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
