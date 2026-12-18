package io.legado.app.ui.book.source.edit

import android.content.Context
import android.graphics.Color
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import io.legado.app.R
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx
import android.graphics.drawable.GradientDrawable

/**
 * 可勾选胶囊（替代 Material Chip，ARC 的 AppCompat 主题下不能直接 new Material Chip）。
 *
 * 提供 isChecked / setOnCheckedChangeListener，样式对齐 T 的 Chip。
 */
class ToggleChip @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : TextView(context, attrs) {

    private var listener: ((Boolean) -> Unit)? = null
    private var checked = false

    var isChecked: Boolean
        get() = checked
        set(value) {
            if (checked == value) return
            checked = value
            refreshStyle()
            listener?.invoke(value)
        }

    fun setOnCheckedChangeListener(l: ((Boolean) -> Unit)?) {
        listener = l
    }

    init {
        // 对齐 Material3 Filter Chip：小圆角、32dp 高、14sp
        textSize = 14f
        gravity = Gravity.CENTER
        minimumHeight = 32.dpToPx()
        setPadding(12.dpToPx(), 0, 12.dpToPx(), 0)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        compoundDrawablePadding = 4.dpToPx()
        isClickable = true
        setOnClickListener { isChecked = !isChecked }
        refreshStyle()
    }

    private fun refreshStyle() {
        val accent = context.accentColor
        val onAccent = if (ColorUtils.isColorLight(accent)) Color.BLACK else Color.WHITE
        val textColor = if (checked) onAccent else context.secondaryTextColor
        setTextColor(textColor)
        background = GradientDrawable().apply {
            cornerRadius = 8.dpToPx().toFloat()
            setColor(if (checked) accent else context.themeCardColorOrDefault())
        }
        // 选中时前面加勾，模仿 Material Filter Chip 的选中态
        if (checked) {
            val size = 16.dpToPx()
            val check = ContextCompat.getDrawable(context, R.drawable.ic_check)?.mutate()
            if (check != null) {
                androidx.core.graphics.drawable.DrawableCompat.setTint(check, textColor)
                check.setBounds(0, 0, size, size)
                setCompoundDrawables(check, null, null, null)
            }
        } else {
            setCompoundDrawables(null, null, null, null)
        }
    }
}

/**
 * 单选 chip 组（替代 Material ChipGroup）。
 */
class SingleChoiceChipGroup @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private var checkedId = -1
    private var listener: ((Int) -> Unit)? = null

    init {
        orientation = HORIZONTAL
    }

    var checkedChipId: Int
        get() = checkedId
        set(value) { check(value) }

    fun setOnCheckedStateChangeListener(l: ((Int) -> Unit)?) {
        listener = l
    }

    fun check(id: Int) {
        if (id == checkedId) return
        checkedId = id
        for (i in 0 until childCount) {
            (getChildAt(i) as? ToggleChip)?.isChecked = getChildAt(i).id == id
        }
        listener?.invoke(id)
    }

    override fun addView(child: android.view.View?, index: Int, params: ViewGroup.LayoutParams?) {
        super.addView(child, index, params)
        if (child is ToggleChip) {
            child.setOnClickListener {
                if (checkedId != child.id) check(child.id)
            }
        }
    }

    override fun addView(child: android.view.View?, params: ViewGroup.LayoutParams?) {
        super.addView(child, params)
        if (child is ToggleChip) {
            child.setOnClickListener {
                if (checkedId != child.id) check(child.id)
            }
        }
    }

    override fun addView(child: android.view.View?) {
        super.addView(child)
        if (child is ToggleChip) {
            child.setOnClickListener {
                if (checkedId != child.id) check(child.id)
            }
        }
    }
}
