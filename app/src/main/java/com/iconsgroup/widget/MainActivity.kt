package com.iconsgroup.widget

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * واجهة التطبيق (الزجاج السائل): خلفية كحلية بفقاعات + شريط تنقل زجاجي بخمس صفحات
 * (الأدوات، قالب، الاختصارات، Island، الإعدادات).
 */
class MainActivity : Activity() {

    private var tab = 0
    private lateinit var content: FrameLayout
    private val tabViews = ArrayList<Pair<LinearLayout, TextView>>() // (حاوية الأيقونة، العنوان)
    private val glyphs = ArrayList<NavIcon>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = savedInstanceState?.getInt("tab") ?: 0
        window.setBackgroundDrawable(ColorDrawable(C.bg))
        window.statusBarColor = C.bg
        window.navigationBarColor = C.bg

        val root = FrameLayout(this)
        root.addView(BubbleBackground(this), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        content = FrameLayout(this)
        col.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        val nav = buildNav()
        val nlp = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        nlp.setMargins(dp(12), dp(4), dp(12), dp(10))
        col.addView(nav, nlp)
        root.addView(col, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        setContentView(root)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab)
    }

    /** نعيد بناء الصفحة عند كل عودة (حالة الأذونات وقائمة الويدجتات تتغير). */
    override fun onResume() {
        super.onResume()
        show(tab)
    }

    private fun buildNav(): View {
        val nav = LinearLayout(this)
        nav.orientation = LinearLayout.HORIZONTAL
        nav.background = Glass.panel(this, 28)
        nav.setPadding(dp(6), dp(8), dp(6), dp(8))

        val tabs = listOf(
            Pair(0, R.string.tab_tools),
            Pair(1, R.string.tab_templates),
            Pair(2, R.string.tab_shortcuts),
            Pair(3, R.string.tab_island),
            Pair(4, R.string.tab_settings)
        )
        tabs.forEachIndexed { i, (kind, label) ->
            val item = LinearLayout(this)
            item.orientation = LinearLayout.VERTICAL
            item.gravity = Gravity.CENTER_HORIZONTAL

            val pill = LinearLayout(this)
            pill.gravity = Gravity.CENTER
            val g = NavIcon(this, kind)
            pill.addView(g, LinearLayout.LayoutParams(dp(24), dp(24)))
            item.addView(pill, LinearLayout.LayoutParams(dp(60), dp(32)))

            val lb = TextView(this)
            lb.text = getString(label)
            lb.textSize = 11f
            lb.gravity = Gravity.CENTER
            lb.maxLines = 1
            lb.setPadding(0, dp(3), 0, 0)
            item.addView(lb)

            item.setOnClickListener { tab = i; show(i) }
            nav.addView(item, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            tabViews.add(Pair(pill, lb))
            glyphs.add(g)
        }
        return nav
    }

    private fun show(i: Int) {
        tabViews.forEachIndexed { k, (pill, lb) ->
            val sel = k == i
            // الصفحة المحددة: كبسولة بنفسجية مثل الصور
            pill.background = if (sel) Glass.tile(this, 0xFF5B4B9C.toInt(), 16) else null
            lb.setTextColor(if (sel) 0xFFC9BFFF.toInt() else 0xFFD9D6E0.toInt())
            lb.setTypeface(null, if (sel) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            glyphs[k].color = if (sel) 0xFFEDE7FF.toInt() else 0xFFD9D6E0.toInt()
        }
        val page: View = when (i) {
            0 -> Pages.tools(this)
            1 -> Pages.templates(this)
            2 -> Pages.shortcuts(this)
            3 -> IslandPage.build(this)
            else -> Pages.settings(this)
        }
        content.removeAllViews()
        content.addView(page, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }
}