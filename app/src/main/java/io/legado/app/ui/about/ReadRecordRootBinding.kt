package io.legado.app.ui.about

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.platform.ComposeView
import androidx.core.widget.NestedScrollView
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import io.legado.app.ui.widget.TitleBar

/**
 * 阅读记录页的编程式布局（替代 activity_read_record.xml）。
 *
 * 子面板内容走 ComposeView（panelOverview / llRecentBooks / llDailyRecords / llReadRank /
 * rvRecentCovers / goalCardContent）。
 */
class ReadRecordRootBinding(val context: Context) : ViewBinding {

    val root: LinearLayout
    val titleBar: TitleBar
    val topBar: ComposeView
    var topBarState by mutableStateOf(ReadRecordTopBarState())
    var topBarTick by mutableIntStateOf(0)
    var onTopBarYearClick: (() -> Unit)? = null
    var onTopBarMoreClick: (() -> Unit)? = null
    var onTopBarMonthClick: ((Int) -> Unit)? = null
    var onTopBarDayClick: ((Int) -> Unit)? = null
    val scrollView: NestedScrollView
    val llReadRecordContent: LinearLayout
    val llRecordHeader: LinearLayout
    val llRecordHeaderTexts: LinearLayout
    val tvRecordDate: TextView
    val tvRecordDateHint: TextView
    val ivComponentMenu: ImageView
    val llReadRecordComponents: LinearLayout
    val panelOverview: ComposeView
    val panelHeatmap: LinearLayout
    val tvHeatmapTitle: TextView
    val tvHeatmapSubtitle: TextView
    val tvHeatmapMonthStart: TextView
    val tvHeatmapMonthCenter: TextView
    val tvHeatmapMonthEnd: TextView
    val heatmapView: ReadHeatmapView
    val tvHeatmapEmpty: TextView
    val panelRecentBooks: LinearLayout
    val llRecentBooks: ComposeView
    val tvRecentBooksEmpty: TextView
    val panelDailyRecords: LinearLayout
    val llDailyRecords: ComposeView
    val tvDailyRecordsEmpty: TextView
    val panelRecentCovers: LinearLayout
    val rvRecentCovers: ComposeView
    val tvRecentCoversEmpty: TextView
    val panelReadRank: LinearLayout
    val ivRankMore: ImageView
    val llReadRank: ComposeView
    val tvReadRankEmpty: TextView
    val panelGoalCard: LinearLayout
    val ivGoalEdit: ImageView
    val goalCardContent: ComposeView

