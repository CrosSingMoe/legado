package io.legado.app.ui.book.search

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.appcompat.widget.AppCompatImageButton
import androidx.compose.ui.platform.ComposeView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import io.legado.app.R
import io.legado.app.ui.widget.SearchView
import io.legado.app.ui.widget.anima.RefreshProgressBar
import io.legado.app.ui.widget.dynamiclayout.DynamicFrameLayout
import androidx.viewbinding.ViewBinding
import android.view.View

/**
 * SearchActivity 的编程式布局（替代 activity_book_search.xml）。
 *
 * 字段名与 ViewBinding 生成的属性一致，Activity 代码不用改。
 */
class BookSearchRootBinding(val context: Context) : ViewBinding {

    val root: FrameLayout
    val searchView: SearchView
    val btnBack: AppCompatImageButton
    val btnSearch: android.widget.TextView
    val btnMenu: AppCompatImageButton
    val refreshProgressBar: RefreshProgressBar
    val contentView: DynamicFrameLayout
    val composeResults: ComposeView
    val llInputHelp: FrameLayout
    val composeInputHelp: ComposeView
    val hsvSourceGroupBar: HorizontalScrollView
    val llSourceGroupTags: LinearLayout
    val fbStartStop: FloatingActionButton

    init {
        val ctx = context

        root = FrameLayout(ctx)

        val main = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 顶栏行：返回 + 搜索框 + 搜索按钮 + 菜单
        val topRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 10), 0, dp(ctx, 2))
        }
        btnBack = AppCompatImageButton(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40)).apply {
                marginStart = dp(ctx, 6)
            }
            setBackgroundResource(R.drawable.bg_more_icon_button_clear)
            contentDescription = ctx.getString(R.string.back)
            setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
            scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
            setImageResource(R.drawable.ic_arrow_back)
        }
        topRow.addView(btnBack)
        searchView = SearchView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 42), 1f).apply {
                marginStart = dp(ctx, 6)
                marginEnd = dp(ctx, 4)
            }
            setBackgroundResource(R.drawable.bg_searchview)
            isFocusable = false
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setPadding(0, 0, 0, 0)
            queryHint = "搜索"
            setIconifiedByDefault(false)
        }
        topRow.addView(searchView)

        btnSearch = android.widget.TextView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(ctx, 42)
            ).apply {
                marginEnd = dp(ctx, 4)
            }
            text = ctx.getString(R.string.search)
            gravity = Gravity.CENTER
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(ctx, 8), 0, dp(ctx, 8), 0)
        }
        topRow.addView(btnSearch)

        btnMenu = AppCompatImageButton(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 38), dp(ctx, 38)).apply {
                marginEnd = dp(ctx, 8)
            }
            setBackgroundResource(R.drawable.bg_more_icon_button_clear)
            contentDescription = ctx.getString(R.string.menu)
            setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
            scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
            setImageResource(R.drawable.ic_more_vert)
        }
        topRow.addView(btnMenu)
        main.addView(topRow)

        refreshProgressBar = RefreshProgressBar(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 2)
            )
        }
        main.addView(refreshProgressBar)

        contentView = DynamicFrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            setBackgroundColor(Color.TRANSPARENT)
        }
        composeResults = ComposeView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        contentView.addView(composeResults)
        main.addView(contentView)

        llInputHelp = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            setBackgroundColor(Color.TRANSPARENT)
            isClickable = true
            isFocusable = true
            visibility = android.view.View.GONE
        }
        composeInputHelp = ComposeView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        llInputHelp.addView(composeInputHelp)
        main.addView(llInputHelp)

        root.addView(main)

        hsvSourceGroupBar = HorizontalScrollView(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 46), Gravity.BOTTOM
            )
            setBackgroundColor(Color.TRANSPARENT)
            clipToPadding = false
            elevation = dp(ctx, 8).toFloat()
            overScrollMode = android.view.View.OVER_SCROLL_NEVER
            setPadding(dp(ctx, 12), 0, dp(ctx, 12), 0)
            isHorizontalScrollBarEnabled = false
            visibility = android.view.View.GONE
        }
        llSourceGroupTags = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        hsvSourceGroupBar.addView(llSourceGroupTags)
        root.addView(hsvSourceGroupBar)

        fbStartStop = FloatingActionButton(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                setMargins(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16))
            }
            contentDescription = ctx.getString(R.string.stop)
            setImageResource(R.drawable.ic_stop_black_24dp)
            visibility = android.view.View.INVISIBLE
            size = FloatingActionButton.SIZE_MINI
        }
        root.addView(fbStartStop)
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
