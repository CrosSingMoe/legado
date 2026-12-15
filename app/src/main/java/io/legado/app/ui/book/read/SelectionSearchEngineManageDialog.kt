package io.legado.app.ui.book.read

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.ui.widget.compose.LegadoMiuixPalette
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextFormDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.toastOnUi

/**
 * 划词搜索搜索引擎管理弹窗（Compose 版）。
 *
 * 取代 dialog_selection_search_engine_manage.xml。
 */
class SelectionSearchEngineManageDialog private constructor() : ComposeDialogFragment() {

    constructor(onChanged: (() -> Unit)? = null) : this() {
        this.onChanged = onChanged
    }

    private var onChanged: (() -> Unit)? = null

    private val engines = mutableStateListOf<ContentSelectConfig.SearchEngine>()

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
                LaunchedEffect(Unit) {
                    reloadEngines()
                }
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
                            text = stringResource(R.string.selection_search_engine_manage),
                            modifier = Modifier.weight(1f),
                            color = style.primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.close),
                            palette = palette,
                            onClick = { dismissAllowingStateLoss() }
                        )
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(engines, key = { _, engine -> engine.id }) { index, engine ->
                            EngineCard(
                                engine = engine,
                                index = index,
                                total = engines.size,
                                style = style,
                                palette = palette,
                                onMoveUp = {
                                    if (index > 0) {
                                        val item = engines.removeAt(index)
                                        engines.add(index - 1, item)
                                        saveAndRefresh()
                                    }
                                },
                                onMoveDown = {
                                    if (index < engines.size - 1) {
                                        val item = engines.removeAt(index)
                                        engines.add(index + 1, item)
                                        saveAndRefresh()
                                    }
                                },
                                onEdit = { showEditDialog(engine) },
                                onDelete = { confirmDelete(engine) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.restore_default),
                            palette = palette,
                            onClick = {
                                ContentSelectConfig.resetSearchEngines(requireContext())
                                reloadEngines()
                                onChanged?.invoke()
                            }
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.cancel),
                            palette = palette,
                            onClick = { dismissAllowingStateLoss() }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.add),
                            palette = palette,
                            primary = true,
                            onClick = { showEditDialog(null) }
                        )
                    }
                }
            }
        }
    }

    private fun reloadEngines() {
        engines.clear()
        engines.addAll(ContentSelectConfig.searchEngines(requireContext()))
    }

    private fun showEditDialog(engine: ContentSelectConfig.SearchEngine?) {
        showComposeTextFormDialog(
            title = getString(if (engine == null) R.string.add else R.string.edit),
            labels = listOf(
                getString(R.string.selection_search_engine_name),
                getString(R.string.selection_search_engine_url_hint),
                getString(R.string.selection_search_engine_hide_css_hint)
            ),
            initialValues = listOf(
                engine?.name.orEmpty(),
                engine?.url.orEmpty(),
                engine?.hideCss.orEmpty()
            ),
            validateInput = { values ->
                val name = values.getOrNull(0)?.trim().orEmpty()
                val url = values.getOrNull(1)?.trim().orEmpty()
                when {
                    name.isBlank() || url.isBlank() -> {
                        toastOnUi(R.string.cannot_empty)
                        false
                    }
                    !url.startsWith("http://", true) && !url.startsWith("https://", true) -> {
                        toastOnUi(R.string.selection_search_engine_url_error)
                        false
                    }
                    else -> true
                }
            }
        ) { values ->
            val edited = ContentSelectConfig.SearchEngine(
                id = engine?.id ?: "engine_${System.currentTimeMillis()}",
                name = values.getOrNull(0).orEmpty().trim(),
                url = values.getOrNull(1).orEmpty().trim(),
                hideCss = values.getOrNull(2).orEmpty().trim()
            )
            val index = engines.indexOfFirst { it.id == edited.id }
            if (index >= 0) {
                engines[index] = edited
            } else {
                engines.add(edited)
            }
            saveAndRefresh()
        }
    }

    private fun confirmDelete(engine: ContentSelectConfig.SearchEngine) {
        showComposeConfirmDialog(
            title = getString(R.string.delete),
            message = engine.name,
            dangerPositive = true,
            onPositive = {
                engines.removeAll { it.id == engine.id }
                if (engines.isEmpty()) {
                    engines.addAll(ContentSelectConfig.defaultSearchEngines)
                }
                saveAndRefresh()
            }
        )
    }

    private fun saveAndRefresh() {
        ContentSelectConfig.saveSearchEngines(requireContext(), engines.toList())
        reloadEngines()
        onChanged?.invoke()
    }
}

@Composable
private fun EngineCard(
    engine: ContentSelectConfig.SearchEngine,
    index: Int,
    total: Int,
    style: AppDialogStyle,
    palette: LegadoMiuixPalette,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    LegadoMiuixCard(
        modifier = Modifier.fillMaxWidth(),
        color = style.fieldSurface,
        contentColor = style.primaryText,
        cornerRadius = style.actionRadius,
        insidePadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = engine.name,
            color = style.primaryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = engine.url,
            modifier = Modifier.padding(top = 5.dp, bottom = 6.dp),
            color = style.secondaryText,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (!engine.hideCss.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.selection_search_engine_hide_css_enabled),
                modifier = Modifier.padding(bottom = 6.dp),
                color = style.accent,
                fontSize = 12.sp
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            EngineActionButton(
                text = "上移",
                enabled = index > 0,
                palette = palette,
                style = style,
                onClick = onMoveUp
            )
            EngineActionButton(
                text = "下移",
                enabled = index < total - 1,
                palette = palette,
                style = style,
                onClick = onMoveDown
            )
            EngineActionButton(
                text = stringResource(R.string.edit),
                palette = palette,
                style = style,
                onClick = onEdit
            )
            EngineActionButton(
                text = stringResource(R.string.delete),
                palette = palette,
                style = style,
                danger = true,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun EngineActionButton(
    text: String,
    palette: LegadoMiuixPalette,
    style: AppDialogStyle,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    LegadoMiuixActionButton(
        text = text,
        palette = palette,
        onClick = {
            if (enabled) onClick()
        },
        modifier = Modifier
            .padding(start = 6.dp)
            .alpha(if (enabled) 1f else 0.4f),
        danger = danger,
        cornerRadius = style.actionRadius,
        minWidth = 0.dp,
        minHeight = 34.dp,
        insidePadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    )
}
