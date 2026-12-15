package io.legado.app.ui.widget.compose

import android.content.Context
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.viewbinding.ViewBinding

/**
 * 不依赖 XML 的 ViewBinding 替代品（Phase 2 基础设施）。
 *
 * 用于「整页都是 Compose」的 Activity：把原来的 `activity_xxx.xml`（内容只是一个
 * `ComposeView`）彻底删掉，直接以程序化创建的 ComposeView 作为根视图。
 *
 * 用法：
 * ```
 * class MyActivity : BaseActivity<ComposeRootBinding>() {
 *     override val binding by lazy { ComposeRootBinding(this) }
 *     override fun onActivityCreated(...) {
 *         binding.setContent { MyScreen(...) }
 *     }
 * }
 * ```
 */
class ComposeRootBinding(context: Context) : ViewBinding {

    val composeView: ComposeView = ComposeView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    }

    override fun getRoot(): ComposeView = composeView

    /** 设置 Compose 内容。 */
    fun setContent(content: @Composable () -> Unit) {
        composeView.setContent(content)
    }
}