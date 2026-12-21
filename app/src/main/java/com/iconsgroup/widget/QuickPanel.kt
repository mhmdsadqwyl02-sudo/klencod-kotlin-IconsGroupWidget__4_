package com.iconsgroup.widget

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * لوحة Island الزجاجية (كما في الصورة):
 *  - شريط علوي: إعدادات التطبيق، لقطة شاشة، تعديل المجلد | ساعة، قفل الشاشة
 *  - أزرار سريعة: كشاف، الوضع الداكن، بلوتوث، واي فاي، بيانات الجوال
 *  - شبكة التطبيقات + منزلقا السطوع والصوت (أنابيب سائلة)
 * عند تعطيل «التحكمات السريعة» تظهر شبكة التطبيقات فقط.
 */
object QuickPanel {

    fun build(svc: IslandService, cfg: IslandConfig, data: WidgetData): View {
        val ctx: Context = svc
        val style = data.settings.popup
        val maxW = ctx.resources.displayMetrics.widthPixels - ctx.dp(16)
        val items = Store.withGestures(ctx, ISLAND_ID, data.flat())

        fun apps(s: PopupStyle, frame: Boolean): View = FolderPanel.build(
            ctx, items, s, maxW,
            onLaunch = { svc.hidePanel(); ctx.launchItem(it) },
            onAdd = { svc.hidePanel(); svc.startNew(Intent(ctx, PickAppsActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, ISLAND_ID)) },
            onLong = { item -> svc.hidePanel(); svc.startNew(EditItemActivity.intent(ctx, ISLAND_ID, item)) },
            onGesture = { spec ->
                if (!Gestures.isPopup(spec)) svc.hidePanel()
                Gestures.run(ctx, spec, ISLAND_ID)
            },
            onPanelLong = {
                svc.hidePanel()
                svc.startNew(Intent(ctx, ConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, ISLAND_ID))
            },
            frame = frame,
            tiles = true
        )

        if (!cfg.quick) return apps(style, true)

        // ---- لوحة زجاجية كاملة ----
        val width = minOf(ctx.dp(style.width), maxW)
        val box = LinearLayout(ctx)
        box.orientation = LinearLayout.VERTICAL
        box.layoutDirection = View.LAYOUT_DIRECTION_LTR
        box.background = Glass.panel(ctx, style.radius.coerceAtLeast(20))
        box.setPadding(ctx.dp(12), ctx.dp(10), ctx.dp(12), ctx.dp(12))
        box.layoutParams = ViewGroup.LayoutParams(width, WRAP_CONTENT)

        // الشريط العلوي
        val top = LinearLayout(ctx)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.addView(small(ctx, "⚙") { svc.hidePanel(); svc.startNew(Intent(ctx, MainActivity::class.java)) })
        top.addView(small(ctx, "📷") { svc.screenshot() })
        top.addView(small(ctx, "✎") {
            svc.hidePanel()
            svc.startNew(Intent(ctx, ConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, ISLAND_ID))
        })
        top.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        top.addView(small(ctx, "🕐") { svc.hidePanel(); svc.startNew(Intent(AlarmClock.ACTION_SHOW_ALARMS)) })
        top.addView(small(ctx, "🔒") { svc.lockScreen() })
        box.addView(top)

        // الأزرار السريعة
        val quick = LinearLayout(ctx)
        quick.orientation = LinearLayout.HORIZONTAL
        quick.setPadding(0, ctx.dp(8), 0, ctx.dp(8))
        val torchTile = quickTile(ctx, "🔦", "Torch", 0xFFB8860B.toInt()) { svc.toggleTorch() }
        svc.onTorchChanged = { on -> torchTile.second.alpha = if (on) 1f else 0.78f }
        torchTile.second.alpha = if (svc.torchOn) 1f else 0.78f
        quick.addView(torchTile.first, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        quick.addView(
            quickTile(ctx, "🌙", "Dark Mode", 0xFF6A4FD0.toInt()) { svc.open(android.provider.Settings.ACTION_DISPLAY_SETTINGS) }.first,
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        )
        quick.addView(
            quickTile(ctx, "🔷", "Bluetooth", 0xFF2D6CDF.toInt()) { svc.open(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS) }.first,
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        )
        quick.addView(
            quickTile(ctx, "📶", "Wi-Fi", 0xFF0E7C86.toInt()) {
                svc.open(if (Build.VERSION.SDK_INT >= 30) android.provider.Settings.Panel.ACTION_WIFI
                         else android.provider.Settings.ACTION_WIFI_SETTINGS)
            }.first,
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        )
        quick.addView(
            quickTile(ctx, "📊", "Mobile Data", 0xFF1F8F6B.toInt()) {
                svc.open(if (Build.VERSION.SDK_INT >= 29) android.provider.Settings.Panel.ACTION_INTERNET_CONNECTIVITY
                         else android.provider.Settings.ACTION_WIRELESS_SETTINGS)
            }.first,
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        )
        box.addView(quick)

        // التطبيقات + أنبوبا السطوع والصوت
        val bottomH = maxOf(style.height, 120)
        val tubeW = ctx.dp(40)
        val gap = ctx.dp(8)
        val appsWidthDp = (style.width - 24 - 2 * 40 - 3 * 8).coerceAtLeast(100)
        val appsStyle = style.copy(
            width = appsWidthDp, height = bottomH, bgColor = Color.TRANSPARENT, radius = 0, stacked = style.stacked
        )
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.addView(apps(appsStyle, false))

        val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val bright = try {
            android.provider.Settings.System.getInt(ctx.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS) / 255f
        } catch (e: Exception) { 0.5f }

        val bSlider = LiquidSlider(ctx, 0xFFE8B54A.toInt(), "☀", bright) { lvl -> setBrightness(svc, lvl) }
        val vSlider = LiquidSlider(ctx, 0xFF4CB8FF.toInt(), "🔊", audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol) { lvl ->
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (lvl * maxVol).toInt().coerceIn(0, maxVol), 0)
        }
        val s1 = LinearLayout.LayoutParams(tubeW, ctx.dp(bottomH))
        s1.setMargins(gap, 0, 0, 0)
        row.addView(bSlider, s1)
        val s2 = LinearLayout.LayoutParams(tubeW, ctx.dp(bottomH))
        s2.setMargins(gap, 0, 0, 0)
        row.addView(vSlider, s2)
        box.addView(row)
        return box
    }

