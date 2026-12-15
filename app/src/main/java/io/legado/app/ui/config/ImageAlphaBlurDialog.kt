package io.legado.app.ui.config

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import io.legado.app.ui.widget.compose.AppDialogSliderRow
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.ComposeEditDialog

/**
 * 背景图片「不透明度 + 模糊度」双滑块弹窗（Compose 版）。
 *
 * 取代 dialog_image_alpha_blur.xml。
 */
class ImageAlphaBlurDialog : ComposeEditDialog() {

    private var titleText: String = ""
    private var alphaState by mutableIntStateOf(100)
    private var blurState by mutableIntStateOf(0)
    private var onConfirmCallback: ((Int, Int) -> Unit)? = null

    override val dialogTitle: String
        get() = titleText

    fun setup(title: String, alpha: Int, blur: Int, onConfirm: (Int, Int) -> Unit) {
        titleText = title
        alphaState = alpha.coerceIn(0, 100)
        blurState = blur.coerceIn(0, 25)
        onConfirmCallback = onConfirm
    }

    @Composable
    override fun FormContent(style: AppDialogStyle) {
        Column {
            AppDialogSliderRow(
                title = "不透明度",
                value = alphaState,
                range = 0..100,
                onValueChange = { alphaState = it },
                showStepper = true,
                valueFormatter = { "$it%" }
            )
            Spacer(Modifier.height(8.dp))
            AppDialogSliderRow(
                title = "模糊度",
                value = blurState,
                range = 0..25,
                onValueChange = { blurState = it },
                showStepper = true
            )
        }
    }

    override fun onConfirm(): Boolean {
        onConfirmCallback?.invoke(alphaState, blurState)
        return true
    }

    companion object {
        fun show(
            activity: FragmentActivity,
            title: String,
            alpha: Int,
            blur: Int,
            onConfirm: (Int, Int) -> Unit
        ) {
            ImageAlphaBlurDialog().apply {
                setup(title, alpha, blur, onConfirm)
            }.show(activity.supportFragmentManager, "ImageAlphaBlurDialog")
        }
    }
}
