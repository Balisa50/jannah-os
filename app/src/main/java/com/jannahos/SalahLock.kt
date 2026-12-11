package com.jannahos

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Chronometer
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat

/**
 * Salah lock: from the adhan, a full-screen cover sits over every app until the prayer
 * window ends, so the phone can't pull you away. Holding the emergency button for five
 * seconds opens it. Off until switched on in Settings.
 */
object SalahLock {
    private const val PREFS = "siraj_salah_lock"
    const val EMERGENCY_HOLD_MS = 5_000L
    val DURATIONS = listOf(10, 15, 20, 30, 45)

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun enabled(c: Context) = prefs(c).getBoolean("enabled", false)
    fun setEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean("enabled", v).apply()
    fun minutes(c: Context) = prefs(c).getInt("minutes", 20)
    fun setMinutes(c: Context, v: Int) = prefs(c).edit().putInt("minutes", v).apply()

    fun canCover(c: Context) = AndroidSettings.canDrawOverlays(c)

    fun overlaySettings(c: Context): Intent =
        Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Pure: when a lock that starts at [adhanAt] ends. */
    fun endsAt(adhanAt: Long, minutes: Int): Long = adhanAt + minutes.coerceIn(1, 60) * 60_000L

    /** Called at adhan. Does nothing unless switched on and allowed to draw over apps. */
    fun startIfEnabled(c: Context, prayer: String, adhanAt: Long) {
        if (!enabled(c) || !canCover(c)) return
        val until = endsAt(if (adhanAt > 0) adhanAt else System.currentTimeMillis(), minutes(c))
        start(c, prayer, until)
    }

    fun start(c: Context, prayer: String, until: Long) {
        if (until <= System.currentTimeMillis() || !canCover(c)) return
        val intent = Intent(c, SalahLockService::class.java).putExtra("prayer", prayer).putExtra("until", until)
        runCatching {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(intent) else c.startService(intent)
        }
    }
}

class SalahLockService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var cover: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prayer = intent?.getStringExtra("prayer").orEmpty().ifBlank { "Salah" }
        val until = intent?.getLongExtra("until", 0L) ?: 0L
        goForeground(prayer, until)
        if (until <= System.currentTimeMillis()) { stopSelf(); return START_NOT_STICKY }
        showCover(prayer, until)
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ stopSelf() }, until - System.currentTimeMillis())
        return START_NOT_STICKY
    }

    private fun goForeground(prayer: String, until: Long) {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Salah lock", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            })
        }
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle("$prayer · phone locked for salah")
            .setContentText("Unlocks at ${android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(until))}")
            .setOngoing(true)
            .setSilent(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, n)
        }
    }

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private fun text(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        gravity = Gravity.CENTER
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun showCover(prayer: String, until: Long) {
        removeCover()
        val wm = getSystemService(WindowManager::class.java) ?: return
        val ink = Color.parseColor("#F2F4F5")
        val muted = Color.parseColor("#9AA3AD")
        val green = Color.parseColor("#2FBF8F")
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0D0F12"))
            setPadding(dp(32f), dp(48f), dp(32f), dp(48f))
            // Swallow every touch so nothing underneath can be used.
            isClickable = true
            isFocusable = true
        }
        root.addView(text("It's time for $prayer", 30f, ink, bold = true))
        root.addView(text("Put the phone down and go and pray.", 18f, muted).apply { setPadding(0, dp(12f), 0, dp(28f)) })
        root.addView(text("Your phone unlocks in", 14f, muted))
        root.addView(Chronometer(this).apply {
            setTextColor(green)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 56f)
            gravity = Gravity.CENTER
            base = SystemClock.elapsedRealtime() + (until - System.currentTimeMillis())
            if (Build.VERSION.SDK_INT >= 24) isCountDown = true
            start()
        })
        val emergency = text("Hold 5 seconds for an emergency", 14f, muted).apply {
            setPadding(dp(16f), dp(14f), dp(16f), dp(14f))
            setBackgroundColor(Color.parseColor("#161A1F"))
        }
        val release = Runnable { stopSelf() }
        emergency.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { (v as TextView).text = "Keep holding…"; handler.postDelayed(release, SalahLock.EMERGENCY_HOLD_MS) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { (v as TextView).text = "Hold 5 seconds for an emergency"; handler.removeCallbacks(release) }
            }
            true
        }
        root.addView(View(this), LinearLayout.LayoutParams(1, dp(56f)))
        root.addView(emergency)

        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE
        )
        runCatching { wm.addView(root, params); cover = root }
    }

    private fun removeCover() {
        val v = cover ?: return
        runCatching { getSystemService(WindowManager::class.java)?.removeView(v) }
        cover = null
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeCover()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "siraj_salah_lock"
        private const val NOTIFICATION_ID = 7301
    }
}
