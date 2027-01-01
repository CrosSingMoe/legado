package io.legado.app.ui.book.info

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.widget.NestedScrollView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.ui.widget.LabelsBar
import io.legado.app.ui.widget.NoChildScrollNestedScrollView
import io.legado.app.ui.widget.TitleBar
import io.legado.app.ui.widget.image.ArcView
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.ui.widget.text.AccentBgTextView

/**
 * 书籍详情页的编程式布局（替代 activity_book_info.xml）。
 *
 * 大页面，按原 XML 的层次做精简复刻；字段名与 ViewBinding 一致。
 */
class BookInfoRootBinding(val context: Context) : ViewBinding {

    val root: ConstraintLayout
    val bgBook: ImageView
    val vwBg: ConstraintLayout
    val titleBar: TitleBar
    val refreshLayout: SwipeRefreshLayout
    val scrollView: NoChildScrollNestedScrollView
    val llInfo: LinearLayout
    val arcView: ArcView
    val llDetailPanel: LinearLayout
    val ivCoverC: CardView
    val ivCover: CoverImageView
    val tvName: TextView
    val tvAuthor: TextView
    val tvLasted: TextView
    val tvReadTime: TextView
    val lbKind: LabelsBar
    val llInfoPage: LinearLayout
    val tvGroup: TextView
    val tvChangeGroup: AccentBgTextView
    val tvOrigin: TextView
    val tvChangeSource: AccentBgTextView
    val llToc: LinearLayout
    val tvToc: TextView
    val tvTocView: AccentBgTextView
    val llDetailContentPanel: LinearLayout
    val llDetailTabs: LinearLayout
    val tvTabIntro: TextView
    val tvTabToc: TextView
    val tvTabInfo: TextView
    val llTocPage: LinearLayout
    val tocScrollView: NestedScrollView
    val llTocPreview: LinearLayout
    val tvTocFull: TextView
    val llIntroPage: LinearLayout
    val tvIntroContainer: FrameLayout
    val tvIntroToggle: TextView
    val llCatalogPanel: LinearLayout
    val tvCatalogTitle: TextView
    val tvCatalogPage: TextView
    val etCatalogSearch: EditText
    val rvCatalog: androidx.recyclerview.widget.RecyclerView
    val flAction: LinearLayout
    val tvShelf: TextView
    val tvRead: AccentBgTextView

    init {
        val ctx = context
        root = ConstraintLayout(ctx)

        bgBook = ImageView(ctx).apply {
            id = R.id.bg_book
            contentDescription = ctx.getString(R.string.bg_image)
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = ConstraintLayout.LayoutParams(0, 0).apply {
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
            }
        }
        root.addView(bgBook)

        vwBg = ConstraintLayout(ctx).apply {
            id = R.id.vw_bg
            setBackgroundColor(0x50000000)
            clipChildren = false
            clipToPadding = false
            layoutParams = ConstraintLayout.LayoutParams(0, 0).apply {
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
            }
        }
        root.addView(vwBg)

        titleBar = TitleBar(ctx).apply {
            id = R.id.title_bar
            title = ctx.getString(R.string.book_info)
            // 顶栏贴顶、占满宽度；以前没有约束，等于和内容一起挤在 0,0，
            // 视觉上就是"顶栏没了、书名和封面顶到状态栏"。
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_CONSTRAINT,
                ConstraintLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
            }
        }
        vwBg.addView(titleBar)

        refreshLayout = SwipeRefreshLayout(ctx).apply {
            id = R.id.refresh_layout
            // 内容从顶栏下方开始，铺到底部
            layoutParams = ConstraintLayout.LayoutParams(0, 0).apply {
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                topToBottom = R.id.title_bar
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
            }
        }
        vwBg.addView(refreshLayout)

        scrollView = NoChildScrollNestedScrollView(ctx).apply {
            id = R.id.scroll_view
            isFillViewport = true
            isFocusable = true
            fitsSystemWindows = false
            isVerticalScrollBarEnabled = true
        }
        refreshLayout.addView(scrollView)

