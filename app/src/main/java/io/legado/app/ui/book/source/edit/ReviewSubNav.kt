package io.legado.app.ui.book.source.edit

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.ui.widget.compose.rememberAppManagementPalette

/**
 * 书源编辑「段评」Tab 的胶囊快捷导航。
 *
 * 点击跳到指定规则项（RecyclerView 位置由调用方决定）。
 */
@Composable
fun ReviewSubNav(onJump: (Int) -> Unit) {
    val palette = rememberAppManagementPalette()
    val settings = palette.settings
    val pills = listOf(
        stringResource(R.string.review_rule_summary_url) to 0,
        stringResource(R.string.review_rule_summary_list) to 1,
        stringResource(R.string.review_rule_summary_paragraph_index) to 2,
        stringResource(R.string.review_rule_summary_count) to 4
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        pills.forEach { (label, position) ->
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(settings.row),
                contentColor = settings.primaryText,
                onClick = { onJump(position) }
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}
