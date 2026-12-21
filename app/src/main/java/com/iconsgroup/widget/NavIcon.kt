package com.iconsgroup.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** أيقونات شريط التنقل (خطّية مثل الصور): 0 أدوات، 1 قالب، 2 اختصارات، 3 Island، 4 إعدادات. */
class NavIcon(ctx: Context, private val kind: Int) : View(ctx) {

    var color: Int = 0xFFD9D6E0.toInt()
        set(v) { field = v; invalidate() }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height).toFloat()
        val u = s / 24f                       // وحدة الرسم: شبكة 24×24
        c.save()
        c.translate((width - s) / 2f, (height - s) / 2f)
        p.color = color
        p.strokeWidth = 1.9f * u
        p.style = Paint.Style.STROKE
        when (kind) {
            0 -> widgets(c, u)
            1 -> compass(c, u)
            2 -> shortcuts(c, u)
            3 -> phone(c, u)
            else -> gear(c, u)
        }
        c.restore()
    }

    private fun rr(c: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, u: Float) {
        c.drawRoundRect(RectF(l * u, t * u, r * u, b * u), rad * u, rad * u, p)
    }

    private fun widgets(c: Canvas, u: Float) {
        rr(c, 3.5f, 3.5f, 10f, 10f, 1.8f, u)
        rr(c, 3.5f, 14f, 10f, 20.5f, 1.8f, u)
        rr(c, 14f, 14f, 20.5f, 20.5f, 1.8f, u)
        val d = Path()                         // معيّن مائل أعلى اليمين
        d.moveTo(17.25f * u, 2.6f * u); d.lineTo(21.4f * u, 6.75f * u)
        d.lineTo(17.25f * u, 10.9f * u); d.lineTo(13.1f * u, 6.75f * u); d.close()
        c.drawPath(d, p)
    }

    private fun compass(c: Canvas, u: Float) {
        c.drawCircle(12f * u, 12f * u, 9f * u, p)
        val n = Path()
        n.moveTo(15.8f * u, 8.2f * u); n.lineTo(13.4f * u, 13.4f * u)
        n.lineTo(8.2f * u, 15.8f * u); n.lineTo(10.6f * u, 10.6f * u); n.close()
        c.drawPath(n, p)
    }

    private fun shortcuts(c: Canvas, u: Float) {
        val d = Path()                         // ورقة بزاوية عليا يمنى مقصوصة
        d.moveTo(14f * u, 3f * u); d.lineTo(6.5f * u, 3f * u)
        d.quadTo(4.5f * u, 3f * u, 4.5f * u, 5f * u); d.lineTo(4.5f * u, 19f * u)
        d.quadTo(4.5f * u, 21f * u, 6.5f * u, 21f * u); d.lineTo(11f * u, 21f * u)
        c.drawPath(d, p)
        c.drawLine(4.5f * u, 17f * u, 11f * u, 17f * u, p)
        star(c, 16.5f * u, 9f * u, 4.6f * u, u)
        c.drawPoint(19.6f * u, 17.2f * u, p)
        c.drawLine(17.2f * u, 15.2f * u, 17.2f * u, 15.2f * u, p)
    }

    private fun star(c: Canvas, cx: Float, cy: Float, r: Float, u: Float) {
        val q = Path()
        val k = r * 0.28f
        q.moveTo(cx, cy - r); q.quadTo(cx + k, cy - k, cx + r, cy)
        q.quadTo(cx + k, cy + k, cx, cy + r); q.quadTo(cx - k, cy + k, cx - r, cy)
        q.quadTo(cx - k, cy - k, cx, cy - r); q.close()
        c.drawPath(q, p)
    }

    private fun phone(c: Canvas, u: Float) {
        rr(c, 6.5f, 2.5f, 17.5f, 21.5f, 2.6f, u)
        p.style = Paint.Style.FILL
        rr(c, 9.2f, 5.2f, 14.8f, 7.2f, 1f, u)
        p.style = Paint.Style.STROKE
    }

    private fun gear(c: Canvas, u: Float) {
        val path = Path()
        val n = 8
        val ro = 9.6f * u
        val ri = 7.3f * u
        for (i in 0 until n * 2) {
            val a = Math.PI * i / n - Math.PI / (n * 2)
            val rad = if (i % 2 == 0) ro else ri
            val a2 = a + Math.PI / (n * 2) * 0.0
            val x = 12f * u + (rad * Math.cos(a2)).toFloat()
            val y = 12f * u + (rad * Math.sin(a2)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        c.drawPath(path, p)
        c.drawCircle(12f * u, 12f * u, 3.2f * u, p)
    }
}
