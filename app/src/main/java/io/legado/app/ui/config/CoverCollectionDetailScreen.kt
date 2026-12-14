package io.legado.app.ui.config

import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import io.legado.app.ui.widget.compose.AppManagementAction
import io.legado.app.ui.widget.compose.AppManagementScaffold
import io.legado.app.ui.widget.compose.releaseComposeImage
import io.legado.app.ui.widget.compose.rememberAppManagementPalette

/**
 * 封面图集详情页（Compose 版）。
 *
 * 替代原 RecyclerView + Adapter + XML 布局，验证 Phase 0 基础设施。
 */
@Composable
fun CoverCollectionDetailScreen(
    title: String,
    images: List<String>,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onDelete: (String) -> Unit
) {
    val palette = rememberAppManagementPalette()
    AppManagementScaffold(
        title = title,
        selectedCount = 0,
        totalCount = images.size,
        onBack = onBack,
        topActions = listOf(
            AppManagementAction(
                text = "导入图片",
                primary = true,
                onClick = onImport
            )
        )
    ) { p ->
        if (images.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "暂无图片", color = p.settings.secondaryText, fontSize = 14.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(images, key = { it }) { path ->
                    CoverImageItem(path = path, onLongClick = { onDelete(path) })
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CoverImageItem(
    path: String,
    onLongClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.75f)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0x22888888))
            .combinedClickable(
                onClick = {},
                onLongClick = onLongClick
            )
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                ImageView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
            },
            update = { imageView ->
                Glide.with(imageView.context.applicationContext ?: imageView.context)
                    .load(path)
                    .centerCrop()
                    .into(imageView)
            },
            onRelease = { imageView ->
                imageView.releaseComposeImage()
            }
        )
    }
}