package io.legado.app.ui.main.ai

import android.os.Bundle
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.entities.AiGeneratedImage
import io.legado.app.data.entities.AiImageGroup
import io.legado.app.databinding.ItemAiGeneratedImageBinding
import io.legado.app.help.ai.AiImageGalleryManager
import io.legado.app.help.ai.AiImageGalleryManager.GalleryFilter
import io.legado.app.help.glide.ImageLoader
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.applyUiLabelStyle
import io.legado.app.lib.theme.applyUiSectionTitleStyle
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.themeMutedColorOrDefault
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.dpToPx
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.view.isVisible

class AiImageGalleryActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }
    private val adapter by lazy { Adapter() }
    private val selectedIds = linkedSetOf<String>()
    private var currentFilter: GalleryFilter = GalleryFilter.ALL
    private var fixedBookKey: String = ""
    private var fixedTitle: String = ""

    private val recyclerView by lazy {
        RecyclerView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            layoutManager = GridLayoutManager(this@AiImageGalleryActivity, 2)
            adapter = this@AiImageGalleryActivity.adapter
            (itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
            setPadding(10.dpToPx(), 0, 10.dpToPx(), 16.dpToPx())
        }
    }

    private var queryState by mutableStateOf("")
    private var chipList by mutableStateOf<List<Pair<String, Boolean>>>(emptyList())
    private var chipTargets: List<GalleryFilter> = emptyList()
    private var batchCount by mutableIntStateOf(0)
    private var emptyVisible by mutableStateOf(false)

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        fixedBookKey = intent.getStringExtra(EXTRA_BOOK_KEY).orEmpty()
        fixedTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        if (fixedBookKey.isNotBlank()) {
            currentFilter = GalleryFilter.BOOK(fixedBookKey)
        }
        initComposeContent()
        reload()
    }

    override fun onResume() {
        super.onResume()
        reload()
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
                    IconButton(onClick = { finish() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                            tint = settings.primaryText
                        )
                    }
                    Text(
                        text = fixedTitle.ifBlank {
                            stringResource(R.string.ai_image_gallery)
                        },
                        modifier = Modifier.weight(1f),
                        color = settings.primaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                OutlinedTextField(
                    value = queryState,
                    onValueChange = {
                        queryState = it
                        reload()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search),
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
                    chipList.forEachIndexed { index, (label, selected) ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) Color(settings.rowPressed) else Color.Transparent,
                            contentColor = if (selected) settings.accent else settings.secondaryText,
                            onClick = {
                                chipTargets.getOrNull(index)?.let {
                                    currentFilter = it
                                    reload()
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    if (!emptyVisible) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { recyclerView }
                        )
                    }
                    if (emptyVisible) {
                        Text(
                            text = stringResource(R.string.ai_image_gallery_empty),
                            modifier = Modifier.align(Alignment.Center),
                            color = settings.secondaryText,
                            fontSize = 14.sp
                        )
                    }
                }
                if (batchCount > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(settings.row))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "已选择 ${batchCount} 张",
                            modifier = Modifier.weight(1f),
                            color = settings.primaryText,
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                        BatchAction(stringResource(R.string.select_all)) { selectAllVisibleImages() }
                        BatchAction(stringResource(R.string.ai_image_group)) { showBatchGroupDialog() }
                        BatchAction(stringResource(R.string.delete)) { confirmBatchDelete() }
                        BatchAction(stringResource(R.string.cancel)) { clearSelection() }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun BatchAction(text: String, onClick: () -> Unit) {
        val palette = rememberAppManagementPalette()
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(palette.settings.row),
            contentColor = palette.settings.accent,
            onClick = onClick
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }

    private fun reload() {
        lifecycleScope.launch {
            val query = queryState.trim()
            val data = withContext(Dispatchers.IO) {
                AiImageGalleryManager.cleanupExpiredTemporary()
                val groups = AiImageGalleryManager.listGroups()
                val images = when {
                    query.isNotBlank() -> AiImageGalleryManager.listImages(GalleryFilter.SEARCH(query))
                        .let { list ->
                            if (fixedBookKey.isBlank()) list
                            else list.filter { it.bookKey == fixedBookKey }
                        }

                    else -> AiImageGalleryManager.listImages(currentFilter)
                }
                groups to images
            }
            selectedIds.retainAll(data.second.map { it.id }.toSet())
            renderFilters(data.first)
            adapter.setItems(data.second)
            emptyVisible = data.second.isEmpty()
            updateBatchBar()
        }
    }

    private fun renderFilters(groups: List<AiImageGroup>) {
        val chips = arrayListOf<Pair<String, Boolean>>()
        val targets = arrayListOf<GalleryFilter>()
        fun add(text: String, filter: GalleryFilter) {
            chips.add(text to (currentFilter == filter))
            targets.add(filter)
        }
        add(getString(R.string.ai_image_gallery_all), GalleryFilter.ALL)
        add(getString(R.string.ai_image_gallery_temporary), GalleryFilter.TEMPORARY)
        add(getString(R.string.favorites), GalleryFilter.FAVORITE)
        if (fixedBookKey.isNotBlank()) {
            add("本书", GalleryFilter.BOOK(fixedBookKey))
        }
        add(
            "角色图",
            GalleryFilter.SOURCE_TYPE(AiImageGalleryManager.SOURCE_TYPE_CHARACTER_AVATAR)
        )
        groups.forEach { group ->
            add(group.name, GalleryFilter.GROUP(group.id))
        }
        chipList = chips
        chipTargets = targets
    }

    private fun toggleSelection(image: AiGeneratedImage) {
        if (!selectedIds.add(image.id)) {
            selectedIds.remove(image.id)
        }
        adapter.notifyDataSetChanged()
        updateBatchBar()
    }

    private fun clearSelection() {
        selectedIds.clear()
        adapter.notifyDataSetChanged()
        updateBatchBar()
    }

    private fun selectAllVisibleImages() {
        val ids = adapter.getItems().map { it.id }
        if (ids.isEmpty()) return
        selectedIds.addAll(ids)
        adapter.notifyDataSetChanged()
        updateBatchBar()
    }

    private fun updateBatchBar() {
        batchCount = selectedIds.size
    }

    private fun showBatchGroupDialog() {
        val ids = selectedIds.toList()
        if (ids.isEmpty()) return
        lifecycleScope.launch {
            val groups = withContext(Dispatchers.IO) { AiImageGalleryManager.listGroups() }
            val labels: List<CharSequence> = groups.map { it.name } +
                getString(R.string.ai_image_new_group)
            showComposeChoiceListDialog(
                getString(R.string.ai_image_favorite_to),
                labels
            ) { index ->
                val group = groups.getOrNull(index)
                if (group != null) {
                    moveSelectedToGroup(ids, group.id)
                } else {
                    showCreateGroupDialog(ids)
                }
            }
        }
    }

    private fun showCreateGroupDialog(ids: List<String>) {
        showComposeTextInputDialog(
            title = getString(R.string.ai_image_new_group),
            hint = getString(R.string.ai_image_new_group)
        ) { text ->
            val name = text.trim()
            if (name.isNotBlank()) {
                val groupId = AiImageGalleryManager.createGroup(name).id
                moveSelectedToGroup(ids, groupId)
            }
        }
    }

    private fun moveSelectedToGroup(ids: List<String>, groupId: String?) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                AiImageGalleryManager.moveImagesToGroup(ids, groupId)
            }
            toastOnUi("已移动分组")
            clearSelection()
            reload()
        }
    }

    private fun confirmBatchDelete() {
        val ids = selectedIds.toList()
        if (ids.isEmpty()) return
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = "删除选中的 ${ids.size} 张图片？",
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        AiImageGalleryManager.deleteImages(ids)
                    }
                    clearSelection()
                    reload()
                }
            }
        )
    }

    private inner class Adapter :
        RecyclerAdapter<AiGeneratedImage, ItemAiGeneratedImageBinding>(this@AiImageGalleryActivity) {

        override fun getViewBinding(parent: ViewGroup): ItemAiGeneratedImageBinding {
            return ItemAiGeneratedImageBinding.inflate(inflater, parent, false).apply {
                root.radius = UiCorner.scaledDp(14f)
                root.cardElevation = 0f
            }
        }

        override fun convert(
            holder: ItemViewHolder,
            binding: ItemAiGeneratedImageBinding,
            item: AiGeneratedImage,
            payloads: MutableList<Any>
        ) = binding.run {
            val selected = item.id in selectedIds
            root.setCardBackgroundColor(
                if (selected) root.context.themeMutedColorOrDefault()
                else root.context.themeCardColorOrDefault()
            )
            ImageLoader.load(this@AiImageGalleryActivity, item.localPath)
                .error(R.drawable.image_loading_error)
                .into(ivImage)
            tvName.text = item.name
            tvPrompt.text = buildImageSubtitle(item)
            tvState.text = if (item.favorite) getString(R.string.in_favorites)
            else getString(R.string.ai_image_gallery_temporary)
            tvSelected.isVisible = selected
            tvSelected.setTextColor(accentColor)
            tvSelected.background = UiCorner.actionSelector(
                this@AiImageGalleryActivity.themeCardColorOrDefault(),
                this@AiImageGalleryActivity.themeMutedColorOrDefault(),
                UiCorner.actionRadius(this@AiImageGalleryActivity)
            )
            tvName.applyUiSectionTitleStyle(this@AiImageGalleryActivity)
            tvPrompt.applyUiLabelStyle(this@AiImageGalleryActivity)
            tvState.applyUiLabelStyle(this@AiImageGalleryActivity)
            tvPrompt.setTextColor(secondaryTextColor)
            tvState.setTextColor(if (item.favorite) accentColor else primaryTextColor)
            tvState.background = UiCorner.actionSelector(
                this@AiImageGalleryActivity.themeCardColorOrDefault(),
                this@AiImageGalleryActivity.themeMutedColorOrDefault(),
                UiCorner.actionRadius(this@AiImageGalleryActivity)
            )
        }

        override fun registerListener(holder: ItemViewHolder, binding: ItemAiGeneratedImageBinding) {
            holder.itemView.setOnClickListener {
                getItem(holder.bindingAdapterPosition - getHeaderCount())?.let { image ->
                    if (selectedIds.isNotEmpty()) {
                        toggleSelection(image)
                    } else {
                        val dialog = AiImagePreviewDialog(image.id).apply {
                            setOnDismissListener { reload() }
                        }
                        showDialogFragment(dialog)
                    }
                }
            }
            holder.itemView.setOnLongClickListener {
                getItem(holder.bindingAdapterPosition - getHeaderCount())?.let { image ->
                    toggleSelection(image)
                }
                true
            }
        }
    }

    private fun buildImageSubtitle(item: AiGeneratedImage): String {
        return buildList {
            if (item.bookName.isNotBlank()) {
                add(item.bookName)
            }
            if (item.chapterTitle.isNotBlank()) {
                add(item.chapterTitle)
            }
            if (item.characterName.isNotBlank()) {
                add(item.characterName)
            }
            add(item.prompt.replace(Regex("\\s+"), " ").take(72))
        }.joinToString(" · ")
    }

    companion object {
        const val EXTRA_BOOK_KEY = "bookKey"
        const val EXTRA_TITLE = "title"
    }
}
