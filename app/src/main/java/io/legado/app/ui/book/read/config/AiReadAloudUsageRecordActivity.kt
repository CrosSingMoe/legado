package io.legado.app.ui.book.read.config

import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.data.appDb
import io.legado.app.data.entities.AiReadAloudUsageRecord
import io.legado.app.model.ReadBook
import io.legado.app.ui.widget.compose.ComposeActionListDialog
import io.legado.app.ui.widget.compose.ComposeConfirmDialog
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * AI 朗读消耗记录。
 *
 * 已迁移到 Compose：去掉了 ActivityThemeManageBinding + RecyclerView + UsageAdapter。
 */
class AiReadAloudUsageRecordActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }

    private var recordsState by mutableStateOf<List<AiReadAloudUsageRecord>>(emptyList())
    private var selectedIdsState by mutableStateOf<Set<Long>>(emptySet())
    private var summaryState by mutableStateOf("")
    private var typeFilter: String = ""
    private var currentBookOnly = false
    private val selectedIds: MutableSet<Long> = linkedSetOf()

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        binding.setContent {
            AiReadAloudUsageRecordScreen(
                summary = summaryState,
                records = recordsState,
                selectedIds = selectedIdsState,
                onBack = ::finish,
                onToggleSelect = ::toggleSelect,
                onShowRecordActions = ::showRecordActions,
                onFilterType = ::showTypeFilter,
                onToggleBookFilter = {
                    currentBookOnly = !currentBookOnly
                    selectedIds.clear()
                    syncSelectionState()
                    load()
                },
                onDeleteSelected = ::deleteSelected,
                onClearAll = ::confirmClearAll,
                onSelectAll = ::toggleSelectAll
            )
        }
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val bookUrl = if (currentBookOnly) ReadBook.book?.bookUrl.orEmpty() else ""
            val loaded = withContext(Dispatchers.IO) {
                appDb.aiReadAloudUsageRecordDao.list(typeFilter, bookUrl)
            }
            recordsState = loaded
            selectedIds.retainAll(loaded.mapTo(hashSetOf()) { it.id })
            syncSelectionState()
            updateSummary()
        }
    }

    private fun syncSelectionState() {
        selectedIdsState = selectedIds.toSet()
    }

    private fun updateSummary() {
        val records = recordsState
        val totalInput = records.sumOf { it.inputTokens }
        val totalCached = records.sumOf { it.cachedInputTokens }
        val totalOutput = records.sumOf { it.outputTokens }
        val total = records.sumOf {
            it.totalTokens.takeIf { value -> value > 0 } ?: (it.inputTokens + it.outputTokens)
        }
        val typeText = typeLabel(typeFilter).takeIf { typeFilter.isNotBlank() } ?: "全部类型"
        val bookText = if (currentBookOnly) "当前书" else "全部书籍"
        summaryState = "$typeText · $bookText · ${records.size} 条 · " +
            "输入 $totalInput · 缓存 $totalCached · 输出 $totalOutput · 总 $total" +
            if (selectedIds.isEmpty()) "" else " · 已选 ${selectedIds.size}"
    }

    private fun toggleSelect(id: Long) {
        if (!selectedIds.add(id)) selectedIds.remove(id)
        syncSelectionState()
        updateSummary()
    }

    private fun toggleSelectAll() {
        if (recordsState.isEmpty()) return
        if (selectedIds.size == recordsState.size) {
            selectedIds.clear()
        } else {
            selectedIds.clear()
            recordsState.mapTo(selectedIds) { it.id }
        }
        syncSelectionState()
        updateSummary()
    }

    private fun showTypeFilter() {
        val types = listOf(
            "" to "全部",
            AiReadAloudUsageRecord.TYPE_ROLE to "多角色",
            AiReadAloudUsageRecord.TYPE_BGM to "配乐",
            AiReadAloudUsageRecord.TYPE_SFX to "音效",
            AiReadAloudUsageRecord.TYPE_AUDIO to "音频分析"
        )
        showDialogFragment(
            ComposeActionListDialog.create(
                title = "类型筛选",
                labels = types.map { if (it.first == typeFilter) "${it.second} ✓" else it.second },
                negativeText = getString(R.string.cancel),
                onSelected = { index ->
                    types.getOrNull(index)?.let { selected ->
                        typeFilter = selected.first
                        selectedIds.clear()
                        syncSelectionState()
                        load()
                    }
                }
            )
        )
    }

    private fun deleteSelected() {
        val ids = selectedIds.toList()
        if (ids.isEmpty()) {
            toastOnUi("请先长按选择记录")
            return
        }
        showDialogFragment(
            ComposeConfirmDialog.create(
                title = "删除记录",
                message = "确定删除选中的 ${ids.size} 条消耗记录？",
                positiveText = getString(R.string.delete),
                negativeText = getString(R.string.cancel),
                dangerPositive = true,
                onPositive = {
                    lifecycleScope.launch(Dispatchers.IO) {
                        appDb.aiReadAloudUsageRecordDao.deleteByIds(ids)
                        selectedIds.clear()
                        launch(Dispatchers.Main) {
                            syncSelectionState()
                            load()
                        }
                    }
                }
            )
        )
    }

    private fun confirmClearAll() {
        showDialogFragment(
            ComposeConfirmDialog.create(
                title = "清空记录",
                message = "确定清空所有朗读 AI 消耗记录？",
                positiveText = getString(R.string.clear),
                negativeText = getString(R.string.cancel),
                dangerPositive = true,
                onPositive = {
                    lifecycleScope.launch(Dispatchers.IO) {
                        appDb.aiReadAloudUsageRecordDao.clear()
                        selectedIds.clear()
                        launch(Dispatchers.Main) {
                            syncSelectionState()
                            load()
                        }
                    }
                }
            )
        )
    }

    private fun showRecordActions(record: AiReadAloudUsageRecord) {
        showDialogFragment(
            ComposeActionListDialog.create(
                title = typeLabel(record.type),
                labels = listOf("删除"),
                dangerIndices = setOf(0),
                negativeText = getString(R.string.cancel),
                onSelected = { index ->
                    if (index == 0) {
                        lifecycleScope.launch(Dispatchers.IO) {
                            appDb.aiReadAloudUsageRecordDao.delete(record.id)
                            selectedIds.remove(record.id)
                            launch(Dispatchers.Main) {
                                syncSelectionState()
                                load()
                            }
                        }
                    }
                }
            )
        )
    }

    companion object {
        private fun typeLabel(type: String): String = when (type) {
            AiReadAloudUsageRecord.TYPE_ROLE -> "多角色"
            AiReadAloudUsageRecord.TYPE_BGM -> "配乐"
            AiReadAloudUsageRecord.TYPE_SFX -> "音效"
            AiReadAloudUsageRecord.TYPE_AUDIO -> "音频分析"
            else -> "全部"
        }
    }
}