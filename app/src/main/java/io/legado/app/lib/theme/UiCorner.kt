package io.legado.app.lib.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.utils.stackBlur
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.utils.BitmapUtils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import splitties.init.appCtx
import java.io.File

object UiCorner {

    private var panelBitmapKey: String? = null
    private var panelBitmap: Bitmap? = null

    fun scale(): Float {
        return AppConfig.uiCornerScale.coerceIn(0f, 3f)
    }

    fun panelRadius(context: Context): Float {
        return context.resources.getDimension(R.dimen.ui_panel_radius) * scale()
    }

    fun actionRadius(context: Context): Float {
        return context.resources.getDimension(R.dimen.ui_action_radius) * scale()
    }

    fun scaledDp(value: Float): Float {
        return value.dpToPx() * scale()
    }

    fun searchRadius(value: Float): Float {
        return if (AppConfig.uiCornerSearchFollow) {
            scaledDp(value)
        } else {
            value.dpToPx()
        }
    }

    fun replyRadius(value: Float): Float {
        return if (AppConfig.uiCornerReplyFollow) {
            scaledDp(value)
        } else {
            value.dpToPx()
        }
    }

    fun effectMode(): String = "solid"

    fun layoutAlpha(): Float {
        return AppConfig.uiLayoutAlpha.coerceIn(0, 100) / 100f
    }

    fun surfaceColor(color: Int, pressed: Boolean = false): Int {
        // 卡片色自身带的透明度要保留，再乘界面不透明度；以前是直接覆盖，
        // 结果主题里调过的卡片透明度被「界面不透明度」抹平了。
        val baseAlpha = (color ushr 24) / 255f
        val factor = (layoutAlpha() + if (pressed) 0.08f else 0f).coerceIn(0f, 1f)
        val alpha = (baseAlpha * factor * 255).toInt().coerceIn(0, 255)
        return ColorUtils.setAlphaComponent(color, alpha)
    }

    fun effectStrokeColor(color: Int): Int {
        val base = if (ColorUtils.calculateLuminance(color) > 0.5) Color.BLACK else Color.WHITE
        val alpha = 0.10f
        return ColorUtils.setAlphaComponent(base, (alpha.coerceIn(0f, 0.5f) * 255).toInt())
    }

