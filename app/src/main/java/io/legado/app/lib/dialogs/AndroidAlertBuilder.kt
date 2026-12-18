package io.legado.app.lib.dialogs

import android.content.Context
import android.content.DialogInterface
import android.graphics.drawable.Drawable
import android.view.KeyEvent
import android.view.View
import androidx.appcompat.app.AlertDialog
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.applyUiBodyTypefaceDeep
import io.legado.app.lib.theme.dialogSurfaceBackground
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.utils.applyBackgroundBlur
import io.legado.app.utils.applyTint

internal class AndroidAlertBuilder(override val ctx: Context) : AlertBuilder<AlertDialog> {
    private val builder = AlertDialog.Builder(ctx)

    override fun setTitle(title: CharSequence) {
        builder.setTitle(title)
    }

    override fun setTitle(titleResource: Int) {
        builder.setTitle(titleResource)
    }

    override fun setMessage(message: CharSequence) {
        builder.setMessage(message)
    }

    override fun setMessage(messageResource: Int) {
        builder.setMessage(messageResource)
    }

    override fun setIcon(icon: Drawable) {
        builder.setIcon(icon)
    }

    override fun setIcon(iconResource: Int) {
        builder.setIcon(iconResource)
    }

    override fun setCustomTitle(customTitle: View) {
        customTitle.applyUiBodyTypefaceDeep(ctx.uiTypeface())
        builder.setCustomTitle(customTitle)
    }

    override fun setCustomView(customView: View) {
        customView.applyUiBodyTypefaceDeep(ctx.uiTypeface())
        builder.setView(customView)
    }

    override fun setCancelable(isCancelable: Boolean) {
        builder.setCancelable(isCancelable)
    }

    override fun onCancelled(handler: (DialogInterface) -> Unit) {
        builder.setOnCancelListener(handler)
    }

    override fun onKeyPressed(handler: (dialog: DialogInterface, keyCode: Int, e: KeyEvent) -> Boolean) {
        builder.setOnKeyListener(handler)
    }

    override fun positiveButton(
        buttonText: String,
        onClicked: ((dialog: DialogInterface) -> Unit)?
    ) {
        builder.setPositiveButton(buttonText) { dialog, _ -> onClicked?.invoke(dialog) }
    }

    override fun positiveButton(
        buttonTextResource: Int,
        onClicked: ((dialog: DialogInterface) -> Unit)?
    ) {
        builder.setPositiveButton(buttonTextResource) { dialog, _ -> onClicked?.invoke(dialog) }
    }

    override fun negativeButton(
        buttonText: String,
        onClicked: ((dialog: DialogInterface) -> Unit)?
    ) {
        builder.setNegativeButton(buttonText) { dialog, _ -> onClicked?.invoke(dialog) }
    }

    override fun negativeButton(
        buttonTextResource: Int,
        onClicked: ((dialog: DialogInterface) -> Unit)?
    ) {
        builder.setNegativeButton(buttonTextResource) { dialog, _ -> onClicked?.invoke(dialog) }
    }

    override fun neutralButton(
        buttonText: String,
        onClicked: ((dialog: DialogInterface) -> Unit)?
    ) {
        builder.setNeutralButton(buttonText) { dialog, _ -> onClicked?.invoke(dialog) }
    }

    override fun neutralButton(
        buttonTextResource: Int,
        onClicked: ((dialog: DialogInterface) -> Unit)?
    ) {
        builder.setNeutralButton(buttonTextResource) { dialog, _ -> onClicked?.invoke(dialog) }
    }

    override fun onDismiss(handler: (dialog: DialogInterface) -> Unit) {
        builder.setOnDismissListener(handler)
    }

    override fun items(
        items: List<CharSequence>,
        onItemSelected: (dialog: DialogInterface, index: Int) -> Unit
    ) {
        builder.setItems(Array(items.size) { i -> items[i].toString() }) { dialog, which ->
            onItemSelected(dialog, which)
        }
    }

    override fun <T> items(
        items: List<T>,
        onItemSelected: (dialog: DialogInterface, item: T, index: Int) -> Unit
    ) {
        builder.setItems(Array(items.size) { i -> items[i].toString() }) { dialog, which ->
            onItemSelected(dialog, items[which], which)
        }
    }

    override fun multiChoiceItems(
        items: Array<String>,
        checkedItems: BooleanArray,
        onClick: (dialog: DialogInterface, which: Int, isChecked: Boolean) -> Unit
    ) {
        builder.setMultiChoiceItems(items, checkedItems) { dialog, which, isChecked ->
            onClick(dialog, which, isChecked)
        }
    }

    override fun singleChoiceItems(
        items: Array<String>,
        checkedItem: Int,
        onClick: ((dialog: DialogInterface, which: Int) -> Unit)?
    ) {
        builder.setSingleChoiceItems(items, checkedItem) { dialog, which ->
            onClick?.invoke(dialog, which)
        }
    }

    override fun build(): AlertDialog {
        val dialog = builder.create()
        dialog.setOnShowListener {
            dialog.window?.decorView?.run {
                applyUiBodyTypefaceDeep(ctx.uiTypeface())
                applyDialogFontScale(dialogFontScale)
            }
        }
        dialog.window?.run {
            if (AppConfig.isEInkMode) {
                val attr = attributes
                attr.dimAmount = 0f
                attr.windowAnimations = 0
                attributes = attr
                setBackgroundDrawableResource(R.drawable.bg_eink_border_dialog)
            } else {
                val attr = attributes
                attr.windowAnimations = R.style.AnimDialogCenter
                attributes = attr
                setBackgroundDrawable(ctx.dialogSurfaceBackground)
            }
            applyBackgroundBlur(AppConfig.dialogBlur)
        }
        return dialog
    }

    override fun show(): AlertDialog {
        val dialog = builder.show().applyTint()
        dialog.window?.decorView?.applyDialogFontScale(dialogFontScale)
        dialog.window?.run {
            if (AppConfig.isEInkMode) {
                val attr = attributes
                attr.dimAmount = 0f
                attr.windowAnimations = 0
                attributes = attr
                setBackgroundDrawableResource(R.drawable.bg_eink_border_dialog)
            } else {
                val attr = attributes
                attr.windowAnimations = R.style.AnimDialogCenter
                attributes = attr
                setBackgroundDrawable(ctx.dialogSurfaceBackground)
            }
            applyBackgroundBlur(AppConfig.dialogBlur)
        }
        return dialog
    }
}

/** 统一弹窗字号：把弹窗内所有 TextView 的字号按系数缩放 */
private val dialogFontScale: Float
    get() = if (AppConfig.isEInkMode) 1f else AppConfig.dialogFontScale.coerceIn(0.6f, 2f)

private fun View.applyDialogFontScale(scale: Float) {
    if (scale == 1f) return
    if (this is android.widget.TextView) {
        // getTextSize 是 px，setTextSize(float) 默认按 sp，必须显式指定 PX
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textSize * scale)
    }
    if (this is android.view.ViewGroup) {
        for (index in 0 until childCount) {
            getChildAt(index).applyDialogFontScale(scale)
        }
    }
}
