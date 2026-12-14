package io.legado.app.lib.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable

/** 通用九宫格背景 Drawable（主界面/详情页背景用）。 */
class NineSliceDrawable(
    private val bitmap: Bitmap,
    private val left: Float,
    private val right: Float,
    private val top: Float,
    private val bottom: Float,
    private val stretchMode: String
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        rect.set(b)
        NineSliceDrawer.draw(
            canvas, bitmap, rect, paint,
            left = left, right = right, top = top, bottom = bottom,
            stretchMode = stretchMode
        )
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/** 适应显示背景 Drawable（完整显示，居中留边）。 */
class CenterInsideBitmapDrawable(
    private val resources: android.content.res.Resources,
    private val bitmap: Bitmap
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        val scale = minOf(
            b.width().toFloat() / bitmap.width,
            b.height().toFloat() / bitmap.height
        )
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        val cx = b.centerX()
        val cy = b.centerY()
        rect.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
        canvas.drawBitmap(bitmap, null, rect, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}