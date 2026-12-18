package io.legado.app.ui.config

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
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
import io.legado.app.utils.dpToPx

/**
 * 主题编辑弹窗的视图容器（以代码构建，取代 dialog_theme_package_edit.xml）。
 *
 * 暴露与原 ViewBinding 相同的属性名，方便 ThemeManageActivity 现有表单逻辑复用。
 */
class ThemePackageEditView(context: Context) {

    private val inflater = LayoutInflater.from(context)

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
        setPadding(2.dpToPx(), 0, 2.dpToPx(), 16.dpToPx())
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

    val tabGroup: LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(4.dpToPx(), 4.dpToPx(), 4.dpToPx(), 4.dpToPx())
        setBackgroundResource(R.drawable.bg_bookshelf_tag_track)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            42.dpToPx()
        ).apply { topMargin = 10.dpToPx() }
    }

    val btnColorGroup: TextView = tabButton(context, R.string.theme_group_color)
    val btnImageGroup: TextView = tabButton(context, R.string.theme_group_image)
    val btnInterfaceGroup: TextView = tabButton(context, R.string.theme_group_interface)
    val btnFontGroup: TextView = tabButton(context, R.string.theme_group_font)

    val llColorGroup: LinearLayout = group(context)
    val llImageGroup: LinearLayout = group(context)
    val llInterfaceGroup: LinearLayout = group(context)
    val llFontGroup: LinearLayout = group(context)

    // 颜色
    val rowPrimary = row(llColorGroup)
    val rowAccent = row(llColorGroup)
    val rowBackground = row(llColorGroup)
    val rowBottomBackground = row(llColorGroup)
    val rowCardColor = row(llColorGroup)
    val rowMutedColor = row(llColorGroup)
    val rowSearchFieldBackgroundColor = row(llColorGroup)
    val rowTabBackgroundColor = row(llColorGroup)
    val rowShelfColor = row(llColorGroup)

    // 图片
    val rowMainBackground = row(llImageGroup)
    val rowMainBackgroundMode = row(llImageGroup)
    val rowMainBackgroundSettings = row(llImageGroup)
    val rowBookInfoBackground = row(llImageGroup)
    val rowBookInfoBackgroundMode = row(llImageGroup)
    val rowBookInfoBackgroundSettings = row(llImageGroup)
    val rowPanelBackground = row(llImageGroup)
    val rowPanelBackgroundMode = row(llImageGroup)
    val rowPanelBackgroundSettings = row(llImageGroup)

    // 界面
    val rowCornerScale = row(llInterfaceGroup)
    val rowLayoutAlpha = row(llInterfaceGroup)
    val rowDialogAlpha = row(llInterfaceGroup)
    val rowDialogFontScale = row(llInterfaceGroup)
    val rowUiSecondTextColor = row(llColorGroup)
    val rowDividerColor = row(llColorGroup)
    val rowDialogBgColor = row(llColorGroup)
    val rowMenuBgColor = row(llColorGroup)
    val rowCardTextColor = row(llColorGroup)
    val rowInputBgColor = row(llColorGroup)
    val rowInputBorderColor = row(llColorGroup)
    val rowCardCorner = row(llInterfaceGroup)
    val rowCardPaddingH = row(llInterfaceGroup)
    val rowCardPaddingV = row(llInterfaceGroup)
    val rowDialogBlur = row(llInterfaceGroup)
    val rowMenuBlur = row(llInterfaceGroup)
    val rowCardBorder = row(llInterfaceGroup)
    val rowSearchBorder = row(llInterfaceGroup)
    val rowSwitchBorder = row(llInterfaceGroup)
    val rowTabBorder = row(llInterfaceGroup)
    val rowPanelBorderColor = row(llInterfaceGroup)
    val rowPanelBorderAlpha = row(llInterfaceGroup)
    val rowCardShadow = row(llInterfaceGroup)
    val rowCardBackgroundBlur = row(llInterfaceGroup)
    val rowSearchFollow = row(llInterfaceGroup)
    val rowReplyFollow = row(llInterfaceGroup)

    // 字体
    val rowFontScale = row(llFontGroup)
    val rowUiFont = row(llFontGroup)
    val rowUiFontColor = row(llFontGroup)
    val rowTitleFont = row(llFontGroup)
    val rowTitleFontColor = row(llFontGroup)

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
        tabGroup.addView(btnColorGroup)
        tabGroup.addView(btnImageGroup)
        tabGroup.addView(btnInterfaceGroup)
        tabGroup.addView(btnFontGroup)

        contentColumn.addView(etName)
        contentColumn.addView(tabGroup)
        contentColumn.addView(llColorGroup)
        contentColumn.addView(llImageGroup)
        contentColumn.addView(llInterfaceGroup)
        contentColumn.addView(llFontGroup)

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

    private fun row(group: LinearLayout): ItemThemePackageOptionBinding {
        val binding = ItemThemePackageOptionBinding.inflate(inflater, group, false)
        group.addView(binding.root)
        return binding
    }

    private fun group(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = 10.dpToPx() }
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
