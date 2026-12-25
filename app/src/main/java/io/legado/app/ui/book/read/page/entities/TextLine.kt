package io.legado.app.ui.book.read.page.entities

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Paint.FontMetrics
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import androidx.annotation.Keep
import io.legado.app.help.PaintPool
import io.legado.app.help.book.highlight.NativeHighlightDraw
import io.legado.app.help.book.highlight.NativeHighlightRender
import io.legado.app.help.book.isImage
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.read.page.ContentTextView
import io.legado.app.ui.book.read.page.entities.TextPage.Companion.emptyTextPage
import io.legado.app.ui.book.read.page.entities.column.BaseColumn
import io.legado.app.ui.book.read.page.entities.column.TextColumn
import io.legado.app.ui.book.read.page.entities.column.TextHtmlColumn
import io.legado.app.ui.book.read.page.provider.ChapterProvider
import io.legado.app.utils.canvasrecorder.CanvasRecorderFactory
import io.legado.app.utils.canvasrecorder.recordIfNeededThenDraw
import io.legado.app.utils.dpToPx

/**
 * 行信息
 */
@Keep
@Suppress("unused", "MemberVisibilityCanBePrivate")
data class TextLine(
    var text: String = "",
    private val textColumns: ArrayList<BaseColumn> = arrayListOf(),
    var lineTop: Float = 0f,
    var lineBase: Float = 0f,
    var lineBottom: Float = 0f,
    var indentWidth: Float = 0f,
    var paragraphNum: Int = 0,
    var sourceIndex: Int = -1,
    var chapterPosition: Int = 0,
    var pagePosition: Int = 0,
    val isTitle: Boolean = false,
    var isParagraphEnd: Boolean = false,
    var isImage: Boolean = false,
    var isHtml: Boolean = false,
    var startX: Float = 0f,
    var indentSize: Int = 0,
    var extraLetterSpacing: Float = 0f,
    var extraLetterSpacingOffsetX: Float = 0f,
    var wordSpacing: Float = 0f,
    var exceed: Boolean = false,
    var onlyTextColumn: Boolean = true,
    var isReadAloudOnly: Boolean = false,
) {

    val columns: List<BaseColumn> get() = textColumns
    val charSize: Int get() = text.length
    val lineStart: Float get() = textColumns.firstOrNull()?.start ?: 0f
    val lineEnd: Float get() = textColumns.lastOrNull()?.end ?: 0f
    val chapterIndices: IntRange get() = chapterPosition..chapterPosition + charSize
    val height: Float inline get() = lineBottom - lineTop
    val canvasRecorder = CanvasRecorderFactory.create()
    var searchResultColumnCount = 0
    var isReadAloud: Boolean = false
        set(value) {
            if (field != value) {
                invalidate()
            }
            if (value) {
                textPage.hasReadAloudSpan = true
            }
            field = value
        }
    var textPage: TextPage = emptyTextPage
    var isLeftLine = true

    fun addColumn(column: BaseColumn) {
        if (column !is TextColumn) {
            onlyTextColumn = false
        }
        column.textLine = this
        textColumns.add(column)
    }

    fun addColumns(columns: Collection<BaseColumn>) {
        onlyTextColumn = false
        columns.forEach { column ->
            column.textLine = this
        }
        textColumns.addAll(columns)
    }

    fun mapColumns(transform: (BaseColumn) -> BaseColumn) {
        for (index in textColumns.indices) {
            textColumns[index] = transform(textColumns[index]).also { it.textLine = this }
        }
        onlyTextColumn = textColumns.all { it is TextColumn }
    }

    fun getColumn(index: Int): BaseColumn {
        return textColumns.getOrElse(index) {
            textColumns.last()
        }
    }

    fun getColumnReverseAt(index: Int, offset: Int = 0): BaseColumn {
        return textColumns[textColumns.lastIndex - offset - index]
    }

    fun getColumnsCount(): Int {
        return textColumns.size
    }

    fun upTopBottom(durY: Float, textHeight: Float, fontMetrics: FontMetrics) {
        lineTop = ChapterProvider.paddingTop + durY
        lineBottom = lineTop + textHeight
        lineBase = lineBottom - fontMetrics.descent
    }

    fun isTouch(x: Float, y: Float, relativeOffset: Float): Boolean {
        return y > lineTop + relativeOffset
                && y < lineBottom + relativeOffset
                && x >= lineStart
                && x <= lineEnd + 20.dpToPx()
    }

    fun isTouchY(y: Float, relativeOffset: Float): Boolean {
        return y > lineTop + relativeOffset
                && y < lineBottom + relativeOffset
    }

    fun isVisible(relativeOffset: Float): Boolean {
        val top = lineTop + relativeOffset
        val bottom = lineBottom + relativeOffset
        val width = bottom - top
        val visibleTop = ChapterProvider.paddingTop
        val visibleBottom = ChapterProvider.visibleBottom
        val visible = when {
            // 完全可视
            top >= visibleTop && bottom <= visibleBottom -> true
            top <= visibleTop && bottom >= visibleBottom -> true
            // 上方第一行部分可视
            top < visibleTop && bottom > visibleTop && bottom < visibleBottom -> {
                if (isImage) {
                    true
                } else {
                    val visibleRate = (bottom - visibleTop) / width
                    visibleRate > 0.6
                }
            }
            // 下方第一行部分可视
            top > visibleTop && top < visibleBottom && bottom > visibleBottom -> {
                if (isImage) {
                    true
                } else {
                    val visibleRate = (visibleBottom - top) / width
                    visibleRate > 0.6
                }
            }
            // 不可视
            else -> false
        }
        return visible
    }

    fun draw(view: ContentTextView, canvas: Canvas, chapterIndex: Int = -1) {
        if (AppConfig.optimizeRender) {
            canvasRecorder.recordIfNeededThenDraw(canvas, view.width, height.toInt()) {
                drawTextLine(view, this, chapterIndex)
            }
        } else {
            drawTextLine(view, canvas, chapterIndex)
        }
    }

    private fun drawTextLine(view: ContentTextView, canvas: Canvas, chapterIndex: Int) {
        drawLocalHighlights(canvas, chapterIndex)
        drawNativeHighlightBands(canvas)
        drawNativeHighlightImages(canvas)
        if (checkFastDraw()) {
            fastDrawTextLine(view, canvas)
        } else {
            for (i in columns.indices) {
                columns[i].draw(view, canvas)
            }
        }
        drawNativeHighlightUnderlines(canvas)

        // 墨水屏模式下的朗读和搜索下划线
        if (AppConfig.isEInkMode && (isReadAloud || searchResultColumnCount > 0)) {
            val underlinePaint = PaintPool.obtain()
            underlinePaint.set(ChapterProvider.contentPaint)
            underlinePaint.strokeWidth = 1.dpToPx().toFloat()
            val lineY = height - 1.dpToPx()
            canvas.drawLine(lineStart + indentWidth, lineY, lineEnd, lineY, underlinePaint)
            PaintPool.recycle(underlinePaint)
        }

        val underlineMode = ReadBookConfig.underlineMode
        if (underlineMode == 0) return
        if (!isImage && !isHtml && ReadBook.book?.isImage != true) {
            drawUnderline(canvas, underlineMode)
        }
    }

    @SuppressLint("NewApi")
    private fun fastDrawTextLine(view: ContentTextView, canvas: Canvas) {
        val textPaint = if (isTitle) {
            ChapterProvider.titlePaint
        } else {
            ChapterProvider.contentPaint
        }
        val textColor = if (isReadAloud) {
            ReadBookConfig.textAccentColor
        } else {
            ReadBookConfig.textColor
        }
        if (textPaint.color != textColor) {
            textPaint.color = textColor
        }
        val paint = PaintPool.obtain()
        paint.set(textPaint)
        val letterSpacing = paint.letterSpacing * paint.textSize
        val letterSpacingHalf = letterSpacing * 0.5f
        if (extraLetterSpacing != 0f) {
            paint.letterSpacing += extraLetterSpacing
        }
        if (wordSpacing != 0f) {
            paint.wordSpacing = wordSpacing
        }
        val offsetX = if (atLeastApi35) letterSpacingHalf else extraLetterSpacingOffsetX
        view.drawTextWithPaperInk(
            canvas = canvas,
            text = text,
            start = indentSize,
            end = text.length,
            x = startX + offsetX,
            y = lineBase - lineTop,
            paint = paint,
            enableBlend = !isReadAloud
        )
        PaintPool.recycle(paint)
        for (i in columns.indices) {
            val column = columns[i] as TextColumn
            if (column.selected) {
                view.drawSelectedRect(canvas, column.start, 0f, column.end, height)
            }
        }
    }


    /** 本地高亮 / 批注：底色铺在文字下，下划线/波浪线/删除线按样式描边 */
    private fun drawLocalHighlights(canvas: Canvas, chapterIndex: Int) {
        if (chapterIndex < 0) return
        val highlights: List<io.legado.app.help.book.highlight.LocalHighlights.Range> =
            io.legado.app.help.book.highlight.LocalHighlights.rangesAt(chapterIndex)
        if (highlights.isEmpty()) return
        val paint = PaintPool.obtain()
        paint.isAntiAlias = true
        paint.style = Paint.Style.FILL
        var runStart = -1f
        var runStyle = ""
        var runColor = 0
        fun flush(end: Float) {
            if (runStart < 0f || end <= runStart) {
                runStart = -1f
                return
            }
            val start = runStart
            val base = (runColor and 0x00FFFFFF)
            when (runStyle) {
                "underline", "wavy", "strike" -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 2f.dpToPx()
                    paint.color = base or (0xFF shl 24)
                    when (runStyle) {
                        "strike" -> {
                            val y = height * 0.55f
                            canvas.drawLine(start, y, end, y, paint)
                        }

                        "wavy" -> {
                            val baseY = height - 2f.dpToPx()
                            val path = Path().apply { moveTo(start, baseY) }
                            var x = start
                            var upwards = true
                            val step = 5f.dpToPx()
                            while (x < end) {
                                val next = (x + step).coerceAtMost(end)
                                path.quadTo(
                                    (x + next) / 2f,
                                    baseY + if (upwards) -2f.dpToPx() else 2f.dpToPx(),
                                    next,
                                    baseY
                                )
                                upwards = !upwards
                                x = next
                            }
                            canvas.drawPath(path, paint)
                        }

                        else -> canvas.drawLine(start, height, end, height, paint)
                    }
                    paint.style = Paint.Style.FILL
                }

                else -> {
                    paint.color = base or (0x3D shl 24)
                    canvas.drawRect(start, 0f, end, height, paint)
                }
            }
            runStart = -1f
        }
        var pos = chapterPosition
        for (index in columns.indices) {
            val column = columns[index]
            val charCount = (column as? io.legado.app.ui.book.read.page.entities.column.TextBaseColumn)?.charData?.length ?: 1
            val charPos = pos
            pos += charCount
            val hit = highlights.firstOrNull { charPos >= it.start && charPos < it.end }
            if (hit == null) {
                flush(if (runStart >= 0f) column.start else 0f)
                continue
            }
            val style = hit.style
            val color = if (hit.color != 0) hit.color else ReadBookConfig.textAccentColor
            if (runStart < 0f) {
                runStart = column.start
                runStyle = style
                runColor = color
            } else if (runStyle != style || runColor != color) {
                flush(column.start)
                runStart = column.start
                runStyle = style
                runColor = color
            }
        }
        if (runStart >= 0f) {
            val last = columns.lastOrNull()
            if (last != null) flush(last.end)
        }
        PaintPool.recycle(paint)
        // 有批注的划线终点画一颗小圆点气泡（参考 ng 的 ReadNoteMarkerStyle）
        highlights.forEach { range ->
            if (!range.hasNote) return@forEach
            if (range.end <= chapterPosition || range.end > chapterPosition + charSize) return@forEach
            var markerX = lineEnd + 4f.dpToPx()
            var pos = chapterPosition
            for (column in columns) {
                val charCount =
                    (column as? io.legado.app.ui.book.read.page.entities.column.TextBaseColumn)
                        ?.charData?.length ?: 1
                if (range.end in (pos + 1)..(pos + charCount)) {
                    markerX = column.end + 5f.dpToPx()
                    break
                }
                pos += charCount
            }
            val markerPaint = PaintPool.obtain()
            markerPaint.isAntiAlias = true
            markerPaint.style = Paint.Style.FILL
            val base = if (range.color != 0) range.color else ReadBookConfig.textAccentColor
            markerPaint.color = (base and 0x00FFFFFF) or (0xFF shl 24)
            val radius = 3.dpToPx().toFloat()
            canvas.drawCircle(
                markerX + radius,
                lineBottom - radius - 1f.dpToPx(),
                radius,
                markerPaint
            )
            PaintPool.recycle(markerPaint)
        }
    }

    /** 规则命中后的结构化底色 / 圆角边框：相邻同款列合并成一整条再画，逐字画会露出接缝。 */
    private fun drawNativeHighlightBands(canvas: Canvas) {
        if (columns.none { (it as? TextHtmlColumn)?.nativeStyle?.hasBand == true }) return
        val paint = PaintPool.obtain()
        forEachNativeRun({ it.hasBand }) { start, end, draw ->
            NativeHighlightRender.drawBand(
                canvas,
                RectF(start, 0f, end, height),
                draw,
                paint,
            )
        }
        PaintPool.recycle(paint)
    }

    /** 规则命中后的原生背景图（平铺/拉伸/裁切/九宫格）。 */
    private fun drawNativeHighlightImages(canvas: Canvas) {
        if (columns.none { (it as? TextHtmlColumn)?.nativeStyle?.hasImage == true }) return
        val paint = PaintPool.obtain()
        forEachNativeRun({ it.hasImage }) { start, end, draw ->
            val bitmap = NativeHighlightRender.loadBitmap(draw.bgImageId)
            if (bitmap != null) {
                val inset = if (draw.bgImageFit == 3) 0f else 1f.dpToPx()
                val rect = if (draw.bgImageFit == 3) {
                    RectF(start - 3f.dpToPx(), 0f, end + 3f.dpToPx(), height)
                } else {
                    RectF(start, inset, end, height - inset)
                }
                if (rect.width() > 0f && rect.height() > 0f) {
                    NativeHighlightRender.drawBackgroundImage(canvas, bitmap, rect, draw, paint)
                    if (draw.bgImageFit == 3) {
                        NativeHighlightRender.drawBackgroundImage(
                            canvas, bitmap, rect, draw, paint, frameOnly = true
                        )
                    }
                }
            }
        }
        PaintPool.recycle(paint)
    }

    /** 规则命中后的原生画线：实线/虚线/波浪/双线/SVG。 */
    private fun drawNativeHighlightUnderlines(canvas: Canvas) {
        if (columns.none { (it as? TextHtmlColumn)?.nativeStyle?.hasUnderline == true }) return
        val paint = PaintPool.obtain()
        forEachNativeRun({ it.hasUnderline }) { start, end, draw ->
            val y = height + draw.underlineOffset.dpToPx()
            NativeHighlightRender.drawStyledUnderline(
                canvas, start, end, y, draw,
                draw.underlineColor ?: ReadBookConfig.textColor, paint
            )
        }
        PaintPool.recycle(paint)
    }

    /** 把相邻、同一样式的列合并成一段再画，避免断线/接缝。 */
    private fun forEachNativeRun(
        predicate: (NativeHighlightDraw) -> Boolean,
        block: (Float, Float, NativeHighlightDraw) -> Unit,
    ) {
        var runStart = 0f
        var runEnd = 0f
        var current: NativeHighlightDraw? = null
        fun flush() {
            val draw = current ?: return
            if (predicate(draw) && runEnd > runStart) block(runStart, runEnd, draw)
            current = null
        }
        for (column in columns) {
            val draw = (column as? TextHtmlColumn)?.nativeStyle
            if (draw != null && draw == current) {
                runEnd = column.end
            } else {
                flush()
                if (draw != null) {
                    runStart = column.start
                    runEnd = column.end
                    current = draw
                }
            }
        }
        flush()
    }

    /**
     * 绘制下划线
     */
    private fun drawUnderline(canvas: Canvas, underlineMode: Int) {
        if (underlineMode !in 1..2) return
        val distance = (ChapterProvider.lineSpacingExtra * 10 - 11).coerceIn(-1f, 10f)
        val lineY = height + distance.dpToPx()
        val paint = PaintPool.obtain()
        paint.isAntiAlias = true
        paint.color = ReadBookConfig.textAccentColor
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.BUTT
        paint.strokeWidth = ReadBookConfig.underlineStrokeWidth.dpToPx()
        if (underlineMode == 2) {
            paint.pathEffect = underlineDashPathEffect(
                ReadBookConfig.underlineDashLength.dpToPx()
            )
        }
        try {
            canvas.drawLine(
                lineStart + indentWidth,
                lineY,
                lineEnd,
                lineY,
                paint
            )
        } finally {
            PaintPool.recycle(paint)
        }
    }

    fun checkFastDraw(): Boolean {
        if (!AppConfig.optimizeRender || exceed || !onlyTextColumn || textPage.isMsgPage) {
            return false
        }
        if (wordSpacing != 0f && (!atLeastApi26 || !wordSpacingWorking)) {
            return false
        }
        return searchResultColumnCount == 0
    }

    fun invalidate() {
        invalidateSelf()
        textPage.invalidate()
    }

    fun invalidateSelf() {
        canvasRecorder.invalidate()
    }

    fun recycleRecorder() {
        canvasRecorder.recycle()
    }

    @SuppressLint("NewApi")
    companion object {
        val emptyTextLine = TextLine()
        private val atLeastApi26 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        val atLeastApi28 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        private val atLeastApi35 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
        private var cachedUnderlineDashLengthPx = Float.NaN
        private var cachedUnderlineDashPathEffect: DashPathEffect? = null

        private fun underlineDashPathEffect(dashLengthPx: Float): DashPathEffect {
            if (cachedUnderlineDashLengthPx != dashLengthPx || cachedUnderlineDashPathEffect == null) {
                cachedUnderlineDashLengthPx = dashLengthPx
                cachedUnderlineDashPathEffect = DashPathEffect(
                    floatArrayOf(dashLengthPx, dashLengthPx),
                    0f
                )
            }
            return checkNotNull(cachedUnderlineDashPathEffect)
        }

        private val wordSpacingWorking by lazy {
            // issue 3785 3846
            val paint = PaintPool.obtain()
            val text = "一二 三"
            val width1 = paint.measureText(text)
            try {
                paint.wordSpacing = 10f
                val width2 = paint.measureText(text)
                width2 - width1 == 10f
            } catch (e: NoSuchMethodError) {
                false
            } finally {
                PaintPool.recycle(paint)
            }
        }
    }

}