    private fun setBrightness(svc: IslandService, level: Float) {
        val ctx: Context = svc
        if (!android.provider.Settings.System.canWrite(ctx)) {
            Toast.makeText(ctx, ctx.getString(R.string.write_settings_needed), Toast.LENGTH_LONG).show()
            svc.hidePanel()
            svc.startNew(
                Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS)
                    .setData(Uri.parse("package:" + ctx.packageName))
            )
            return
        }
        try {
            val cr = ctx.contentResolver
            android.provider.Settings.System.putInt(
                cr, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE,
                android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            android.provider.Settings.System.putInt(
                cr, android.provider.Settings.System.SCREEN_BRIGHTNESS, (level * 255).toInt().coerceIn(1, 255)
            )
        } catch (e: Exception) {
        }
    }

    /** زر صغير في الشريط العلوي. */
    private fun small(ctx: Context, glyph: String, onClick: () -> Unit): View {
        val t = TextView(ctx)
        t.text = glyph
        t.textSize = 16f
        t.gravity = Gravity.CENTER
        t.setTextColor(Glass.gold)
        t.setOnClickListener { onClick() }
        val lp = LinearLayout.LayoutParams(ctx.dp(36), ctx.dp(36))
        lp.setMargins(0, 0, ctx.dp(4), 0)
        t.layoutParams = lp
        return t
    }

    /** زر سريع: مربع زجاجي لامع + اسم. يعيد (الحاوية، المربع) ليمكن تظليل المربع (الكشاف). */
    private fun quickTile(ctx: Context, glyph: String, label: String, tint: Int, onClick: () -> Unit): Pair<View, View> {
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        val tile = Glass.iconTile(ctx, glyph, 50, tint)
        tile.setOnClickListener { onClick() }
        col.addView(tile)
        val t = TextView(ctx)
        t.text = label
        t.textSize = 10f
        t.setTextColor(0xFFE8E4DA.toInt())
        t.maxLines = 1
        t.gravity = Gravity.CENTER
        t.setPadding(0, ctx.dp(3), 0, 0)
        col.addView(t)
        return Pair(col, tile)
    }
}
