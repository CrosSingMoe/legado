package io.legado.app.help.book.highlight

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.util.LruCache
import androidx.core.graphics.PathParser
import io.legado.app.help.reader.ReaderAssets
import io.legado.app.utils.dpToPx

/** 原生高亮命中后的可绘制样式：画线 + 背景图。 */
data class NativeHighlightDraw(
    val ruleId: String = "",
    val ruleName: String = "",
    val underlineMode: Int = 0,
    val underlineColor: Int? = null,
    val underlineWidth: Float = 1f,
    val underlineOffset: Float = 3f,
    val underlineSvgPath: String = "",
    val bgImageId: String = "",
    val bgImageFit: Int = 0,
    val bgImageScale: Float = 1f,
    val npLeft: Float = 0.1f,
    val npRight: Float = 0.1f,
    val npTop: Float = 0.1f,
    val npBottom: Float = 0.1f,
    /** 结构化底色（ARGB）；null = 不铺色。 */
    val bgFillColor: Int? = null,
    /** 结构化边框（ARGB）；null = 不描边，粗细与圆角随之无效。 */
    val borderColor: Int? = null,
    val borderWidth: Float = 1f,
    val borderRadius: Float = 4f,
) {
    val hasUnderline: Boolean get() = underlineMode in 1..5
    val hasImage: Boolean get() = bgImageId.isNotBlank()
    val hasBand: Boolean get() = bgFillColor != null || borderColor != null
    val isEmpty: Boolean get() = !hasUnderline && !hasImage && !hasBand
}

/**
 * 画线 / 背景图绘制，逻辑对齐 legado_ng 的 TextLine + ReadHighlightImageRenderer：
 * 实线、虚线、波浪、双线、SVG path 五种；背景图支持平铺、拉伸、裁切、九宫格。
 */
object NativeHighlightRender {

    private val bitmapCache = LruCache<String, Bitmap>(16)

    fun resolveUnderlineMode(rule: HighlightRule, decoration: String): Int {
        if (rule.underlineMode in 1..5) return rule.underlineMode
        if (!decoration.contains("underline")) return 0
        return when (rule.styleType) {
            "doubleLine" -> 4
            "dottedLine" -> 2
            "wavyLine" -> 3
            else -> when {
                decoration.contains("wavy") -> 3
                decoration.contains("dashed") || decoration.contains("dotted") -> 2
                decoration.contains("double") -> 4
                else -> 1
            }
        }
    }

    fun drawStyledUnderline(
        canvas: Canvas,
        start: Float,
        end: Float,
        y: Float,
        draw: NativeHighlightDraw,
        color: Int,
        paint: Paint,
    ) {
        if (end <= start) return
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.color = color
        paint.strokeWidth = draw.underlineWidth.dpToPx()
        when (draw.underlineMode) {
            1 -> canvas.drawLine(start, y, end, y, paint)
            2 -> {
                paint.pathEffect = DashPathEffect(
                    floatArrayOf(8f.dpToPx().toFloat(), 5f.dpToPx().toFloat()), 0f
                )
                canvas.drawLine(start, y, end, y, paint)
                paint.pathEffect = null
            }
            3 -> drawWavy(canvas, paint, start, end, y)
            4 -> {
                canvas.drawLine(start, y, end, y, paint)
                canvas.drawLine(start, y + 3f.dpToPx(), end, y + 3f.dpToPx(), paint)
            }
            5 -> drawSvg(canvas, paint, start, end, y, draw.underlineSvgPath)
        }
    }

    private fun drawWavy(canvas: Canvas, paint: Paint, start: Float, end: Float, y: Float) {
        val path = Path().apply { moveTo(start, y) }
        var x = start
        var upwards = true
        val length = 6f.dpToPx().toFloat()
        while (x < end) {
            val next = (x + length).coerceAtMost(end)
            path.quadTo((x + next) / 2, y + if (upwards) -3f.dpToPx() else 3f.dpToPx(), next, y)
            upwards = !upwards
            x = next
        }
        canvas.drawPath(path, paint)
    }

    private fun drawSvg(canvas: Canvas, paint: Paint, start: Float, end: Float, y: Float, data: String) {
        if (data.isBlank()) return
        val path = runCatching { PathParser.createPathFromPathData(data) }.getOrNull() ?: return
        canvas.save()
        canvas.translate(start, y - 50f)
        canvas.scale((end - start) / 100f, 1f)
        canvas.drawPath(path, paint)
        canvas.restore()
    }

