package io.legado.app.ui.image

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageButton
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.ui.widget.ImageCropOverlayView
import io.legado.app.ui.widget.image.PhotoView

/**
 * 图片裁剪页的编程式布局（替代 activity_image_crop.xml）。
 */
class ImageCropRootBinding(val context: Context) : ViewBinding {

    val root: FrameLayout
    val photoView: PhotoView
    val cropOverlay: ImageCropOverlayView
    val actionBar: LinearLayout
    val btnCancel: AppCompatImageButton
    val btnConfirm: AppCompatImageButton

    init {
        val ctx = context
        root = FrameLayout(ctx).apply {
            setBackgroundColor(0xFF111111.toInt())
        }

        photoView = PhotoView(ctx).apply {
            id = R.id.photo_view
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(0xFF111111.toInt())
        }
        root.addView(photoView)

        cropOverlay = ImageCropOverlayView(ctx).apply {
            id = R.id.crop_overlay
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(cropOverlay)

        actionBar = LinearLayout(ctx).apply {
            id = R.id.action_bar
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 16), 0, dp(ctx, 16), 0)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 64), Gravity.BOTTOM
            )
        }
        btnCancel = AppCompatImageButton(ctx).apply {
            id = R.id.btn_cancel
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44))
            setBackgroundResource(R.drawable.bg_image_crop_toolbar)
            contentDescription = ctx.getString(R.string.cancel)
            setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
            setImageResource(R.drawable.ic_baseline_close)
            setColorFilter(android.graphics.Color.WHITE)
        }
        actionBar.addView(btnCancel)

        actionBar.addView(TextView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(ctx, 16)
                marginEnd = dp(ctx, 16)
            }
            gravity = Gravity.CENTER
            text = ctx.getString(R.string.image_crop_hint)
            setTextColor(android.graphics.Color.WHITE)
            textSize = 14f
        })

        btnConfirm = AppCompatImageButton(ctx).apply {
            id = R.id.btn_confirm
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44))
            setBackgroundResource(R.drawable.bg_image_crop_toolbar)
            contentDescription = ctx.getString(R.string.confirm)
            setPadding(dp(ctx, 10), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
            setImageResource(R.drawable.ic_check)
            setColorFilter(android.graphics.Color.WHITE)
        }
        actionBar.addView(btnConfirm)

        root.addView(actionBar)
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
