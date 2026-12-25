package io.legado.app.ui.config

import android.os.Bundle
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.MainBottomNavConfig
import io.legado.app.ui.widget.compose.AppManagementListRow
import io.legado.app.ui.widget.compose.AppManagementPalette
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.utils.postEvent
import io.legado.app.utils.putPrefBoolean
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * 底栏设置：书架 / 发现 / 订阅 / 统计 / 我的 五个入口。
 *
 * - 除「我的」外都能开关（我的始终显示，开关灰色不可点）
 * - 长按整行拖拽排序
 * - 点「发现」→ 选发现页模式（新版 / 经典 / 套件）；点「订阅」→ 选订阅页模式（新版 / 经典）
 */
class BottomBarSettingActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        binding.setContent {
            LegadoComposeTheme {
                val palette = rememberAppManagementPalette()
                AppManagementScaffold(
                    title = getString(R.string.bottom_bar_setting),
                    selectedCount = 0,
                    totalCount = 0,
                    palette = palette,
                    onBack = { finish() }
                ) { p ->
                    BottomBarItemsScreen(palette = p, onItemClick = ::onItemClick)
                }
            }
        }
    }

    private fun onItemClick(spec: MainBottomNavConfig.ItemSpec) {
        when (spec.key) {
            MainBottomNavConfig.KEY_DISCOVERY -> showDiscoveryModeDialog()
            MainBottomNavConfig.KEY_RSS -> showRssModeDialog()
        }
    }

    private fun showDiscoveryModeDialog() {
        val entries = resources.getStringArray(R.array.discovery_page_mode_entries)
        val values = resources.getStringArray(R.array.discovery_page_mode_values)
        showComposeChoiceListDialog(
            title = getString(R.string.modern_discovery_page),
            labels = entries.toList(),
            selectedIndex = values.indexOf(AppConfig.discoveryPageMode)
        ) { index ->
            val value = values.getOrNull(index) ?: return@showComposeChoiceListDialog
            if (AppConfig.discoveryPageMode != value) {
                AppConfig.discoveryPageMode = value
                postEvent(EventBus.NOTIFY_MAIN, false)
            }
        }
    }

    private fun showRssModeDialog() {
        val entries = resources.getStringArray(R.array.rss_page_mode_entries)
        val values = resources.getStringArray(R.array.page_mode_values)
        val current = if (AppConfig.modernRssPage) "modern" else "legacy"
        showComposeChoiceListDialog(
            title = getString(R.string.modern_rss_page),
            labels = entries.toList(),
            selectedIndex = values.indexOf(current)
        ) { index ->
            val value = values.getOrNull(index) ?: return@showComposeChoiceListDialog
            val modern = value == "modern"
            if (AppConfig.modernRssPage != modern) {
                putPrefBoolean(PreferKey.modernRssPage, modern)
                postEvent(EventBus.NOTIFY_MAIN, false)
            }
        }
    }
}

@Composable
private fun BottomBarItemsScreen(
    palette: AppManagementPalette,
    onItemClick: (MainBottomNavConfig.ItemSpec) -> Unit
) {
    val listState = rememberLazyListState()
    var orderedItems by remember { mutableStateOf(MainBottomNavConfig.items()) }
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        orderedItems = orderedItems.toMutableList().apply {
            add(to.index, removeAt(from.index))
        }
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        items(items = orderedItems, key = { it.key }) { item ->
            val spec = MainBottomNavConfig.spec(item.key) ?: return@items
            val locked = spec.lockedVisible
            ReorderableItem(reorderState, key = item.key) {
                AppManagementListRow(
                    title = stringResource(spec.titleRes),
                    palette = palette,
                    modifier = Modifier.longPressDraggableHandle(
                        onDragStopped = {
                            MainBottomNavConfig.save(orderedItems)
                            postEvent(EventBus.NOTIFY_MAIN, true)
                        }
                    ),
                    switchChecked = if (locked) true else item.visible,
                    onSwitchChange = if (locked) {
                        {}
                    } else {
                        { checked ->
                            val next = orderedItems.map { current ->
                                if (current.key == item.key) current.copy(visible = checked) else current
                            }
                            orderedItems = next
                            MainBottomNavConfig.save(next)
                            postEvent(EventBus.NOTIFY_MAIN, true)
                        }
                    },
                    switchEnabled = !locked,
                    onClick = { onItemClick(spec) }
                )
            }
        }
    }
}
