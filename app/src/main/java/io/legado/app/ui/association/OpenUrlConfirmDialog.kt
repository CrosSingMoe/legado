package io.legado.app.ui.association

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.toastOnUi
import splitties.init.appCtx

/**
 * 打开外部链接 / 应用的确认弹窗。
 *
 * 已迁移到 Compose：去掉 dialog_open_url_confirm.xml + Toolbar 菜单。
 */
class OpenUrlConfirmDialog private constructor() : ComposeDialogFragment() {

    constructor(
        uri: String,
        mimeType: String?,
        sourceOrigin: String? = null,
        sourceName: String? = null,
        sourceType: Int
    ) : this() {
        arguments = Bundle().apply {
            putString("uri", uri)
            putString("mimeType", mimeType)
            putString("sourceOrigin", sourceOrigin)
            putString("sourceName", sourceName)
            putInt("sourceType", sourceType)
        }
    }

    val viewModel by viewModels<OpenUrlConfirmViewModel>()

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        val args = arguments ?: Bundle()
        viewModel.initData(args)
        if (viewModel.uri.isBlank()) {
            dismissAllowingStateLoss()
        }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                AppDialogFrame(
                    title = "跳转确认",
                    message = viewModel.sourceName.takeIf { it.isNotBlank() },
                    scrollContent = false,
                    content = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "正在请求跳转链接/应用，是否跳转？",
                                color = style.secondaryText,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    },
                    actions = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Spacer(Modifier.weight(1f))
                            LegadoMiuixActionButton(
                                text = "更多",
                                palette = palette,
                                primary = false,
                                onClick = { showMoreActions() }
                            )
                            Spacer(Modifier.size(8.dp))
                            LegadoMiuixActionButton(
                                text = getString(R.string.cancel),
                                palette = palette,
                                primary = false,
                                onClick = { dismissAllowingStateLoss() }
                            )
                            Spacer(Modifier.size(8.dp))
                            LegadoMiuixActionButton(
                                text = getString(R.string.ok),
                                palette = palette,
                                primary = true,
                                onClick = {
                                    openUrl()
                                    dismissAllowingStateLoss()
                                }
                            )
                        }
                    }
                )
            }
        }
    }

    private fun showMoreActions() {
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

    private fun openUrl() {
        try {
            val uri = viewModel.uri.toUri()
            val mimeType = viewModel.mimeType
            val targetIntent = Intent(Intent.ACTION_VIEW).apply {
                if (!mimeType.isNullOrBlank()) {
                    setDataAndType(uri, mimeType)
                } else {
                    data = uri
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (targetIntent.resolveActivity(appCtx.packageManager) != null) {
                startActivity(targetIntent)
            } else {
                toastOnUi(R.string.can_not_open)
            }
        } catch (e: Exception) {
            AppLog.put("打开链接失败", e, true)
        }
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
        super.onDestroy()
        activity?.finish()
    }
}