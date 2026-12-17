package io.legado.app.ui.rss.article

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.viewbinding.ViewBinding
import androidx.viewpager.widget.ViewPager
import io.legado.app.ui.widget.TitleBar

/**
 * RSS 分类/排行页的编程式布局（替代 activity_rss_artivles.xml）。
 */
class RssSortRootBinding(val context: Context) : ViewBinding {

    val root: LinearLayout
    val titleBar: TitleBar
    val tabsContainer: LinearLayout
    val viewPager: ViewPager

    init {
        val ctx = context
        root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        titleBar = TitleBar(ctx).apply { id = io.legado.app.R.id.title_bar }
        root.addView(titleBar)

        tabsContainer = LinearLayout(ctx).apply {
            id = io.legado.app.R.id.tabs_container
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(androidx.core.content.ContextCompat.getColor(ctx, io.legado.app.R.color.background))
            setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 8), dp(ctx, 8))
        }
        root.addView(tabsContainer)

        viewPager = ViewPager(ctx).apply {
            id = io.legado.app.R.id.view_pager
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        root.addView(viewPager)
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
