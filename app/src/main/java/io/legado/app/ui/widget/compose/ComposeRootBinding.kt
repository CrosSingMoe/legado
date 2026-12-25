package io.legado.app.ui.widget.compose

import android.content.Context
import android.view.ViewGroup
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.viewbinding.ViewBinding

/**
 * 整页 Compose 的根布局应当躲开系统栏。
 *
 * [ComposeRootBinding] 创建的是铺满窗口的 ComposeView，配合 edge-to-edge 时，
 * 页面自己的标题行会顶到状态栏下面。所有这类页面的根 modifier 统一挂这个。
 * 窗口本身还占着系统栏（inset 已被 decor 消费）时，这里的 padding 为 0，等于无副作用。
 */
fun Modifier.composeRootInsets(): Modifier =
    this.statusBarsPadding().navigationBarsPadding()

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