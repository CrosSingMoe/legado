package io.legado.app.ui.code

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.Switch
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.viewbinding.ViewBinding
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import io.github.rosemoe.sora.widget.CodeEditor
import io.legado.app.R
import io.legado.app.ui.widget.TitleBar

/**
 * 代码编辑页的编程式布局（替代 activity_code_edit.xml）。
 */
class CodeEditRootBinding(val context: Context) : ViewBinding {

    val root: LinearLayout
    val titleBar: TitleBar
    val editText: CodeEditor
    val searchGroup: LinearLayout
    val tvSearchResult: TextView
    val switchRegex: Switch
    val etFind: TextInputEditText
    val btnCloseFind: ImageView
    val replaceGroup: LinearLayout
    val etReplace: TextInputEditText
    val btnCloseReplace: ImageView
    val btnPrevious: Button
    val btnNext: Button
    val btnReplace: Button
    val btnReplaceAll: Button

    init {
        val ctx = context
        root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        titleBar = TitleBar(ctx).apply {
            id = R.id.title_bar
            title = ctx.getString(R.string.edit_code)
        }
        root.addView(titleBar)

        editText = CodeEditor(ctx).apply {
            id = R.id.edit_text
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            setTextSize(18f)
        }
        root.addView(editText)

        searchGroup = LinearLayout(ctx).apply {
            id = R.id.search_group
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 12), 0, dp(ctx, 12), 0)
            visibility = View.GONE
        }

        // 第一行：搜索结果 + 正则开关
        val row1 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row1.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.search_result)
            textSize = 14f
        })
        tvSearchResult = TextView(ctx).apply {
            text = "0"
            textSize = 14f
            setPadding(dp(ctx, 8), 0, 0, 0)
        }
        row1.addView(tvSearchResult)
        row1.addView(Space(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, 0, 1f)
        })
        switchRegex = Switch(ctx).apply {
            id = R.id.switch_regex
            isChecked = true
            text = ctx.getString(R.string.regex)
        }
        row1.addView(switchRegex)
        searchGroup.addView(row1)

        // 第二行：查找
        val row2 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }
        row2.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.find)
            setTextColor(ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 14f
        })
        val findLayout = TextInputLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_NONE
        }
        etFind = TextInputEditText(ctx).apply { id = R.id.et_find }
        findLayout.addView(etFind)
        row2.addView(findLayout)
        btnCloseFind = ImageView(ctx).apply {
            id = R.id.btn_close_find
            contentDescription = ctx.getString(R.string.close)
            setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 8), dp(ctx, 8))
            setImageResource(R.drawable.ic_baseline_close)
        }
        row2.addView(btnCloseFind)
        searchGroup.addView(row2)

        // 第三行：替换
        replaceGroup = LinearLayout(ctx).apply {
            id = R.id.replace_group
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
        }
        replaceGroup.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.replace)
            setTextColor(ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 14f
        })
        val replaceLayout = TextInputLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_NONE
        }
        etReplace = TextInputEditText(ctx).apply { id = R.id.et_replace }
        replaceLayout.addView(etReplace)
        replaceGroup.addView(replaceLayout)
        btnCloseReplace = ImageView(ctx).apply {
            id = R.id.btn_close_replace
            contentDescription = ctx.getString(R.string.close)
            setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 8), dp(ctx, 8))
            setImageResource(R.drawable.ic_baseline_close)
        }
        replaceGroup.addView(btnCloseReplace)
        searchGroup.addView(replaceGroup)

        // 第四行：按钮
        val row4 = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        btnPrevious = button(ctx, R.string.btn_previous)
        btnNext = button(ctx, R.string.btn_next)
        btnReplace = button(ctx, R.string.replace)
        btnReplaceAll = button(ctx, R.string.replace_all).apply {
            isEnabled = false
            setTextColor(
                ContextCompat.getColorStateList(ctx, R.color.selector_btn_text_color)
            )
        }
        row4.addView(btnPrevious)
        row4.addView(btnNext)
        row4.addView(btnReplace)
        row4.addView(btnReplaceAll)
        searchGroup.addView(row4)

        root.addView(searchGroup)
    }

    private fun button(ctx: Context, textRes: Int) =
        Button(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            text = ctx.getString(textRes)
            setTextColor(ContextCompat.getColor(ctx, R.color.primaryText))
            textSize = 14f
        }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
