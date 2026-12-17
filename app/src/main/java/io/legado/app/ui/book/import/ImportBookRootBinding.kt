package io.legado.app.ui.book.import

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.ui.widget.SelectActionBar
import io.legado.app.ui.widget.TitleBar
import io.legado.app.ui.widget.anima.RefreshProgressBar
import io.legado.app.ui.widget.recycler.scroller.FastScrollRecyclerView
import io.legado.app.ui.widget.text.StrokeTextView

/**
 * 导入本地/RSS 书籍页共用的编程式布局（替代 activity_import_book.xml）。
 *
 * 属性名与原 ViewBinding 一致，Activity 代码不用改。
 */
class ImportBookRootBinding(val context: Context) : ViewBinding {

    val root: ConstraintLayout
    val titleBar: TitleBar
    val layTop: LinearLayout
    val tvPath: TextView
    val tvGoBack: StrokeTextView
    val refreshProgressBar: RefreshProgressBar
    val recyclerView: FastScrollRecyclerView
    val tvEmptyMsg: TextView
    val selectActionBar: SelectActionBar

    init {
        val ctx = context
        root = ConstraintLayout(ctx)

        titleBar = TitleBar(ctx).apply {
            id = R.id.title_bar
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT,
                ConstraintLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
            }
        }
        // 内容布局 view_search 是 TitleBar 的 contentLayout（属性只在 XML 里生效，代码里手动 inflate）
        android.view.LayoutInflater.from(ctx).inflate(R.layout.view_search, titleBar)
        root.addView(titleBar)

        layTop = LinearLayout(ctx).apply {
            id = R.id.lay_top
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(ctx, 36)
            setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 8), dp(ctx, 8))
            elevation = dp(ctx, 1).toFloat()
            setBackgroundColor(
                ContextCompat.getColor(ctx, R.color.background)
            )
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT,
                ConstraintLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topToBottom = R.id.title_bar
            }
        }
        tvPath = TextView(ctx).apply {
            id = R.id.tv_path
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            isFocusable = true
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            setTextColor(ContextCompat.getColor(ctx, R.color.secondaryText))
            textSize = 13f
        }
        layTop.addView(tvPath)

        tvGoBack = StrokeTextView(ctx, null).apply {
            id = R.id.tv_go_back
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4)); gravity = Gravity.CENTER }
            gravity = Gravity.CENTER
            setPadding(dp(ctx, 16), 0, dp(ctx, 16), 0)
            text = ctx.getString(R.string.go_back)
            textSize = 14f
        }
        layTop.addView(tvGoBack)
        root.addView(layTop)

        refreshProgressBar = RefreshProgressBar(ctx).apply {
            id = R.id.refresh_progress_bar
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT, dp(ctx, 2)
            ).apply { topToBottom = R.id.lay_top }
        }
        root.addView(refreshProgressBar)

        val frame = FrameLayout(ctx).apply {
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT, 0
            ).apply {
                topToBottom = R.id.refresh_progress_bar
                bottomToTop = R.id.select_action_bar
            }
        }
        recyclerView = FastScrollRecyclerView(ctx).apply {
            id = R.id.recycler_view
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        frame.addView(recyclerView)
        tvEmptyMsg = TextView(ctx).apply {
            id = R.id.tv_empty_msg
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply { setMargins(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16)) }
            gravity = Gravity.CENTER
            text = ctx.getString(R.string.empty)
            visibility = View.GONE
        }
        frame.addView(tvEmptyMsg)
        root.addView(frame)

        selectActionBar = SelectActionBar(ctx).apply {
            id = R.id.select_action_bar
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT,
                ConstraintLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID }
        }
        root.addView(selectActionBar)
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
