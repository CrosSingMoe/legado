package io.legado.app.ui.widget.compose

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity

/**
 * 通用「滑块取值」弹窗（Phase 1 基础设施）。
 *
 * 用于替换各类 `alert { customView { 单个 SeekBar } }` 写法。
 */
class SliderValueDialog private constructor() : ComposeDialogFragment() {

    constructor(
        title: String,
        value: Int,
        range: IntRange,
        valueSuffix: String = "",
        onConfirm: (Int) -> Unit
    ) : this() {
        arguments = Bundle().apply {
            putString("title", title)
            putInt("value", value)
            putInt("min", range.first)
            putInt("max", range.last)
            putString("suffix", valueSuffix)
        }
        this.onConfirmCallback = onConfirm
    }

    private var onConfirmCallback: ((Int) -> Unit)? = null

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        val args = arguments ?: Bundle()
        val title = args.getString("title").orEmpty()
        val initial = args.getInt("value", 0)
        val min = args.getInt("min", 0)
        val max = args.getInt("max", 100)
        val suffix = args.getString("suffix").orEmpty()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                var current by remember { mutableIntStateOf(initial.coerceIn(min, max)) }
                AppDialogFrame(
                    title = title,
                    scrollContent = false,
                    content = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AppDialogSliderRow(
                                title = title,
                                value = current,
                                range = min..max,
                                onValueChange = { current = it },
                                showStepper = true,
                                valueFormatter = { "$it$suffix" }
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
                                text = "取消",
                                palette = palette,
                                primary = false,
                                onClick = { dismissAllowingStateLoss() }
                            )
                            Spacer(Modifier.size(8.dp))
                            LegadoMiuixActionButton(
                                text = "确定",
                                palette = palette,
                                primary = true,
                                onClick = {
                                    onConfirmCallback?.invoke(current)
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
            window.setBackgroundDrawableResource(io.legado.app.R.color.transparent)
        }
    }

    companion object {
        fun show(
            activity: FragmentActivity,
            title: String,
            value: Int,
            range: IntRange,
            valueSuffix: String = "",
            onConfirm: (Int) -> Unit
        ) {
            SliderValueDialog(title, value, range, valueSuffix, onConfirm)
                .show(activity.supportFragmentManager, "SliderValueDialog")
        }
    }
}