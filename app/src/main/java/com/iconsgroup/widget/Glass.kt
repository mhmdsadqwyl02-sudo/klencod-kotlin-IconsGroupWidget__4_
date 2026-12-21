package com.iconsgroup.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.sin

/** أدوات التصميم «الزجاج السائل»: أسطح شفافة، حدود ذهبية، أيقونات لامعة. */
object Glass {
    val gold = 0xFFE8C987.toInt()

    private val tints = intArrayOf(
        0xFF3B5BDB.toInt(), 0xFFB8860B.toInt(), 0xFF6A4FD0.toInt(), 0xFF0E7C86.toInt(), 0xFFC2410C.toInt()
    )

    fun lighten(c: Int, f: Float): Int {
        fun m(x: Int) = (x + (255 - x) * f).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(c), m(Color.red(c)), m(Color.green(c)), m(Color.blue(c)))
    }

    fun darken(c: Int, f: Float): Int {
        fun m(x: Int) = (x * (1 - f)).toInt().coerceIn(0, 255)
        return Color.argb(Color.alpha(c), m(Color.red(c)), m(Color.green(c)), m(Color.blue(c)))
    }

    /** بطاقة زجاجية شفافة بحد ذهبي رقيق. */
    fun glass(ctx: Context, radiusDp: Int): GradientDrawable {
        val d = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0x33FFFFFF.toInt(), 0x0EFFFFFF.toInt())
        )
        d.cornerRadius = ctx.dp(radiusDp).toFloat()
        d.setStroke(ctx.dp(1), 0x66E8C987.toInt())
        return d
    }

    /** لوحة زجاجية داكنة (نوافذ الإعدادات واللوحات المنبثقة). */
    fun panel(ctx: Context, radiusDp: Int): GradientDrawable {
        val d = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0xF0141B33.toInt(), 0xF00B1022.toInt())
        )
        d.cornerRadius = ctx.dp(radiusDp).toFloat()
        d.setStroke(ctx.dp(1), 0x88E8C987.toInt())
        return d
    }

    /** مربع أيقونة لامع (تدرج + لمعة علوية + حد أبيض شفاف). */
    fun tile(ctx: Context, tint: Int, radiusDp: Int): Drawable {
        val r = ctx.dp(radiusDp).toFloat()
        val base = GradientDrawable(
            GradientDrawable.Orientation.TL_BR, intArrayOf(lighten(tint, 0.35f), darken(tint, 0.25f))
        )
        base.cornerRadius = r
        base.setStroke(ctx.dp(1), 0x77FFFFFF)
        val gloss = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x66FFFFFF, 0x00FFFFFF)
        )
        gloss.cornerRadius = r
        val l = LayerDrawable(arrayOf<Drawable>(base, gloss))
        val inset = ctx.dp(2)
        l.setLayerInset(1, inset, inset, inset, ctx.dp(sizeHalf(radiusDp)))
        return l
    }

    private fun sizeHalf(radiusDp: Int) = (radiusDp * 2).coerceAtLeast(10)

    fun iconTile(ctx: Context, glyph: String, sizeDp: Int, tint: Int = 0): TextView {
        val t = TextView(ctx)
        t.text = glyph
        t.gravity = Gravity.CENTER
        t.setTextColor(Color.WHITE)
        t.textSize = sizeDp * 0.46f
        val c = if (tint != 0) tint else tints[abs(glyph.hashCode()) % tints.size]
        t.background = tile(ctx, c, sizeDp / 3)
        t.layoutParams = LinearLayout.LayoutParams(ctx.dp(sizeDp), ctx.dp(sizeDp))
        return t
    }

    /** زر بنفسجي بحد ذهبي (مثل «إضافة» و«تطبيق» في التصميم). */
    fun pill(ctx: Context, text: String): TextView {
        val t = TextView(ctx)
        t.text = text
        t.setTextColor(Color.WHITE)
        t.textSize = 14f
        t.gravity = Gravity.CENTER
        t.setTypeface(t.typeface, android.graphics.Typeface.BOLD)
        t.setPadding(ctx.dp(18), ctx.dp(8), ctx.dp(18), ctx.dp(8))
        val d = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(0xFF7B5CF0.toInt(), 0xFF4B35A8.toInt())
        )
        d.cornerRadius = ctx.dp(18).toFloat()
        d.setStroke(ctx.dp(1), 0xAAE8C987.toInt())
        t.background = d
        return t
    }
}

