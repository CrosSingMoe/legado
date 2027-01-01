package io.legado.app.ui.widget

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.viewpager.widget.ViewPager
import kotlin.math.abs

class LockableViewPager @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewPager(context, attrs) {

    var swipeEnabled: Boolean = true

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var horizontalDragging = false

    /**
     * Compose 内容（LazyColumn / LazyVerticalGrid / clickable）会在手势开始后
     * requestDisallowInterceptTouchEvent(true)，把 ViewPager 的横向拦截关掉，
     * 导致在书封/列表项上左右滑时切不了分组。这里在事件流最前面检测到横向拖动时
     * 把 disallow 标志清掉，让后面的事件重新走 ViewPager 的拦截逻辑。
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (swipeEnabled) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    downY = ev.y
                    horizontalDragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!horizontalDragging) {
                        val dx = abs(ev.x - downX)
                        val dy = abs(ev.y - downY)
                        if (dx > touchSlop && dx > dy) {
                            horizontalDragging = true
                            requestDisallowInterceptTouchEvent(false)
                        }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    horizontalDragging = false
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!swipeEnabled) return false
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!swipeEnabled) return false
        return super.onTouchEvent(ev)
    }
}
