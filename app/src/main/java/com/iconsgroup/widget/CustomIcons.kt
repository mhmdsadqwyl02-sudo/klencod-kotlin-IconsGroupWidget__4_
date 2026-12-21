package com.iconsgroup.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import java.io.File

/** أيقونات مخصصة للتطبيقات (تغيير الأيقونة): ملف PNG لكل تطبيق/اختصار. */
object CustomIcons {
    private const val SIZE = 192

    private fun file(ctx: Context, key: String): File {
        val dir = File(ctx.filesDir, "icons")
        dir.mkdirs()
        return File(dir, Integer.toHexString(key.hashCode()) + ".png")
    }

    fun has(ctx: Context, key: String) = file(ctx, key).exists()

    /** يحفظ الصورة مقصوصة مربعة من المنتصف. */
    fun save(ctx: Context, key: String, src: Bitmap) {
        val side = minOf(src.width, src.height)
        val sx = (src.width - side) / 2
        val sy = (src.height - side) / 2
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, Rect(sx, sy, sx + side, sy + side), Rect(0, 0, SIZE, SIZE), null)
        file(ctx, key).outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    fun reset(ctx: Context, key: String) { file(ctx, key).delete() }

    fun load(ctx: Context, key: String, px: Int): Bitmap? {
        val f = file(ctx, key)
        if (!f.exists()) return null
        val b = android.graphics.BitmapFactory.decodeFile(f.absolutePath) ?: return null
        return if (b.width == px) b else Bitmap.createScaledBitmap(b, px, px, true)
    }
}
