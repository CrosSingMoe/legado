package io.legado.app.ui.book.read

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.ui.book.read.epub.EpubReadView
import io.legado.app.ui.book.read.page.ReadView

/**
 * 阅读页的编程式布局（替代 activity_book_read.xml）。
 */
class ReadBookRootBinding(val context: Context) : ViewBinding {

    val root: FrameLayout
    val readView: ReadView
    val epubReadView: EpubReadView
    val textMenuPosition: View
    val cursorLeft: ImageView
    val cursorRight: ImageView
    val readMenu: ReadMenu
    val searchMenu: SearchMenu
    val readAiPanel: ReadAiFloatingPanel
    val readAiSummaryPanel: ReadAiSummaryPanel
    val navigationBar: View
    val readAloudPlayerPanel: ReadAloudPlayerPanel

    init {
        val ctx = context
        root = FrameLayout(ctx)

        readView = ReadView(ctx).apply {
            id = R.id.read_view
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(readView)

        epubReadView = EpubReadView(ctx).apply {
            id = R.id.epub_read_view
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }
        root.addView(epubReadView)

        textMenuPosition = View(ctx).apply {
            id = R.id.text_menu_position
            layoutParams = FrameLayout.LayoutParams(0, 0)
            visibility = View.INVISIBLE
        }
        root.addView(textMenuPosition)

        cursorLeft = ImageView(ctx).apply {
            id = R.id.cursor_left
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            contentDescription = ctx.getString(R.string.select_start)
            setImageResource(R.drawable.ic_cursor_left)
            visibility = View.INVISIBLE
        }
        root.addView(cursorLeft)

        cursorRight = ImageView(ctx).apply {
            id = R.id.cursor_right
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            contentDescription = ctx.getString(R.string.select_end)
            setImageResource(R.drawable.ic_cursor_right)
            visibility = View.INVISIBLE
        }
        root.addView(cursorRight)

        readMenu = ReadMenu(ctx).apply {
            id = R.id.read_menu
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }
        root.addView(readMenu)

        searchMenu = SearchMenu(ctx).apply {
            id = R.id.search_menu
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }
        root.addView(searchMenu)

        readAiPanel = ReadAiFloatingPanel(ctx).apply {
            id = R.id.read_ai_panel
            layoutParams = FrameLayout.LayoutParams(
                dp(ctx, 320), ViewGroup.LayoutParams.WRAP_CONTENT
            )
            visibility = View.GONE
        }
        root.addView(readAiPanel)

        readAiSummaryPanel = ReadAiSummaryPanel(ctx).apply {
            id = R.id.read_ai_summary_panel
            layoutParams = FrameLayout.LayoutParams(
                dp(ctx, 340), ViewGroup.LayoutParams.WRAP_CONTENT
            )
            visibility = View.GONE
        }
        root.addView(readAiSummaryPanel)

        navigationBar = View(ctx).apply {
            id = R.id.navigation_bar
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, Gravity.BOTTOM
            )
            setBackgroundColor(
                androidx.core.content.ContextCompat.getColor(ctx, R.color.background_menu)
            )
        }
        root.addView(navigationBar)

        readAloudPlayerPanel = ReadAloudPlayerPanel(ctx).apply {
            id = R.id.read_aloud_player_panel
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            visibility = View.GONE
        }
        root.addView(readAloudPlayerPanel)
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
