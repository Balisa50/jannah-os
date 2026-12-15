package com.jannahos

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
import android.telecom.TelecomManager
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.Chronometer
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * Blocks apps during the prayer window. When a blocked app comes to the front, a cover
 * sits over it with "I prayed", a limited emergency unlock and "Go home". Calls, the
 * home screen, the keyboard and SIRAJ are never blocked. Nothing about which apps
 * were opened is stored.
 */
class AppBlocker : AccessibilityService() {
    private var cover: View? = null
    private var covering = 0L
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    /** The app in front, kept in memory only, so the window can pause it the moment it opens. */
    private var front: String? = null
    private var essential: Set<String> = emptySet()
    private var overlays: Set<String> = emptySet()

    override fun onServiceConnected() {
        instance = this
        loadEssentials()
        Learner.noteBlockerOn(this)
    }

    private fun loadEssentials() {
        essential = essentials(this)
        overlays = keyboards(this) + setOf("android", "com.android.systemui")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // The notification shade, the keyboard and our own cover sit on top of an app; they don't replace it.
        if (pkg in overlays || (pkg == packageName && event.className?.startsWith("com.jannahos.") != true)) return
        front = pkg
        check()
    }

    private fun check() {
        handler.removeCallbacksAndMessages(null)
        val open = PrayerWindow.current(this)
        val pkg = front
        if (open == null || pkg == null || !PrayerWindow.blockOn(this) || !open.blocks ||
            pkg in essential || pkg in PrayerWindow.allowed(this)) { hide(); return }
        show(open)
        // Lift the cover the moment the window ends.
        handler.postDelayed({ check() }, (open.until - System.currentTimeMillis()).coerceAtLeast(0L) + 500L)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        handler.removeCallbacksAndMessages(null)
        hide()
        super.onDestroy()
    }

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private fun font(id: Int, fallback: Typeface) = runCatching { androidx.core.content.res.ResourcesCompat.getFont(this, id) }.getOrNull() ?: fallback

    private fun label(s: String, size: Float, color: Int, bold: Boolean = false, serif: Boolean = false) = TextView(this).apply {
        text = s; setTextColor(color); setTextSize(TypedValue.COMPLEX_UNIT_SP, size); gravity = Gravity.CENTER
        typeface = when {
            serif -> font(if (Lang.rtl) R.font.naskh_arabic_medium else R.font.newsreader_medium, Typeface.SERIF)
            bold -> font(if (Lang.rtl) R.font.plex_arabic_semibold else R.font.dm_sans_semibold, Typeface.DEFAULT_BOLD)
            else -> font(if (Lang.rtl) R.font.plex_arabic_regular else R.font.dm_sans_regular, Typeface.DEFAULT)
        }
    }

    private fun button(s: String, bg: Int, fg: Int, onClick: () -> Unit) = label(s, 17f, fg, bold = true).apply {
        setPadding(dp(18f), dp(16f), dp(18f), dp(16f))
        background = android.graphics.drawable.GradientDrawable().apply { setColor(bg); cornerRadius = dp(18f).toFloat() }
        setOnClickListener { onClick() }
    }

    private fun show(open: PrayerWindow.Open) {
        if (cover != null && covering == open.adhanAt) return
        hide()
        covering = open.adhanAt
        val ink = Color.parseColor("#F2F4F5"); val muted = Color.parseColor("#9AA3AD")
        val green = Color.parseColor("#2FBF8F"); val card = Color.parseColor("#161A1F")
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0D0F12"))
            setPadding(dp(28f), dp(40f), dp(28f), dp(40f))
            isClickable = true
            layoutDirection = if (Lang.rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        // Fade in rather than snapping over the app.
        root.alpha = 0f
        root.animate().alpha(1f).setDuration(180L).start()
        val name = open.prayer.ifBlank { tr("Salah") }
        root.addView(label(tr("It's time for {0}", name), 32f, ink, serif = true))
        root.addView(label(tr("Opens again in"), 15f, muted).apply { setPadding(0, dp(20f), 0, 0) })
        root.addView(Chronometer(this).apply {
            setTextColor(green); setTextSize(TypedValue.COMPLEX_UNIT_SP, 52f); gravity = Gravity.CENTER
            base = SystemClock.elapsedRealtime() + (open.until - System.currentTimeMillis())
            if (Build.VERSION.SDK_INT >= 24) isCountDown = true
            start()
        })
        val gap = { LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12f) } }
        root.addView(View(this), LinearLayout.LayoutParams(1, dp(28f)))
        root.addView(button(tr("I prayed"), green, Color.parseColor("#06140F")) {
            PrayerWindow.prayed(this); hide()
        }, gap())
        val left = PrayerWindow.emergenciesLeft(this)
        root.addView(button(if (left > 0) tr("Emergency · {0} left today", left) else tr("No emergencies left today"), card, if (left > 0) ink else muted) {
            val remaining = PrayerWindow.useEmergency(this)
            if (remaining >= 0) {
                Toast.makeText(this, if (remaining == 1) tr("Unlocked. You have 1 emergency left today.") else tr("Unlocked. You have {0} emergencies left today.", remaining), Toast.LENGTH_LONG).show()
                hide()
            }
        }, gap())
        root.addView(button(tr("Go home"), card, muted) { performGlobalAction(GLOBAL_ACTION_HOME) }, gap())

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE
        )
        runCatching { getSystemService(WindowManager::class.java).addView(root, params); cover = root }
    }

    private fun hide() {
        val v = cover ?: return
        runCatching { getSystemService(WindowManager::class.java).removeView(v) }
        cover = null
    }

    companion object {
        /** Apps that always stay open: calls, home screen, keyboard, system UI and SIRAJ. */
        fun essentials(c: Context): Set<String> {
            val pm = c.packageManager
            val out = mutableSetOf(c.packageName, "android", "com.android.systemui", "com.android.emergency",
                "com.android.incallui", "com.samsung.android.incallui", "com.google.android.dialer", "com.android.dialer",
                "com.android.server.telecom", "com.android.phone")
            runCatching { c.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()?.let { out += it }
            runCatching {
                pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)?.activityInfo?.packageName
            }.getOrNull()?.let { out += it }
            return out + keyboards(c)
        }

        private fun keyboards(c: Context): Set<String> =
            runCatching { c.getSystemService(InputMethodManager::class.java)?.enabledInputMethodList?.map { it.packageName }?.toSet() }
                .getOrNull().orEmpty()

        @Volatile private var instance: AppBlocker? = null

        /** The prayer window opened or closed: check the app already in front. */
        fun refresh() { instance?.let { s -> s.handler.post { s.loadEssentials(); s.check() } } }

        fun enabled(c: Context): Boolean {
            val list = android.provider.Settings.Secure.getString(c.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            return list.split(':').any { it.startsWith(c.packageName + "/") }
        }
    }
}
