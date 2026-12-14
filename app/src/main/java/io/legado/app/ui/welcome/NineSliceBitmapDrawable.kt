package io.legado.app.ui.welcome

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import io.legado.app.lib.theme.NineSliceDrawer

/** 启动图九宫格 Drawable。 */
class NineSliceBitmapDrawable(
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