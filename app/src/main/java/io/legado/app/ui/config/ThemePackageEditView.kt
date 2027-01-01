package io.legado.app.ui.config

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import io.legado.app.R
import io.legado.app.databinding.ItemThemePackageOptionBinding
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx

/**
 * 主题编辑弹窗的视图容器（代码构建）。
 *
 * 分组按「控件结构」组织，不再按颜色/图片/界面/字体分 Tab：
 * 全局色彩 → 弹窗 → 菜单 → 壁纸 → 卡片 → 输入框 → 搜索框 → 开关 → 选项卡 → 仿真书架 → 资源绑定
 *
 * 暴露与原 ViewBinding 相同的属性名，方便 ThemeManageActivity 现有表单逻辑复用。
 */
class ThemePackageEditView(context: Context) {

    private val inflater = LayoutInflater.from(context)
    private val ctx: Context = context

    val root: LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    private val scrollContent = ScrollView(context).apply {
        isFillViewport = true
        clipToPadding = false
        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
    }

    private val contentColumn = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(16.dpToPx(), 0, 16.dpToPx(), 16.dpToPx())
    }

    val etName: EditText = EditText(context).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            44.dpToPx()
        )
        setBackgroundResource(R.drawable.bg_preference_item_modern)
        hint = context.getString(R.string.theme_name)
        setPadding(14.dpToPx(), 0, 14.dpToPx(), 0)
        isSingleLine = true
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
    }

    // ---------------- 顶部：日/夜切换 + 实时预览 ----------------
    val modeTabBar: LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        visibility = View.GONE
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            40.dpToPx()
        ).apply { topMargin = 2.dpToPx() }
    }

    val btnLightMode: TextView = modeTab(context, R.string.theme_mode_light)
    val btnDarkMode: TextView = modeTab(context, R.string.theme_mode_dark)

    /** 所有行卡片；必须早于下面 rowXxx 的属性初始化，否则 row() 首次调用时还是 null。 */
    val rows = mutableListOf<ItemThemePackageOptionBinding>()

    /** 每个分组的整块卡片容器（一行一个卡片改成一组一个卡片） */
    val sectionGroups = mutableListOf<LinearLayout>()

    private val previewPanel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(14.dpToPx(), 14.dpToPx(), 14.dpToPx(), 14.dpToPx())
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 6.dpToPx() }
    }

    private val previewTitle = TextView(context).apply {
        text = "书架"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        setTypeface(typeface, Typeface.BOLD)
    }

    private val previewSubtitle = TextView(context).apply {
        text = "12 本 · 上次读到第 3 章"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setPadding(0, 4.dpToPx(), 0, 0)
    }

    private val previewCoverRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, 12.dpToPx(), 0, 0)
    }

    private val previewCovers: List<View> = List(3) {
        View(context).apply {
            layoutParams = LinearLayout.LayoutParams(52.dpToPx(), 74.dpToPx()).apply {
                marginEnd = 8.dpToPx()
            }
        }
    }

    private val previewCardText = TextView(context).apply {
        text = "示例卡片"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        setPadding(12.dpToPx(), 10.dpToPx(), 12.dpToPx(), 10.dpToPx())
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 12.dpToPx() }
    }

    private val previewAction = TextView(context).apply {
        text = "继续阅读"
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setPadding(16.dpToPx(), 8.dpToPx(), 16.dpToPx(), 8.dpToPx())
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 12.dpToPx() }
    }

    // 旧的 Tab 结构保留成隐藏控件，避免调用方引用报错，实际不再显示
    val tabGroup: LinearLayout = LinearLayout(context).apply { visibility = View.GONE }
    val btnColorGroup: TextView = tabButton(context, R.string.theme_group_color)
    val btnImageGroup: TextView = tabButton(context, R.string.theme_group_image)
    val btnInterfaceGroup: TextView = tabButton(context, R.string.theme_group_interface)
    val btnFontGroup: TextView = tabButton(context, R.string.theme_group_font)

    // 旧分组别名（不再加入页面，仅作占位）
    val llColorGroup: LinearLayout = LinearLayout(context).apply { visibility = View.GONE }
    val llImageGroup: LinearLayout = LinearLayout(context).apply { visibility = View.GONE }
    val llInterfaceGroup: LinearLayout = LinearLayout(context).apply { visibility = View.GONE }
    val llFontGroup: LinearLayout = LinearLayout(context).apply { visibility = View.GONE }

    // ---------------- 新分组：按控件结构 ----------------
    val llGlobalColor: LinearLayout = group(context)
    val llDialogGroup: LinearLayout = group(context)
    val llMenuGroup: LinearLayout = group(context)
    val llWallpaperGroup: LinearLayout = group(context)
    val llCardGroup: LinearLayout = group(context)
    val llInputGroup: LinearLayout = group(context)
    val llSearchGroup: LinearLayout = group(context)
    val llSwitchGroup: LinearLayout = group(context)
    val llTabGroup: LinearLayout = group(context)
    val llShelfGroup: LinearLayout = group(context)
    val llBindingGroup: LinearLayout = group(context)

    // 全局色彩
    val rowPrimary = row(llGlobalColor)
    val rowAccent = row(llGlobalColor)
    val rowBackground = row(llGlobalColor)
    val rowMutedColor = row(llGlobalColor)
    val rowBottomBackground = row(llGlobalColor)
    val rowUiFontColor = row(llGlobalColor)
    val rowTitleFontColor = row(llGlobalColor)
    val rowUiSecondTextColor = row(llGlobalColor)
    val rowPanelBorderColor = row(llGlobalColor)
    val rowPanelBorderAlpha = row(llGlobalColor)
    val rowDividerColor = row(llGlobalColor)
    val rowCornerScale = row(llGlobalColor)
    val rowLayoutAlpha = row(llGlobalColor)

    // 弹窗
    val rowDialogBgColor = row(llDialogGroup)
    val rowDialogBlur = row(llDialogGroup)
    val rowDialogAlpha = row(llDialogGroup)
    val rowDialogFontScale = row(llDialogGroup)

    // 菜单
    val rowMenuBgColor = row(llMenuGroup)
    val rowMenuBlur = row(llMenuGroup)
    val rowMenuAlpha = row(llMenuGroup)
    val rowMenuItemBgColor = row(llMenuGroup)
    val rowMenuItemAlpha = row(llMenuGroup)

    // 壁纸
    val rowMainBackground = row(llWallpaperGroup)
    val rowMainBackgroundMode = row(llWallpaperGroup)
    val rowMainBackgroundSettings = row(llWallpaperGroup)
    val rowBookInfoBackground = row(llWallpaperGroup)
    val rowBookInfoBackgroundMode = row(llWallpaperGroup)
    val rowBookInfoBackgroundSettings = row(llWallpaperGroup)
    val rowPanelBackground = row(llWallpaperGroup)
    val rowPanelBackgroundMode = row(llWallpaperGroup)
    val rowPanelBackgroundSettings = row(llWallpaperGroup)

    // 卡片
    val rowCardColor = row(llCardGroup)
    val rowCardTextColor = row(llCardGroup)
    val rowCardCorner = row(llCardGroup)
    val rowCardPaddingH = row(llCardGroup)
    val rowCardPaddingV = row(llCardGroup)
    val rowCardShadow = row(llCardGroup)
    val rowCardBorder = row(llCardGroup)
    val rowCardBackgroundBlur = row(llCardGroup)
    val rowSearchFollow = row(llCardGroup)
    val rowReplyFollow = row(llCardGroup)

    // 输入框
    val rowInputBgColor = row(llInputGroup)
    val rowInputBorderColor = row(llInputGroup)
    val rowInputAlpha = row(llInputGroup)

    // 搜索框
    val rowSearchBorder = row(llSearchGroup)
    val rowSearchFieldBackgroundColor = row(llSearchGroup)
    val rowSearchAlpha = row(llSearchGroup)

    // 开关
    val rowSwitchBorder = row(llSwitchGroup)

    // 选项卡
    val rowTabBorder = row(llTabGroup)
    val rowTabBackgroundColor = row(llTabGroup)

    // 仿真书架
    val rowShelfColor = row(llShelfGroup)

    // 资源绑定（全局字体）
    val rowFontScale = row(llBindingGroup)
    val rowUiFont = row(llBindingGroup)
    val rowTitleFont = row(llBindingGroup)

    private val actionBar = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(2.dpToPx(), 8.dpToPx(), 2.dpToPx(), 6.dpToPx())
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 12.dpToPx() }
    }

    val btnDelete: TextView = actionButton(
        context = context,
        textRes = R.string.theme_delete_local,
        textColor = Color.parseColor("#FFFF4444"),
        bold = false
    ).apply { visibility = View.GONE }

    val btnCancel: TextView = actionButton(
        context = context,
        textRes = R.string.dialog_cancel,
        textColor = ContextCompat.getColor(context, R.color.secondaryText),
        bold = false
    )

    val btnConfirm: TextView = actionButton(
        context = context,
        textRes = R.string.dialog_confirm,
        textColor = ContextCompat.getColor(context, R.color.accent),
        bold = true
    ).apply {
        layoutParams = LinearLayout.LayoutParams(96.dpToPx(), 40.dpToPx()).apply {
            marginStart = 8.dpToPx()
        }
    }

    init {
        modeTabBar.addView(btnLightMode)
        modeTabBar.addView(btnDarkMode)
        contentColumn.addView(modeTabBar)

        previewPanel.addView(previewTitle)
        previewPanel.addView(previewSubtitle)
        previewCovers.forEach { previewCoverRow.addView(it) }
        previewPanel.addView(previewCoverRow)
        previewPanel.addView(previewCardText)
        previewPanel.addView(previewAction)
        contentColumn.addView(sectionTitle(ctx, R.string.theme_preview))
        contentColumn.addView(previewPanel)
        contentColumn.addView(sectionTitle(ctx, R.string.theme_name))
        contentColumn.addView(etName)

        addSection(R.string.theme_section_global_color, llGlobalColor)
        addSection(R.string.theme_section_dialog, llDialogGroup)
        addSection(R.string.theme_section_menu, llMenuGroup)
        addSection(R.string.theme_section_wallpaper, llWallpaperGroup)
        addSection(R.string.theme_section_card, llCardGroup)
        addSection(R.string.theme_section_input, llInputGroup)
        addSection(R.string.theme_section_search, llSearchGroup)
        addSection(R.string.theme_section_shelf, llShelfGroup)
        addSection(R.string.theme_section_binding, llBindingGroup)

        scrollContent.addView(
            contentColumn,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        actionBar.addView(btnDelete)
        actionBar.addView(space(context))
        actionBar.addView(btnCancel)
        actionBar.addView(btnConfirm)

        root.addView(
            scrollContent,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        root.addView(actionBar)
    }

    /**
     * 实时预览：书架卡片 + 标题 + 次要文字 + 强调按钮。
     * 颜色全部由当前表单里的值推出来，改一个色就刷一次。
     */
    fun updatePreview(
        background: Int,
        card: Int,
        text: Int,
        secondText: Int,
        accent: Int
    ) {
        previewPanel.background = rounded(background, 16, ColorUtils.withAlpha(text, 0.12f))
        previewTitle.setTextColor(text)
        previewSubtitle.setTextColor(secondText)
        // 三本书：强调色、强调色淡一档、文字色淡底，模拟书架
        previewCovers.forEachIndexed { index, cover ->
            val color = when (index) {
                0 -> accent
                1 -> ColorUtils.withAlpha(accent, 0.55f)
                else -> ColorUtils.withAlpha(text, 0.18f)
            }
            cover.background = rounded(color, 6, ColorUtils.withAlpha(text, 0.10f))
        }
        previewCardText.background = rounded(card, 12)
        previewCardText.setTextColor(text)
        previewAction.background = rounded(accent, 999)
        previewAction.setTextColor(if (ColorUtils.isColorLight(accent)) Color.BLACK else Color.WHITE)
    }

    fun setActiveMode(isNight: Boolean, accent: Int, inactive: Int) {
        listOf(btnLightMode to !isNight, btnDarkMode to isNight).forEach { (tab, active) ->
            if (active) {
                tab.background = rounded(ColorUtils.withAlpha(accent, 0.16f), 12)
                tab.setTextColor(accent)
                tab.setTypeface(tab.typeface, Typeface.BOLD)
            } else {
                tab.background = null
                tab.setTextColor(inactive)
                tab.setTypeface(tab.typeface, Typeface.NORMAL)
            }
        }
    }

    private fun rounded(color: Int, radiusDp: Int, strokeColor: Int? = null) =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp.dpToPx().toFloat()
            setColor(color)
            strokeColor?.let { setStroke(1.dpToPx(), it) }
        }

    private fun modeTab(context: Context, textRes: Int): TextView = TextView(context).apply {
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
            marginEnd = 6.dpToPx()
        }
        gravity = Gravity.CENTER
        setText(textRes)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
    }

    private fun addSection(titleRes: Int, group: LinearLayout) {
        contentColumn.addView(sectionTitle(ctx, titleRes))
        contentColumn.addView(group)
    }

    private fun row(group: LinearLayout): ItemThemePackageOptionBinding {
        val binding = ItemThemePackageOptionBinding.inflate(inflater, group, false)
        // 行本身透明，卡片底色统一由所在分组承担
        binding.root.background = null
        group.addView(binding.root)
        rows += binding
        return binding
    }

    private fun group(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 4.dpToPx() }
        setBackgroundResource(R.drawable.bg_preference_item_modern)
        setPadding(0, 2.dpToPx(), 0, 2.dpToPx())
        sectionGroups += this
    }

    private fun sectionTitle(context: Context, textRes: Int): View {
        val wrap = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 20.dpToPx() }
            setPadding(6.dpToPx(), 0, 6.dpToPx(), 6.dpToPx())
        }
        wrap.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(3.dpToPx(), 13.dpToPx()).apply {
                marginEnd = 8.dpToPx()
            }
            background = rounded(ContextCompat.getColor(context, R.color.accent), 2)
        })
        wrap.addView(TextView(context).apply {
            setText(textRes)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(ContextCompat.getColor(context, R.color.secondaryText))
            setTypeface(typeface, Typeface.BOLD)
        })
        return wrap
    }

    /** 整页模式下由顶部「保存」负责提交，隐藏底部那排按钮。 */
    fun setBottomActionsVisible(visible: Boolean) {
        actionBar.visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun tabButton(context: Context, textRes: Int): TextView = TextView(context).apply {
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        gravity = Gravity.CENTER
        isSingleLine = true
        setText(textRes)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
    }

    private fun actionButton(
        context: Context,
        textRes: Int,
        textColor: Int,
        bold: Boolean
    ): TextView = TextView(context).apply {
        layoutParams = LinearLayout.LayoutParams(96.dpToPx(), 40.dpToPx())
        gravity = Gravity.CENTER
        setText(textRes)
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        if (bold) {
            setTypeface(typeface, Typeface.BOLD)
        }
    }

    private fun space(context: Context): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(0, 1.dpToPx(), 1f)
    }
}
