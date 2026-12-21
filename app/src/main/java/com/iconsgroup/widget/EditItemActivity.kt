package com.iconsgroup.widget

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * قائمة الضغط المطول على أيقونة (كما في الفيديو): إعادة تسمية، إضافة تطبيقات، إعدادات، إزالة الأيقونة.
 * خلفيتها شفافة بدون تعتيم، فيبقى مكان الويدجت ظاهراً.
 */
class EditItemActivity : Activity() {

    private var id = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pkg = ""
    private var action = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        pkg = intent.getStringExtra(EXTRA_PKG).orEmpty()
        action = intent.getStringExtra(EXTRA_ACTION).orEmpty()
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        val item = Item(pkg = pkg, action = action,
            label = if (action.isNotEmpty()) Shortcuts.byAction(action)?.label.orEmpty() else "")
        val current = Store.load(this, id).items.firstOrNull { matches(it) } ?: item

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.background = Glass.panel(this, 22)
        card.setPadding(dp(18), dp(14), dp(18), dp(8))

        // الرأس: أيقونة + اسم
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val img = ImageView(this)
        img.setImageBitmap(Renderer.itemBitmap(this, item, dp(40)))
        head.addView(img, LinearLayout.LayoutParams(dp(40), dp(40)))
        val name = TextView(this)
        name.text = itemLabel(current)
        name.setTextColor(Color.WHITE)
        name.textSize = 17f
        name.setTypeface(name.typeface, Typeface.BOLD)
        name.setPadding(dp(12), 0, dp(12), 0)
        head.addView(name, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        card.addView(head)

        card.addView(row("✎", getString(R.string.rename)) { rename(current) })
        // إيماءات الأيقونة: سحب لأعلى / لأسفل / نقر مزدوج (تعمل داخل المنبثق وIsland)
        card.addView(row("↕", getString(R.string.gestures)) { showGestures() })
        card.addView(row("◐", getString(R.string.change_icon)) { changeIcon() })
        card.addView(row("＋", getString(R.string.add_app)) {
            startActivity(Intent(this, PickAppsActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            finish()
        })
        card.addView(row("⚙", getString(R.string.widget_settings)) {
            startActivity(Intent(this, ConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            finish()
        })
        card.addView(row("✕", getString(R.string.remove_icon), 0xFFFF5A52.toInt()) { remove() })

        setContentView(card)
        window.setLayout((resources.displayMetrics.widthPixels * 0.8f).toInt(), WRAP_CONTENT)
        window.setGravity(Gravity.CENTER)
        setFinishOnTouchOutside(true)
    }

    private fun matches(it: Item): Boolean =
        if (action.isNotEmpty()) it.action == action else (!it.isShortcut && !it.isFolder && it.pkg == pkg)

    private fun row(sym: String, label: String, color: Int = Color.WHITE, onClick: () -> Unit): View {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(0, dp(13), 0, dp(13))
        val t = TextView(this)
        t.text = label; t.setTextColor(color); t.textSize = 16f
        val s = TextView(this)
        s.text = sym; s.setTextColor(color); s.textSize = 20f
        r.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        r.addView(s)
        r.setOnClickListener { onClick() }
        return r.also { it.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT) }
    }

    /** قائمة الإيماءات الخمس (كما في الفيديو)؛ تعمل لأي تطبيق حتى داخل المجلد. */
    private fun showGestures() {
        val item = Item(pkg = pkg, action = action)
        val cur = Store.gestOf(this, id, item)
        val titles = listOf(R.string.g_swipe_up, R.string.g_swipe_down, R.string.g_swipe_left,
            R.string.g_swipe_right, R.string.g_double)
        val values = listOf(cur.up, cur.down, cur.left, cur.right, cur.dbl)
        val names = Array(5) { getString(titles[it]) + ": " + Gestures.label(this, values[it]) }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.gestures))
            .setItems(names) { _, which ->
                Gestures.pick(this, getString(titles[which])) { spec ->
                    val c = Store.gestOf(this, id, item)
                    val n = when (which) {
                        0 -> c.copy(up = spec)
                        1 -> c.copy(down = spec)
                        2 -> c.copy(left = spec)
                        3 -> c.copy(right = spec)
                        else -> c.copy(dbl = spec)
                    }
                    Store.saveGest(this, id, Store.gKey(item), n)
                    Renderer.refresh(this, id)
                    showGestures()
                }
            }
            .setNegativeButton(getString(R.string.done)) { _, _ -> finish() }
            .show()
    }

    // ---------- تغيير الأيقونة ----------

    private fun iconKey() = Store.gKey(Item(pkg = pkg, action = action))

    private fun changeIcon() {
        val opts = arrayOf(
            getString(R.string.icon_from_gallery),
            getString(R.string.icon_from_app),
            getString(R.string.icon_reset)
        )
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.change_icon))
            .setItems(opts) { _, w ->
                when (w) {
                    0 -> startActivityForResult(
                        Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),
                        REQ_ICON
                    )
                    1 -> {
                        val pm = packageManager
                        val apps = pm.queryIntentActivities(
                            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
                        ).map { Pair(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
                            .distinctBy { it.second }.sortedBy { it.first.lowercase() }
                        AlertDialog.Builder(this)
                            .setTitle(getString(R.string.icon_from_app))
                            .setItems(apps.map { it.first }.toTypedArray()) { _, i ->
                                val d = pm.getApplicationIcon(apps[i].second)
                                val s = 192
                                val bm = android.graphics.Bitmap.createBitmap(s, s, android.graphics.Bitmap.Config.ARGB_8888)
                                val cv = android.graphics.Canvas(bm)
                                d.setBounds(0, 0, s, s); d.draw(cv)
                                applyIcon(bm)
                            }.show()
                    }
                    else -> { CustomIcons.reset(this, iconKey()); iconDone() }
                }
            }.show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_ICON && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val bm = contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(it)
                }
                if (bm != null) applyIcon(bm)
            } catch (e: Exception) {
                android.widget.Toast.makeText(this, e.message ?: "error", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun applyIcon(bm: android.graphics.Bitmap) {
        CustomIcons.save(this, iconKey(), bm)
        iconDone()
    }

    private fun iconDone() {
        // تحديث كل الويدجتات وIsland لأن الأيقونة المخصصة عامة للتطبيق
        Pages.targets(this).forEach { Renderer.refresh(this, it.id) }
        finish()
    }

    private fun rename(current: Item) {
        val input = EditText(this)
        input.setText(itemLabel(current))
        input.setSelectAllOnFocus(true)
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.rename))
            .setView(input)
            .setPositiveButton(getString(R.string.ok)) { _, _ ->
                val nm = input.text.toString().trim()
                val d = Store.load(this, id)
                val i = d.items.indexOfFirst { matches(it) }
                if (i >= 0) {
                    // نص فارغ = الرجوع لاسم التطبيق الأصلي
                    d.items[i] = d.items[i].copy(label = if (action.isNotEmpty() && nm.isEmpty()) d.items[i].label else nm)
                    Store.save(this, id, d)
                    Renderer.refresh(this, id)
                }
                finish()
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    private fun remove() {
        val d = Store.load(this, id)
        val i = d.items.indexOfFirst { matches(it) }
        if (i >= 0) {
            d.items.removeAt(i)
        } else if (pkg.isNotEmpty()) {
            // العنصر داخل مجلد: نحذفه من أبناء المجلدات
            for (k in d.items.indices) {
                val it = d.items[k]
                if (it.isFolder && it.children.contains(pkg)) d.items[k] = it.copy(children = it.children - pkg)
            }
        }
        Store.save(this, id, d)
        Renderer.refresh(this, id)
        finish()
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_ACTION = "action"
        private const val REQ_ICON = 77

        fun intent(ctx: Context, id: Int, item: Item): Intent =
            Intent(ctx, EditItemActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(EXTRA_PKG, item.pkg)
                .putExtra(EXTRA_ACTION, item.action)
    }
}
