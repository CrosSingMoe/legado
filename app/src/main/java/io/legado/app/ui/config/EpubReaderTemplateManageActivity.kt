package io.legado.app.ui.config

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.EventBus
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplate
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplatePackages
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplateStore
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.AppManagementMenuAction
import io.legado.app.ui.widget.compose.AppPackageManageItemCard
import io.legado.app.ui.widget.compose.AppPackageManageScreen
import io.legado.app.ui.widget.compose.ComposeActionListDialog
import io.legado.app.ui.widget.compose.ComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.inputStream
import io.legado.app.utils.postEvent
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** EPUB 渲染模板管理页（独立设置页）：选择 / 导入 / 导出 / 删除。 */
class EpubReaderTemplateManageActivity : BaseActivity<ThemeManageRootBinding>() {

    override val binding by lazy { ThemeManageRootBinding(this) }

    private val templates = mutableStateOf<List<EpubReaderTemplate>>(emptyList())
    private val selectedId = mutableStateOf("")
    private var pendingExportFile: File? = null

    private val importer = registerForActivityResult(HandleFileContract()) { result ->
        val uri = result.uri ?: return@registerForActivityResult
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    uri.inputStream(applicationContext).getOrThrow().use(EpubReaderTemplatePackages::importPackage)
                }
            }.onSuccess {
                reload()
                toastOnUi(R.string.reader_template_imported)
                postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.wrong_format))
            }
        }
    }

    private val exporter = registerForActivityResult(HandleFileContract()) { result ->
        pendingExportFile?.delete()
        pendingExportFile = null
        if (result.uri != null) toastOnUi(R.string.export_success)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        binding.titleBar.title = getString(R.string.epub_reader_templates)
        binding.tabBar.visibility = View.GONE
        binding.tvSummary.visibility = View.GONE
        binding.btnAdd.visibility = View.GONE
        val container = binding.recyclerView.parent as ViewGroup
        val index = container.indexOfChild(binding.recyclerView)
        val params = binding.recyclerView.layoutParams
        container.removeView(binding.recyclerView)
        container.addView(ComposeView(this).apply {
            layoutParams = params
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                io.legado.app.ui.widget.compose.LegadoComposeTheme {
                    EpubReaderTemplateManageScreen(
                        templates = templates.value,
                        selectedId = selectedId.value,
                        onApply = ::applyTemplate,
                        onMoreActions = ::actions,
                        onAdd = ::add
                    )
                }
            }
        }, index)
        reload()
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        val list = runCatching { EpubReaderTemplateStore.list() }.getOrDefault(emptyList())
        templates.value = list
        val id = runCatching {
            ReadBookConfig.epubReaderTemplateId.ifEmpty {
                ReadBookConfig.config.readerTemplateId.ifEmpty { EpubReaderTemplateStore.defaultId }
            }
        }.getOrDefault(EpubReaderTemplateStore.defaultId)
        selectedId.value = if (list.any { it.id == id }) id else EpubReaderTemplateStore.defaultId
    }

    private fun applyTemplate(template: EpubReaderTemplate) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { ReadBookConfig.saveEpubReaderTemplateSelection(template.id) }
            }.onSuccess {
                postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
                reload()
                toastOnUi(R.string.reader_scheme_epub_applied)
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.wrong_format))
            }
        }
    }

    private fun add() {
        val labels = buildList {
            add(getString(R.string.reader_template_import))
            if (EpubReaderTemplateStore.hasHiddenBuiltIns()) add(getString(R.string.reader_template_restore_builtins))
        }
        showDialogFragment(ComposeActionListDialog.create(
            title = getString(R.string.epub_reader_templates),
            labels = labels,
            negativeText = getString(R.string.cancel)
        ) { index ->
            if (index == 0) {
                importer.launch {
                    mode = HandleFileContract.FILE
                    title = getString(R.string.reader_template_import_title)
                    allowExtensions = arrayOf("zip", "json")
                }
            } else if (index == 1) {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { EpubReaderTemplateStore.restoreBuiltIns() }
                    reload()
                    toastOnUi(R.string.reader_template_restored)
                }
            }
        })
    }

    private fun actions(template: EpubReaderTemplate): List<AppManagementMenuAction> = buildList {
        add(AppManagementMenuAction("重命名") { rename(template) })
        add(AppManagementMenuAction(getString(R.string.reader_template_export)) { exportTemplate(template) })
        add(AppManagementMenuAction(getString(R.string.reader_template_copy_edit)) {
            lifecycleScope.launch {
                withContext(Dispatchers.IO) {
                    val copy = EpubReaderTemplateStore.copyOf(template)
                    EpubReaderTemplateStore.save(copy)
                }
                reload()
            }
        })
        add(AppManagementMenuAction(getString(R.string.delete), danger = true) { confirmDelete(template) })
    }

    private fun rename(template: EpubReaderTemplate) {
        showComposeTextInputDialog(
            title = "重命名",
            hint = getString(R.string.reader_template_name),
            initialValue = template.name,
            onPositive = { name ->
                val newName = name.trim()
                if (newName.isNotEmpty()) {
                    lifecycleScope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                EpubReaderTemplateStore.save(template.copy(name = newName))
                            }
                        }.onFailure { toastOnUi(it.localizedMessage ?: getString(R.string.wrong_format)) }
                        reload()
                    }
                }
            }
        )
    }

    private fun exportTemplate(template: EpubReaderTemplate) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val name = template.name.trim().ifBlank { "reader-template" }
                        .replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_").take(80) + ".zip"
                    val file = File.createTempFile("reader-template-export-", ".zip", cacheDir)
                    file.outputStream().use { output ->
                        EpubReaderTemplatePackages.exportTemplate(template.id, output)
                    }
                    name to file
                }
            }.onSuccess { (name, file) ->
                pendingExportFile = file
                exporter.launch {
                    mode = HandleFileContract.EXPORT
                    showUploadUrl = false
                    fileData = HandleFileContract.FileData(name, file, EpubReaderTemplatePackages.mimeType)
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.wrong_format))
            }
        }
    }

    private fun confirmDelete(template: EpubReaderTemplate) {
        val builtIn = EpubReaderTemplateStore.isBuiltIn(template.id)
        showDialogFragment(ComposeConfirmDialog.create(
            title = getString(R.string.delete),
            message = getString(
                if (builtIn) R.string.reader_template_delete_builtin
                else R.string.reader_template_delete_custom,
                template.name
            ),
            positiveText = getString(R.string.delete),
            negativeText = getString(R.string.cancel),
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { EpubReaderTemplateStore.delete(template.id) }
                    postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
                    reload()
                    toastOnUi(R.string.reader_template_deleted)
                }
            }
        ))
    }
}

