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
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT,
                ConstraintLayout.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(bgBook)

        vwBg = ConstraintLayout(ctx).apply {
            id = R.id.vw_bg
            setBackgroundColor(0x50000000)
            clipChildren = false
            clipToPadding = false
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT,
                ConstraintLayout.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(vwBg)

        titleBar = TitleBar(ctx).apply {
            id = R.id.title_bar
            title = ctx.getString(R.string.book_info)
        }
        vwBg.addView(titleBar)

        refreshLayout = SwipeRefreshLayout(ctx).apply {
            id = R.id.refresh_layout
        }
        vwBg.addView(refreshLayout)

        scrollView = NoChildScrollNestedScrollView(ctx).apply {
            id = R.id.scroll_view
            isFillViewport = true
            isFocusable = true
        }
        refreshLayout.addView(scrollView)

        llInfo = LinearLayout(ctx).apply {
            id = R.id.ll_info
            orientation = LinearLayout.VERTICAL
        }
        scrollView.addView(llInfo)

        arcView = ArcView(ctx).apply {
            id = R.id.arc_view
            visibility = View.GONE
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
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        titleCol.addView(tvName)
        tvAuthor = TextView(ctx).apply {
            id = R.id.tv_author
            text = ctx.getString(R.string.author)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 14f
        }
        titleCol.addView(tvAuthor)

        val lastRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        lastRow.addView(ImageView(ctx).apply {
            id = R.id.ic_book_last
            setImageResource(R.drawable.ic_book_last)
        })
        tvLasted = TextView(ctx).apply { id = R.id.tv_lasted }
        lastRow.addView(tvLasted)
        titleCol.addView(lastRow)

        val readTimeRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tvReadTime = TextView(ctx).apply { id = R.id.tv_read_time }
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
        }
        val groupRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tvGroup = TextView(ctx).apply {
            id = R.id.tv_group
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        groupRow.addView(tvGroup)
        tvChangeGroup = AccentBgTextView(ctx).apply { id = R.id.tv_change_group }
        groupRow.addView(tvChangeGroup)
        llInfoPage.addView(groupRow)

        val sourceRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tvOrigin = TextView(ctx).apply {
            id = R.id.tv_origin
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        sourceRow.addView(tvOrigin)
        tvChangeSource = AccentBgTextView(ctx).apply { id = R.id.tv_change_source }
        sourceRow.addView(tvChangeSource)
        llInfoPage.addView(sourceRow)

        dividerToc(ctx)?.let { llInfoPage.addView(it) }

        llToc = LinearLayout(ctx).apply {
            id = R.id.ll_toc
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tvToc = TextView(ctx).apply {
            id = R.id.tv_toc
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        llToc.addView(tvToc)
        tvTocView = AccentBgTextView(ctx).apply { id = R.id.tv_toc_view }
        llToc.addView(tvTocView)
        llInfoPage.addView(llToc)
        llInfo.addView(llInfoPage)

        // -------- 详情内容面板（简介/目录 tab）--------
        llDetailContentPanel = LinearLayout(ctx).apply {
            id = R.id.ll_detail_content_panel
            orientation = LinearLayout.VERTICAL
        }
        llDetailTabs = LinearLayout(ctx).apply {
            id = R.id.ll_detail_tabs
            orientation = LinearLayout.HORIZONTAL
        }
        tvTabIntro = TextView(ctx).apply {
            id = R.id.tv_tab_intro
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            text = ctx.getString(R.string.book_info_tab_intro)
            gravity = Gravity.CENTER
        }
        tvTabToc = TextView(ctx).apply {
            id = R.id.tv_tab_toc
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            text = ctx.getString(R.string.chapter_list)
            gravity = Gravity.CENTER
        }
        tvTabInfo = TextView(ctx).apply {
            id = R.id.tv_tab_info
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            text = ctx.getString(R.string.book_info_tab_info)
            gravity = Gravity.CENTER
        }
        llDetailTabs.addView(tvTabIntro)
        llDetailTabs.addView(tvTabToc)
        llDetailTabs.addView(tvTabInfo)
        llDetailContentPanel.addView(llDetailTabs)

        llTocPage = LinearLayout(ctx).apply {
            id = R.id.ll_toc_page
            orientation = LinearLayout.VERTICAL
        }
        tocScrollView = NestedScrollView(ctx).apply { id = R.id.toc_scroll_view }
        llTocPreview = LinearLayout(ctx).apply {
            id = R.id.ll_toc_preview
            orientation = LinearLayout.VERTICAL
        }
        tocScrollView.addView(llTocPreview)
        llTocPage.addView(tocScrollView)
        tvTocFull = TextView(ctx).apply { id = R.id.tv_toc_full }
        llTocPage.addView(tvTocFull)
        llDetailContentPanel.addView(llTocPage)

        llIntroPage = LinearLayout(ctx).apply {
            id = R.id.ll_intro_page
            orientation = LinearLayout.VERTICAL
        }
        tvIntroContainer = FrameLayout(ctx).apply { id = R.id.tv_intro_container }
        llIntroPage.addView(tvIntroContainer)
        tvIntroToggle = TextView(ctx).apply { id = R.id.tv_intro_toggle }
        llIntroPage.addView(tvIntroToggle)
        llDetailContentPanel.addView(llIntroPage)
        llInfo.addView(llDetailContentPanel)

        // -------- 目录面板 --------
        llCatalogPanel = LinearLayout(ctx).apply {
            id = R.id.ll_catalog_panel
            orientation = LinearLayout.VERTICAL
        }
        val catalogHeader = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        tvCatalogTitle = TextView(ctx).apply { id = R.id.tv_catalog_title }
        tvCatalogPage = TextView(ctx).apply { id = R.id.tv_catalog_page }
        catalogHeader.addView(tvCatalogTitle)
        catalogHeader.addView(tvCatalogPage)
        llCatalogPanel.addView(catalogHeader)
        etCatalogSearch = EditText(ctx).apply { id = R.id.et_catalog_search }
        llCatalogPanel.addView(etCatalogSearch)
        rvCatalog = androidx.recyclerview.widget.RecyclerView(ctx).apply {
            id = R.id.rv_catalog
        }
        llCatalogPanel.addView(rvCatalog)
        llInfo.addView(llCatalogPanel)

        // -------- 底部操作条 --------
        flAction = LinearLayout(ctx).apply {
            id = R.id.fl_action
            orientation = LinearLayout.HORIZONTAL
        }
        tvShelf = TextView(ctx).apply {
            id = R.id.tv_shelf
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            gravity = Gravity.CENTER
        }
        tvRead = AccentBgTextView(ctx).apply {
            id = R.id.tv_read
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            gravity = Gravity.CENTER
        }
        flAction.addView(tvShelf)
        flAction.addView(tvRead)
        root.addView(flAction)
    }

    private fun dividerToc(ctx: Context): View? = View(ctx).apply {
        id = R.id.divider_toc
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 1
        )
        setBackgroundColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.background))
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
