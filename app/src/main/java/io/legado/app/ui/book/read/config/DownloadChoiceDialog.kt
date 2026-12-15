package io.legado.app.ui.book.read.config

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import io.legado.app.R
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette

/**
 * 离线缓存章节范围弹窗（Compose 版）。
 *
 * 取代 dialog_download_choice.xml + alert { customView }。
 */
class DownloadChoiceDialog private constructor() : ComposeDialogFragment() {

    constructor(
        defaultStart: Int,
        defaultEnd: Int,
        onConfirm: (start: Int, end: Int) -> Unit
    ) : this() {
        arguments = Bundle().apply {
            putInt("start", defaultStart)
            putInt("end", defaultEnd)
        }
        this.onConfirmCallback = onConfirm
    }

    private var onConfirmCallback: ((Int, Int) -> Unit)? = null

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        val args = arguments ?: Bundle()
        val defaultStart = args.getInt("start", 1)
        val defaultEnd = args.getInt("end", 1)
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                var startText by remember { mutableStateOf(defaultStart.toString()) }
                var endText by remember { mutableStateOf(defaultEnd.toString()) }
                AppDialogFrame(
                    title = getString(R.string.offline_cache),
                    scrollContent = false,
                    content = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = startText,
                                onValueChange = { startText = it.filter(Char::isDigit) },
                                label = { Text(getString(R.string.chapter)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            )
                            OutlinedTextField(
                                value = endText,
                                onValueChange = { endText = it.filter(Char::isDigit) },
                                label = { Text(getString(R.string.to)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                            Spacer(Modifier.weight(1f))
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
                                    val start = startText.toIntOrNull() ?: defaultStart
                                    val end = endText.toIntOrNull() ?: defaultEnd
                                    onConfirmCallback?.invoke(start, end)
                                    dismissAllowingStateLoss()
                                }
                            )
                        }
                    }
                )
            }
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

    companion object {
        fun show(
            activity: FragmentActivity,
            defaultStart: Int,
            defaultEnd: Int,
            onConfirm: (Int, Int) -> Unit
        ) {
            DownloadChoiceDialog(defaultStart, defaultEnd, onConfirm)
                .show(activity.supportFragmentManager, "DownloadChoiceDialog")
        }
    }
}