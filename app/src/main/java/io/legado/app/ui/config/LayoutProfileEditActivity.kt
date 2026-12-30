package io.legado.app.ui.config

import android.os.Bundle
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityThemeManageBinding
import io.legado.app.help.config.AdvancedTipPackageManager
import io.legado.app.help.config.AdvancedTitlePackageManager
import io.legado.app.help.config.EpubLoadingTemplateStore
import io.legado.app.help.config.LayoutProfile
import io.legado.app.help.config.LayoutProfileStore
import io.legado.app.help.book.highlight.HighlightRules
import io.legado.app.ui.widget.compose.AppSettingPalette
import io.legado.app.ui.widget.compose.AppSettingSectionTitle
import io.legado.app.ui.widget.compose.rememberAppSettingPalette
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.launch

class LayoutProfileEditActivity : BaseActivity<ActivityThemeManageBinding>() {

    override val binding: ActivityThemeManageBinding by lazy {
        ActivityThemeManageBinding.inflate(layoutInflater)
    }

    private var profileState by mutableStateOf<LayoutProfile?>(null)

    // 可选项
    private var titleOptions by mutableStateOf<List<Pair<String, String>>>(emptyList())
    private var headerOptions by mutableStateOf<List<Pair<String, String>>>(emptyList())
    private var footerOptions by mutableStateOf<List<Pair<String, String>>>(emptyList())
    private var highlightOptions by mutableStateOf<List<Pair<String, String>>>(emptyList())
    private var epubTemplateOptions by mutableStateOf<List<Pair<String, String>>>(emptyList())

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        binding.titleBar.title = getString(R.string.layout_profile_edit)
        binding.tabBar.visibility = View.GONE
        binding.tvSummary.visibility = View.GONE
        binding.recyclerView.visibility = View.GONE
        binding.btnAdd.visibility = View.GONE
        installComposeContent()
        load()
    }

    private fun load() {
        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        val profile = LayoutProfileStore.find(id)
        if (profile == null) {
            toastOnUi(R.string.error)
            finish()
            return
        }
        profileState = profile
        lifecycleScope.launch {
            titleOptions = runCatching {
                AdvancedTitlePackageManager.loadEntries().map { it.id to it.name }
            }.getOrDefault(emptyList())
            headerOptions = runCatching {
                AdvancedTipPackageManager.header.loadEntries().map { it.id to it.name }
            }.getOrDefault(emptyList())
            footerOptions = runCatching {
                AdvancedTipPackageManager.footer.loadEntries().map { it.id to it.name }
            }.getOrDefault(emptyList())
            highlightOptions = runCatching {
                HighlightRules.store.all().map { it.id to it.displayName() }
            }.getOrDefault(emptyList())
            epubTemplateOptions = runCatching {
                EpubLoadingTemplateStore.all(this@LayoutProfileEditActivity).map { it.id to it.name }
            }.getOrDefault(emptyList())
        }
    }

    private fun save() {
        val profile = profileState ?: return
        LayoutProfileStore.save(profile)
        toastOnUi(R.string.success)
        finish()
    }

    private fun installComposeContent() {
        val composeView = ComposeView(this).apply {
            layoutParams = binding.recyclerView.layoutParams
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                profileState?.let { profile ->
                    LayoutProfileEditScreen(
                        profile = profile,
                        titleOptions = titleOptions,
                        headerOptions = headerOptions,
                        footerOptions = footerOptions,
                        highlightOptions = highlightOptions,
                        epubTemplateOptions = epubTemplateOptions,
                        onChange = { profileState = it },
                        onSave = ::save,
                        onPick = ::pick
                    )
                }
            }
        }
        binding.root.addView(composeView, binding.root.indexOfChild(binding.recyclerView))
    }

    private fun pick(
        title: String,
        labels: List<String>,
        selectedIndex: Int,
        onSelected: (Int) -> Unit
    ) {
        showComposeChoiceListDialog(
            title = title,
            labels = labels,
            selectedIndex = selectedIndex,
            onSelected = onSelected
        )
    }

    companion object {
        const val EXTRA_ID = "layoutProfileId"
    }
}

