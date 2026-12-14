package io.legado.app.lib.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF

/**
 * 九宫格（9-slice）绘制：把位图切成 9 块。
 * 四角保持原比例不拉伸；四边单向拉伸；中心双向拉伸。
 *
 * 切片位置用归一化比例（0~1）表示：
 * - [left]/[right] 是左右切线的比例（left 从左边算，right 从右边算）
 * - [top]/[bottom] 是上下切线的比例
 * - [stretchMode]：all 中心双向拉伸 / horizontal 只横向拉伸 / vertical 只纵向拉伸
 */
object NineSliceDrawer {

    const val MODE_ALL = "all"
    const val MODE_HORIZONTAL = "horizontal"
    const val MODE_VERTICAL = "vertical"

    fun draw(
        canvas: Canvas,
        bitmap: Bitmap,
        bounds: RectF,
        paint: Paint,
        left: Float = 1f / 3f,
        right: Float = 1f / 3f,
        top: Float = 1f / 3f,
        bottom: Float = 1f / 3f,
        stretchMode: String = MODE_ALL
    ) {
        val bw = bitmap.width
        val bh = bitmap.height
        if (bw <= 0 || bh <= 0) return

        var l = left.coerceIn(0f, 0.9f)
        var r = right.coerceIn(0f, 0.9f)
        var t = top.coerceIn(0f, 0.9f)
        var b = bottom.coerceIn(0f, 0.9f)
        // 左右/上下之和不能超过 98%，超出时按比例压缩
        if (l + r > 0.98f) {
            val scale = 0.98f / (l + r)
            l *= scale; r *= scale
        }
        if (t + b > 0.98f) {
            val scale = 0.98f / (t + b)
            t *= scale; b *= scale
        }

        val sliceW = (bw * l).toInt()
        val sliceWr = (bw * r).toInt()
        val sliceH = (bh * t).toInt()
        val sliceHb = (bh * b).toInt()

        val srcLeft = Rect(0, 0, sliceW, sliceH)
        val srcTop = Rect(sliceW, 0, bw - sliceWr, sliceH)
        val srcRight = Rect(bw - sliceWr, 0, bw, sliceH)
        val srcLeftMid = Rect(0, sliceH, sliceW, bh - sliceHb)
        val srcCenter = Rect(sliceW, sliceH, bw - sliceWr, bh - sliceHb)
        val srcRightMid = Rect(bw - sliceWr, sliceH, bw, bh - sliceHb)
        val srcBottomLeft = Rect(0, bh - sliceHb, sliceW, bh)
        val srcBottomMid = Rect(sliceW, bh - sliceHb, bw - sliceWr, bh)
        val srcBottomRight = Rect(bw - sliceWr, bh - sliceHb, bw, bh)

        val bl = bounds.left
        val bt = bounds.top
        val br = bounds.right
        val bb = bounds.bottom

        val dl = bl + sliceW
        val dr = br - sliceWr
        val dt = bt + sliceH
        val db = bb - sliceHb

        val stretchH = stretchMode != MODE_VERTICAL
        val stretchV = stretchMode != MODE_HORIZONTAL

        if (dr <= dl || db <= dt) {
            canvas.drawBitmap(bitmap, null, bounds, paint)
            return
        }

        // 四角（不拉伸）
        canvas.drawBitmap(bitmap, srcLeft, RectF(bl, bt, dl, dt), paint)
        canvas.drawBitmap(bitmap, srcRight, RectF(dr, bt, br, dt), paint)
        canvas.drawBitmap(bitmap, srcBottomLeft, RectF(bl, db, dl, bb), paint)
        canvas.drawBitmap(bitmap, srcBottomRight, RectF(dr, db, br, bb), paint)

        // 四条边
        drawEdge(canvas, bitmap, srcTop, RectF(dl, bt, dr, dt), paint, stretchH)
        drawEdge(canvas, bitmap, srcBottomMid, RectF(dl, db, dr, bb), paint, stretchH)
        drawEdge(canvas, bitmap, srcLeftMid, RectF(bl, dt, dl, db), paint, stretchV)
        drawEdge(canvas, bitmap, srcRightMid, RectF(dr, dt, br, db), paint, stretchV)

        // 中心
        val centerDst = RectF(dl, dt, dr, db)
        if (stretchH && stretchV) {
            canvas.drawBitmap(bitmap, srcCenter, centerDst, paint)
        } else {
            drawCentered(canvas, bitmap, srcCenter, centerDst, paint, stretchH, stretchV)
        }
    }

    private fun drawEdge(canvas: Canvas, bitmap: Bitmap, src: Rect, dst: RectF, paint: Paint, stretch: Boolean) {
        if (stretch) {
            canvas.drawBitmap(bitmap, src, dst, paint)
        } else {
            // 不拉伸：按原尺寸居中
            val cx = dst.centerX()
            val cy = dst.centerY()
            val hw = src.width() / 2f
            val hh = src.height() / 2f
            val save = canvas.save()
            canvas.clipRect(dst)
            canvas.drawBitmap(bitmap, src, RectF(cx - hw, cy - hh, cx + hw, cy + hh), paint)
            canvas.restoreToCount(save)
        }
    }

    private fun drawCentered(
        canvas: Canvas, bitmap: Bitmap, src: Rect, dst: RectF, paint: Paint,
        stretchH: Boolean, stretchV: Boolean
    ) {
        val w = if (stretchH) dst.width() else src.width().toFloat()
        val h = if (stretchV) dst.height() else src.height().toFloat()
        val cx = dst.centerX()
        val cy = dst.centerY()
        val save = canvas.save()
        canvas.clipRect(dst)
        canvas.drawBitmap(bitmap, src, RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f), paint)
        canvas.restoreToCount(save)
    }
}