package io.legado.app.ui.main.ai

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.data.entities.AiGeneratedImage
import io.legado.app.help.ai.AiImageGalleryManager
import io.legado.app.help.glide.ImageLoader
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixPalette
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.image.PhotoView
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * AI 图片预览弹窗（Compose 版）。
 *
 * 取代 dialog_ai_image_preview.xml。
 */
class AiImagePreviewDialog private constructor() : ComposeDialogFragment() {

    constructor(imageId: String) : this() {
        arguments = Bundle().apply {
            putString(EXTRA_IMAGE_ID, imageId)
        }
    }

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private var imageId: String = ""
    private var image by mutableStateOf<AiGeneratedImage?>(null)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        imageId = arguments?.getString(EXTRA_IMAGE_ID).orEmpty()
        image = AiImageGalleryManager.getImage(imageId)
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                val target = image
                if (target == null) {
                    LaunchedEffect(Unit) {
                        dismissAllowingStateLoss()
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(style.surface)
                    ) {
                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            factory = { ctx ->
                                PhotoView(ctx).apply {
                                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                                }
                            },
                            update = { photoView ->
                                if (photoView.tag != target.localPath) {
                                    photoView.tag = target.localPath
                                    ImageLoader.load(requireContext(), target.localPath)
                                        .error(R.drawable.image_loading_error)
                                        .into(photoView)
                                }
                            }
                        )
                        Text(
                            text = target.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            color = style.primaryText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PreviewActionButton(
                                text = getString(
                                    if (target.favorite) {
                                        R.string.ai_image_cancel_favorite
                                    } else {
                                        R.string.favorite
                                    }
                                ),
                                style = style,
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                onClick = { toggleFavorite() }
                            )
                            if (target.favorite) {
                                PreviewActionButton(
                                    text = getString(R.string.ai_image_group),
                                    style = style,
                                    palette = palette,
                                    modifier = Modifier.weight(1f),
                                    onClick = { selectGroup() }
                                )
                            }
                            PreviewActionButton(
                                text = getString(R.string.ai_image_rename),
                                style = style,
                                palette = palette,
                                modifier = Modifier
                                    .weight(1f)
                                    .alpha(if (target.favorite) 1f else 0.45f),
                                onClick = { renameImage() }
                            )
                            PreviewActionButton(
                                text = getString(R.string.delete),
                                style = style,
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                danger = true,
                                onClick = { confirmDelete() }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun reload() {
        val target = AiImageGalleryManager.getImage(imageId)
        image = target
        if (target == null) {
            dismissAllowingStateLoss()
        }
    }

    private fun toggleFavorite() {
        val target = image ?: return
        if (target.favorite) {
            AiImageGalleryManager.setFavorite(target.id, false, null)
            toastOnUi(R.string.out_favorites)
            reload()
        } else {
            showGroupSelector(getString(R.string.ai_image_favorite_to)) { groupId ->
                AiImageGalleryManager.setFavorite(target.id, true, groupId)
                toastOnUi(R.string.in_favorites)
                reload()
            }
        }
    }

    private fun selectGroup() {
        val target = image ?: return
        if (!target.favorite) return
        showGroupSelector(getString(R.string.ai_image_group)) { groupId ->
            AiImageGalleryManager.setFavorite(target.id, true, groupId)
            reload()
        }
    }

    private fun showGroupSelector(title: String, onSelected: (String) -> Unit) {
        val groups = AiImageGalleryManager.listGroups()
        val labels = groups.map { it.name } + getString(R.string.ai_image_new_group)
        showComposeChoiceListDialog(
            title = title,
            labels = labels
        ) { index ->
            if (index == groups.size) {
                createGroup(onSelected)
            } else {
                onSelected(groups[index].id)
            }
        }
    }

    private fun createGroup(onCreated: (String) -> Unit) {
        showComposeTextInputDialog(
            title = getString(R.string.ai_image_new_group),
            hint = getString(R.string.ai_image_new_group)
        ) { text ->
            val name = text.trim()
            if (name.isNotBlank()) {
                onCreated(AiImageGalleryManager.createGroup(name).id)
            }
        }
    }

    private fun renameImage() {
        val target = image ?: return
        if (!target.favorite) return
        showComposeTextInputDialog(
            title = getString(R.string.ai_image_rename),
            initialValue = target.name
        ) { text ->
            val name = text.trim()
            if (name.isNotBlank()) {
                AiImageGalleryManager.renameImage(target.id, name)
                reload()
            }
        }
    }

    private fun confirmDelete() {
        val target = image ?: return
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = getString(R.string.ai_image_delete_confirm),
            dangerPositive = true,
            onPositive = {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        AiImageGalleryManager.deleteImage(target.id)
                    }
                    dismissAllowingStateLoss()
                }
            }
        )
    }

    companion object {
        private const val EXTRA_IMAGE_ID = "imageId"
    }
}

@Composable
private fun PreviewActionButton(
    text: String,
    style: AppDialogStyle,
    palette: LegadoMiuixPalette,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    LegadoMiuixActionButton(
        text = text,
        palette = palette,
        onClick = onClick,
        modifier = modifier,
        danger = danger,
        cornerRadius = style.actionRadius,
        minWidth = 0.dp,
        minHeight = 38.dp,
        insidePadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
    )
}
