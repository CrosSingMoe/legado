package io.legado.app.ui.widget

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSmoothScroller
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.dpToPx

/**
 * 编辑页字段快速定位条：胶囊高亮随强调色，点击平滑滚动 RecyclerView 到字段、手动滚动反向高亮。
 *
 * 来自 阅读T 的 FieldNavBar（按 ARC 的主题 API 适配）。
 */
class FieldNavBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : HorizontalScrollView(context, attrs) {

    private val group = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        val pad = 4.dpToPx()
        setPadding(pad, pad, pad, pad)
    }
    private var selectedIndex = 0
    private var clickScrolling = false

    init {
        isHorizontalScrollBarEnabled = false
        addView(group, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
    }

    fun setLabels(labels: List<String>) {
        group.removeAllViews()
        labels.forEachIndexed { index, label ->
            group.addView(buildPill(label, index))
        }
        selectedIndex = 0
        applyPillStyles()
        scrollTo(0, 0)
    }

    fun attachToRecyclerView(rv: RecyclerView) {
        // 点击→滚到列表：近处（两屏内）平滑保持手感；远处直接落位——平滑滚动逐像素刷途中字段
        onItemClick = { index ->
            (rv.layoutManager as? LinearLayoutManager)?.let { lm ->
                val targetTop = lm.findViewByPosition(index)?.top
                val near = targetTop != null && rv.height > 0 &&
                    kotlin.math.abs(targetTop) <= rv.height * 2
                if (near) {
                    clickScrolling = true
                    val scroller = object : LinearSmoothScroller(context) {
                        override fun getVerticalSnapPreference() = SNAP_TO_START
                        override fun calculateDtToFit(
                            viewStart: Int,
                            viewEnd: Int,
                            boxStart: Int,
                            boxEnd: Int,
                            snapPreference: Int,
                        ): Int = boxStart - viewStart + 4.dpToPx()
                    }
                    scroller.targetPosition = index
                    lm.startSmoothScroll(scroller)
                } else {
                    clickScrolling = true
                    lm.scrollToPositionWithOffset(index, 4.dpToPx())
                    rv.post {
                        if (clickScrolling) clickScrolling = false
                    }
                }
            }
        }
        // 滚列表→反向高亮
        rv.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (clickScrolling) return
                val lm = recyclerView.layoutManager as? LinearLayoutManager ?: return
                val first = lm.findFirstVisibleItemPosition()
                if (first != RecyclerView.NO_POSITION) select(first)
            }

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) clickScrolling = false
            }
        })
    }

    fun select(index: Int) {
        if (index == selectedIndex || index !in 0 until group.childCount) return
        selectedIndex = index
        applyPillStyles()
        group.getChildAt(index)?.let {
            smoothScrollTo((it.left - 16.dpToPx()).coerceAtLeast(0), 0)
        }
    }

    private var onItemClick: ((Int) -> Unit)? = null

    private fun buildPill(label: String, index: Int) = TextView(context).apply {
        text = label
        textSize = 12f
        gravity = Gravity.CENTER
        val h = 12.dpToPx()
        val v = 6.dpToPx()
        setPadding(h, v, h, v)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { marginEnd = 6.dpToPx() }
        setOnClickListener {
            select(index)
            onItemClick?.invoke(index)
        }
    }

    private fun applyPillStyles() {
        val accent = context.accentColor
        val onAccent = if (ColorUtils.isColorLight(accent)) Color.BLACK else Color.WHITE
        val unselectedText = context.secondaryTextColor
        val cardColor = context.themeCardColorOrDefault()
        for (i in 0 until group.childCount) {
            val pill = group.getChildAt(i) as? TextView ?: continue
            val selected = i == selectedIndex
            pill.setTextColor(if (selected) onAccent else unselectedText)
            pill.background = GradientDrawable().apply {
                cornerRadius = 999f
                setColor(if (selected) accent else cardColor)
            }
        }
    }
}
