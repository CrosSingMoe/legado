package io.legado.app.ui.widget.dialog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.legado.app.R
import io.legado.app.help.IntentData
import io.legado.app.ui.widget.code.CodeView
import io.legado.app.ui.widget.code.addJsPattern
import io.legado.app.ui.widget.code.addJsonPattern
import io.legado.app.ui.widget.code.addLegadoPattern
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.disableEdit

/**
 * 代码查看 / 编辑弹窗（Compose 版）。
 *
 * 取代 dialog_code_view.xml：标题栏与保存按钮改用 Compose，编辑区仍是 CodeView。
 */
class CodeDialog private constructor() : ComposeDialogFragment() {

    constructor(code: String, disableEdit: Boolean = true, requestId: String? = null) : this() {
        arguments = Bundle().apply {
            putBoolean("disableEdit", disableEdit)
            putString("code", IntentData.put(code))
            putString("requestId", requestId)
        }
    }

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val args = arguments ?: Bundle()
        val readOnly = args.getBoolean("disableEdit")
        val code = args.getString("code")?.let { IntentData.get(it) } ?: ""
        val requestId = args.getString("requestId")
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                var codeView by remember { mutableStateOf<CodeView?>(null) }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(style.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (readOnly) "code view" else "code edit",
                            modifier = Modifier.weight(1f),
                            color = style.primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (readOnly) {
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.close),
                                palette = palette,
                                onClick = { dismissAllowingStateLoss() }
                            )
                        } else {
                            LegadoMiuixActionButton(
                                text = stringResource(R.string.action_save),
                                palette = palette,
                                primary = true,
                                onClick = {
                                    codeView?.text?.toString()?.let { codeText ->
                                        (parentFragment as? Callback)?.onCodeSave(codeText, requestId)
                                            ?: (activity as? Callback)?.onCodeSave(codeText, requestId)
                                    }
                                    dismissAllowingStateLoss()
                                }
                            )
                        }
                    }
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        factory = { ctx ->
                            CodeView(ctx).apply {
                                if (readOnly) disableEdit()
                                addLegadoPattern()
                                addJsonPattern()
                                addJsPattern()
                                setText(code)
                                codeView = this
                            }
                        }
                    )
                }
            }
        }
    }

    interface Callback {
        fun onCodeSave(code: String, requestId: String?)
    }
}
