package io.legado.app.ui.code.config

import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_LINE_SEPARATOR
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_FOR_EMPTY_LINE
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_INNER
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_IN_SELECTION
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_LEADING
import io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_TRAILING
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixChoiceRow
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeNumberPickerDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt

/**
 * 代码编辑器设置弹窗（Compose 版）。
 *
 * 取代 dialog_edit_settings.xml。
 */
class SettingsDialog private constructor() : ComposeDialogFragment() {

    constructor(context: Context, callBack: CallBack) : this() {
        appContext = context.applicationContext
        this.callBack = callBack
    }

    private var appContext: Context? = null
    private var callBack: CallBack? = null
    private val initialNonPrintable = AppConfig.editNonPrintable

    private var fontScale by mutableIntStateOf(AppConfig.editFontScale)
    private var autoComplete by mutableStateOf(AppConfig.editAutoComplete)
    private var nonPrintable by mutableIntStateOf(AppConfig.editNonPrintable)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                AppDialogFrame(
                    title = stringResource(R.string.config_settings),
                    scrollContent = true,
                    content = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LegadoMiuixChoiceRow(
                                text = requireContext().getString(R.string.font_size, fontScale),
                                selected = false,
                                palette = palette,
                                onClick = { showFontSizePicker() },
                                showSelectedMark = false
                            )
                            AppDialogSwitchRow(
                                text = stringResource(R.string.auto_complete),
                                checked = autoComplete,
                                onCheckedChange = { checked ->
                                    autoComplete = checked
                                    putPrefBoolean(PreferKey.editAutoComplete, checked)
                                    callBack?.upEdit(autoComplete = checked)
                                }
                            )
                            NonPrintableSectionTitle(style)
                            NonPrintableSwitch(
                                text = stringResource(R.string.whitespace_leading),
                                flag = FLAG_DRAW_WHITESPACE_LEADING
                            )
                            NonPrintableSwitch(
                                text = stringResource(R.string.whitespace_inner),
                                flag = FLAG_DRAW_WHITESPACE_INNER
                            )
                            NonPrintableSwitch(
                                text = stringResource(R.string.whitespace_trailing),
                                flag = FLAG_DRAW_WHITESPACE_TRAILING
                            )
                            NonPrintableSwitch(
                                text = stringResource(R.string.whitespace_empty),
                                flag = FLAG_DRAW_WHITESPACE_FOR_EMPTY_LINE
                            )
                            NonPrintableSwitch(
                                text = stringResource(R.string.line_separator),
                                flag = FLAG_DRAW_LINE_SEPARATOR
                            )
                            NonPrintableSwitch(
                                text = stringResource(R.string.whitespace_selection),
                                flag = FLAG_DRAW_WHITESPACE_IN_SELECTION
                            )
                        }
                    },
                    actions = {
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.ok),
                            palette = palette,
                            primary = true,
                            onClick = { dismissAllowingStateLoss() }
                        )
                    }
                )
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun NonPrintableSectionTitle(style: AppDialogStyle) {
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.non_printable_set),
            color = style.accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth()
        )
    }

    @androidx.compose.runtime.Composable
    private fun NonPrintableSwitch(text: String, flag: Int) {
        AppDialogSwitchRow(
            text = text,
            checked = nonPrintable and flag != 0,
            onCheckedChange = { on ->
                nonPrintable = if (on) nonPrintable or flag else nonPrintable and flag.inv()
            }
        )
    }

    private fun showFontSizePicker() {
        showComposeNumberPickerDialog(
            title = getString(R.string.font_scale),
            value = fontScale,
            minValue = 9,
            maxValue = 36,
            customText = getString(R.string.btn_default_s),
            onValue = { value ->
                fontScale = value
                putPrefInt(PreferKey.editFontScale, value)
                callBack?.upEdit(fontSize = value)
            },
            onCustom = {
                fontScale = 16
                putPrefInt(PreferKey.editFontScale, 16)
                callBack?.upEdit(fontSize = 16)
            }
        )
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (nonPrintable != initialNonPrintable) {
            putPrefInt(PreferKey.editNonPrintable, nonPrintable)
            callBack?.upEdit(editNonPrintable = nonPrintable)
        }
    }

    interface CallBack {
        fun upEdit(fontSize: Int? = null, autoComplete: Boolean? = null, autoWarp: Boolean? = null, editNonPrintable: Int? = null)
    }
}