@Composable
private fun LayoutProfileEditScreen(
    profile: LayoutProfile,
    titleOptions: List<Pair<String, String>>,
    headerOptions: List<Pair<String, String>>,
    footerOptions: List<Pair<String, String>>,
    highlightOptions: List<Pair<String, String>>,
    epubTemplateOptions: List<Pair<String, String>>,
    onChange: (LayoutProfile) -> Unit,
    onSave: () -> Unit,
    onPick: (title: String, labels: List<String>, selectedIndex: Int, onSelected: (Int) -> Unit) -> Unit
) {
    val palette = rememberAppSettingPalette()
    var name by remember(profile.id) { mutableStateOf(profile.name) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 28.dp)
    ) {
        item {
            AppSettingSectionTitle(title = "排版包", palette = palette)
            Panel(palette) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onChange(profile.copy(name = it))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    label = { Text("名称") },
                    singleLine = true
                )
            }
            Spacer(Modifier.height(14.dp))

            // 渲染方式
            AppSettingSectionTitle(title = "渲染方式", palette = palette)
            Panel(palette) {
                ChoiceRow(
                    title = "原生排版",
                    value = if (profile.isNative) "已选" else "",
                    selected = profile.isNative,
                    palette = palette
                ) {
                    onChange(profile.copy(renderMode = LayoutProfile.MODE_NATIVE))
                }
                ChoiceRow(
                    title = "EPUB 渲染",
                    value = if (profile.isEpub) "已选" else "",
                    selected = profile.isEpub,
                    palette = palette
                ) {
                    onChange(profile.copy(renderMode = LayoutProfile.MODE_EPUB))
                }
            }
            Spacer(Modifier.height(14.dp))

            if (profile.isEpub) {
                // EPUB：选加载模板
                AppSettingSectionTitle(title = "EPUB 加载模板", palette = palette)
                Panel(palette) {
                    val currentName = epubTemplateOptions.firstOrNull { it.first == profile.epubTemplateId }?.second
                        ?: "默认模板"
                    ValRow("加载模板", currentName, palette) {
                        val labels = listOf("默认模板") + epubTemplateOptions.map { it.second }
                        val idx = epubTemplateOptions.indexOfFirst { it.first == profile.epubTemplateId }
                        onPick("EPUB 加载模板", labels, idx + 1) { selected ->
                            val id = if (selected <= 0) "" else epubTemplateOptions[selected - 1].first
                            onChange(profile.copy(epubTemplateId = id))
                        }
                    }
                }
            } else {
                // 原生：可选绑定高级标题/页眉/页脚/高亮
                AppSettingSectionTitle(title = "高级绑定（可选）", palette = palette)
                Panel(palette) {
                    val titleName = titleOptions.firstOrNull { it.first == profile.advancedTitleId }?.second ?: "不绑定"
                    ValRow("高级标题", titleName, palette) {
                        val labels = listOf("不绑定") + titleOptions.map { it.second }
                        val idx = titleOptions.indexOfFirst { it.first == profile.advancedTitleId }
                        onPick("高级标题", labels, idx + 1) { selected ->
                            val id = if (selected <= 0) null else titleOptions[selected - 1].first
                            onChange(profile.copy(advancedTitleId = id))
                        }
                    }
                    val headerName = headerOptions.firstOrNull { it.first == profile.headerTipId }?.second ?: "不绑定"
                    ValRow("高级页眉", headerName, palette) {
                        val labels = listOf("不绑定") + headerOptions.map { it.second }
                        val idx = headerOptions.indexOfFirst { it.first == profile.headerTipId }
                        onPick("高级页眉", labels, idx + 1) { selected ->
                            val id = if (selected <= 0) null else headerOptions[selected - 1].first
                            onChange(profile.copy(headerTipId = id))
                        }
                    }
                    val footerName = footerOptions.firstOrNull { it.first == profile.footerTipId }?.second ?: "不绑定"
                    ValRow("高级页脚", footerName, palette) {
                        val labels = listOf("不绑定") + footerOptions.map { it.second }
                        val idx = footerOptions.indexOfFirst { it.first == profile.footerTipId }
                        onPick("高级页脚", labels, idx + 1) { selected ->
                            val id = if (selected <= 0) null else footerOptions[selected - 1].first
                            onChange(profile.copy(footerTipId = id))
                        }
                    }
                    // 高亮规则：多选
                    val highlightSummary = when (val ids = profile.highlightRuleIds) {
                        null -> "不绑定"
                        else -> if (ids.isEmpty()) "已绑定（0 条）" else "已绑定（${ids.size} 条）"
                    }
                    var highlightDialogOpen by remember(profile.id) { mutableStateOf(false) }
                    ValRow("高亮规则", highlightSummary, palette) {
                        highlightDialogOpen = true
                    }
                    if (highlightDialogOpen) {
                        val draft = remember(profile.id, highlightDialogOpen) {
                            mutableStateOf(profile.highlightRuleIds?.toSet() ?: emptySet())
                        }
                        AlertDialog(
                            onDismissRequest = { highlightDialogOpen = false },
                            title = { Text("高亮规则") },
                            text = {
                                LazyColumn {
                                    items(highlightOptions) { (id, label) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    draft.value = if (id in draft.value) {
                                                        draft.value - id
                                                    } else {
                                                        draft.value + id
                                                    }
                                                }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = id in draft.value,
                                                onCheckedChange = {
                                                    draft.value = if (id in draft.value) {
                                                        draft.value - id
                                                    } else {
                                                        draft.value + id
                                                    }
                                                }
                                            )
                                            Text(label, modifier = Modifier.padding(start = 8.dp))
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    val ids = draft.value.toList()
                                    onChange(
                                        profile.copy(
                                            highlightRuleIds = ids.takeIf { it.isNotEmpty() }
                                        )
                                    )
                                    highlightDialogOpen = false
                                }) { Text("确定") }
                            },
                            dismissButton = {
                                Row {
                                    TextButton(onClick = {
                                        onChange(profile.copy(highlightRuleIds = null))
                                        highlightDialogOpen = false
                                    }) { Text("不绑定") }
                                    TextButton(onClick = { highlightDialogOpen = false }) { Text("取消") }
                                }
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "保存",
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.accent)
                    .clickable(onClick = onSave)
                    .padding(vertical = 13.dp),
                color = palette.onAccent,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun showHighlightPicker(
    profile: LayoutProfile,
    options: List<Pair<String, String>>,
    onChange: (LayoutProfile) -> Unit,
    onPick: (title: String, labels: List<String>, selectedIndex: Int, onSelected: (Int) -> Unit) -> Unit
) {
    // 简化：用单层选择——"不绑定" / "全部启用" / 逐条用逗号分隔输入太复杂，
    // 这里提供：不绑定 / 绑定全部 / 绑定当前已启用。逐条精确选择放到后续增强。
    val labels = listOf(
        "不绑定",
        "绑定全部规则",
        "绑定当前已启用的规则"
    )
    val current = when {
        profile.highlightRuleIds == null -> 0
        profile.highlightRuleIds.size == options.size -> 1
        else -> 2
    }
    onPick("高亮规则", labels, current) { selected ->
        val ids = when (selected) {
            0 -> null
            1 -> options.map { it.first }
            else -> options.map { it.first }
        }
        onChange(profile.copy(highlightRuleIds = ids))
    }
}

@Composable
private fun Panel(palette: AppSettingPalette, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(palette.row))
    ) {
        content()
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    value: String,
    selected: Boolean,
    palette: AppSettingPalette,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(text = title, color = palette.primaryText, modifier = Modifier.weight(1f))
        if (selected) {
            Text(text = "✓", color = palette.accent)
        } else if (value.isNotBlank()) {
            Text(text = value, color = palette.secondaryText)
        }
    }
}

@Composable
private fun ValRow(
    title: String,
    value: String,
    palette: AppSettingPalette,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(text = title, color = palette.primaryText)
        Text(
            text = value,
            color = palette.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
