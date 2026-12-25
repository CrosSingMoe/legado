package io.legado.app.ui.widget.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.themeSearchFieldBackgroundColorOrDefault
import io.legado.app.lib.theme.themeSearchFieldBackgroundColorOrNull

/**
 * 全应用统一的搜索栏。
 *
 * 视觉规范对齐「书源管理」页：38dp 高、18dp 放大镜、14sp 文本、12dp 圆角。
 * 颜色和边框跟随「界面管理 → 编辑界面 → 搜索框」：
 *  - 搜索框底色：主题里的 searchFieldBackgroundColor，没设就用列表行底色
 *  - 边框：主题 searchBorder 开关
 *  - 圆角：UiCorner.searchRadius（跟随界面圆角缩放）
 */
@Composable
fun AppSearchField(
    query: String,
    hint: String,
    palette: AppSettingPalette,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val signature = palette.themeSignature
    val customBg = remember(context, signature) {
        context.themeSearchFieldBackgroundColorOrNull()
    }
    val backgroundColor = run {
        val base = customBg ?: palette.row
        // 搜索栏不透明度：0~100，和界面不透明度相乘
        val factor = AppConfig.searchFieldAlpha.coerceIn(0, 100) / 100f
        val alpha = (((base ushr 24) / 255f) * factor * 255).toInt().coerceIn(0, 255)
        (base and 0x00FFFFFF) or (alpha shl 24)
    }
    val radiusPx = remember(context, signature) { UiCorner.searchRadius(12f) }
    val radius = with(density) { radiusPx.toDp() }
    val shape = RoundedCornerShape(radius)
    val showBorder = AppConfig.searchBorder
    val borderColor = palette.border?.let { Color(it) }
        ?: palette.secondaryText.copy(alpha = 0.28f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(shape)
            .background(Color(backgroundColor))
            .then(
                if (showBorder) Modifier.border(1.dp, borderColor, shape) else Modifier
            )
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_search),
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        if (readOnly || onClick != null) {
            Text(
                text = hint,
                modifier = Modifier.weight(1f),
                color = palette.secondaryText,
                fontSize = 14.sp,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = palette.primaryText,
                    fontSize = 14.sp,
                    fontFamily = palette.bodyFontFamily
                ),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier.weight(1f),
                decorationBox = { innerTextField ->
                    Box {
                        if (query.isBlank()) {
                            Text(
                                text = hint,
                                color = palette.secondaryText,
                                fontSize = 14.sp,
                                fontFamily = palette.bodyFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )
            if (query.isNotEmpty()) {
                AppManagementIconAction(
                    iconRes = R.drawable.ic_baseline_close,
                    contentDescription = null,
                    tint = palette.secondaryText,
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        trailingContent?.invoke(this)
    }
}
