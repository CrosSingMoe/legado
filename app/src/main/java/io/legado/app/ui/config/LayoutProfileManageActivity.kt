package io.legado.app.ui.config

import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityThemeManageBinding
import io.legado.app.help.config.LayoutProfile
import io.legado.app.help.config.LayoutProfileStore
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.AppSettingPalette
import io.legado.app.ui.widget.compose.AppSettingSectionTitle
import io.legado.app.ui.widget.compose.rememberAppSettingPalette
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.externalFiles
import io.legado.app.utils.getFile
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val MENU_IMPORT = 1

class LayoutProfileManageActivity : BaseActivity<ActivityThemeManageBinding>() {

    override val binding: ActivityThemeManageBinding by lazy {
        ActivityThemeManageBinding.inflate(layoutInflater)
    }

    private var profilesState by mutableStateOf<List<LayoutProfile>>(emptyList())
    private var activeIdState by mutableStateOf("")

    private val importFile = registerForActivityResult(HandleFileContract()) {
        it.uri?.let(::importProfile)
    }

    private val exportFile = registerForActivityResult(HandleFileContract()) {
        if (it.uri != null) toastOnUi(R.string.export_success)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        binding.titleBar.title = getString(R.string.layout_profile_manage)
        binding.tabBar.visibility = View.GONE
        binding.tvSummary.visibility = View.GONE
        binding.recyclerView.visibility = View.GONE
        binding.btnAdd.visibility = View.GONE
        installComposeContent()
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, MENU_IMPORT, 0, R.string.layout_profile_import)
            .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        return true
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            MENU_IMPORT -> { selectImport(); true }
            else -> super.onCompatOptionsItemSelected(item)
        }
    }

    private fun selectImport() {
        importFile.launch {
            mode = HandleFileContract.FILE
            title = getString(R.string.layout_profile_import)
            allowExtensions = arrayOf("zip")
        }
    }

    private fun importProfile(uri: Uri) {
        lifecycleScope.launch {
            runCatching {
                val file = externalFiles.getFile(
                    "layoutProfileImports",
                    "import_${System.currentTimeMillis()}.zip"
                )
                file.parentFile?.mkdirs()
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(file).use { output -> input.copyTo(output) }
                } ?: throw IllegalArgumentException("读取文件失败")
                LayoutProfileStore.importPackage(file)
            }.onSuccess { profile ->
                // 和「外观套装」安装时的行为对齐：导入后立刻同步进阅读页的预设列表，
                // 否则用户会看到「导入成功」却在 阅读页 → 界面 → 预设 里找不到。
                // EPUB 渲染包没有 readConfig，syncToConfigList 会返回 false，此时跳过。
                val synced = runCatching {
                    withContext(Dispatchers.IO) { LayoutProfileStore.syncToConfigList(profile) }
                }.getOrDefault(false)
                toastOnUi(
                    if (synced) {
                        R.string.layout_profile_imported_to_preset
                    } else {
                        R.string.layout_profile_imported
                    }
                )
                refresh()
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun applyProfile(profile: LayoutProfile) {
        lifecycleScope.launch {
            runCatching {
                LayoutProfileStore.apply(profile)
            }.onSuccess {
                activeIdState = profile.id
                toastOnUi(R.string.layout_profile_applied)
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun exportProfile(profile: LayoutProfile) {
        lifecycleScope.launch {
            runCatching {
                LayoutProfileStore.exportPackage(profile)
            }.onSuccess { file ->
                exportFile.launch {
                    mode = HandleFileContract.EXPORT
                    showUploadUrl = false
                    fileData = HandleFileContract.FileData(
                        file.name.ifBlank { "layout_profile.zip" },
                        file,
                        "application/zip"
                    )
                }
            }.onFailure {
                toastOnUi(it.localizedMessage ?: getString(R.string.error))
            }
        }
    }

    private fun renameProfile(profile: LayoutProfile) {
        showComposeTextInputDialog(
            title = getString(R.string.layout_profile_rename),
            initialValue = profile.name,
            onPositive = { name ->
                if (name.isNotBlank()) {
                    LayoutProfileStore.save(profile.copy(name = name.trim()))
                    refresh()
                }
            }
        )
    }

    private fun deleteProfile(profile: LayoutProfile) {
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = getString(R.string.layout_profile_delete_confirm, profile.name),
            positiveText = getString(R.string.delete),
            negativeText = getString(R.string.cancel),
            dangerPositive = true,
            onPositive = {
                LayoutProfileStore.delete(profile.id)
                refresh()
            }
        )
    }

    private fun refresh() {
        profilesState = LayoutProfileStore.list()
    }

    private fun installComposeContent() {
        val composeView = ComposeView(this).apply {
            layoutParams = binding.recyclerView.layoutParams
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LayoutProfileScreen(
                    profiles = profilesState,
                    activeId = activeIdState,
                    onApply = ::applyProfile,
                    onEdit = { startActivity<LayoutProfileEditActivity> { putExtra(LayoutProfileEditActivity.EXTRA_ID, it.id) } },
                    onExport = ::exportProfile,
                    onRename = ::renameProfile,
                    onDelete = ::deleteProfile
                )
            }
        }
        binding.root.addView(composeView, binding.root.indexOfChild(binding.recyclerView))
    }
}

@Composable
private fun LayoutProfileScreen(
    profiles: List<LayoutProfile>,
    activeId: String,
    onApply: (LayoutProfile) -> Unit,
    onEdit: (LayoutProfile) -> Unit,
    onExport: (LayoutProfile) -> Unit,
    onRename: (LayoutProfile) -> Unit,
    onDelete: (LayoutProfile) -> Unit
) {
    val palette = rememberAppSettingPalette()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp, 10.dp, 12.dp, 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AppSettingSectionTitle(title = stringResourceCompat(R.string.layout_profile_manage), palette = palette)
        }
        if (profiles.isEmpty()) {
            item {
                Text(
                    text = stringResourceCompat(R.string.layout_profile_empty),
                    color = palette.secondaryText,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        items(profiles, key = { it.id }) { profile ->
            LayoutProfileCard(
                profile = profile,
                active = profile.id == activeId,
                palette = palette,
                onClick = { onApply(profile) },
                onEdit = { onEdit(profile) },
                onExport = { onExport(profile) },
                onRename = { onRename(profile) },
                onDelete = { onDelete(profile) }
            )
        }
    }
}

@Composable
private fun LayoutProfileCard(
    profile: LayoutProfile,
    active: Boolean,
    palette: AppSettingPalette,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(palette.row))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name.ifBlank { "未命名排版包" },
                    color = palette.primaryText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildSummary(profile),
                    color = palette.secondaryText,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (active) {
                Text(
                    text = stringResourceCompat(R.string.layout_profile_active),
                    color = palette.accent,
                    fontSize = 13.sp
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            ActionText(stringResourceCompat(R.string.edit), palette.accent, onEdit)
            ActionText(stringResourceCompat(R.string.export_str), palette.accent, onExport)
            ActionText(stringResourceCompat(R.string.layout_profile_rename), palette.accent, onRename)
            ActionText(stringResourceCompat(R.string.delete), palette.danger, onDelete)
        }
    }
}

private fun buildSummary(profile: LayoutProfile): String {
    val parts = mutableListOf<String>()
    parts += if (profile.isEpub) "EPUB 渲染" else "原生排版"
    profile.advancedTitleId?.let { parts += "高级标题" }
    profile.headerTipId?.let { parts += "高级页眉" }
    profile.footerTipId?.let { parts += "高级页脚" }
    profile.highlightRuleIds?.let { parts += "高亮规则×${it.size}" }
    return parts.joinToString(" · ")
}

@Composable
private fun ActionText(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text = text,
        color = color,
        fontSize = 13.sp,
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun stringResourceCompat(id: Int): String = androidx.compose.ui.res.stringResource(id)
