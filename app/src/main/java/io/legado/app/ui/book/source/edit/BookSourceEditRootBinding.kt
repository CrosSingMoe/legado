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
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.tabs.TabLayout
import io.legado.app.R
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

    val topCard: MaterialCardView
    val llTopHeader: LinearLayout
    val tvTopSummary: TextView
    val ivTopArrow: ImageView
    val llTopExpand: LinearLayout
    val cgType: ChipGroup
    val chipTypeText: Chip
    val chipTypeAudio: Chip
    val chipTypeImage: Chip
    val chipTypeFile: Chip
    val chipTypeVideo: Chip
    val cbIsEnable: Chip
    val cbIsEnableExplore: Chip
    val cbIsEnableCookie: Chip
    val cbIsEnableReview: Chip
    val cbIsEventListener: Chip
    val cbIsCustomButton: Chip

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
        topCard = MaterialCardView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(ctx, 4), 0, dp(ctx, 4), 0) }
            radius = dp(ctx, 12).toFloat()
            cardElevation = 0f
            strokeWidth = 0
            setCardBackgroundColor(
                androidx.core.content.ContextCompat.getColor(ctx, R.color.background_card)
            )
        }
        val cardContent = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 16), 0, dp(ctx, 16), 0)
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
                androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText)
            )
        }
        llTopHeader.addView(tvTopSummary)
        ivTopArrow = ImageView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24))
            contentDescription = ctx.getString(R.string.expand)
            setImageResource(R.drawable.ic_arrow_down)
            setColorFilter(
                androidx.core.content.ContextCompat.getColor(ctx, R.color.secondaryText)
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
        }
        typeRow.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.book_type)
            setTextColor(
                androidx.core.content.ContextCompat.getColor(ctx, R.color.primaryText)
            )
        })
        cgType = ChipGroup(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(ctx, 16) }
            isSingleSelection = true
            isSelectionRequired = true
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
        typeRow.addView(cgType)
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
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 40)
            )
            elevation = dp(ctx, 2).toFloat()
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
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(recyclerView)
    }

    private fun chatChip(ctx: Context, id: Int) = Chip(ctx).apply {
        this.id = id
        isCheckable = true
        isClickable = true
        chipBackgroundColor = android.content.res.ColorStateList.valueOf(
            androidx.core.content.ContextCompat.getColor(ctx, R.color.background_card)
        )
    }

    private fun switchChip(ctx: Context, id: Int, textRes: Int, checked: Boolean) = Chip(ctx).apply {
        this.id = id
        text = ctx.getString(textRes)
        isCheckable = true
        isChecked = checked
        layoutParams = ViewGroup.MarginLayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(ctx, 6) }
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
