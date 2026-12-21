package com.iconsgroup.widget

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.Toast

/** صفحات التطبيق: الأدوات، قالب، الاختصارات، الإعدادات (و Island في IslandPage). */
object Pages {

    // ---------- أدوات مشتركة ----------

    fun scaffold(
        a: Activity, title: String, trailing: List<View> = emptyList(), glyph: String? = null
    ): Pair<ScrollView, LinearLayout> {
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(a.dp(16), a.dp(16), a.dp(16), a.dp(16))

        val head = LinearLayout(a)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(a.dp(4), a.dp(8), a.dp(4), a.dp(16))
        if (glyph != null) head.addView(Glass.iconTile(a, glyph, 44, 0xFF5B4B9C.toInt()))
        val t = Rows.tv(a, title, 26f, C.accent, true)
        t.setPadding(a.dp(12), 0, a.dp(8), 0)
        head.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        trailing.forEach { head.addView(it) }
        box.addView(head)

        val sv = ScrollView(a)
        sv.setBackgroundColor(Color.TRANSPARENT) // تظهر خلفية الفقاعات
        sv.isVerticalScrollBarEnabled = false
        sv.addView(box, MATCH_PARENT, WRAP_CONTENT)
        return Pair(sv, box)
    }

    fun addGroup(box: LinearLayout, g: View) {
        box.addView(g, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    fun circleButton(a: Activity, sym: String, onClick: (View) -> Unit): View {
        val b = Rows.tv(a, sym, 22f, C.accent, true)
        b.gravity = Gravity.CENTER
        b.background = Glass.glass(a, 26)
        b.setOnClickListener { onClick(it) }
        val lp = LinearLayout.LayoutParams(a.dp(52), a.dp(52))
        lp.setMargins(a.dp(6), 0, 0, 0)
        b.layoutParams = lp
        return b
    }

    fun openConfig(a: Activity, id: Int, popup: Boolean = false) {
        val i = Intent(a, ConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        if (popup) i.putExtra(ConfigActivity.EXTRA_SCREEN, "popup")
        a.startActivity(i)
    }

    /** وجهات التعديل: مجلد Island + كل ويدجت موضوع على الشاشة الرئيسية. */
    data class Target(val id: Int, val name: String)

    fun targets(a: Activity): List<Target> {
        val mgr = AppWidgetManager.getInstance(a)
        val out = ArrayList<Target>()
        out.add(Target(ISLAND_ID, a.getString(R.string.island_folder)))
        mgr.getAppWidgetIds(ComponentName(a, GridWidgetProvider::class.java)).forEach {
            out.add(Target(it, a.getString(R.string.widget_grid_label) + " #" + it))
        }
        mgr.getAppWidgetIds(ComponentName(a, FolderWidgetProvider::class.java)).forEach {
            out.add(Target(it, a.getString(R.string.widget_folder_label) + " #" + it))
        }
        return out
    }

    fun chooseTarget(a: Activity, title: String, onPick: (Int) -> Unit) {
        val l = targets(a)
        AlertDialog.Builder(a)
            .setTitle(title)
            .setItems(l.map { it.name }.toTypedArray()) { _, i -> onPick(l[i].id) }
            .show()
    }

    private fun pin(a: Activity, cls: Class<*>) {
        val m = AppWidgetManager.getInstance(a)
        if (Build.VERSION.SDK_INT >= 26 && m.isRequestPinAppWidgetSupported) {
            m.requestPinAppWidget(ComponentName(a, cls), null, null)
        } else {
            Toast.makeText(a, a.getString(R.string.pin_unsupported), Toast.LENGTH_LONG).show()
        }
    }

    // ---------- الأدوات ----------

    fun tools(a: Activity): View {
        val plus = circleButton(a, "＋") { anchor ->
            val m = PopupMenu(a, anchor)
            m.menu.add(0, 1, 0, a.getString(R.string.widget_grid_label))
            m.menu.add(0, 2, 1, a.getString(R.string.widget_folder_label))
            m.setOnMenuItemClickListener {
                pin(a, if (it.itemId == 1) GridWidgetProvider::class.java else FolderWidgetProvider::class.java)
                true
            }
            m.show()
        }
        val more = circleButton(a, "⋮") { anchor ->
            val m = PopupMenu(a, anchor)
            m.menu.add(0, 1, 0, a.getString(R.string.how_to_use))
            m.setOnMenuItemClickListener { howTo(a); true }
            m.show()
        }
        val (sv, box) = scaffold(a, a.getString(R.string.tab_tools), listOf(plus, more), "⊞")

        // بطاقة Island أولاً، ثم كل ويدجت موجود على الشاشة الرئيسية
        val all = targets(a)
        all.forEachIndexed { index, t ->
            val sub = if (t.id == ISLAND_ID) "Island" else a.getString(R.string.widget_on_home)
            val lp = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            lp.bottomMargin = a.dp(14)
            box.addView(card(a, t.id, if (index == 0) "Island Folder" else t.name, sub), lp)
        }
        if (all.size == 1) {
            val hint = Rows.tv(a, a.getString(R.string.no_widgets_hint), 13f, C.sub)
            hint.setPadding(a.dp(8), a.dp(8), a.dp(8), 0)
            box.addView(hint)
        }
        return sv
    }

    private fun card(a: Activity, id: Int, title: String, sub: String): View {
        val data = Store.load(a, id)
        val items = data.flat().take(15)

        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.background = Glass.glass(a, 28)
        box.clipToOutline = true
        // الضغط على الويدجت يفتح إعداداته (والنافذة المنبثقة من القائمة)
        box.setOnClickListener { openConfig(a, id) }

        val preview = LinearLayout(a)
        preview.orientation = LinearLayout.VERTICAL
        preview.gravity = Gravity.CENTER_HORIZONTAL
        preview.setPadding(0, a.dp(22), 0, a.dp(22))
        if (items.isEmpty()) {
            val e = Rows.tv(a, a.getString(R.string.empty_hint), 13f, C.sub)
            e.gravity = Gravity.CENTER
            e.setPadding(a.dp(24), 0, a.dp(24), 0)
            preview.addView(e)
        }
        items.chunked(5).forEach { rowItems ->
            val r = LinearLayout(a)
            r.orientation = LinearLayout.HORIZONTAL
            rowItems.forEach { item ->
                val img = ImageView(a)
                img.setImageBitmap(Renderer.itemBitmap(a, item, a.dp(42)))
                val lp = LinearLayout.LayoutParams(a.dp(48), a.dp(48))
                lp.setMargins(a.dp(2), a.dp(2), a.dp(2), a.dp(2))
                r.addView(img, lp)
            }
            preview.addView(r)
        }
        box.addView(preview)

        val footer = LinearLayout(a)
        footer.orientation = LinearLayout.HORIZONTAL
        footer.gravity = Gravity.CENTER_VERTICAL
        footer.setBackgroundColor(C.card2)
        footer.setPadding(a.dp(16), a.dp(14), a.dp(16), a.dp(14))
        val col = LinearLayout(a)
        col.orientation = LinearLayout.VERTICAL
        col.addView(Rows.tv(a, title, 18f, C.text, true))
        col.addView(Rows.tv(a, sub, 14f, C.accent))
        footer.addView(col, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))

        val edit = circleButton(a, "✎") { openConfig(a, id) }
        val menu = circleButton(a, "⋮") { anchor ->
            val m = PopupMenu(a, anchor)
            m.menu.add(0, 1, 0, a.getString(R.string.widget_settings))
            m.menu.add(0, 2, 1, a.getString(R.string.popup_settings))
            m.menu.add(0, 3, 2, a.getString(R.string.add_app))
            m.setOnMenuItemClickListener {
                when (it.itemId) {
                    1 -> openConfig(a, id)
                    2 -> openConfig(a, id, popup = true)
                    3 -> a.startActivity(
                        Intent(a, PickAppsActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    )
                }
                true
            }
            m.show()
        }
        footer.addView(edit)
        footer.addView(menu)
        box.addView(footer)
        return box
    }

    fun howTo(a: Activity) {
        AlertDialog.Builder(a)
            .setTitle(a.getString(R.string.how_to_use))
            .setMessage(a.getString(R.string.main_steps))
            .setPositiveButton(a.getString(R.string.ok), null)
            .show()
    }

    // ---------- قالب ----------

    private data class Template(val nameRes: Int, val island: Int, val bg: Int, val radius: Int)

    private val templateList = listOf(
        Template(R.string.tpl_dark, 0xFF000000.toInt(), 0xFF0D0D0D.toInt(), 36),
        Template(R.string.tpl_glass, 0xFF2D6CDF.toInt(), 0xCC141B33.toInt(), 30),
        Template(R.string.tpl_purple, 0xFF8E4DFF.toInt(), 0xFF2A1B4D.toInt(), 32),
        Template(R.string.tpl_light, 0xFFE0A93B.toInt(), 0xFFF2F2F7.toInt(), 28),
        Template(R.string.tpl_neon, 0xFF22C55E.toInt(), 0xFF0A1F14.toInt(), 24),
        Template(R.string.tpl_red, 0xFFE53935.toInt(), 0xFF2B0A0A.toInt(), 36)
    )

    fun templates(a: Activity): View {
        val (sv, box) = scaffold(a, a.getString(R.string.tab_templates), emptyList(), "🎨")
        val hint = Rows.tv(a, a.getString(R.string.templates_hint), 13f, C.sub)
        hint.setPadding(a.dp(8), 0, a.dp(8), a.dp(12))
        box.addView(hint)

        templateList.forEach { t ->
            val card = LinearLayout(a)
            card.orientation = LinearLayout.HORIZONTAL
            card.gravity = Gravity.CENTER_VERTICAL
            card.background = Glass.glass(a, 24)
            card.setPadding(a.dp(16), a.dp(14), a.dp(16), a.dp(14))

            // معاينة: مسار ملوّن بزر ذهبي ونقاط (كما في التصميم)
            val track = LinearLayout(a)
            track.orientation = LinearLayout.HORIZONTAL
            track.gravity = Gravity.CENTER_VERTICAL
            val tbg = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(t.bg, t.island))
            tbg.cornerRadius = a.dp(20).toFloat()
            tbg.setStroke(a.dp(1), 0x99E8C987.toInt())
            track.background = tbg
            track.setPadding(a.dp(4), 0, a.dp(8), 0)
            val knob = View(a)
            val kd = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFFFFF1BF.toInt(), 0xFFB98A2E.toInt()))
            kd.shape = GradientDrawable.OVAL
            knob.background = kd
            track.addView(knob, LinearLayout.LayoutParams(a.dp(26), a.dp(26)))
            repeat(3) {
                val d = View(a)
                val dd = GradientDrawable()
                dd.shape = GradientDrawable.OVAL
                dd.setColor(Glass.lighten(t.island, 0.4f))
                d.background = dd
                val lp = LinearLayout.LayoutParams(a.dp(8), a.dp(8))
                lp.setMargins(a.dp(8), 0, 0, 0)
                track.addView(d, lp)
            }
            card.addView(track, LinearLayout.LayoutParams(a.dp(110), a.dp(34)))

            val name = Rows.tv(a, a.getString(t.nameRes), 18f, C.text, true)
            name.setPadding(a.dp(16), 0, a.dp(8), 0)
            card.addView(name, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            card.addView(Glass.pill(a, a.getString(R.string.apply)))

            card.setOnClickListener {
                chooseTarget(a, a.getString(R.string.apply_to)) { id -> applyTemplate(a, t, id) }
            }
            val lp = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            lp.bottomMargin = a.dp(12)
            box.addView(card, lp)
        }
        return sv
    }

    private fun applyTemplate(a: Activity, t: Template, id: Int) {
        if (id == ISLAND_ID) {
            val c = Store.loadIsland(a)
            c.style.color = t.island
            Store.saveIsland(a, c)
        }
        val d = Store.load(a, id)
        d.settings.popup.bgColor = t.bg
        d.settings.popup.radius = t.radius
        Store.save(a, id, d)
        Renderer.refresh(a, id)
        Toast.makeText(a, a.getString(R.string.applied), Toast.LENGTH_SHORT).show()
    }

    // ---------- الاختصارات ----------

    fun shortcuts(a: Activity): View {
        val (sv, box) = scaffold(a, a.getString(R.string.tab_shortcuts), emptyList(), "⚡")
        val hint = Rows.tv(a, a.getString(R.string.shortcuts_hint), 13f, C.sub)
        hint.setPadding(a.dp(8), 0, a.dp(8), a.dp(12))
        box.addView(hint)

        val g = Rows.group(a)
        Shortcuts.all.forEach { s ->
            val item = Item(action = s.action, label = s.label)
            val img = ImageView(a)
            img.setImageBitmap(Renderer.shortcutBitmap(item, a.dp(44)))
            val r = Rows.row(a, s.label, null, null, Glass.pill(a, a.getString(R.string.add)), null)
            r.addView(img, 0, LinearLayout.LayoutParams(a.dp(44), a.dp(44)))
            r.setOnClickListener {
                chooseTarget(a, a.getString(R.string.add_to)) { id ->
                    val d = Store.load(a, id)
                    if (d.items.none { it.action == s.action }) d.items.add(item)
                    Store.save(a, id, d)
                    Renderer.refresh(a, id)
                    Toast.makeText(a, a.getString(R.string.added), Toast.LENGTH_SHORT).show()
                }
            }
            g.addView(r)
        }
        addGroup(box, g)
        return sv
    }

    // ---------- الإعدادات ----------

    fun settings(a: Activity): View {
        val (sv, box) = scaffold(a, a.getString(R.string.tab_settings), emptyList(), "🔔")

        box.addView(Rows.section(a, a.getString(R.string.permissions)))
        val g1 = Rows.group(a)
        g1.addView(Rows.info(a, a.getString(R.string.accessibility_permission),
            a.getString(if (IslandService.isEnabled(a)) R.string.on else R.string.off), "♿") {
            a.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        g1.addView(Rows.info(a, a.getString(R.string.battery_whitelist),
            a.getString(if (ignoringBattery(a)) R.string.on else R.string.off), "🔋") {
            requestBattery(a)
        })
        g1.addView(Rows.info(a, a.getString(R.string.write_settings),
            a.getString(if (android.provider.Settings.System.canWrite(a)) R.string.on else R.string.off), "🔆") {
            requestWriteSettings(a)
        })
        addGroup(box, g1)

        box.addView(Rows.section(a, "Island"))
        val g2 = Rows.group(a)
        g2.addView(Rows.info(a, a.getString(R.string.reset_island), a.getString(R.string.reset_island_sub), "↺") {
            AlertDialog.Builder(a)
                .setMessage(a.getString(R.string.reset_island_confirm))
                .setPositiveButton(a.getString(R.string.ok)) { _, _ ->
                    Store.saveIsland(a, IslandConfig())
                    val d = Store.load(a, ISLAND_ID)
                    d.settings.popup = PopupStyle.island()
                    Store.save(a, ISLAND_ID, d)
                    IslandService.instance?.refresh()
                    Toast.makeText(a, a.getString(R.string.applied), Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton(a.getString(R.string.cancel), null)
                .show()
        })
        addGroup(box, g2)

        box.addView(Rows.section(a, a.getString(R.string.about)))
        val g3 = Rows.group(a)
        g3.addView(Rows.info(a, a.getString(R.string.how_to_use), null, "?") { howTo(a) })
        val ver = try { a.packageManager.getPackageInfo(a.packageName, 0).versionName } catch (e: Exception) { "1.0" }
        g3.addView(Rows.info(a, a.getString(R.string.app_name), "v$ver", "ℹ") { })
        addGroup(box, g3)
        return sv
    }

    fun ignoringBattery(a: Activity): Boolean =
        (a.getSystemService(Activity.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(a.packageName)

    fun requestBattery(a: Activity) {
        try {
            a.startActivity(
                Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:" + a.packageName))
            )
        } catch (e: Exception) {
            a.startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    /** إذن تعديل إعدادات النظام: مطلوب فقط لمنزلق السطوع في لوحة Island. */
    fun requestWriteSettings(a: Activity) {
        a.startActivity(
            Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS)
                .setData(Uri.parse("package:" + a.packageName))
        )
    }
}
