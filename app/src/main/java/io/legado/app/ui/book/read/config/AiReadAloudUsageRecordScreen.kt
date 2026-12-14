package io.legado.app.ui.book.read.config

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.data.entities.AiReadAloudUsageRecord
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.ComposeManageScreen
import io.legado.app.ui.widget.compose.rememberAppManagementPalette

/**
 * AI 朗读消耗记录页（Compose）。
 *
 * 替代原 ActivityThemeManageBinding + RecyclerView + UsageAdapter。
 */
@Composable
fun AiReadAloudUsageRecordScreen(
    summary: String,
    records: List<AiReadAloudUsageRecord>,
    selectedIds: Set<Long>,
    onBack: () -> Unit,
    onToggleSelect: (Long) -> Unit,
    onShowRecordActions: (AiReadAloudUsageRecord) -> Unit,
    onFilterType: () -> Unit,
    onToggleBookFilter: () -> Unit,
    onDeleteSelected: () -> Unit,
    onClearAll: () -> Unit,
    onSelectAll: () -> Unit
) {
    val palette = rememberAppManagementPalette()
    ComposeManageScreen(
        title = "消耗记录",
        selectedCount = selectedIds.size,
        totalCount = records.size,
        onBack = onBack,
        onSelectAll = onSelectAll,
        topActions = listOf(
            AppManagementAction(text = "类型筛选", onClick = onFilterType),
            AppManagementAction(text = "当前书/全部", onClick = onToggleBookFilter),
            AppManagementAction(text = "清空全部", danger = true, onClick = onClearAll)
        ),
        bottomActions = listOf(
            AppManagementAction(text = "删除选中", danger = true, onClick = onDeleteSelected)
        ),
        isEmpty = records.isEmpty(),
        emptyText = "暂无记录"
    ) {
        item("summary") {
            Text(
                text = summary,
                color = palette.settings.secondaryText,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }
        items(records.size) { index ->
            val record = records[index]
            UsageRecordRow(
                record = record,
                selected = record.id in selectedIds,
                hasSelection = selectedIds.isNotEmpty(),
                palette = palette,
                onClick = {
                    if (selectedIds.isNotEmpty()) onToggleSelect(record.id)
                    else onShowRecordActions(record)
                },
                onLongClick = { onToggleSelect(record.id) }
            )
        }
    }
}

@Composable
private fun UsageRecordRow(
    record: AiReadAloudUsageRecord,
    selected: Boolean,
    hasSelection: Boolean,
    palette: io.legado.app.ui.widget.compose.AppManagementPalette,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) palette.settings.accent.copy(alpha = 0.18f)
                else Color(palette.settings.row)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = buildString {
                    if (selected) append("✓ ")
                    append(typeLabel(record.type))
                    append(" · ")
                    append(statusLabel(record.status))
                    if (record.batchName.isNotBlank()) append(" · ").append(record.batchName)
                },
                color = palette.settings.primaryText,
                fontSize = 15.sp,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = buildSubLine(record),
                color = palette.settings.secondaryText,
                fontSize = 12.sp,
                maxLines = 3
            )
        }
        if (hasSelection) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (selected) "✓" else "",
                color = palette.settings.accent,
                fontSize = 18.sp
            )
        }
    }
}

private fun buildSubLine(record: AiReadAloudUsageRecord): String = buildList {
    add(record.chapterTitle.ifBlank { record.bookName.ifBlank { "未知章节" } })
    add(formatTime(record.createdAt))
    if (record.modelId.isNotBlank()) add(record.modelId)
    add("输入 ${record.inputTokens}")
    if (record.cachedInputTokens > 0) add("缓存 ${record.cachedInputTokens}")
    add("输出 ${record.outputTokens}")
    add("总 ${record.totalTokens.takeIf { it > 0 } ?: (record.inputTokens + record.outputTokens)}")
    if (record.error.isNotBlank()) add(record.error)
}.joinToString(" · ")

private fun typeLabel(type: String): String = when (type) {
    AiReadAloudUsageRecord.TYPE_ROLE -> "多角色"
    AiReadAloudUsageRecord.TYPE_BGM -> "配乐"
    AiReadAloudUsageRecord.TYPE_SFX -> "音效"
    AiReadAloudUsageRecord.TYPE_AUDIO -> "音频分析"
    else -> "全部"
}

private fun statusLabel(status: String): String = when (status) {
    AiReadAloudUsageRecord.STATUS_SUCCESS -> "成功"
    AiReadAloudUsageRecord.STATUS_FAILED -> "失败"
    AiReadAloudUsageRecord.STATUS_CACHE -> "缓存"
    else -> status.ifBlank { "未知" }
}

private val timeFormat = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())

private fun formatTime(time: Long): String =
    if (time > 0) timeFormat.format(java.util.Date(time)) else "-"