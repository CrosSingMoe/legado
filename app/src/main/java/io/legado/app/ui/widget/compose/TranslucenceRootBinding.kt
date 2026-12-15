package io.legado.app.ui.widget.compose

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.ui.widget.anima.RotateLoading
import io.legado.app.utils.dpToPx

/**
 * 半透明加载层根视图（程序化构建，取代 activity_translucence.xml）。
 *
 * 用于文件关联、在线导入、验证码等「透明 Activity + 加载圈」场景。
 */
class TranslucenceRootBinding(context: Context) : ViewBinding {

    val rotateLoading: RotateLoading = RotateLoading(context).apply {
        visibility = View.GONE
    }

    private val rootView: FrameLayout = FrameLayout(context).apply {
        setBackgroundColor(ContextCompat.getColor(context, R.color.transparent50))
        addView(
            rotateLoading,
            FrameLayout.LayoutParams(36.dpToPx(), 36.dpToPx(), Gravity.CENTER)
        )
    }

    override fun getRoot(): View = rootView
}
