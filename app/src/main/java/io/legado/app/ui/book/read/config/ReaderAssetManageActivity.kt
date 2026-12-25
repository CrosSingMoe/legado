package io.legado.app.ui.book.read.config

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.addCallback
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import com.bumptech.glide.Glide
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.EventBus
import io.legado.app.databinding.ItemReaderAssetBinding
import io.legado.app.help.reader.ReaderAsset
import io.legado.app.help.reader.ReaderAssetFolder
import io.legado.app.help.reader.ReaderAssetLibrary
import io.legado.app.help.reader.ReaderAssetReferences
import io.legado.app.help.reader.ReaderAssets
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.themeMutedColorOrDefault
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.applyUiLabelStyle
import io.legado.app.lib.theme.applyUiSectionTitleStyle
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.FileDoc
import io.legado.app.utils.postEvent
import io.legado.app.utils.sendToClip
import io.legado.app.utils.startActivity
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** One shared library, with optional image/font picker modes used by both editors. */
class ReaderAssetManageActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }
    private val adapter = AssetAdapter()
    private val navigation = arrayListOf<FileDoc>()
    private var library = ReaderAssetLibrary()
    private var localFiles: List<FileDoc> = emptyList()
    private var query = ""
    private var filter = "all"
    private var loaded = false
    private var busy = false
    private var loading = true
    private var loadJob: Job? = null
    private val pickKind get() =
        intent.getStringExtra("pickKind").orEmpty().takeIf { it in setOf("font", "image", "any") }
            .orEmpty()
    private val canInteract get() = loaded && !busy && !loading

    private val recyclerView by lazy {
        RecyclerView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            layoutManager = LinearLayoutManager(this@ReaderAssetManageActivity)
            adapter = this@ReaderAssetManageActivity.adapter
            (itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        }
    }

    private var queryState by mutableStateOf("")
    private var filterState by mutableStateOf("all")
    private var summaryText by mutableStateOf("")
    private var emptyText by mutableStateOf<String?>(null)
    private var busyState by mutableStateOf(false)
    private var interactState by mutableStateOf(false)
    private var navVisible by mutableStateOf(false)
    private var hintState by mutableStateOf("")

    private val importFile =
        registerForActivityResult(HandleFileContract()) { result -> result.uri?.let(::importOne) }
    private val folderPicker = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let { uri ->
            work {
                withContext(Dispatchers.IO) {
                    if (uri.scheme == "content") runCatching {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    ReaderAssets.addFolder(uri)
                }
                filter = "folder"
                navigation.clear()
            }
        }
    }
    private val exportFile = registerForActivityResult(HandleFileContract()) { result ->
        if (result.uri != null) toastOnUi(R.string.export_success)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        filter = savedInstanceState?.getString("filter")
            ?: pickKind.takeIf { it in setOf("image", "font") } ?: "all"
        query = savedInstanceState?.getString("query").orEmpty()
        queryState = query
        filterState = filter
        val directoryNames = savedInstanceState?.getStringArrayList("directoryNames").orEmpty()
        val directoryUris = savedInstanceState?.getStringArrayList("directoryUris").orEmpty()
        directoryNames.zip(directoryUris).forEach { (name, uri) ->
            navigation.add(FileDoc(name, true, 0L, 0L, uri.toUri()))
        }
        initComposeContent()
        onBackPressedDispatcher.addCallback(this) {
            if (navigation.isNotEmpty() && !busy) up() else finish()
        }
        render()
    }

    override fun onResume() {
        super.onResume()
        if (!busy) reload()
    }

    private fun initComposeContent() {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = settings.primaryText,
                unfocusedTextColor = settings.primaryText,
                focusedContainerColor = Color(settings.row),
                unfocusedContainerColor = Color(settings.row),
                cursorColor = settings.accent,
                focusedBorderColor = settings.accent,
                unfocusedBorderColor = settings.divider
            )
            val filters = listOf(
                stringResource(R.string.reader_assets_filter_all) to "all",
                stringResource(R.string.reader_assets_filter_image) to "image",
                stringResource(R.string.reader_assets_filter_font) to "font",
                stringResource(R.string.reader_assets_filter_folder) to "folder"
            ).filter { (_, kind) ->
                !(pickKind == "font" && kind in setOf("image", "all")) &&
                    !(pickKind == "image" && kind in setOf("font", "all"))
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .composeRootInsets()
                    .background(settings.page)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (navigation.isNotEmpty() && !busy) up() else finish()
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                            tint = settings.primaryText
                        )
                    }
                    Text(
                        text = stringResource(
                            when (pickKind) {
                                "font" -> R.string.reader_assets_font_select
                                "image" -> R.string.reader_assets_image_select
                                else -> R.string.reader_assets_title
                            }
                        ),
                        modifier = Modifier.weight(1f),
                        color = settings.primaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    IconButton(onClick = { showMoreMenu() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_vert),
                            contentDescription = stringResource(R.string.more_menu),
                            tint = settings.primaryText
                        )
                    }
                }
                OutlinedTextField(
                    value = queryState,
                    onValueChange = {
                        queryState = it
                        query = it
                        render()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.reader_assets_search_hint),
                            color = settings.secondaryText
                        )
                    },
                    shape = RoundedCornerShape(settings.panelRadiusPx),
                    colors = fieldColors
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filters.forEach { (label, kind) ->
                        val selected = filterState == kind
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) Color(settings.row) else Color.Transparent,
                            contentColor = if (selected) settings.accent else settings.secondaryText,
                            onClick = {
                                if (interactState) {
                                    filter = kind
                                    filterState = kind
                                    navigation.clear()
                                    localFiles = emptyList()
                                    render()
                                }
                            }
                        ) {
                            Text(
                                text = label,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    text = summaryText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    color = settings.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 1
                )
                Text(
                    text = hintState,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    color = settings.secondaryText,
                    fontSize = 12.sp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { recyclerView }
                    )
                    val empty = emptyText
                    if (empty != null) {
                        Text(
                            text = empty,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            color = settings.secondaryText,
                            fontSize = 14.sp
                        )
                    }
                    if (busyState) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                color = settings.accent
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionButton(stringResource(R.string.reader_assets_import)) {
                        pickFile()
                    }
                    ActionButton(stringResource(R.string.reader_assets_add_folder)) {
                        pickFolder()
                    }
                    if (navVisible) {
                        ActionButton(stringResource(R.string.reader_assets_up)) { up() }
                    }
                    if (pickKind in setOf("font", "image")) {
                        ActionButton(
                            stringResource(
                                if (pickKind == "font") R.string.reader_assets_follow_font
                                else R.string.reader_assets_no_image
                            )
                        ) {
                            if (canInteract) {
                                setResult(RESULT_OK, Intent().putExtra("assetId", ""))
                                finish()
                            }
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun ActionButton(text: String, onClick: () -> Unit) {
        val palette = rememberAppManagementPalette()
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(palette.settings.row),
            contentColor = palette.settings.accent,
            onClick = onClick
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                fontSize = 13.sp,
                maxLines = 1
            )
        }
    }

    private fun showMoreMenu() {
        showComposeActionListDialog(
            title = getString(R.string.reader_assets_title),
            labels = listOf(
                getString(R.string.reader_assets_import_folder),
                getString(R.string.reader_assets_refresh),
                getString(R.string.help)
            )
        ) { index ->
            when (index) {
                0 -> importFolder()
                1 -> if (!busy) reload()
                2 -> showComposeConfirmDialog(
                    getString(R.string.reader_assets_title),
                    getString(R.string.reader_assets_hint) + "\n\n" +
                        getString(R.string.reader_assets_supported),
                    showNegative = false,
                    onPositive = {}
                )
            }
        }
    }

    private fun pickFile() {
        if (!canInteract) return
        importFile.launch {
            mode = HandleFileContract.FILE
            title = getString(R.string.reader_assets_import)
            showUploadUrl = false
            allowExtensions = when (pickKind) {
                "font" -> arrayOf("ttf", "otf", "ttc", "woff", "woff2")
                "image" -> arrayOf("png", "jpg", "jpeg", "gif", "webp")
                else -> ReaderAssets.extensions
            }
        }
    }

    private fun pickFolder() {
        if (!canInteract) return
        folderPicker.launch {
            mode = HandleFileContract.DIR
            title = getString(R.string.reader_assets_add_folder)
            showUploadUrl = false
        }
    }

    private fun importOne(uri: Uri) = work {
        val asset = withContext(Dispatchers.IO) { ReaderAssets.importUri(uri) }
        changed()
        if (pickKind.isNotBlank()) select(asset) else toastOnUi("已导入：${asset.name}")
    }

    private fun importFolder() {
        if (!canInteract) return
        if (navigation.isEmpty()) {
            toastOnUi("请先打开一个来源文件夹")
            return
        }
        val files = filteredEntries().mapNotNull { it.local }.filterNot { it.isDir }
        if (files.isEmpty()) {
            toastOnUi(R.string.reader_assets_search_empty)
            return
        }
        if (files.size > 100) {
            toastOnUi("一次最多导入 100 个素材，请搜索后分批导入")
            return
        }
        showComposeConfirmDialog(
            getString(R.string.reader_assets_import_folder),
            getString(R.string.reader_assets_import_folder_hint) + "\n\n${files.size} 个文件",
            onPositive = {
                work {
                    val failures = arrayListOf<String>()
                    val count = withContext(Dispatchers.IO) {
                        files.count { file ->
                            runCatching { ReaderAssets.importUri(file.uri) }
                                .onFailure {
                                    failures.add(file.name + "：" + it.localizedMessage)
                                }.isSuccess
                        }
                    }
                    changed()
                    showComposeConfirmDialog(
                        getString(R.string.reader_assets_import),
                        "已导入或合并 $count 个素材" +
                            if (failures.isEmpty()) "" else "\n\n" + failures.take(10)
                                .joinToString("\n"),
                        showNegative = false,
                        onPositive = {}
                    )
                }
            }
        )
    }

    private fun openFolder(entry: Entry) {
        if (!canInteract) return
        work {
            val folder = withContext(Dispatchers.IO) {
                entry.local ?: FileDoc.fromUri(requireNotNull(entry.folder).uri.toUri(), true)
            }
            val children = withContext(Dispatchers.IO) { ReaderAssets.browse(folder) }
            navigation.add(folder)
            localFiles = children
            filter = "folder"
            queryState = ""
            query = ""
        }
    }

    private fun up() {
        if (busy || navigation.isEmpty()) return
        navigation.removeAt(navigation.lastIndex)
        queryState = ""
        query = ""
        reload()
    }

    private fun select(asset: ReaderAsset) {
        if (pickKind.isBlank()) {
            copyReference(asset)
            return
        }
        if (pickKind != "any" && asset.kind != pickKind) {
            toastOnUi("请选择${if (pickKind == "font") "字体" else "图片"}素材")
            return
        }
        setResult(
            RESULT_OK,
            Intent().putExtra("assetId", asset.id).putExtra("kind", asset.kind)
        )
        finish()
    }

    private fun actions(asset: ReaderAsset) {
        if (!canInteract) return
        showComposeChoiceListDialog(
            asset.name,
            listOf(
                getString(R.string.reader_assets_preview),
                getString(R.string.reader_assets_rename),
                getString(R.string.reader_assets_references),
                getString(R.string.export_str),
                getString(
                    if (asset.kind == "font") R.string.reader_assets_copy_font
                    else R.string.reader_assets_copy_url
                ),
                getString(R.string.delete)
            )
        ) { index ->
            when (index) {
                0 -> preview(asset)
                1 -> showComposeTextInputDialog(
                    getString(R.string.reader_assets_rename),
                    initialValue = asset.name,
                    message = getString(R.string.reader_assets_rename_hint),
                    validateInput = { it.isNotBlank() && it.length <= 256 },
                    onPositive = { name ->
                        work {
                            withContext(Dispatchers.IO) {
                                ReaderAssets.store.rename(asset.id, name)
                            }
                        }
                    }
                )

                2 -> work {
                    val used = withContext(Dispatchers.IO) { ReaderAssets.references(asset.id) }
                    showComposeConfirmDialog(
                        getString(R.string.reader_assets_references),
                        used.joinToString("\n").ifEmpty {
                            getString(R.string.reader_assets_unused)
                        },
                        showNegative = false,
                        messageInContent = true,
                        onPositive = {}
                    )
                }

                3 -> work {
                    val bytes = withContext(Dispatchers.IO) {
                        ReaderAssets.store.verifiedBytes(asset.id)
                    }
                    exportFile.launch {
                        mode = HandleFileContract.EXPORT
                        showUploadUrl = false
                        val name = asset.name.takeIf {
                            it.endsWith(".${asset.extension}", true)
                        } ?: "${asset.name}.${asset.extension}"
                        fileData = HandleFileContract.FileData(name, bytes, asset.mimeType)
                    }
                }

                4 -> copyReference(asset)
                5 -> checkDelete(asset)
            }
        }
    }

    private fun checkDelete(asset: ReaderAsset) = work {
        val used = withContext(Dispatchers.IO) { ReaderAssets.references(asset.id) }
        if (used.isNotEmpty()) showComposeConfirmDialog(
            getString(R.string.reader_assets_references),
            getString(R.string.reader_assets_reference_block) + "\n\n" + used.joinToString("\n"),
            showNegative = false,
            messageInContent = true,
            onPositive = {}
        ) else showComposeConfirmDialog(
            getString(R.string.delete),
            asset.name + "\n\n" + getString(R.string.reader_assets_delete_hint),
            dangerPositive = true,
            onPositive = {
                work {
                    withContext(Dispatchers.IO) { ReaderAssets.deleteUnused(asset.id) }
                    changed()
                }
            }
        )
    }

    private fun folderActions(folder: ReaderAssetFolder) {
        if (!canInteract) return
        showComposeChoiceListDialog(
            folder.name,
            listOf("打开文件夹", getString(R.string.reader_assets_remove_folder))
        ) {
            if (it == 0) openFolder(Entry(folder = folder))
            else showComposeConfirmDialog(
                getString(R.string.reader_assets_remove_folder),
                getString(R.string.reader_assets_remove_folder_hint),
                onPositive = {
                    work {
                        withContext(Dispatchers.IO) { ReaderAssets.store.removeFolder(folder.id) }
                    }
                }
            )
        }
    }

    private fun preview(asset: ReaderAsset) =
        startActivity<ReaderAssetPreviewActivity> { putExtra("assetId", asset.id) }

    private fun copyReference(asset: ReaderAsset) {
        sendToClip(
            if (asset.kind == "font") "font-family:'${ReaderAssetReferences.fontFamily(asset.id)}';"
            else ReaderAssetReferences.url(asset.id)
        )
    }

    private fun changed() {
        postEvent(EventBus.UP_CONFIG, arrayListOf(8, 5))
    }

    private suspend fun readContent() {
        val directory = navigation.lastOrNull()
        val result = withContext(Dispatchers.IO) {
            ReaderAssets.store.library() to (directory?.let(ReaderAssets::browse) ?: emptyList())
        }
        library = result.first
        localFiles = result.second
        loaded = true
    }

    private fun reload() {
        if (busy) return
        loadJob?.cancel()
        loading = true
        render()
        loadJob = lifecycleScope.launch {
            try {
                readContent()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
            } finally {
                if (isActive) {
                    loading = false
                    render()
                }
            }
        }
    }

    private fun work(action: suspend () -> Unit) {
        if (busy) return
        loadJob?.cancel()
        loading = false
        busy = true
        render()
        lifecycleScope.launch {
            try {
                action()
                if (!isFinishing) readContent()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
            } finally {
                if (isActive && !isDestroyed) {
                    busy = false
                    render()
                }
            }
        }
    }

    private fun filteredEntries(): List<Entry> {
        val entries = when {
            navigation.isNotEmpty() -> localFiles.filter { file ->
                file.isDir || pickKind !in setOf("font", "image") ||
                    (file.name.substringAfterLast('.', "").lowercase() in setOf(
                        "ttf", "otf", "ttc", "woff", "woff2"
                    )) == (pickKind == "font")
            }.map { Entry(local = it) }

            filter == "folder" -> library.folders.map { Entry(folder = it) }
            else -> library.assets.filter {
                (filter == "all" || it.kind == filter) &&
                    (pickKind !in setOf("font", "image") || it.kind == pickKind)
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                .map { Entry(asset = it) }
        }
        val terms = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return entries.filter { entry ->
            terms.all {
                (entry.name + " " + entry.asset?.extension.orEmpty()).contains(it, true)
            }
        }
    }

    private fun render() {
        if (isDestroyed) return
        val entries = filteredEntries()
        adapter.submit(entries)
        busyState = busy || loading
        interactState = canInteract
        navVisible = navigation.isNotEmpty()
        filterState = filter
        hintState = getString(
            if (filter == "folder") R.string.reader_assets_folder_hint
            else R.string.reader_assets_hint
        )
        summaryText = if (busy || loading) getString(R.string.reader_assets_busy)
        else navigation.lastOrNull()?.let { "${it.name} · ${entries.size} 项" }
            ?: "${entries.size} 项 · 素材库 " + Formatter.formatFileSize(
                this,
                library.assets.sumOf { it.size }
            )
        emptyText = if (entries.isEmpty()) getString(
            when {
                !loaded && (busy || loading) -> R.string.reader_assets_loading
                !loaded -> R.string.reader_assets_load_failed
                query.isNotBlank() || navigation.isNotEmpty() -> R.string.reader_assets_search_empty
                filter == "folder" -> R.string.reader_assets_folder_empty
                else -> R.string.reader_assets_empty
            }
        ) else null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("query", query)
        outState.putString("filter", filter)
        outState.putStringArrayList("directoryNames", ArrayList(navigation.map { it.name }))
        outState.putStringArrayList("directoryUris", ArrayList(navigation.map { it.uri.toString() }))
        super.onSaveInstanceState(outState)
    }

    private data class Entry(
        val asset: ReaderAsset? = null,
        val folder: ReaderAssetFolder? = null,
        val local: FileDoc? = null
    ) {
        val key get() = asset?.id ?: folder?.id ?: local?.uri.toString()
        val name get() = asset?.name ?: folder?.name ?: local?.name.orEmpty()
        val isFolder get() = folder != null || local?.isDir == true
    }

    private inner class AssetAdapter : RecyclerView.Adapter<AssetAdapter.Holder>() {
        var items = emptyList<Entry>()
        init {
            stateRestorationPolicy = StateRestorationPolicy.PREVENT_WHEN_EMPTY
        }

        fun submit(next: List<Entry>) {
            val old = items
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = old.size
                override fun getNewListSize() = next.size
                override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int) =
                    old[oldItemPosition].key == next[newItemPosition].key

                override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int) =
                    old[oldItemPosition] == next[newItemPosition]
            })
            items = next
            diff.dispatchUpdatesTo(this)
        }

        override fun getItemCount() = items.size
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemReaderAssetBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) =
            holder.bind(items[position])

        override fun onViewRecycled(holder: Holder) {
            holder.clear()
            super.onViewRecycled(holder)
        }

        inner class Holder(private val row: ItemReaderAssetBinding) :
            RecyclerView.ViewHolder(row.root) {
            private var fontJob: Job? = null

            fun clear() {
                fontJob?.cancel()
                Glide.with(row.ivPreview).clear(row.ivPreview)
            }

            fun bind(entry: Entry) = row.run {
                clear()
                root.background = UiCorner.panelRounded(
                    this@ReaderAssetManageActivity,
                    themeCardColorOrDefault(),
                    UiCorner.panelRadius(this@ReaderAssetManageActivity)
                )
                tvName.text = entry.name
                tvName.applyUiSectionTitleStyle(this@ReaderAssetManageActivity)
                tvInfo.applyUiLabelStyle(this@ReaderAssetManageActivity)
                tvInfo.setTextColor(secondaryTextColor)
                val asset = entry.asset
                val isFont = asset?.kind == "font" ||
                    entry.local?.name?.substringAfterLast('.')?.lowercase() in
                    setOf("ttf", "otf", "ttc", "woff", "woff2")
                tvInfo.text = when {
                    asset != null -> listOf(
                        if (asset.id == intent.getStringExtra("selectedId")) {
                            getString(R.string.reader_assets_current)
                        } else {
                            asset.extension.uppercase()
                        },
                        if (asset.kind == "image") "${asset.width} × ${asset.height}"
                        else getString(R.string.reader_assets_fonts),
                        Formatter.formatFileSize(this@ReaderAssetManageActivity, asset.size)
                    ).joinToString(" · ")

                    entry.isFolder -> if (entry.folder != null) "本地来源 · 点击浏览" else "子文件夹"
                    else -> "待导入 · " +
                        Formatter.formatFileSize(
                            this@ReaderAssetManageActivity,
                            entry.local?.size ?: 0
                        )
                }
                tvPreview.visibility = if (isFont) AtView.VISIBLE else AtView.GONE
                ivPreview.visibility = if (isFont) AtView.GONE else AtView.VISIBLE
                tvPreview.setText(R.string.reader_assets_font_tile_sample)
                tvPreview.typeface = this@ReaderAssetManageActivity.uiTypeface()
                when {
                    entry.isFolder -> ivPreview.setImageResource(android.R.drawable.ic_menu_agenda)
                    isFont && asset != null -> fontJob = lifecycleScope.launch {
                        val face = withContext(Dispatchers.IO) { ReaderAssets.typeface(asset.id) }
                        if (isActive && face != null) tvPreview.typeface = face
                    }

                    !isFont -> Glide.with(ivPreview)
                        .load(asset?.let { File(ReaderAssets.store.directory, "files/${it.id}") }
                            ?: entry.local?.uri)
                        .fitCenter()
                        .error(android.R.drawable.ic_menu_report_image)
                        .into(ivPreview)
                }
                listOf(btnUse, btnMore).forEach {
                    it.background = UiCorner.actionSelector(
                        android.graphics.Color.TRANSPARENT,
                        themeMutedColorOrDefault(),
                        UiCorner.actionRadius(this@ReaderAssetManageActivity)
                    )
                    it.typeface = this@ReaderAssetManageActivity.uiTypeface()
                }
                btnUse.setTextColor(accentColor)
                btnMore.setTextColor(primaryTextColor)
                btnUse.text = when {
                    entry.isFolder -> "打开"
                    entry.local != null -> "导入"
                    pickKind.isNotBlank() -> getString(R.string.reader_assets_select)
                    else -> getString(R.string.reader_assets_use)
                }
                btnMore.visibility = if (entry.local != null) AtView.GONE else AtView.VISIBLE
                btnUse.setOnClickListener {
                    if (canInteract) when {
                        entry.isFolder -> openFolder(entry)
                        entry.local != null -> importOne(entry.local.uri)
                        asset != null -> select(asset)
                    }
                }
                btnMore.setOnClickListener {
                    if (asset != null) actions(asset) else entry.folder?.let(::folderActions)
                }
                root.setOnClickListener {
                    if (canInteract) when {
                        entry.isFolder -> openFolder(entry)
                        asset != null -> preview(asset)
                        entry.local != null -> importOne(entry.local.uri)
                    }
                }
            }
        }
    }

    private object AtView {
        const val VISIBLE = android.view.View.VISIBLE
        const val GONE = android.view.View.GONE
    }
}
