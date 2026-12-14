package io.legado.app.ui.config

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import io.legado.app.lib.theme.NineSliceDrawer
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 9-Slice 切片编辑器：可视化拖拽选择可拉伸区域，支持拉伸模式与实时预览。
 */
@Composable
fun NineSliceEditor(
    imagePath: String?,
    left: Float,
    right: Float,
    top: Float,
    bottom: Float,
    stretchMode: String,
    onLeft: (Float) -> Unit,
    onRight: (Float) -> Unit,
    onTop: (Float) -> Unit,
    onBottom: (Float) -> Unit,
    onStretchMode: (String) -> Unit,
    onReset: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dialogStyle: AppDialogStyle = rememberAppDialogStyle()
) {
    val bitmap: ImageBitmap? = remember(imagePath) { loadBitmap(imagePath) }
    val accent = dialogStyle.accent
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("9-Slice 拉伸", color = dialogStyle.primaryText, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            Text(
                "✕", color = dialogStyle.primaryText, fontSize = 20.sp,
                modifier = Modifier.padding(8.dp).pointerInput(Unit) { detectTapGestures { onDismiss() } }
            )
        }
        Spacer(Modifier.height(6.dp))
        Text("拖拽绿线选择允许拉伸的原图区域", color = dialogStyle.secondaryText, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("拉伸模式", color = dialogStyle.primaryText, fontSize = 15.sp)
            Spacer(Modifier.weight(1f))
            ModeChip("全部", stretchMode == NineSliceDrawer.MODE_ALL, accent, dialogStyle) {
                onStretchMode(NineSliceDrawer.MODE_ALL)
            }
            ModeChip("水平", stretchMode == NineSliceDrawer.MODE_HORIZONTAL, accent, dialogStyle) {
                onStretchMode(NineSliceDrawer.MODE_HORIZONTAL)
            }
            ModeChip("垂直", stretchMode == NineSliceDrawer.MODE_VERTICAL, accent, dialogStyle) {
                onStretchMode(NineSliceDrawer.MODE_VERTICAL)
            }
        }
        Spacer(Modifier.height(12.dp))

        if (bitmap != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                NineSliceImageEditor(
                    image = bitmap,
                    left = left, right = right, top = top, bottom = bottom,
                    onLeft = onLeft, onRight = onRight, onTop = onTop, onBottom = onBottom
                )
                Spacer(Modifier.height(10.dp))
                Text("预览", color = dialogStyle.secondaryText, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                NineSlicePreview(
                    image = bitmap,
                    left = left, right = right, top = top, bottom = bottom,
                    stretchMode = stretchMode
                )
                Spacer(Modifier.height(8.dp))
                SliceSlider("左切线", left, dialogStyle) { onLeft(it) }
                SliceSlider("右切线", right, dialogStyle) { onRight(it) }
                SliceSlider("上切线", top, dialogStyle) { onTop(it) }
                SliceSlider("下切线", bottom, dialogStyle) { onBottom(it) }
            }
        } else {
            Text("无法加载图片", color = dialogStyle.danger)
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionChip("重置", dialogStyle.secondaryText, dialogStyle) { onReset() }
            Spacer(Modifier.weight(1f))
            ActionChip("取消", dialogStyle.secondaryText, dialogStyle) { onDismiss() }
            ActionChip("确定", accent, dialogStyle) { onConfirm() }
        }
    }
}

/** 单条切线的百分比滑块（0~90%）。 */
@Composable
private fun SliceSlider(label: String, value: Float, style: AppDialogStyle, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = style.primaryText, fontSize = 13.sp, modifier = Modifier.widthIn(min = 56.dp))
        androidx.compose.material3.Slider(
            value = value.coerceIn(0f, 0.9f),
            onValueChange = { onChange((it * 100f).roundToInt() / 100f) },
            valueRange = 0f..0.9f,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
        )
        Text("${(value * 100).roundToInt()}%", color = style.secondaryText, fontSize = 12.sp,
            modifier = Modifier.widthIn(min = 34.dp))
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, accent: Color, style: AppDialogStyle, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (selected) style.onAccent else style.secondaryText,
        fontSize = 13.sp,
        modifier = Modifier
            .padding(start = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent else style.fieldSurface)
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .pointerInput(Unit) { detectTapGestures { onClick() } }
    )
}

@Composable
private fun ActionChip(label: String, color: Color, style: AppDialogStyle, onClick: () -> Unit) {
    Text(
        text = label,
        color = color,
        fontSize = 15.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(style.fieldSurface)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .pointerInput(Unit) { detectTapGestures { onClick() } }
    )
}

