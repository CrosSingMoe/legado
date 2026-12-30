package io.legado.app.ui.about

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.TopBarConfig
import io.legado.app.ui.widget.compose.MainTopBarBackdrop
import io.legado.app.ui.widget.compose.MainTopBarMetrics
import io.legado.app.ui.widget.compose.rememberAppSettingPalette
import io.legado.app.ui.widget.compose.titleRowHeight
import io.legado.app.ui.widget.compose.titleRowTopPadding

data class ReadRecordTopBarState(
    val title: String = "",
    val month: Int = 1,
    val day: Int = 1,
    val daysInMonth: Int = 31,
    val expanded: Boolean = false
)

/**
 * 阅读统计（阅读记录）页顶栏：和其它主界面页签同款 Compose 顶栏
 * （MainTopBarBackdrop + 标题行 20sp + 顶栏设置），下面挂月份 / 日期标签。
 */
@Composable
fun ReadRecordTopBar(
    state: ReadRecordTopBarState,
    tick: Int,
    onYearClick: () -> Unit,
    onMoreClick: () -> Unit,
    onMonthClick: (Int) -> Unit,
    onDayClick: (Int) -> Unit
) {
    val context = LocalContext.current
    val palette = rememberAppSettingPalette()
    val topBarConfig = remember(tick) {
        TopBarConfig.currentConfig(context, AppConfig.isNightTheme)
    }
    MainTopBarBackdrop(
        config = topBarConfig,
        defaultColor = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(
                    start = MainTopBarMetrics.HorizontalPadding,
                    end = MainTopBarMetrics.HorizontalPadding,
                    top = topBarConfig.titleRowTopPadding()
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topBarConfig.titleRowHeight()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onYearClick)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.title,
                        color = palette.primaryText,
                        fontSize = 20.sp,
                        fontFamily = palette.titleFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.size(2.dp))
                    Icon(
                        painter = painterResource(R.drawable.ic_expand_more),
                        contentDescription = null,
                        tint = palette.primaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Icon(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = stringResource(R.string.read_record_customize_components),
                    tint = palette.primaryText,
                    modifier = Modifier
                        .clickable(onClick = onMoreClick)
                        .padding(8.dp)
                        .size(22.dp)
                )
            }
            TagChipRow(
                count = 12,
                selected = state.month - 1,
                label = { stringResource(R.string.read_record_month_value, it + 1) },
                palette = palette,
                onClick = { onMonthClick(it + 1) }
            )
            if (state.expanded) {
                Spacer(modifier = Modifier.height(2.dp))
                TagChipRow(
                    count = state.daysInMonth.coerceAtLeast(1),
                    selected = state.day - 1,
                    label = { (it + 1).toString() },
                    palette = palette,
                    onClick = { onDayClick(it + 1) }
                )
            }
            Spacer(modifier = Modifier.height(MainTopBarMetrics.SearchBottomPadding))
        }
    }
}

@Composable
private fun TagChipRow(
    count: Int,
    selected: Int,
    label: @Composable (Int) -> String,
    palette: io.legado.app.ui.widget.compose.AppSettingPalette,
    onClick: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until count) {
            val isSelected = i == selected
            Text(
                text = label(i),
                color = if (isSelected) palette.onAccent else palette.primaryText,
                fontSize = 12.sp,
                fontFamily = palette.bodyFontFamily,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) palette.accent else palette.row.let { Color(it) })
                    .clickable { onClick(i) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}
