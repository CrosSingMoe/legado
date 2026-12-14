package io.legado.app.ui.config

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.databinding.ActivityCoverCollectionDetailBinding
import io.legado.app.help.config.CoverCollectionManager
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.utils.toastOnUi
import io.legado.app.utils.viewbindingdelegate.viewBinding
import kotlinx.coroutines.launch

/**
 * 封面图集详情页。
 *
 * 已迁移到 Compose（Phase 0 基础设施验证）：
 * 去掉 RecyclerView + Adapter，内容由 [CoverCollectionDetailScreen] 渲染。
 */
class CoverCollectionDetailActivity : BaseActivity<ActivityCoverCollectionDetailBinding>() {

    override val binding by viewBinding(ActivityCoverCollectionDetailBinding::inflate)

    private var isNight = false
    private var collectionId: String? = null
    private var collection: CoverCollectionManager.Collection? = null
    private val imagesState = mutableStateOf<List<String>>(emptyList())
    private val titleState = mutableStateOf("")

    private val importImages = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        val current = collection ?: return@registerForActivityResult
        lifecycleScope.launch {
            kotlin.runCatching {
                collection = CoverCollectionManager.addImages(this@CoverCollectionDetailActivity, current, uris)
            }.onFailure {
                toastOnUi(it.localizedMessage)
            }
            bindCollection()
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        isNight = intent.getBooleanExtra("isNight", false)
        collectionId = intent.getStringExtra("id")
        initComposeContent()
        loadCollection()
    }

    private fun initComposeContent() {
        binding.titleBar.visibility = View.GONE
        val container = binding.recyclerView.parent as? ViewGroup ?: return
        val index = container.indexOfChild(binding.recyclerView)
        container.removeView(binding.recyclerView)
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setContent {
                CoverCollectionDetailScreen(
                    title = titleState.value,
                    images = imagesState.value,
                    onBack = ::finish,
                    onImport = { importImages.launch("image/*") },
                    onDelete = ::confirmDeleteImage
                )
            }
        }
        container.addView(composeView, index)
    }

    private fun loadCollection() {
        lifecycleScope.launch {
            collection = CoverCollectionManager.get(isNight, collectionId)
            bindCollection()
        }
    }

    private fun bindCollection() {
        val current = collection ?: return
        title = current.name
        titleState.value = current.name
        imagesState.value = current.images
    }

    private fun confirmDeleteImage(imagePath: String) {
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = getString(R.string.cover_collection_delete_image_confirm),
            positiveText = getString(R.string.delete),
            negativeText = getString(R.string.cancel),
            dangerPositive = true,
            onPositive = { deleteImage(imagePath) }
        )
    }

    private fun deleteImage(imagePath: String) {
        val current = collection ?: return
        lifecycleScope.launch {
            kotlin.runCatching {
                collection = CoverCollectionManager.deleteImage(current, imagePath)
            }.onFailure {
                toastOnUi(it.localizedMessage)
            }
            bindCollection()
        }
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean = false

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean = false
}