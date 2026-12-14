package io.legado.app.ui.widget.compose

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.fragment.app.DialogFragment
import io.legado.app.R

/**
 * 统一的「编辑」对话框基类（Phase 0 基础设施）。
 *
 * 取代各页面自己写的 XML 编辑弹窗。子类只需实现 [FormContent] 提供表单内容，
 * 标题 / 确认 / 取消 / 滚动 / 宽度 / 圆角 / 动画都由基类统一处理。
 */
abstract class ComposeEditDialog : DialogFragment() {

    /** 对话框标题 */
    protected open val dialogTitle: String get() = ""

    /** 标题右侧的辅助说明（可空） */
    protected open val dialogMessage: String? get() = null

    /** 确认按钮文案 */
    protected open val positiveText: String get() = "确定"

    /** 取消按钮文案 */
    protected open val negativeText: String get() = "取消"

    /** 是否可滚动（长表单默认 true） */
    protected open val scrollable: Boolean get() = true

    /** 自定义内容区域（子类实现） */
    @Composable
    protected abstract fun FormContent(style: AppDialogStyle)

    /** 点击确认时的回调；返回 false 可阻止关闭（如校验失败） */
    protected open fun onConfirm(): Boolean = true

    /** 点击取消 / 关闭 */
    protected open fun onCancel() {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_TITLE, R.style.Theme_Legado_ComposeDialog_Center)
    }

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val style = rememberAppDialogStyle()
                    val miuixPalette = style.toMiuixPalette()
                    AppDialogFrame(
                        title = dialogTitle,
                        message = dialogMessage,
                        scrollContent = false,
                        content = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (scrollable) Modifier.verticalScroll(rememberScrollState())
                                        else Modifier
                                    )
                                    .padding(vertical = 4.dp)
                            ) {
                                FormContent(style)
                            }
                        },
                        actions = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Spacer(Modifier.weight(1f))
                                LegadoMiuixActionButton(
                                    text = negativeText,
                                    palette = miuixPalette,
                                    onClick = {
                                        onCancel()
                                        dismissAllowingStateLoss()
                                    },
                                    primary = false
                                )
                                Spacer(Modifier.width(8.dp))
                                LegadoMiuixActionButton(
                                    text = positiveText,
                                    palette = miuixPalette,
                                    onClick = {
                                        if (onConfirm()) dismissAllowingStateLoss()
                                    },
                                    primary = true
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.let { window ->
            val attr = window.attributes
            attr.gravity = Gravity.CENTER
            attr.width = (resources.displayMetrics.widthPixels * 0.92f).toInt()
            window.attributes = attr
            window.setBackgroundDrawableResource(R.color.transparent)
        }
    }
}