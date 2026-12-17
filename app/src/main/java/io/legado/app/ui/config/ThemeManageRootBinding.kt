package io.legado.app.ui.config

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.ui.widget.TitleBar

/**
 * 主题管理页的编程式布局（替代 activity_theme_manage.xml）。
 *
 * 三个 Activity 共用：ThemeManageActivity（主体 Compose）、ParagraphRuleManageActivity、
 * ReadAloudBgmManageActivity。所以保留原布局的 tabBar / tvSummary / recyclerView / btnAdd。
 */
open class ThemeManageRootBinding(val context: Context) : ViewBinding {

    val root: LinearLayout
    val titleBar: TitleBar
    val tabBar: LinearLayout
    val btnDay: TextView
    val btnNight: TextView
    val tvSummary: TextView
    val recyclerView: RecyclerView
    val btnAdd: TextView
    val contentContainer: FrameLayout

    init {
        val ctx = context
        root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        titleBar = TitleBar(ctx).apply {
            id = R.id.title_bar
            title = ctx.getString(R.string.theme_manage_title)
        }
        root.addView(titleBar)

        tabBar = LinearLayout(ctx).apply {
            id = R.id.tab_bar
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 42)
            ).apply { setMargins(dp(ctx, 16), dp(ctx, 10), dp(ctx, 16), 0) }
            setBackgroundResource(R.drawable.bg_bookshelf_tag_track)
        }
        btnDay = TextView(ctx).apply {
            id = R.id.btn_day
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            gravity = Gravity.CENTER
            text = ctx.getString(R.string.theme_day)
            textSize = 14f
            setBackgroundResource(R.drawable.bg_bookshelf_tag_item)
        }
        tabBar.addView(btnDay)
        btnNight = TextView(ctx).apply {
            id = R.id.btn_night
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            gravity = Gravity.CENTER
            text = ctx.getString(R.string.theme_night)
            textSize = 14f
            setBackgroundResource(R.drawable.bg_bookshelf_tag_item)
        }
        tabBar.addView(btnNight)
        root.addView(tabBar)

        tvSummary = TextView(ctx).apply {
            id = R.id.tv_summary
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(ctx, 18), dp(ctx, 10), dp(ctx, 18), 0) }
            minHeight = dp(ctx, 18)
            text = ctx.getString(R.string.theme_package_summary_default)
            textSize = 13f
        }
        root.addView(tvSummary)

        recyclerView = RecyclerView(ctx).apply {
            id = R.id.recycler_view
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(ctx, 8) }
            clipToPadding = false
            setPadding(dp(ctx, 16), 0, dp(ctx, 16), dp(ctx, 16))
        }
        root.addView(recyclerView)

        contentContainer = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            visibility = View.GONE
        }
        root.addView(contentContainer)

        btnAdd = TextView(ctx).apply {
            id = R.id.btn_add
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 48)
            ).apply { setMargins(dp(ctx, 16), 0, dp(ctx, 16), dp(ctx, 16)) }
            gravity = Gravity.CENTER
            text = ctx.getString(R.string.theme_add)
            textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setBackgroundResource(R.drawable.bg_book_info_action_secondary)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
        }
        root.addView(btnAdd)
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