@Composable
private fun NineSliceImageEditor(
    image: ImageBitmap,
    left: Float, right: Float, top: Float, bottom: Float,
    onLeft: (Float) -> Unit, onRight: (Float) -> Unit,
    onTop: (Float) -> Unit, onBottom: (Float) -> Unit
) {
    var boxW by remember { mutableStateOf(1f) }
    var boxH by remember { mutableStateOf(1f) }
    // 当前正在拖拽的线：0=无 1=左 2=右 3=上 4=下
    var draggingLine by remember { mutableStateOf(0) }
    val ratio = image.width.toFloat() / image.height.toFloat()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height((150 * ratio.coerceIn(0.6f, 2.0f)).dp.coerceAtMost(150.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFF0F0F0))
            .onSizeChanged { boxW = it.width.toFloat().coerceAtLeast(1f); boxH = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(boxW, boxH) {
                detectDragGestures(
                    onDragStart = { pos ->
                        // 换算到图片实际显示区域的相对坐标
                        val imgRatio = image.width.toFloat() / image.height.toFloat()
                        val boxRatio = boxW / boxH
                        val dispW: Float
                        val dispH: Float
                        if (imgRatio > boxRatio) { dispW = boxW; dispH = boxW / imgRatio }
                        else { dispH = boxH; dispW = boxH * imgRatio }
                        val offX = (boxW - dispW) / 2f
                        val offY = (boxH - dispH) / 2f
                        val x = (pos.x - offX) / dispW
                        val y = (pos.y - offY) / dispH
                        val dl = abs(x - left)
                        val dr = abs(x - (1f - right))
                        val dt = abs(y - top)
                        val db = abs(y - (1f - bottom))
                        val threshold = 0.08f
                        draggingLine = when (minOf(dl, dr, dt, db)) {
                            dl -> if (dl <= threshold) 1 else 0
                            dr -> if (dr <= threshold) 2 else 0
                            dt -> if (dt <= threshold) 3 else 0
                            else -> if (db <= threshold) 4 else 0
                        }
                    },
                    onDragEnd = { draggingLine = 0 },
                    onDragCancel = { draggingLine = 0 }
                ) { change, _ ->
                    if (draggingLine == 0) return@detectDragGestures
                    val imgRatio = image.width.toFloat() / image.height.toFloat()
                    val boxRatio = boxW / boxH
                    val dispW: Float
                    val dispH: Float
                    if (imgRatio > boxRatio) { dispW = boxW; dispH = boxW / imgRatio }
                    else { dispH = boxH; dispW = boxH * imgRatio }
                    val offX = (boxW - dispW) / 2f
                    val offY = (boxH - dispH) / 2f
                    val x = ((change.position.x - offX) / dispW).coerceIn(0f, 1f)
                    val y = ((change.position.y - offY) / dispH).coerceIn(0f, 1f)
                    // 吸附到 0.5% 精度，拖得稳
                    fun snap(v: Float) = (v * 200f).roundToInt() / 200f
                    when (draggingLine) {
                        1 -> onLeft(snap(x.coerceIn(0f, 0.9f)))
                        2 -> onRight(snap((1f - x).coerceIn(0f, 0.9f)))
                        3 -> onTop(snap(y.coerceIn(0f, 0.9f)))
                        4 -> onBottom(snap((1f - y).coerceIn(0f, 0.9f)))
                    }
                }
            }
    ) {
        Image(
            bitmap = image,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            // 计算图片 Fit 后在实际框内的显示区域
            val boxRatio = w / h
            val imgRatio = image.width.toFloat() / image.height.toFloat()
            val dispW: Float
            val dispH: Float
            if (imgRatio > boxRatio) {
                dispW = w; dispH = w / imgRatio
            } else {
                dispH = h; dispW = h * imgRatio
            }
            val offX = (w - dispW) / 2f
            val offY = (h - dispH) / 2f
            val lx = offX + left * dispW
            val rx = offX + (1f - right) * dispW
            val ty = offY + top * dispH
            val by = offY + (1f - bottom) * dispH
            val green = Color(0xFF4CAF50)
            val orange = Color(0xFFFF9800)
            // 可拉伸区
            drawRect(green.copy(alpha = 0.18f), Offset(lx, ty), Size((rx - lx).coerceAtLeast(0f), (by - ty).coerceAtLeast(0f)))
            // 四条线（拖动中的高亮）
            val leftColor = if (draggingLine == 1) orange else green
            val rightColor = if (draggingLine == 2) orange else green
            val topColor = if (draggingLine == 3) orange else green
            val bottomColor = if (draggingLine == 4) orange else green
            drawLine(leftColor, Offset(lx, 0f), Offset(lx, h), strokeWidth = 3f)
            drawLine(rightColor, Offset(rx, 0f), Offset(rx, h), strokeWidth = 3f)
            drawLine(topColor, Offset(0f, ty), Offset(w, ty), strokeWidth = 3f)
            drawLine(bottomColor, Offset(0f, by), Offset(w, by), strokeWidth = 3f)
            // 拖拽点
            listOf(Offset(lx, ty) to leftColor, Offset(rx, ty) to rightColor,
                Offset(lx, by) to leftColor, Offset(rx, by) to rightColor).forEach { (p, c) ->
                drawCircle(c, radius = 7f, center = p)
                drawCircle(Color.White, radius = 4f, center = p)
            }
        }
    }
}

@Composable
private fun NineSlicePreview(
    image: ImageBitmap,
    left: Float, right: Float, top: Float, bottom: Float,
    stretchMode: String
) {
    val androidBitmap: Bitmap = remember(image) { image.asAndroidBitmap() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFFAFAFA))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            val rect = android.graphics.RectF(8f, 8f, size.width - 8f, size.height - 8f)
            drawIntoCanvas { c ->
                NineSliceDrawer.draw(
                    c.nativeCanvas, androidBitmap, rect, paint,
                    left = left, right = right, top = top, bottom = bottom,
                    stretchMode = stretchMode
                )
            }
        }
    }
}

private fun loadBitmap(path: String?): ImageBitmap? {
    if (path.isNullOrBlank()) return null
    val file = File(path)
    if (!file.isFile) return null
    return runCatching {
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
    }.getOrNull()
}