/** مفتاح تبديل: مسار أزرق وزر ذهبي، كما في التصميم. */
class GlassSwitch(ctx: Context) : View(ctx) {
    private var pos = 0f
    private var listener: ((Boolean) -> Unit)? = null
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x66FFFFFF
        strokeWidth = ctx.dp(1).toFloat()
    }
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var anim: ValueAnimator? = null

    var isChecked: Boolean = false
        set(v) {
            if (field == v) return
            field = v
            val target = if (v) 1f else 0f
            if (!isAttachedToWindow) {
                pos = target
                invalidate()
            } else {
                anim?.cancel()
                anim = ValueAnimator.ofFloat(pos, target).apply {
                    duration = 160
                    addUpdateListener { pos = it.animatedValue as Float; invalidate() }
                    start()
                }
            }
        }

    init {
        setOnClickListener { toggle() }
    }

    fun setOnCheckedChangeListener(l: (Boolean) -> Unit) {
        listener = l
    }

    fun toggle() {
        isChecked = !isChecked
        listener?.invoke(isChecked)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(context.dp(54), context.dp(30))
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = h / 2f
        val on = pos > 0.5f
        trackPaint.shader = LinearGradient(
            0f, 0f, w, 0f,
            if (on) intArrayOf(0xFF4F8DF7.toInt(), 0xFF2457C9.toInt())
            else intArrayOf(0xFF4A5070.toInt(), 0xFF2C3150.toInt()),
            null, Shader.TileMode.CLAMP
        )
        val rect = RectF(0f, 0f, w, h)
        c.drawRoundRect(rect, r, r, trackPaint)
        c.drawRoundRect(rect, r, r, strokePaint)
        val kr = r - context.dp(3)
        val cx = r + pos * (w - 2 * r)
        knobPaint.shader = RadialGradient(
            cx - kr / 3f, r - kr / 3f, kr * 1.4f,
            intArrayOf(0xFFFFF1BF.toInt(), 0xFFE8C987.toInt(), 0xFFB98A2E.toInt()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, r, kr, knobPaint)
    }
}

/** خلفية التطبيق: تدرج كحلي + فقاعات زجاجية. */
class BubbleBackground(ctx: Context) : View(ctx) {
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x33FFFFFF
        strokeWidth = ctx.dp(1).toFloat()
    }
    // (x، y، نصف القطر) كنسب من العرض
    private val bubbles = listOf(
        Triple(0.98f, 0.10f, 0.20f), Triple(0.00f, 0.38f, 0.24f), Triple(1.02f, 0.66f, 0.16f),
        Triple(0.04f, 0.92f, 0.15f), Triple(0.72f, 0.98f, 0.11f)
    )

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        bg.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(0xFF060A18.toInt(), 0xFF111A3C.toInt(), 0xFF08122A.toInt()),
            null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, bg)
        bubbles.forEach { (x, y, rf) ->
            val r = rf * w
            val cx = x * w
            val cy = y * h
            fill.shader = RadialGradient(
                cx, cy, r,
                intArrayOf(0x00000000, 0x108FB4FF, 0x40C9D8FF),
                floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP
            )
            c.drawCircle(cx, cy, r, fill)
            c.drawCircle(cx, cy, r, line)
        }
    }
}

/** أنبوب سائل عمودي (سطوع/صوت) كما في صورة Island. */
class LiquidSlider(
    ctx: Context,
    private val liquid: Int,
    private val glyph: String,
    var level: Float,
    private val onChange: (Float) -> Unit
) : View(ctx) {
    private val tube = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FFFFFF }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x88FFFFFF.toInt()
        strokeWidth = ctx.dp(1.5f.toInt().coerceAtLeast(1)).toFloat()
    }
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x66FFFFFF
        strokeWidth = ctx.dp(1).toFloat()
    }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = ctx.dp(16).toFloat()
        color = Color.WHITE
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = w / 2f
        val rect = RectF(1f, 1f, w - 1f, h - 1f)
        c.drawRoundRect(rect, r, r, tube)
        val path = Path()
        path.addRoundRect(rect, r, r, Path.Direction.CW)
        c.save()
        c.clipPath(path)
        val top = h - (h * level.coerceIn(0f, 1f))
        fillP.shader = LinearGradient(
            0f, top, 0f, h,
            intArrayOf(Glass.lighten(liquid, 0.45f), liquid, Glass.darken(liquid, 0.25f)),
            null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, top, w, h, fillP)
        c.restore()
        // تدريجات
        for (i in 1..8) {
            val y = h * 0.1f + (h * 0.7f) * i / 9f
            c.drawLine(w * 0.62f, y, w * 0.86f, y, tick)
        }
        c.drawRoundRect(rect, r, r, edge)
        c.drawText(glyph, w / 2f, h - context.dp(10).toFloat(), txt)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                level = (1f - e.y / height).coerceIn(0f, 1f)
                invalidate()
                onChange(level)
            }
        }
        return true
    }
}

/** موجة صوتية متحركة تظهر في كبسولة Island الموسّعة. */
class WaveView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeWidth = ctx.dp(2).toFloat()
        color = 0xFFFF8FB1.toInt()
    }
    private var t = 0f

    override fun onDraw(c: Canvas) {
        val n = 22
        val w = width.toFloat()
        val h = height.toFloat()
        val step = w / n
        for (i in 0 until n) {
            val a = 0.25f + 0.75f * abs(sin(t + i * 0.55f))
            val x = step * (i + 0.5f)
            c.drawLine(x, h / 2f - h * 0.4f * a, x, h / 2f + h * 0.4f * a, p)
        }
        t += 0.18f
        if (isShown) postInvalidateOnAnimation()
    }
}

/** يضمن أن يأخذ العرض/الارتفاع قيماً ثابتة داخل LinearLayout. */
fun View.fixedSize(w: Int, h: Int): View {
    layoutParams = ViewGroup.LayoutParams(w, h)
    return this
}
