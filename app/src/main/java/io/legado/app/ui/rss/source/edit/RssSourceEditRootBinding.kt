package io.legado.app.ui.rss.source.edit

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatCheckBox
import androidx.appcompat.widget.AppCompatSpinner
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.google.android.material.tabs.TabLayout
import io.legado.app.R
import io.legado.app.ui.widget.TitleBar

/**
 * RSS 源编辑页的编程式布局（替代 activity_rss_source_edit.xml）。
 */
class RssSourceEditRootBinding(val context: Context) : ViewBinding {

    val root: LinearLayout
    val titleBar: TitleBar
    val cbIsEnable: AppCompatCheckBox
    val cbSingleUrl: AppCompatCheckBox
    val cbIsEnableCookie: AppCompatCheckBox
    val cbIsEnablePreload: AppCompatCheckBox
    val spType: AppCompatSpinner
    val lyType: AppCompatSpinner
    val tabLayout: TabLayout
    val recyclerView: RecyclerView

    init {
        val ctx = context
        root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }

        titleBar = TitleBar(ctx).apply {
            id = R.id.title_bar
            title = ctx.getString(R.string.rss_source_edit)
        }
        root.addView(titleBar)

        // 第一行：四个复选框
        val row1 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(ctx, 8), 0, dp(ctx, 8), 0)
        }
        cbIsEnable = checkBox(ctx, R.string.is_enable, true)
        cbSingleUrl = checkBox(ctx, R.string.single_url, false)
        cbIsEnableCookie = checkBox(ctx, R.string.auto_save_cookie, true)
        cbIsEnablePreload = checkBox(ctx, R.string.enable_preload, false)
        row1.addView(cbIsEnable)
        row1.addView(cbSingleUrl)
        row1.addView(cbIsEnableCookie)
        row1.addView(cbIsEnablePreload)
        root.addView(HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(row1)
        })

        // 第二行：类型 + 布局
        val row2 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 8), 0, dp(ctx, 8), 0)
        }
        row2.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.book_type)
            gravity = Gravity.CENTER
        })
        spType = AppCompatSpinner(ctx, null, 0, R.style.Spinner).apply {
            id = R.id.sp_type
            adapter = ArrayAdapter(
                ctx, android.R.layout.simple_spinner_item,
                ctx.resources.getStringArray(R.array.rss_type)
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        }
        row2.addView(spType)
        row2.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.layout_type)
            gravity = Gravity.CENTER
        })
        lyType = AppCompatSpinner(ctx, null, 0, R.style.Spinner).apply {
            id = R.id.ly_type
            adapter = ArrayAdapter(
                ctx, android.R.layout.simple_spinner_item,
                ctx.resources.getStringArray(R.array.layout_type)
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        }
        row2.addView(lyType)
        root.addView(HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(row2)
        })

        tabLayout = TabLayout(ctx).apply {
            id = R.id.tab_layout
            setBackgroundColor(
                androidx.core.content.ContextCompat.getColor(ctx, R.color.background)
            )
            elevation = dp(ctx, 3).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 36)
            )
        }
        root.addView(tabLayout)

        recyclerView = RecyclerView(ctx).apply {
            id = R.id.recycler_view
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(recyclerView)
    }

    private fun checkBox(ctx: Context, textRes: Int, checked: Boolean) =
        AppCompatCheckBox(ctx).apply {
            text = ctx.getString(textRes)
            isChecked = checked
        }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
