package com.iconsgroup.widget

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Island: كبسولة صغيرة قرب الكاميرا. عند الضغط تتمدد (أيقونة + اسم + موجة + زر «⋯»)
 * وتظهر تحتها لوحة زجاجية فيها التحكمات السريعة وشبكة التطبيقات.
 * تعمل كخدمة وصولية (TYPE_ACCESSIBILITY_OVERLAY) فلا تحتاج إذن «الظهور فوق التطبيقات».
 * لا تقرأ أي محتوى من الشاشة (canRetrieveWindowContent = false).
 */
class IslandService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: IslandService? = null

        fun isEnabled(ctx: Context): Boolean {
            val s = android.provider.Settings.Secure.getString(
                ctx.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val cn = ComponentName(ctx, IslandService::class.java)
            return s.split(':').any {
                it.equals(cn.flattenToString(), true) || it.equals(cn.flattenToShortString(), true)
            }
        }
    }

    private var wm: WindowManager? = null
    private var capsule: FrameLayout? = null
    private var capsuleParams: WindowManager.LayoutParams? = null
    private var content: LinearLayout? = null
    private var panel: View? = null
    private var sizeAnim: ValueAnimator? = null
    private val main = Handler(Looper.getMainLooper())
    private var shownAt = 0L

    // الكشاف
    var torchOn = false
    var onTorchChanged: ((Boolean) -> Unit)? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        refresh()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // عند تغيّر النافذة الأمامية (فتح تطبيق...) نغلق لوحة المجلد
        // نتجاهل نوافذنا نفسها (اللوحة/الكبسولة تولّد هذا الحدث فتُغلق فوراً) ومهلة قصيرة بعد الفتح
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && panel != null &&
            event.packageName?.toString() != packageName &&
            System.currentTimeMillis() - shownAt > 1200
        ) hidePanel()
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        removeAll()
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        removeAll()
        instance = null
        super.onDestroy()
    }

    // ---------- أدوات تستعملها اللوحة ----------

    fun startNew(i: Intent) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { }
    }

    fun open(action: String) {
        hidePanel()
        startNew(Intent(action))
    }

    fun lockScreen() {
        hidePanel()
        if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
    }

    fun screenshot() {
        hidePanel()
        // ننتظر اختفاء اللوحة قبل الالتقاط
        if (Build.VERSION.SDK_INT >= 28) main.postDelayed({ performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) }, 350)
    }

    fun toggleTorch() {
        try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            torchOn = !torchOn
            cm.setTorchMode(id, torchOn)
            onTorchChanged?.invoke(torchOn)
        } catch (e: Exception) {
            torchOn = false
        }
    }

    // ---------- الكبسولة ----------

    /** يعيد رسم الكبسولة حسب الإعدادات الحالية (يُستدعى بعد أي تعديل). */
    fun refresh() {
        val w = wm ?: return
        hidePanel()
        sizeAnim?.cancel()
        capsule?.let { try { w.removeView(it) } catch (e: Exception) { } }
        capsule = null
        content = null

        val cfg = Store.loadIsland(this)
        if (!cfg.enabled) return
        val st = cfg.style

        val v = FrameLayout(this)
        val bg = GradientDrawable()
        bg.setColor(st.color)
        bg.cornerRadius = dp(st.radius).toFloat()
        bg.setStroke(dp(1), 0x33FFFFFF)
        v.background = bg

        // محتوى الحالة الموسّعة (مخفي وهي مطوية): أيقونة + اسم + موجة + زر «⋯»
        val c = LinearLayout(this)
        c.orientation = LinearLayout.HORIZONTAL
        c.gravity = Gravity.CENTER_VERTICAL
        c.setPadding(dp(8), dp(4), dp(8), dp(4))
        c.visibility = View.GONE
        c.layoutDirection = View.LAYOUT_DIRECTION_LTR
        c.addView(Glass.iconTile(this, "◈", 28, 0xFF5B4B9C.toInt()))
        val label = TextView(this)
        label.text = "Island Folder"
        label.setTextColor(Color.WHITE)
        label.textSize = 13f
        label.maxLines = 1
        label.setPadding(dp(8), 0, dp(8), 0)
        c.addView(label)
        c.addView(WaveView(this), LinearLayout.LayoutParams(0, dp(20), 1f))
        val more = TextView(this)
        more.text = "⋯"
        more.setTextColor(Color.WHITE)
        more.textSize = 18f
        more.gravity = Gravity.CENTER
        more.background = Glass.glass(this, 14)
        more.setOnClickListener {
            hidePanel()
            startNew(
                Intent(this, ConfigActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, ISLAND_ID)
            )
        }
        c.addView(more, LinearLayout.LayoutParams(dp(28), dp(28)))
        v.addView(c, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        content = c

        // نقر = فتح/إغلاق اللوحة. سحب لأعلى/لأسفل ونقر مزدوج حسب ما تحدده في صفحة Island.
        fun spec(s: String): (() -> Unit)? =
            if (s.isEmpty()) null else ({ vibrate(cfg.vibrate); Gestures.run(this, s, ISLAND_ID) })
        Gestures.attach(
            v,
            Handlers(
                onTap = { vibrate(cfg.vibrate); if (panel != null) hidePanel() else showPanel() },
                onDouble = spec(cfg.gDouble),
                onUp = spec(cfg.gUp) ?: { hidePanel() }, // افتراضياً: السحب لأعلى يغلق اللوحة
                onDown = spec(cfg.gDown)
            )
        )

        val lp = params(dp(st.width), dp(st.height), 0)
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        lp.x = dp(st.offX)
        lp.y = dp(st.offY)
        try {
            w.addView(v, lp)
            capsule = v
            capsuleParams = lp
        } catch (e: Exception) {
        }
    }

    private fun params(w: Int, h: Int, extraFlags: Int): WindowManager.LayoutParams {
        val lp = WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or extraFlags,
            PixelFormat.TRANSLUCENT
        )
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        return lp
    }

    /** يمدّد الكبسولة/يطويها بحركة سلسة (العرض والارتفاع). */
    private fun animateCapsule(expand: Boolean) {
        val v = capsule ?: return
        val lp = capsuleParams ?: return
        val st = Store.loadIsland(this).style
        val maxW = resources.displayMetrics.widthPixels - dp(24)
        val fromW = lp.width
        val fromH = lp.height
        val toW = if (expand) minOf(dp(300), maxW).coerceAtLeast(dp(st.width)) else dp(st.width)
        val toH = if (expand) maxOf(dp(st.height), dp(40)) else dp(st.height)
        val cnt = content
        if (expand) { cnt?.alpha = 0f; cnt?.visibility = View.VISIBLE }
        sizeAnim?.cancel()
        sizeAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 200
            addUpdateListener {
                val f = it.animatedValue as Float
                lp.width = (fromW + (toW - fromW) * f).toInt()
                lp.height = (fromH + (toH - fromH) * f).toInt()
                // المحتوى يظهر بعد اتساع الكبسولة ويختفي أولاً عند الطي (بلا نص مقصوص)
                cnt?.alpha = if (expand) ((f - 0.5f) * 2f).coerceIn(0f, 1f) else (1f - f * 2f).coerceIn(0f, 1f)
                try { wm?.updateViewLayout(v, lp) } catch (e: Exception) { }
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: android.animation.Animator) {
                    if (!expand && panel == null) cnt?.visibility = View.GONE
                }
            })
            start()
        }
    }

    // ---------- اللوحة ----------

    /** تظهر اللوحة (تُستخدم أيضاً لزر «معاينة» في التطبيق). */
    fun showPanel() {
        val w = wm ?: return
        if (panel != null) return
        val cfg = Store.loadIsland(this)
        val data = Store.load(this, ISLAND_ID)
        val style = data.settings.popup

        val content = QuickPanel.build(this, cfg, data)
        val root = FrameLayout(this)
        root.addView(content)
        root.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_OUTSIDE) { hidePanel(); true } else false
        }

        val lp = params(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        )
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        val expandedH = maxOf(cfg.style.height, 40)
        lp.y = dp(cfg.style.offY + expandedH + style.offsetY)
        try {
            w.addView(root, lp)
            panel = root
            shownAt = System.currentTimeMillis()
            animateCapsule(true)
            root.alpha = 0f
            root.scaleX = 0.6f
            root.scaleY = 0.6f
            root.pivotY = 0f
            root.post {
                root.pivotX = root.width / 2f
                root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start()
            }
        } catch (e: Exception) {
        }
    }

    fun hidePanel() {
        val had = panel != null
        panel?.let { try { wm?.removeView(it) } catch (e: Exception) { } }
        panel = null
        onTorchChanged = null
        if (had) animateCapsule(false)
    }

    private fun removeAll() {
        sizeAnim?.cancel()
        panel?.let { try { wm?.removeView(it) } catch (e: Exception) { } }
        panel = null
        capsule?.let { try { wm?.removeView(it) } catch (e: Exception) { } }
        capsule = null
    }

    private fun vibrate(on: Boolean) {
        if (!on) return
        try {
            val vib: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vib.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) {
        }
    }
}