    /**
     * 结构化底色 + 圆角边框（md3 的色带口径）：先铺色再描边，两者共用同一个圆角，
     * 否则边角处会露出两条弧线之间的缝。描边压在边界内侧半根线宽，相邻行的框才不互咬。
     */
    fun drawBand(canvas: Canvas, bounds: RectF, draw: NativeHighlightDraw, paint: Paint) {
        if (bounds.width() <= 0f || bounds.height() <= 0f) return
        val radius = draw.borderRadius.coerceIn(0f, 24f).dpToPx()
        draw.bgFillColor?.let { color ->
            paint.reset()
            paint.isAntiAlias = true
            paint.style = Paint.Style.FILL
            paint.color = color
            if (radius > 0f) {
                canvas.drawRoundRect(bounds, radius, radius, paint)
            } else {
                canvas.drawRect(bounds, paint)
            }
        }
        draw.borderColor?.let { color ->
            paint.reset()
            paint.isAntiAlias = true
            paint.style = Paint.Style.STROKE
            paint.color = color
            val stroke = draw.borderWidth.coerceIn(0.5f, 10f).dpToPx()
            paint.strokeWidth = stroke
            val inset = stroke / 2f
            val edge = RectF(
                bounds.left + inset, bounds.top + inset,
                bounds.right - inset, bounds.bottom - inset,
            )
            if (edge.width() > 0f && edge.height() > 0f) {
                canvas.drawRoundRect(edge, radius, radius, paint)
            }
        }
    }

    fun drawBackgroundImage(
        canvas: Canvas,
        bitmap: Bitmap,
        destination: RectF,
        draw: NativeHighlightDraw,
        paint: Paint,
        frameOnly: Boolean = false,
    ) {
        val scale = draw.bgImageScale.coerceIn(0.1f, 5f)
        paint.reset()
        paint.isAntiAlias = true
        paint.isFilterBitmap = true
        paint.style = Paint.Style.FILL
        when (draw.bgImageFit) {
            1 -> {
                val width = destination.width() * scale
                val height = destination.height() * scale
                val target = RectF(
                    destination.centerX() - width / 2,
                    destination.centerY() - height / 2,
                    destination.centerX() + width / 2,
                    destination.centerY() + height / 2,
                )
                canvas.save()
                canvas.clipRect(destination)
                canvas.drawBitmap(bitmap, null, target, paint)
                canvas.restore()
            }
            2 -> {
                val cover = maxOf(
                    destination.width() / bitmap.width,
                    destination.height() / bitmap.height
                ) * scale
                val width = bitmap.width * cover
                val height = bitmap.height * cover
                val target = RectF(
                    destination.centerX() - width / 2,
                    destination.centerY() - height / 2,
                    destination.centerX() + width / 2,
                    destination.centerY() + height / 2,
                )
                canvas.save()
                canvas.clipRect(destination)
                canvas.drawBitmap(bitmap, null, target, paint)
                canvas.restore()
            }
            3 -> drawNineSlice(canvas, bitmap, destination, draw, paint, frameOnly)
            else -> {
                val shader = BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                shader.setLocalMatrix(Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(destination.left, destination.top)
                })
                paint.shader = shader
                canvas.drawRect(destination, paint)
                paint.shader = null
            }
        }
    }

    private fun drawNineSlice(
        canvas: Canvas,
        bitmap: Bitmap,
        destination: RectF,
        draw: NativeHighlightDraw,
        paint: Paint,
        frameOnly: Boolean,
    ) {
        val left = (bitmap.width * draw.npLeft.coerceIn(0f, 0.5f)).toInt()
        val right = bitmap.width - (bitmap.width * draw.npRight.coerceIn(0f, 0.5f)).toInt()
        val top = (bitmap.height * draw.npTop.coerceIn(0f, 0.5f)).toInt()
        val bottom = bitmap.height - (bitmap.height * draw.npBottom.coerceIn(0f, 0.5f)).toInt()
        if (left >= right || top >= bottom) return
        if (!frameOnly) {
            canvas.drawBitmap(
                bitmap,
                Rect(left, top, right, bottom),
                destination,
                paint
            )
            return
        }
        val leftWidth = destination.width() * draw.npLeft
        val rightWidth = destination.width() * draw.npRight
        val topHeight = destination.height() * draw.npTop
        val bottomHeight = destination.height() * draw.npBottom
        val sourceX = intArrayOf(0, left, right, bitmap.width)
        val sourceY = intArrayOf(0, top, bottom, bitmap.height)
        val targetX = floatArrayOf(
            destination.left - leftWidth, destination.left,
            destination.right, destination.right + rightWidth
        )
        val targetY = floatArrayOf(
            destination.top - topHeight, destination.top,
            destination.bottom, destination.bottom + bottomHeight
        )
        for (row in 0..2) for (column in 0..2) {
            if (row == 1 && column == 1) continue
            if (sourceX[column] >= sourceX[column + 1] || sourceY[row] >= sourceY[row + 1] ||
                targetX[column] >= targetX[column + 1] || targetY[row] >= targetY[row + 1]
            ) continue
            canvas.drawBitmap(
                bitmap,
                Rect(sourceX[column], sourceY[row], sourceX[column + 1], sourceY[row + 1]),
                RectF(targetX[column], targetY[row], targetX[column + 1], targetY[row + 1]),
                paint
            )
        }
    }

    fun loadBitmap(assetId: String): Bitmap? {
        if (assetId.isBlank()) return null
        bitmapCache.get(assetId)?.let { return it }
        // 高亮规则的背景图存在 HighlightRules.store 的 assets 目录里，
        // 也兼容早期/共享的 ReaderAssets 存储
        val file = HighlightRules.store.assetFile(assetId)
            ?: ReaderAssets.store.file(assetId)
            ?: return null
        val bitmap = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull() ?: return null
        bitmapCache.put(assetId, bitmap)
        return bitmap
    }
}