    init {
        val ctx = context
        root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        titleBar = TitleBar(ctx).apply {
            id = R.id.title_bar
            title = ctx.getString(R.string.read_record)
        }
        root.addView(titleBar)

        topBar = ComposeView(ctx).apply {
            id = R.id.top_bar
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val s = topBarState
                    val t = topBarTick
                    ReadRecordTopBar(
                        state = s,
                        tick = t,
                        onYearClick = { onTopBarYearClick?.invoke() },
                        onMoreClick = { onTopBarMoreClick?.invoke() },
                        onMonthClick = { onTopBarMonthClick?.invoke(it) },
                        onDayClick = { onTopBarDayClick?.invoke(it) }
                    )
                }
            }
        }
        root.addView(topBar)

        scrollView = NestedScrollView(ctx).apply {
            id = R.id.scroll_view
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            clipToPadding = false
            isFillViewport = true
        }

        llReadRecordContent = LinearLayout(ctx).apply {
            id = R.id.ll_read_record_content
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 24))
        }

        // 顶部日期行
        llRecordHeader = LinearLayout(ctx).apply {
            id = R.id.ll_record_header
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
        }
        llRecordHeaderTexts = LinearLayout(ctx).apply {
            id = R.id.ll_record_header_texts
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        tvRecordDate = TextView(ctx).apply {
            id = R.id.tv_record_date
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            isClickable = true
            isFocusable = true
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 28f
        }
        llRecordHeaderTexts.addView(tvRecordDate)
        tvRecordDateHint = TextView(ctx).apply {
            id = R.id.tv_record_date_hint
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 6) }
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.secondaryText))
            textSize = 13f
        }
        llRecordHeaderTexts.addView(tvRecordDateHint)
        llRecordHeader.addView(llRecordHeaderTexts)

        ivComponentMenu = ImageView(ctx).apply {
            id = R.id.iv_component_menu
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 40), dp(ctx, 40))
            contentDescription = ctx.getString(R.string.read_record_customize_components)
            setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 8), dp(ctx, 8))
            setImageResource(R.drawable.ic_more_vert)
            setColorFilter(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
        }
        llRecordHeader.addView(ivComponentMenu)
        llReadRecordContent.addView(llRecordHeader)

        // 组件容器
        llReadRecordComponents = LinearLayout(ctx).apply {
            id = R.id.ll_read_record_components
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 18) }
        }

        panelOverview = ComposeView(ctx).apply {
            id = R.id.panel_overview
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        llReadRecordComponents.addView(panelOverview)

        // ---- 热力图 ----
        panelHeatmap = LinearLayout(ctx).apply {
            id = R.id.panel_heatmap
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 18))
        }
        tvHeatmapTitle = TextView(ctx).apply {
            id = R.id.tv_heatmap_title
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            text = ctx.getString(R.string.read_record_heatmap)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        panelHeatmap.addView(tvHeatmapTitle)
        tvHeatmapSubtitle = TextView(ctx).apply {
            id = R.id.tv_heatmap_subtitle
            text = ctx.getString(R.string.read_record_heatmap_range)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.secondaryText))
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 4) }
        }
        panelHeatmap.addView(tvHeatmapSubtitle)
        val monthRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 14) }
        }
        tvHeatmapMonthStart = TextView(ctx).apply {
            id = R.id.tv_heatmap_month_start
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.secondaryText))
            textSize = 11f
        }
        monthRow.addView(tvHeatmapMonthStart)
        tvHeatmapMonthCenter = TextView(ctx).apply {
            id = R.id.tv_heatmap_month_center
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            gravity = Gravity.CENTER
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.secondaryText))
            textSize = 11f
        }
        monthRow.addView(tvHeatmapMonthCenter)
        tvHeatmapMonthEnd = TextView(ctx).apply {
            id = R.id.tv_heatmap_month_end
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            gravity = Gravity.END
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.secondaryText))
            textSize = 11f
        }
        monthRow.addView(tvHeatmapMonthEnd)
        panelHeatmap.addView(monthRow)
        heatmapView = ReadHeatmapView(ctx).apply {
            id = R.id.heatmap_view
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 120)
            ).apply { topMargin = dp(ctx, 12) }
        }
        panelHeatmap.addView(heatmapView)
        tvHeatmapEmpty = TextView(ctx).apply {
            id = R.id.tv_heatmap_empty
            text = ctx.getString(R.string.read_record_stats_waiting)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.secondaryText))
            textSize = 12f
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 12) }
        }
        panelHeatmap.addView(tvHeatmapEmpty)
        llReadRecordComponents.addView(panelHeatmap)

        // ---- 最近在读 ----
        panelRecentBooks = LinearLayout(ctx).apply {
            id = R.id.panel_recent_books
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 18))
        }
        panelRecentBooks.addView(sectionTitle(ctx, R.string.read_record_recent_books))
        llRecentBooks = ComposeView(ctx).apply {
            id = R.id.ll_recent_books
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 10) }
        }
        panelRecentBooks.addView(llRecentBooks)
        tvRecentBooksEmpty = emptyText(ctx, R.id.tv_recent_books_empty, R.string.read_record_empty_recent_books)
        panelRecentBooks.addView(tvRecentBooksEmpty)
        llReadRecordComponents.addView(panelRecentBooks)

        // ---- 最近阅读 ----
        panelDailyRecords = LinearLayout(ctx).apply {
            id = R.id.panel_daily_records
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 18))
        }
        panelDailyRecords.addView(sectionTitle(ctx, R.string.read_record_recent_days))
        llDailyRecords = ComposeView(ctx).apply {
            id = R.id.ll_daily_records
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 10) }
        }
        panelDailyRecords.addView(llDailyRecords)
        tvDailyRecordsEmpty = emptyText(ctx, R.id.tv_daily_records_empty, R.string.read_record_empty_daily)
        panelDailyRecords.addView(tvDailyRecordsEmpty)
        llReadRecordComponents.addView(panelDailyRecords)

        // ---- 最近封面 ----
        panelRecentCovers = LinearLayout(ctx).apply {
            id = R.id.panel_recent_covers
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 18))
        }
        panelRecentCovers.addView(sectionTitle(ctx, R.string.read_record_recent_covers))
        rvRecentCovers = ComposeView(ctx).apply {
            id = R.id.rv_recent_covers
            clipToPadding = false
            setPadding(0, 0, dp(ctx, 4), 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 12) }
        }
        panelRecentCovers.addView(rvRecentCovers)
        tvRecentCoversEmpty = emptyText(ctx, R.id.tv_recent_covers_empty, R.string.read_record_empty_recent_books)
        panelRecentCovers.addView(tvRecentCoversEmpty)
        llReadRecordComponents.addView(panelRecentCovers)

        // ---- 阅读排行 ----
        panelReadRank = LinearLayout(ctx).apply {
            id = R.id.panel_read_rank
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 18))
        }
        val rankHeader = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        rankHeader.addView(TextView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            text = ctx.getString(R.string.read_record_read_rank)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        ivRankMore = ImageView(ctx).apply {
            id = R.id.iv_rank_more
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 28), dp(ctx, 28))
            contentDescription = ctx.getString(R.string.read_record_view_all_rank)
            setPadding(dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4))
            setImageResource(R.drawable.ic_arrow_right)
            setColorFilter(androidx.core.content.ContextCompat.getColor(ctx, R.color.secondaryText))
        }
        rankHeader.addView(ivRankMore)
        panelReadRank.addView(rankHeader)
        llReadRank = ComposeView(ctx).apply {
            id = R.id.ll_read_rank
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 10) }
        }
        panelReadRank.addView(llReadRank)
        tvReadRankEmpty = emptyText(ctx, R.id.tv_read_rank_empty, R.string.read_record_rank_empty)
        panelReadRank.addView(tvReadRankEmpty)
        llReadRecordComponents.addView(panelReadRank)

        // ---- 目标卡片 ----
        panelGoalCard = LinearLayout(ctx).apply {
            id = R.id.panel_goal_card
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 18), dp(ctx, 18), dp(ctx, 18), dp(ctx, 18))
        }
        val goalHeader = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        goalHeader.addView(TextView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            text = ctx.getString(R.string.read_record_goal_card)
            setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        ivGoalEdit = ImageView(ctx).apply {
            id = R.id.iv_goal_edit
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 28), dp(ctx, 28))
            contentDescription = ctx.getString(R.string.edit)
            setPadding(dp(ctx, 4), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4))
            setImageResource(R.drawable.ic_edit)
            setColorFilter(androidx.core.content.ContextCompat.getColor(ctx, R.color.secondaryText))
        }
        goalHeader.addView(ivGoalEdit)
        panelGoalCard.addView(goalHeader)
        goalCardContent = ComposeView(ctx).apply {
            id = R.id.goal_card_content
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 14) }
        }
        panelGoalCard.addView(goalCardContent)
        llReadRecordComponents.addView(panelGoalCard)

        llReadRecordContent.addView(llReadRecordComponents)
        scrollView.addView(llReadRecordContent)
        root.addView(scrollView)
    }

    private fun sectionTitle(ctx: Context, textRes: Int) = TextView(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        text = ctx.getString(textRes)
        setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText))
        textSize = 16f
        setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun emptyText(ctx: Context, id: Int, textRes: Int) = TextView(ctx).apply {
        this.id = id
        text = ctx.getString(textRes)
        setTextColor(androidx.core.content.ContextCompat.getColor(ctx, R.color.secondaryText))
        textSize = 12f
        visibility = View.GONE
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(ctx, 12) }
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
