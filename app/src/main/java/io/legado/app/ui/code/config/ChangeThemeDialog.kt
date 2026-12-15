package io.legado.app.ui.code.config

import android.content.Context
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.ThemeConfig
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixChoiceRow
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt

/**
 * 代码编辑器的主题选择弹窗。
 *
 * 已迁移到 Compose：去掉 dialog_edit_change_theme.xml + RadioGroup。
 * 主题索引：左列 i -> i*2，右列 i -> i*2+1。
 */
class ChangeThemeDialog : ComposeDialogFragment() {

    private var callBack: CallBack? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is CallBack) {
            callBack = context
        }
    }

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                var auto by remember { mutableStateOf(AppConfig.editTemeAuto) }
                val isDark = auto && ThemeConfig.isDarkTheme()
                var themeIndex by remember {
                    mutableIntStateOf(if (isDark) AppConfig.editThemeDark else AppConfig.editTheme)
                }
                // 初次打开时同步给宿主
                androidx.compose.runtime.LaunchedEffect(themeIndex) {
                    callBack?.upTheme(themeIndex)
                }

                fun applyTheme(index: Int) {
                    themeIndex = index
                    if (isDark) {
                        putPrefInt(PreferKey.editThemeDark, index)
                    } else {
                        putPrefInt(PreferKey.editTheme, index)
                    }
                    callBack?.upTheme(index)
                }

                AppDialogFrame(
                    title = getString(R.string.change_theme),
                    scrollContent = false,
                    content = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            LegadoMiuixChoiceRow(
                                text = getString(R.string.system_auto),
                                selected = auto,
                                palette = palette,
                                onClick = {
                                    auto = !auto
                                    putPrefBoolean(PreferKey.editTemeAuto, auto)
                                }
                            )
                            Spacer(Modifier.size(6.dp))
                            ThemeChoiceColumns(
                                palette = palette,
                                themeIndex = themeIndex,
                                onSelect = ::applyTheme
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
                                text = getString(R.string.ok),
                                palette = palette,
                                primary = true,
                                onClick = { dismissAllowingStateLoss() }
                            )
                        }
                    }
                )
            }
        }
    }

    @Composable
    private fun ThemeChoiceColumns(
        palette: io.legado.app.ui.widget.compose.LegadoMiuixPalette,
        themeIndex: Int,
        onSelect: (Int) -> Unit
    ) {
        val leftNames = listOf(
            R.string.edit_theme_monokai_dimmed,
            R.string.edit_theme_modern_dark,
            R.string.edit_theme_solarized_dark,
            R.string.edit_theme_abyss
        )
        val rightNames = listOf(
            R.string.edit_theme_monokai,
            R.string.edit_theme_modern_light,
            R.string.edit_theme_solarized_light,
            R.string.edit_theme_quiet_light
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                leftNames.forEachIndexed { index, nameRes ->
                    val target = index * 2
                    LegadoMiuixChoiceRow(
                        text = getString(nameRes),
                        selected = themeIndex == target,
                        palette = palette,
                        onClick = { onSelect(target) }
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                rightNames.forEachIndexed { index, nameRes ->
                    val target = index * 2 + 1
                    LegadoMiuixChoiceRow(
                        text = getString(nameRes),
                        selected = themeIndex == target,
                        palette = palette,
                        onClick = { onSelect(target) }
                    )
                }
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

    interface CallBack {
        fun upTheme(index: Int)
    }
}