        llInfo = LinearLayout(ctx).apply {
            id = R.id.ll_info
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.transparent))
            setPadding(0, 0, 0, 0)
        }
        scrollView.addView(llInfo)

        arcView = ArcView(ctx).apply {
            id = R.id.arc_view
            visibility = View.GONE
            setBackgroundColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.background))
        }
        llInfo.addView(arcView)

        // -------- 封面 + 书名信息 --------
        llDetailPanel = LinearLayout(ctx).apply {
            id = R.id.ll_detail_panel
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            setPadding(dp(ctx, 14), dp(ctx, 14), dp(ctx, 14), dp(ctx, 14))
            setBackgroundResource(R.drawable.bg_book_info_intro_panel)
        }
        ivCoverC = CardView(ctx).apply {
            id = R.id.iv_cover_c
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 108), dp(ctx, 144)).apply {
                marginEnd = dp(ctx, 16)
            }
            radius = ctx.resources.getDimension(R.dimen.ui_panel_radius).toFloat()
            cardElevation = 0f
        }
        ivCover = CoverImageView(ctx).apply {
            id = R.id.iv_cover
            contentDescription = ctx.getString(R.string.img_cover)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(R.drawable.image_cover_default)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        ivCoverC.addView(ivCover)
        llDetailPanel.addView(ivCoverC)

        val titleCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            minimumHeight = dp(ctx, 144)
        }
        tvName = TextView(ctx).apply {
            id = R.id.tv_name
            text = ctx.getString(R.string.book_name)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 21f
            includeFontPadding = false
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        titleCol.addView(tvName)
        tvAuthor = TextView(ctx).apply {
            id = R.id.tv_author
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 10) }
            text = ctx.getString(R.string.author)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 14f
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        titleCol.addView(tvAuthor)

        val lastRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        lastRow.addView(ImageView(ctx).apply {
            id = R.id.ic_book_last
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 15), dp(ctx, 15))
            contentDescription = ctx.getString(R.string.read_dur_progress)
            setImageResource(R.drawable.ic_book_last)
            setColorFilter(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
        })
        tvLasted = TextView(ctx).apply {
            id = R.id.tv_lasted
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(ctx, 7)
            }
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 12.5f
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        lastRow.addView(tvLasted)
        titleCol.addView(lastRow)

        val readTimeRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tvReadTime = TextView(ctx).apply {
            id = R.id.tv_read_time
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(ctx, 7)
            }
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 12.5f
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        readTimeRow.addView(tvReadTime)
        titleCol.addView(readTimeRow)

        lbKind = LabelsBar(ctx).apply { id = R.id.lb_kind }
        titleCol.addView(lbKind)
        llDetailPanel.addView(titleCol)
        llInfo.addView(llDetailPanel)

        // -------- 信息页（分组/来源/目录）--------
        llInfoPage = LinearLayout(ctx).apply {
            id = R.id.ll_info_page
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 14) }
            setBackgroundResource(R.drawable.bg_book_info_intro_panel)
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
        }
        val groupRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, 8) }
        }
        groupRow.addView(iconView(ctx, R.drawable.ic_groups, R.string.read_dur_progress))
        tvGroup = TextView(ctx).apply {
            id = R.id.tv_group
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(ctx, 10)
            }
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 13.5f
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        groupRow.addView(tvGroup)
        tvChangeGroup = accentBtn(ctx, R.id.tv_change_group, R.string.change_group)
        groupRow.addView(tvChangeGroup)
        llInfoPage.addView(groupRow)

        val sourceRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        sourceRow.addView(iconView(ctx, R.drawable.ic_exchange, R.string.change_origin))
        tvOrigin = TextView(ctx).apply {
            id = R.id.tv_origin
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(ctx, 10)
            }
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 13.5f
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        sourceRow.addView(tvOrigin)
        tvChangeSource = accentBtn(ctx, R.id.tv_change_source, R.string.change_book_source_action)
        sourceRow.addView(tvChangeSource)
        llInfoPage.addView(sourceRow)

        dividerToc(ctx)?.let { llInfoPage.addView(it) }

        llToc = LinearLayout(ctx).apply {
            id = R.id.ll_toc
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
        }
        llToc.addView(iconView(ctx, R.drawable.ic_folder_open, R.string.read_dur_progress))
        tvToc = TextView(ctx).apply {
            id = R.id.tv_toc
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(ctx, 10)
            }
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 13.5f
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        llToc.addView(tvToc)
        tvTocView = accentBtn(ctx, R.id.tv_toc_view, R.string.view_toc)
        llToc.addView(tvTocView)
        llInfoPage.addView(llToc)
        llInfo.addView(llInfoPage)

        // -------- 详情内容面板（简介/目录 tab）--------
        llDetailContentPanel = LinearLayout(ctx).apply {
            id = R.id.ll_detail_content_panel
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(ctx, 14) }
            minimumHeight = dp(ctx, 260)
            setBackgroundResource(R.drawable.bg_book_info_intro_panel)
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
        }
        llDetailTabs = LinearLayout(ctx).apply {
            id = R.id.ll_detail_tabs
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            gravity = Gravity.CENTER
            setPadding(dp(ctx, 3), dp(ctx, 3), dp(ctx, 3), dp(ctx, 3))
        }
        tvTabIntro = TextView(ctx).apply {
            id = R.id.tv_tab_intro
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            text = ctx.getString(R.string.book_info_tab_intro)
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 14f
            setBackgroundResource(R.drawable.bg_bookshelf_tag_item)
        }
        tvTabToc = TextView(ctx).apply {
            id = R.id.tv_tab_toc
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            text = ctx.getString(R.string.chapter_list)
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 14f
            setBackgroundResource(R.drawable.bg_bookshelf_tag_item)
        }
        tvTabInfo = TextView(ctx).apply {
            id = R.id.tv_tab_info
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            text = ctx.getString(R.string.book_info_tab_info)
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 14f
            setBackgroundResource(R.drawable.bg_bookshelf_tag_item)
            visibility = View.GONE
        }
        llDetailTabs.addView(tvTabIntro)
        llDetailTabs.addView(tvTabToc)
        llDetailTabs.addView(tvTabInfo)
        llDetailContentPanel.addView(llDetailTabs)

        llTocPage = LinearLayout(ctx).apply {
            id = R.id.ll_toc_page
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(ctx, 12) }
            setBackgroundColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.transparent))
            visibility = View.GONE
        }
        tocScrollView = NestedScrollView(ctx).apply {
            id = R.id.toc_scroll_view
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            isFillViewport = false
            isVerticalScrollBarEnabled = true
        }
        llTocPreview = LinearLayout(ctx).apply {
            id = R.id.ll_toc_preview
            orientation = LinearLayout.VERTICAL
        }
        tocScrollView.addView(llTocPreview)
        llTocPage.addView(tocScrollView)
        tvTocFull = TextView(ctx).apply {
            id = R.id.tv_toc_full
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 38)
            ).apply { topMargin = dp(ctx, 8) }
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.accent))
            textSize = 13.5f
            setText(ctx.getString(R.string.view_toc))
        }
        llTocPage.addView(tvTocFull)
        llDetailContentPanel.addView(llTocPage)

        llIntroPage = LinearLayout(ctx).apply {
            id = R.id.ll_intro_page
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(ctx, 12) }
        }
        tvIntroContainer = FrameLayout(ctx).apply {
            id = R.id.tv_intro_container
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        llIntroPage.addView(tvIntroContainer)
        tvIntroToggle = TextView(ctx).apply {
            id = R.id.tv_intro_toggle
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(ctx, 34)
            ).apply { topMargin = dp(ctx, 6); gravity = Gravity.END }
            gravity = Gravity.CENTER
            includeFontPadding = false
            setPadding(dp(ctx, 14), 0, dp(ctx, 14), 0)
            setBackgroundResource(R.drawable.bg_book_info_subtle_button)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.accent))
            textSize = 13f
            setText(ctx.getString(R.string.expand))
            visibility = View.GONE
        }
        llIntroPage.addView(tvIntroToggle)
        llDetailContentPanel.addView(llIntroPage)
        llInfo.addView(llDetailContentPanel)

        // -------- 目录面板 --------
        llCatalogPanel = LinearLayout(ctx).apply {
            id = R.id.ll_catalog_panel
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 14) }
            setBackgroundResource(R.drawable.bg_book_info_intro_panel)
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
        }
        val catalogHeader = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 38)
            )
        }
        tvCatalogTitle = TextView(ctx).apply {
            id = R.id.tv_catalog_title
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            gravity = Gravity.CENTER_VERTICAL
            includeFontPadding = false
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 15f
            setText(ctx.getString(R.string.book_info_tab_toc))
        }
        tvCatalogPage = TextView(ctx).apply {
            id = R.id.tv_catalog_page
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 12.5f
            setText(ctx.getString(R.string.catalog_page_indicator_empty))
        }
        catalogHeader.addView(tvCatalogTitle)
        catalogHeader.addView(tvCatalogPage)
        llCatalogPanel.addView(catalogHeader)
        etCatalogSearch = EditText(ctx).apply {
            id = R.id.et_catalog_search
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 38)
            ).apply { topMargin = dp(ctx, 8) }
            setBackgroundResource(R.drawable.bg_textfield_search)
            hint = ctx.getString(R.string.search)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            includeFontPadding = false
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            setHintTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
            textSize = 13.5f
            maxLines = 1
            setPadding(dp(ctx, 14), 0, dp(ctx, 14), 0)
        }
        llCatalogPanel.addView(etCatalogSearch)
        rvCatalog = androidx.recyclerview.widget.RecyclerView(ctx).apply {
            id = R.id.rv_catalog
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(ctx, 8) }
        }
        llCatalogPanel.addView(rvCatalog)
        llInfo.addView(llCatalogPanel)

        // -------- 底部操作条 --------
        flAction = LinearLayout(ctx).apply {
            id = R.id.fl_action
            orientation = LinearLayout.HORIZONTAL
            clipChildren = false
            clipToPadding = false
            setPadding(0, dp(ctx, 10), 0, dp(ctx, 12))
            // 底部操作条也要有约束，否则会叠到顶部去
            layoutParams = ConstraintLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
            }
        }
        tvShelf = TextView(ctx).apply {
            id = R.id.tv_shelf
            layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 48), 1f).apply { marginEnd = dp(ctx, 6) }
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setBackgroundResource(R.drawable.bg_book_info_action_secondary)
            isClickable = true
            isFocusable = true
        }
        tvRead = AccentBgTextView(ctx).apply {
            id = R.id.tv_read
            layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 48), 1f).apply { marginStart = dp(ctx, 6) }
            gravity = Gravity.CENTER
            includeFontPadding = false
            setText(ctx.getString(R.string.reading))
            textSize = 15f
            setRadius(14)
        }
        flAction.addView(tvShelf)
        flAction.addView(tvRead)
        root.addView(flAction)
    }

    private fun iconView(ctx: Context, src: Int, descRes: Int) = ImageView(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(dp(ctx, 17), dp(ctx, 17))
        contentDescription = ctx.getString(descRes)
        setImageResource(src)
        setColorFilter(androidx.core.content.ContextCompat.getColor(ctx, R.color.tv_text_summary))
    }

    private fun dividerToc(ctx: Context): View? = View(ctx).apply {
        id = R.id.divider_toc
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 1
        )
        setBackgroundColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.bg_divider_line))
        visibility = View.GONE
    }

    private fun accentBtn(ctx: Context, id: Int, textRes: Int) = AccentBgTextView(ctx).apply {
        this.id = id
        text = ctx.getString(textRes)
        textSize = 12f
        setRadius(5)
        setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4))
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
