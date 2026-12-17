package io.legado.app.ui.video

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.help.gsyVideo.VideoPlayer
import io.legado.app.ui.widget.TitleBar
import io.legado.app.ui.widget.image.ImageButton
import io.legado.app.ui.widget.text.AccentBgTextView

/**
 * 视频播放页的编程式布局（替代 activity_video_player.xml）。
 */
class VideoPlayerRootBinding(val context: Context) : ViewBinding {

    val root: LinearLayout
    val titleBar: TitleBar
    val playerView: VideoPlayer
    val bottomPanel: LinearLayout
    val detailTabs: LinearLayout
    val tabIntro: TextView
    val tabToc: TextView
    val tabInfo: TextView
    val panelIntro: LinearLayout
    val data: LinearLayout
    val tvName: TextView
    val tvAuthor: TextView
    val scrollViewR: NestedScrollView
    val tvIntroContainer: FrameLayout
    val chaptersContainer: LinearLayout
    val volumes: RecyclerView
    val chapters: RecyclerView
    val ivChapter: ImageButton
    val panelInfo: LinearLayout
    val tvVideoSource: TextView
    val btnChangeSource: AccentBgTextView
    val tvVideoOrigin: TextView
    val btnEditSource: AccentBgTextView
    val llLoginSource: LinearLayout
    val btnLoginSource: AccentBgTextView

    init {
        val ctx = context
        root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        titleBar = TitleBar(ctx).apply { id = R.id.title_bar }
        root.addView(titleBar)

        playerView = VideoPlayer(ctx).apply {
            id = R.id.playerView
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        root.addView(playerView)

        bottomPanel = LinearLayout(ctx).apply {
            id = R.id.bottom_panel
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            setBackgroundResource(R.drawable.bg_book_info_intro_panel)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { setMargins(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 14)) }
        }

        detailTabs = LinearLayout(ctx).apply {
            id = R.id.detail_tabs
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(ctx, 3), dp(ctx, 3), dp(ctx, 3), dp(ctx, 3))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 38)
            )
        }
        tabIntro = tab(ctx, R.id.tab_intro, R.string.book_info_tab_intro)
        tabToc = tab(ctx, R.id.tab_toc, R.string.chapter_list).apply {
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
        }
        tabInfo = tab(ctx, R.id.tab_info, R.string.book_info_tab_info).apply {
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
        }
        detailTabs.addView(tabIntro)
        detailTabs.addView(tabToc)
        detailTabs.addView(tabInfo)
        bottomPanel.addView(detailTabs)

        // ---- 简介 ----
        panelIntro = LinearLayout(ctx).apply {
            id = R.id.panel_intro
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(ctx, 10) }
        }
        data = LinearLayout(ctx).apply {
            id = R.id.data
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        tvName = TextView(ctx).apply {
            id = R.id.tv_name
            text = ctx.getString(R.string.book_name)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 18f
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        data.addView(tvName)
        tvAuthor = TextView(ctx).apply {
            id = R.id.tv_author
            text = ctx.getString(R.string.author)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 13f
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 6) }
        }
        data.addView(tvAuthor)
        scrollViewR = NestedScrollView(ctx).apply {
            id = R.id.scroll_view_r
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(ctx, 8) }
        }
        tvIntroContainer = FrameLayout(ctx).apply {
            id = R.id.tv_intro_container
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }
        scrollViewR.addView(tvIntroContainer)
        data.addView(scrollViewR)
        panelIntro.addView(data)
        bottomPanel.addView(panelIntro)

        // ---- 目录 ----
        chaptersContainer = LinearLayout(ctx).apply {
            id = R.id.chapters_container
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(ctx, 12) }
        }
        volumes = RecyclerView(ctx).apply {
            id = R.id.volumes
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 40)
            )
            layoutManager = LinearLayoutManager(ctx, LinearLayoutManager.HORIZONTAL, false)
        }
        chaptersContainer.addView(volumes)
        val chaptersWrap = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        chapters = RecyclerView(ctx).apply {
            id = R.id.chapters
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            layoutManager = LinearLayoutManager(ctx)
        }
        chaptersWrap.addView(chapters)
        ivChapter = ImageButton(ctx).apply {
            id = R.id.iv_chapter
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 42)
            )
            setBackgroundResource(R.drawable.bg_more_icon_button_clear)
            contentDescription = ctx.getString(R.string.chapter_list)
            setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 8), dp(ctx, 8))
            setImageResource(R.drawable.ic_chapter_list)
            setColorFilter(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
        }
        chaptersWrap.addView(ivChapter)
        chaptersContainer.addView(chaptersWrap)
        bottomPanel.addView(chaptersContainer)

        // ---- 信息 ----
        panelInfo = LinearLayout(ctx).apply {
            id = R.id.panel_info
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(ctx, 12) }
        }
        val row1 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row1.addView(iconView(ctx, R.drawable.ic_exchange, R.string.change_origin))
        tvVideoSource = TextView(ctx).apply {
            id = R.id.tv_video_source
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(ctx, 10)
            }
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 13.5f
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        row1.addView(tvVideoSource)
        btnChangeSource = accentBtn(ctx, R.id.btn_change_source, R.string.change_book_source_action)
        row1.addView(btnChangeSource)
        panelInfo.addView(row1)
        panelInfo.addView(divider(ctx))
        val row2 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row2.addView(iconView(ctx, R.drawable.ic_edit, R.string.edit_source))
        tvVideoOrigin = TextView(ctx).apply {
            id = R.id.tv_video_origin
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(ctx, 10)
            }
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 13.5f
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        row2.addView(tvVideoOrigin)
        btnEditSource = accentBtn(ctx, R.id.btn_edit_source, R.string.edit_source)
        row2.addView(btnEditSource)
        panelInfo.addView(row2)
        panelInfo.addView(divider(ctx))
        llLoginSource = LinearLayout(ctx).apply {
            id = R.id.ll_login_source
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        llLoginSource.addView(iconView(ctx, R.drawable.ic_web_outline, R.string.login))
        llLoginSource.addView(TextView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(ctx, 10)
            }
            text = ctx.getString(R.string.login)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 13.5f
            maxLines = 1
        })
        btnLoginSource = accentBtn(ctx, R.id.btn_login_source, R.string.login)
        llLoginSource.addView(btnLoginSource)
        panelInfo.addView(llLoginSource)
        bottomPanel.addView(panelInfo)

        root.addView(bottomPanel)
    }

    private fun tab(ctx: Context, id: Int, textRes: Int) = TextView(ctx).apply {
        this.id = id
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        gravity = Gravity.CENTER
        includeFontPadding = false
        text = ctx.getString(textRes)
        setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
        textSize = 14f
        setBackgroundResource(R.drawable.bg_bookshelf_tag_item)
    }

    private fun iconView(ctx: Context, src: Int, descRes: Int) = ImageView(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(dp(ctx, 17), dp(ctx, 17))
        contentDescription = ctx.getString(descRes)
        setImageResource(src)
        setColorFilter(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
    }

    private fun accentBtn(ctx: Context, id: Int, textRes: Int) = AccentBgTextView(ctx).apply {
        this.id = id
        text = ctx.getString(textRes)
        textSize = 12f
        setRadius(5)
        setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(ctx, 10) }
    }

    private fun divider(ctx: Context) = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 1
        ).apply { setMargins(0, dp(ctx, 11), 0, dp(ctx, 11)) }
        setBackgroundColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.bg_divider_line))
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
