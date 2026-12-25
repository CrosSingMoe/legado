package io.legado.app.ui.book.source.edit

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.google.android.flexbox.FlexboxLayout
import androidx.cardview.widget.CardView
import com.google.android.material.tabs.TabLayout
import io.legado.app.R
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.ui.widget.FieldNavBar
import io.legado.app.ui.widget.TitleBar

/**
 * 书源编辑页的编程式布局（对齐 阅读T 的 book source edit 结构）。
 *
 * 结构：TitleBar → 可折叠摘要卡片（类型 ChipGroup + 开关 Chip 组）→ TabLayout
 * → FieldNavBar（字段快速定位条）→ RecyclerView。
 */
class BookSourceEditRootBinding(val context: Context) : ViewBinding {

    val root: LinearLayout
    val titleBar: TitleBar

    val topCard: CardView
    val llTopHeader: LinearLayout
    val tvTopSummary: TextView
    val ivTopArrow: ImageView
    val llTopExpand: LinearLayout
    val cgType: SingleChoiceChipGroup
    val chipTypeText: ToggleChip
    val chipTypeAudio: ToggleChip
    val chipTypeImage: ToggleChip
    val chipTypeFile: ToggleChip
    val chipTypeVideo: ToggleChip
    val cbIsEnable: ToggleChip
    val cbIsEnableExplore: ToggleChip
    val cbIsEnableCookie: ToggleChip
    val cbIsEnableReview: ToggleChip
    val cbIsEventListener: ToggleChip
    val cbIsCustomButton: ToggleChip

    val tabLayout: TabLayout
    val fieldNav: FieldNavBar
    val recyclerView: RecyclerView

    init {
        val ctx = context
        root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        titleBar = TitleBar(ctx).apply {
            id = R.id.title_bar
            title = ctx.getString(R.string.edit_book_source)
        }
        root.addView(titleBar)

        // ---------- 可折叠摘要卡片 ----------
        topCard = CardView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(ctx, 4), 0, dp(ctx, 4), 0) }
            radius = dp(ctx, 12).toFloat()
            cardElevation = 0f
            setCardBackgroundColor(
                ctx.themeCardColorOrDefault()
            )
        }
        val cardContent = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            // 对齐 T：内容左右 padding = space_m(12dp)，上下 0
            setPadding(dp(ctx, 12), 0, dp(ctx, 12), 0)
        }
        topCard.addView(cardContent)

        llTopHeader = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(ctx, 40)
            isClickable = true
            isFocusable = true
        }
        tvTopSummary = TextView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(
                ctx.primaryTextColor
            )
        }
        llTopHeader.addView(tvTopSummary)
        ivTopArrow = ImageView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24))
            contentDescription = ctx.getString(R.string.expand)
            setImageResource(R.drawable.ic_arrow_down)
            setColorFilter(
                ctx.secondaryTextColor
            )
        }
        llTopHeader.addView(ivTopArrow)
        cardContent.addView(llTopHeader)

        llTopExpand = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        // 类型
        val typeRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            // 对齐 T：类型行上边距 = space_xs(4dp)
            setPadding(0, dp(ctx, 4), 0, 0)
        }
        typeRow.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.book_type)
            setTextColor(
                ctx.primaryTextColor
            )
        })
        cgType = SingleChoiceChipGroup(ctx).apply {
            // 装在 HorizontalScrollView（FrameLayout）里，必须用 FrameLayout.LayoutParams
            layoutParams = android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        chipTypeText = chatChip(ctx, R.id.chip_type_text).apply { text = "Text"; isChecked = true }
        chipTypeAudio = chatChip(ctx, R.id.chip_type_audio).apply { text = "Audio" }
        chipTypeImage = chatChip(ctx, R.id.chip_type_image).apply { text = "Image" }
        chipTypeFile = chatChip(ctx, R.id.chip_type_file).apply { text = "File" }
        chipTypeVideo = chatChip(ctx, R.id.chip_type_video).apply { text = "Video" }
        cgType.addView(chipTypeText)
        cgType.addView(chipTypeAudio)
        cgType.addView(chipTypeImage)
        cgType.addView(chipTypeFile)
        cgType.addView(chipTypeVideo)
        // 5 个类型 chip 在窄屏会溢出，套一层横向滚动
        typeRow.addView(android.widget.HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(ctx, 12) }
            addView(cgType)
        })
        llTopExpand.addView(typeRow)

        // 开关 chips
        val flex = FlexboxLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 8) }
            flexWrap = com.google.android.flexbox.FlexWrap.WRAP
        }
        cbIsEnable = switchChip(ctx, R.id.cb_is_enable, R.string.is_enable, true)
        cbIsEnableExplore = switchChip(ctx, R.id.cb_is_enable_explore, R.string.discovery, true)
        cbIsEnableCookie = switchChip(ctx, R.id.cb_is_enable_cookie, R.string.auto_save_cookie, true)
        cbIsEnableReview = switchChip(ctx, R.id.cb_is_enable_review, R.string.review, false)
        cbIsEventListener = switchChip(ctx, R.id.cb_is_event_listener, R.string.is_event_listener, false)
        cbIsCustomButton = switchChip(ctx, R.id.cb_is_custom_button, R.string.custom_button, false)
        listOf(
            cbIsEnable, cbIsEnableExplore, cbIsEnableCookie, cbIsEnableReview,
            cbIsEventListener, cbIsCustomButton
        ).forEach { flex.addView(it) }
        llTopExpand.addView(flex)
        cardContent.addView(llTopExpand)
        root.addView(topCard)

        // ---------- Tab ----------
        tabLayout = TabLayout(ctx).apply {
            id = R.id.tab_layout
            // 颜色由 Activity 按真实页面底色设置；这里只定高度。
            // 原来写死 40dp，Material Tab 自带上下内边距，字号放大后文字会被上下裁掉。
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            minimumHeight = dp(ctx, 42)
            elevation = dp(ctx, 2).toFloat()
            // 7 个页签在固定模式下会被均分截断，改成可横向滚动
            tabMode = TabLayout.MODE_SCROLLABLE
            tabGravity = TabLayout.GRAVITY_CENTER
            isTabIndicatorFullWidth = false
        }
        root.addView(tabLayout)

        // ---------- 字段快速定位条 ----------
        fieldNav = FieldNavBar(ctx).apply {
            id = R.id.field_nav
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        root.addView(fieldNav)

        recyclerView = RecyclerView(ctx).apply {
            id = R.id.recycler_view
            clipToPadding = false
            // 原 XML 用 app:layoutManager 指定，缺了它 RecyclerView 完全不渲染（下面一片空白）
            layoutManager = androidx.recyclerview.widget.LinearLayoutManager(ctx)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0
            ).apply { weight = 1f }
        }
        root.addView(recyclerView)
    }

    private fun chatChip(ctx: Context, id: Int) = ToggleChip(ctx).apply {
        this.id = id
        // 单选组是 LinearLayout，chip 之间留 8dp
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(ctx, 8) }
    }

    private fun switchChip(ctx: Context, id: Int, textRes: Int, checked: Boolean) = ToggleChip(ctx).apply {
        this.id = id
        text = ctx.getString(textRes)
        isChecked = checked
        // FlexboxLayout 内部会把子 View 的 LayoutParams 强转成 FlexItem，这里必须用它自己的类型
        layoutParams = com.google.android.flexbox.FlexboxLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { rightMargin = dp(ctx, 8); bottomMargin = dp(ctx, 8) }
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