    private fun roundedColor(color: Int, radius: Float, pressed: Boolean, transparent: Boolean): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(if (transparent) surfaceColor(color, pressed) else color)
        }
    }

    fun rounded(color: Int, radius: Float): GradientDrawable {
        return roundedColor(color, radius, false, true)
    }

    fun opaqueRounded(color: Int, radius: Float): GradientDrawable {
        return roundedColor(color, radius, false, false)
    }

    fun panelRounded(context: Context, color: Int, radius: Float): Drawable {
        val border = panelBorderColor(context)
        val base = if (border != null) {
            roundedStroke(color, radius, 1.dpToPx(), border)
        } else {
            rounded(color, radius)
        }
        val image = panelImageDrawable(context, radius)
        if (image == null) {
            return base
        }
        if (border == null) {
            return LayerDrawable(arrayOf(base, image))
        }
        return LayerDrawable(
            arrayOf(
                base,
                image,
                strokeOnly(radius, 1.dpToPx(), border)
            )
        )
    }

    fun panelRoundedStroke(
        context: Context,
        color: Int,
        radius: Float,
        strokeWidth: Int,
        strokeColor: Int
    ): Drawable {
        val border = applyPanelBorderAlpha(context, strokeColor)
        val base = roundedStroke(color, radius, strokeWidth, border)
        val image = panelImageDrawable(context, radius) ?: return base
        return LayerDrawable(arrayOf(base, image, strokeOnly(radius, strokeWidth, border)))
    }

    fun panelInsetStrokeDrawable(
        context: Context,
        color: Int,
        radius: Float
    ): Drawable {
        return PanelInsetStrokeDrawable(
            color = surfaceColor(color),
            radius = radius,
            panelImage = panelImageDrawable(context, radius),
            strokeColor = panelBorderColor(context)
        )
    }

    fun panelImageDrawable(
        context: Context,
        radius: Float,
        alphaMultiplier: Float = 1f
    ): Drawable? {
        val path = context.getPrefString(
            if (AppConfig.isNightTheme) PreferKey.panelBgImageN else PreferKey.panelBgImage
        )
        val bitmap = loadPanelBitmap(path) ?: return null
        val mode = context.getPrefString(
            if (AppConfig.isNightTheme) PreferKey.panelBgScaleTypeN else PreferKey.panelBgScaleType
        ) ?: ThemeConfig.PANEL_BG_CROP
        val night = AppConfig.isNightTheme
        fun slice(key: String, keyN: String, def: Float): Float =
            context.getPrefString(if (night) keyN else key)?.toFloatOrNull() ?: def
        val imageAlpha = context.getPrefInt(
            if (night) PreferKey.panelBgAlphaN else PreferKey.panelBgAlpha, 100
        ).coerceIn(0, 100)
        val blurStrength = context.getPrefInt(
            if (night) PreferKey.panelBgBlurN else PreferKey.panelBgBlur, 0
        ).coerceIn(0, 25)
        val finalBitmap = if (blurStrength > 0) {
            runCatching { bitmap.stackBlur(blurStrength) }.getOrDefault(bitmap)
        } else bitmap
        return RoundedBitmapDrawable(
            bitmap = finalBitmap,
            radius = radius,
            fitInside = mode == ThemeConfig.PANEL_BG_FIT,
            alphaMultiplier = alphaMultiplier,
            nineSlice = mode == ThemeConfig.PANEL_BG_NINE_SLICE,
            imageAlpha = imageAlpha / 100f,
            sliceLeft = slice(PreferKey.panelNineSliceLeft, PreferKey.panelNineSliceLeftN, 1f / 3f),
            sliceRight = slice(PreferKey.panelNineSliceRight, PreferKey.panelNineSliceRightN, 1f / 3f),
            sliceTop = slice(PreferKey.panelNineSliceTop, PreferKey.panelNineSliceTopN, 1f / 3f),
            sliceBottom = slice(PreferKey.panelNineSliceBottom, PreferKey.panelNineSliceBottomN, 1f / 3f),
            sliceStretch = context.getPrefString(
                if (night) PreferKey.panelNineSliceStretchN else PreferKey.panelNineSliceStretch
            ) ?: NineSliceDrawer.MODE_ALL
        )
    }

    /** 按指定图片路径构建卡片壁纸（编辑页预览用，不读全局偏好）。 */
    fun panelImageForPath(
        path: String?,
        radius: Float,
        fitInside: Boolean = false
    ): Drawable? {
        val bitmap = loadPanelBitmap(path) ?: return null
        return RoundedBitmapDrawable(bitmap, radius, fitInside)
    }

    fun warmPanelBitmap(context: Context = appCtx) {
        val path = context.getPrefString(
            if (AppConfig.isNightTheme) PreferKey.panelBgImageN else PreferKey.panelBgImage
        )
        loadPanelBitmap(path)
    }

    fun roundedStroke(color: Int, radius: Float, strokeWidth: Int, strokeColor: Int): GradientDrawable {
        return rounded(color, radius).apply {
            setStroke(strokeWidth, strokeColor)
        }
    }

    fun strokeOnly(radius: Float, strokeWidth: Int, strokeColor: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(Color.TRANSPARENT)
            setStroke(strokeWidth, strokeColor)
        }
    }

    fun opaqueRoundedStroke(color: Int, radius: Float, strokeWidth: Int, strokeColor: Int): GradientDrawable {
        return opaqueRounded(color, radius).apply {
            setStroke(strokeWidth, strokeColor)
        }
    }

    fun actionSelector(defaultColor: Int, pressedColor: Int, radius: Float): StateListDrawable {
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), roundedColor(pressedColor, radius, true, false))
            addState(intArrayOf(android.R.attr.state_selected), roundedColor(pressedColor, radius, true, false))
            addState(intArrayOf(), opaqueRounded(defaultColor, radius))
        }
    }

    fun actionStrokeSelector(
        defaultColor: Int,
        pressedColor: Int,
        radius: Float,
        strokeWidth: Int,
        strokeColor: Int
    ): StateListDrawable {
        return StateListDrawable().apply {
            addState(
                intArrayOf(android.R.attr.state_pressed),
                roundedColor(pressedColor, radius, true, false).apply {
                    setStroke(strokeWidth, strokeColor)
                }
            )
            addState(
                intArrayOf(android.R.attr.state_selected),
                roundedColor(pressedColor, radius, true, false).apply {
                    setStroke(strokeWidth, strokeColor)
                }
            )
            addState(intArrayOf(), opaqueRoundedStroke(defaultColor, radius, strokeWidth, strokeColor))
        }
    }

    fun loadPanelBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank() || path.startsWith("http", ignoreCase = true)) {
            panelBitmapKey = null
            panelBitmap = null
            return null
        }
        val file = File(path)
        if (!file.exists()) {
            panelBitmapKey = null
            panelBitmap = null
            return null
        }
        val key = "${file.absolutePath}:${file.length()}:${file.lastModified()}"
        panelBitmap?.takeIf { panelBitmapKey == key && !it.isRecycled }?.let { return it }
        return kotlin.runCatching {
            BitmapUtils.decodeBitmap(file.absolutePath, 1080, 1080)
        }.getOrNull()?.also {
            panelBitmapKey = key
            panelBitmap = it
        }
    }

    fun panelBorderColor(context: Context): Int? {
        val key = if (AppConfig.isNightTheme) PreferKey.panelBorderColorN else PreferKey.panelBorderColor
        val value = context.getPrefString(key)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { applyPanelBorderAlpha(context, value.toColorInt()) }.getOrNull()
    }

    fun panelBorderAlpha(context: Context): Int {
        val key = if (AppConfig.isNightTheme) PreferKey.panelBorderAlphaN else PreferKey.panelBorderAlpha
        return context.getPrefInt(key, 100).coerceIn(0, 100)
    }

    private fun applyPanelBorderAlpha(context: Context, color: Int): Int {
        val alpha = panelBorderAlpha(context) * 255 / 100
        return ColorUtils.setAlphaComponent(color, alpha.coerceIn(0, 255))
    }

    class RoundedBitmapDrawable(
        private val bitmap: Bitmap,
        private val radius: Float,
        private val fitInside: Boolean,
        alphaMultiplier: Float = 1f,
        private val nineSlice: Boolean = false,
        private val imageAlpha: Float = 1f,
        private val sliceLeft: Float = 1f / 3f,
        private val sliceRight: Float = 1f / 3f,
        private val sliceTop: Float = 1f / 3f,
        private val sliceBottom: Float = 1f / 3f,
        private val sliceStretch: String = NineSliceDrawer.MODE_ALL
    ) : Drawable() {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            alpha = (layoutAlpha() * alphaMultiplier.coerceIn(1f, 4f) * imageAlpha.coerceIn(0f, 1f) * 255).toInt().coerceIn(0, 255)
        }
        private val rect = RectF()
        private val matrix = Matrix()
        private val path = Path()
        private val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = paint.alpha }

        override fun draw(canvas: Canvas) {
            val bounds = bounds
            if (bounds.isEmpty) return
            rect.set(bounds)
            if (nineSlice) {
                path.reset()
                path.addRoundRect(rect, radius, radius, Path.Direction.CW)
                val save = canvas.save()
                canvas.clipPath(path)
                slicePaint.alpha = paint.alpha
                slicePaint.colorFilter = paint.colorFilter
                NineSliceDrawer.draw(
                    canvas, bitmap, rect, slicePaint,
                    left = sliceLeft, right = sliceRight, top = sliceTop, bottom = sliceBottom,
                    stretchMode = sliceStretch
                )
                canvas.restoreToCount(save)
                return
            }
            val scale = if (fitInside) {
                minOf(bounds.width() / bitmap.width.toFloat(), bounds.height() / bitmap.height.toFloat())
            } else {
                maxOf(bounds.width() / bitmap.width.toFloat(), bounds.height() / bitmap.height.toFloat())
            }
            val dx = bounds.left + (bounds.width() - bitmap.width * scale) / 2f
            val dy = bounds.top + (bounds.height() - bitmap.height * scale) / 2f
            matrix.reset()
            matrix.setScale(scale, scale)
            matrix.postTranslate(dx, dy)
            paint.shader?.setLocalMatrix(matrix)
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
            slicePaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
            slicePaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class PanelInsetStrokeDrawable(
        color: Int,
        private val radius: Float,
        private val panelImage: Drawable?,
        strokeColor: Int?
    ) : Drawable() {

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
        private val strokePaint = strokeColor?.let {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1f
                this.color = it
            }
        }
        private val rect = RectF()

        override fun draw(canvas: Canvas) {
            val bounds = bounds
            if (bounds.isEmpty) return
            val strokeInset = 0.5f
            rect.set(
                bounds.left + strokeInset,
                bounds.top + strokeInset,
                bounds.right - strokeInset,
                bounds.bottom - strokeInset
            )
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
            panelImage?.let {
                it.bounds = bounds
                it.draw(canvas)
            }
            strokePaint?.let {
                canvas.drawRoundRect(rect, radius, radius, it)
            }
        }

        override fun setAlpha(alpha: Int) {
            fillPaint.alpha = alpha
            strokePaint?.alpha = alpha
            panelImage?.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            fillPaint.colorFilter = colorFilter
            strokePaint?.colorFilter = colorFilter
            panelImage?.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
