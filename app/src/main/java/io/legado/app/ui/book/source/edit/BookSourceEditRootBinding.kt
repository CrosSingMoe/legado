package io.legado.app.ui.book.source.edit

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
import androidx.compose.ui.platform.ComposeView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.google.android.material.tabs.TabLayout
import io.legado.app.R
import io.legado.app.ui.widget.TitleBar

/**
 * 书源编辑页的编程式布局（替代 activity_book_source_edit.xml）。
 */
class BookSourceEditRootBinding(val context: Context) : ViewBinding {

    val root: LinearLayout
    val titleBar: TitleBar
    val spType: AppCompatSpinner
    val cbIsEnable: AppCompatCheckBox
    val cbIsEnableExplore: AppCompatCheckBox
    val cbIsEnableCookie: AppCompatCheckBox
    val cbIsEnableReview: AppCompatCheckBox
    val cbIsEventListener: AppCompatCheckBox
    val cbIsCustomButton: AppCompatCheckBox
    val tabLayout: TabLayout
    val reviewSubNav: ComposeView
    val recyclerView: RecyclerView

    init {
        val ctx = context
        root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        titleBar = TitleBar(ctx).apply {
            id = R.id.title_bar
            title = ctx.getString(R.string.edit_book_source)
        }
        root.addView(titleBar)

        // 第一行：类型 + 启用 / 发现 / cookie / 段评
        val row1 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 8), 0, dp(ctx, 8), 0)
        }
        row1.addView(TextView(ctx).apply {
            text = ctx.getString(R.string.book_type)
            gravity = Gravity.CENTER
        })
        spType = AppCompatSpinner(ctx).apply {
            id = R.id.sp_type
            adapter = ArrayAdapter(
                ctx, android.R.layout.simple_spinner_item,
                ctx.resources.getStringArray(R.array.book_type)
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        }
        row1.addView(spType)
        cbIsEnable = checkBox(ctx, R.string.is_enable, true)
        cbIsEnableExplore = checkBox(ctx, R.string.discovery, true)
        cbIsEnableCookie = checkBox(ctx, R.string.auto_save_cookie, true)
        cbIsEnableReview = checkBox(ctx, R.string.review, false).apply {
            visibility = View.GONE
        }
        row1.addView(cbIsEnable)
        row1.addView(cbIsEnableExplore)
        row1.addView(cbIsEnableCookie)
        row1.addView(cbIsEnableReview)
        root.addView(HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(row1)
        })

        // 第二行：事件监听 / 自定义按钮
        val row2 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 8), 0, dp(ctx, 8), 0)
        }
        cbIsEventListener = checkBox(ctx, R.string.is_event_listener, false)
        cbIsCustomButton = checkBox(ctx, R.string.custom_button, false)
        row2.addView(cbIsEventListener)
        row2.addView(cbIsCustomButton)
        root.addView(HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(row2)
        })

        tabLayout = TabLayout(ctx).apply {
            id = R.id.tab_layout
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 36)
            )
            elevation = dp(ctx, 3).toFloat()
        }
        root.addView(tabLayout)

        reviewSubNav = ComposeView(ctx).apply {
            id = R.id.review_sub_nav
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            visibility = View.GONE
        }
        root.addView(reviewSubNav)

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
