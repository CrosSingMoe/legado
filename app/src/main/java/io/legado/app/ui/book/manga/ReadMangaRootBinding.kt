package io.legado.app.ui.book.manga

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.google.android.material.progressindicator.CircularProgressIndicator
import android.widget.TextView
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.ui.book.manga.recyclerview.WebtoonFrame
import io.legado.app.ui.book.manga.recyclerview.WebtoonRecyclerView
import io.legado.app.ui.book.read.MangaMenu
import io.legado.app.ui.widget.ReaderInfoBarView
import io.legado.app.ui.widget.text.AccentTextView

/**
 * 漫画阅读页的编程式布局（替代 activity_manga.xml）。
 */
class ReadMangaRootBinding(val context: Context) : ViewBinding {

    val root: FrameLayout
    val webtoonFrame: WebtoonFrame
    val recyclerView: WebtoonRecyclerView
    val infobar: ReaderInfoBarView
    val mangaMenu: MangaMenu
    val flLoading: FrameLayout
    val llLoading: LinearLayout
    val pbLoading: CircularProgressIndicator
    val tvLoadingMessage: TextView
    val llRetry: LinearLayout
    val tvMsg: TextView
    val tvRetry: AccentTextView

    init {
        val ctx = context
        root = FrameLayout(ctx)

        webtoonFrame = WebtoonFrame(ctx).apply {
            id = R.id.webtoon_frame
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        recyclerView = WebtoonRecyclerView(ctx).apply {
            id = R.id.recycler_view
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        webtoonFrame.addView(recyclerView)
        root.addView(webtoonFrame)

        infobar = ReaderInfoBarView(ctx).apply {
            id = R.id.infobar
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 20), Gravity.BOTTOM
            ).apply { bottomMargin = dp(ctx, 10) }
            setPadding(dp(ctx, 10), 0, dp(ctx, 10), 0)
            visibility = View.GONE
        }
        root.addView(infobar)

        mangaMenu = MangaMenu(ctx).apply {
            id = R.id.manga_menu
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }
        root.addView(mangaMenu)

        flLoading = FrameLayout(ctx).apply {
            id = R.id.fl_loading
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(
                androidx.core.content.ContextCompat.getColor(ctx, R.color.background)
            )
        }
        llLoading = LinearLayout(ctx).apply {
            id = R.id.ll_loading
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER
            )
        }
        pbLoading = CircularProgressIndicator(ctx).apply {
            id = R.id.pb_loading
            isIndeterminate = true
            setIndicatorColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.white))
        }
        llLoading.addView(pbLoading)
        tvLoadingMessage = TextView(ctx).apply {
            id = R.id.tv_loading_message
            text = ctx.getString(R.string.loading)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 10) }
        }
        llLoading.addView(tvLoadingMessage)
        flLoading.addView(llLoading)

        llRetry = LinearLayout(ctx).apply {
            id = R.id.ll_retry
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        tvMsg = TextView(ctx).apply {
            id = R.id.tv_msg
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
        }
        llRetry.addView(tvMsg)
        tvRetry = AccentTextView(ctx, null).apply {
            id = R.id.tv_retry
            text = "重新加载"
            textSize = 18f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16)) }
        }
        llRetry.addView(tvRetry)
        flLoading.addView(llRetry)
        root.addView(flLoading)
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
