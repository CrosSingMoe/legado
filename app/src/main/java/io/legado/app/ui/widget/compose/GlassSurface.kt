package io.legado.app.ui.widget.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.legado.app.lib.theme.AppSurfaceTokens
import kotlin.math.min

/**
 * 轻量 NG 玻璃面板：半透明底 + 顶部高光 + 强调色辉光 + 描边 + 阴影。
 * 不依赖 NG 主题体系，直接吃现有 AppDialogStyle，所以全局弹窗/阅读菜单都能共用。
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    style: AppDialogStyle,
    shape: Shape = RoundedCornerShape(style.panelRadius),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    showShadow: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = style.surface
    val topColor = lerpColor(base, Color.White, 0.10f).copy(alpha = base.alpha)
    val bottomColor = lerpColor(base, Color.Black, 0.04f).copy(alpha = base.alpha)
    val glow = style.accent.copy(alpha = if (base.luminance() < 0.5f) 0.16f else 0.10f)
    val gloss = Color.White.copy(alpha = if (base.luminance() < 0.5f) 0.12f else 0.08f)
    val highlight = Color.White.copy(alpha = if (base.luminance() < 0.5f) 0.26f else 0.38f)

    Box(
        modifier = modifier
            .then(
                if (showShadow) {
                    Modifier.shadow(
                        elevation = AppSurfaceTokens.DialogShadowDp.dp,
                        shape = shape,
                        clip = false
                    )
                } else Modifier
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .drawWithCache {
                val stroke = AppSurfaceTokens.BorderWidthDp.dp.toPx()
                val highlightWidth = 1.dp.toPx()
                val glowRadius = min(size.width, size.height) * 0.9f
                val radius = style.panelRadius.toPx()
                onDrawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(glow, Color.Transparent),
                            center = Offset(0f, 0f),
                            radius = glowRadius
                        )
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(gloss, Color.Transparent),
                            startY = 0f,
                            endY = size.height * 0.42f
                        )
                    )
                    drawRoundRect(
                        color = style.stroke,
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = stroke)
                    )
                    drawLine(
                        color = highlight,
                        start = Offset(size.width * 0.12f, stroke / 2f),
                        end = Offset(size.width * 0.88f, stroke / 2f),
                        strokeWidth = highlightWidth
                    )
                }
            }
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

private fun Color.luminance(): Float = 0.299f * red + 0.587f * green + 0.114f * blue

private fun lerpColor(start: Color, stop: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (stop.red - start.red) * t,
        green = start.green + (stop.green - start.green) * t,
        blue = start.blue + (stop.blue - start.blue) * t,
        alpha = start.alpha + (stop.alpha - start.alpha) * t
    )
}
