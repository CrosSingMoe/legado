package io.legado.app.ui.association

import android.graphics.Bitmap
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.viewModels
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.Target
import io.legado.app.R
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.help.source.SourceVerificationHelp
import io.legado.app.model.ImageProvider
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.ui.widget.dialog.PhotoDialog
import io.legado.app.utils.showDialogFragment

/**
 * 图片验证码对话框。
 *
 * 已迁移到 Compose：去掉 dialog_verification_code_view.xml + Toolbar 菜单。
 * 结果保存在内存中：key = "${sourceOrigin}_verificationResult"
 */
class VerificationCodeDialog private constructor() : ComposeDialogFragment() {

    constructor(
        imageUrl: String,
        sourceOrigin: String? = null,
        sourceName: String? = null,
        sourceType: Int
    ) : this() {
        arguments = Bundle().apply {
            putString("imageUrl", imageUrl)
            putString("sourceOrigin", sourceOrigin)
            putString("sourceName", sourceName)
            putInt("sourceType", sourceType)
        }
    }

    val viewModel by viewModels<VerificationCodeViewModel>()

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        val args = arguments ?: Bundle()
        viewModel.initData(args)
        val imageUrl = args.getString("imageUrl").orEmpty()
        val sourceOrigin = args.getString("sourceOrigin")
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                var code by remember { mutableStateOf("") }
                AppDialogFrame(
                    title = "验证码",
                    message = args.getString("sourceName"),
                    scrollContent = false,
                    content = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AndroidView(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(96.dp)
                                    .clickable {
                                        if (imageUrl.isNotBlank()) {
                                            showDialogFragment(PhotoDialog(imageUrl, sourceOrigin))
                                        }
                                    },
                                factory = { ctx ->
                                    android.widget.ImageView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                                    }
                                },
                                update = { imageView ->
                                    loadImage(imageView, imageUrl, sourceOrigin)
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = code,
                                onValueChange = { code = it },
                                label = { Text(getString(R.string.verification_code)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            )
                        }
                    },
                    actions = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            LegadoMiuixActionButton(
                                text = "更多",
                                palette = palette,
                                primary = false,
                                onClick = { showMoreActions(sourceOrigin) }
                            )
                            Spacer(Modifier.weight(1f))
                            LegadoMiuixActionButton(
                                text = getString(R.string.ok),
                                palette = palette,
                                primary = true,
                                onClick = {
                                    if (!sourceOrigin.isNullOrBlank()) {
                                        SourceVerificationHelp.setResult(sourceOrigin, code)
                                    }
                                    dismissAllowingStateLoss()
                                }
                            )
                        }
                    }
                )
            }
        }
    }

    private fun loadImage(imageView: android.widget.ImageView, url: String, sourceUrl: String?) {
        if (url.isBlank()) return
        ImageProvider.remove(url)
        ImageLoader.loadBitmap(requireContext(), url).apply {
            sourceUrl?.let {
                apply(RequestOptions().set(OkHttpModelLoader.sourceOriginOption, it))
            }
        }.error(R.drawable.image_loading_error)
            .diskCacheStrategy(DiskCacheStrategy.NONE)
            .skipMemoryCache(true)
            .listener(object : RequestListener<Bitmap> {
                override fun onLoadFailed(
                    e: GlideException?,
                    model: Any?,
                    target: Target<Bitmap?>,
                    isFirstResource: Boolean
                ): Boolean = false

                override fun onResourceReady(
                    resource: Bitmap,
                    model: Any,
                    target: Target<Bitmap?>?,
                    dataSource: DataSource,
                    isFirstResource: Boolean
                ): Boolean {
                    val bitmap = resource.copy(resource.config!!, true)
                    ImageProvider.put(url, bitmap)
                    return false
                }
            })
            .into(imageView)
    }

    private fun showMoreActions(sourceOrigin: String?) {
        showComposeActionListDialog(
            title = "书源操作",
            labels = listOf("禁用此书源", "删除此书源"),
            dangerIndices = setOf(1),
            negativeText = getString(R.string.cancel),
            onSelected = { index ->
                when (index) {
                    0 -> viewModel.disableSource { dismissAllowingStateLoss() }
                    1 -> showComposeConfirmDialog(
                        title = getString(R.string.delete),
                        message = getString(R.string.sure_del) + "\n" + viewModel.sourceName,
                        positiveText = getString(R.string.ok),
                        negativeText = getString(R.string.cancel),
                        dangerPositive = true,
                        onPositive = { viewModel.deleteSource { dismissAllowingStateLoss() } }
                    )
                }
            }
        )
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.let { window ->
            val attr = window.attributes
            attr.gravity = Gravity.CENTER
            attr.width = (resources.displayMetrics.widthPixels * 0.92f).toInt()
            window.attributes = attr
            window.setBackgroundDrawableResource(R.color.transparent)
        }
    }

    override fun onDestroy() {
        arguments?.getString("sourceOrigin")?.takeIf { it.isNotBlank() }?.let {
            SourceVerificationHelp.checkResult(it)
        }
        super.onDestroy()
        activity?.finish()
    }
}