package com.iconsgroup.widget

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun roundRect(color: Int, radiusPx: Int): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusPx.toFloat()
    }

/** ألوان واجهة التطبيق (داكنة بنفسجية). */
object C {
    // «الزجاج السائل»: خلفية كحلية + أسطح زجاجية شفافة + لمسات ذهبية
    val bg = 0xFF0A1022.toInt()
    val card = 0x1AFFFFFF
    val card2 = 0x2AFFFFFF
    val text = 0xFFF5F1E8.toInt()
    val sub = 0xFFA9B2D0.toInt()
    val accent = 0xFFE8C987.toInt()
    val pill = 0xFF5B4B9C.toInt()
    val danger = 0xFFB3261E.toInt()
}

fun luminance(c: Int): Double =
    (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0

fun hex(c: Int): String =
    if (Color.alpha(c) == 255) String.format("#%06X", c and 0xFFFFFF) else String.format("#%08X", c)

fun parseHex(s: String): Int? = try {
    val t = s.trim()
    Color.parseColor(if (t.startsWith("#")) t else "#$t")
} catch (e: Exception) {
    null
}

/** تشغيل تطبيق عن طريق اسم الحزمة. */
fun Context.launchPkg(pkg: String) {
    packageManager.getLaunchIntentForPackage(pkg)?.let {
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { startActivity(it) } catch (e: Exception) { }
    }
}

/** تشغيل اختصار نظام عن طريق action (مثل إعدادات الواي فاي). */
fun Context.launchAction(action: String) {
    try {
        startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
    }
}

fun Context.launchItem(item: Item) {
    when {
        item.isShortcut -> launchAction(item.action)
        !item.isFolder -> launchPkg(item.pkg)
    }
}

fun Context.appLabel(pkg: String): String = try {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
} catch (e: Exception) {
    pkg
}

/** الاسم المعروض: اسم المجلد، أو الاسم المخصص (إعادة التسمية)، أو اسم التطبيق. */
fun Context.itemLabel(item: Item): String = when {
    item.isFolder -> item.folderName
    item.label.isNotEmpty() -> item.label
    else -> appLabel(item.pkg)
}