@Composable
private fun EpubReaderTemplateManageScreen(
    templates: List<EpubReaderTemplate>,
    selectedId: String,
    onApply: (EpubReaderTemplate) -> Unit,
    onMoreActions: (EpubReaderTemplate) -> List<AppManagementMenuAction>,
    onAdd: () -> Unit
) {
    AppPackageManageScreen(
        isNightMode = AppConfig.isNightTheme,
        summaryText = stringResource(R.string.epub_reader_templates_summary),
        addText = stringResource(R.string.reader_template_import),
        onSwitchDayNight = {},
        onAdd = onAdd,
        showDayNightTabs = false
    ) { palette ->
        items(templates, key = { it.id }) { template ->
            val active = template.id == selectedId
            AppPackageManageItemCard(
                title = template.name.ifBlank { "未命名模板" },
                info = template.description.ifBlank {
                    stringResource(
                        if (EpubReaderTemplateStore.isBuiltIn(template.id)) R.string.epub_loading_builtin
                        else R.string.epub_loading_custom
                    )
                },
                isActive = active,
                canEdit = false,
                applyText = stringResource(
                    if (active) R.string.reader_template_selected else R.string.reader_template_apply
                ),
                editText = "",
                moreActions = onMoreActions(template),
                palette = palette,
                onApply = { onApply(template) },
                onEdit = {}
            )
        }
    }
}
