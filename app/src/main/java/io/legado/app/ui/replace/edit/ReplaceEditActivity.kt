package io.legado.app.ui.replace.edit

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.ui.code.CodeEditActivity
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showHelp
import io.legado.app.utils.toastOnUi

/**
 * 编辑替换规则（Compose 版），取代 activity_replace_edit.xml。
 */
class ReplaceEditActivity :
    VMBaseActivity<ComposeRootBinding, ReplaceEditViewModel>() {

    companion object {

        fun startIntent(
            context: Context,
            id: Long = -1,
            pattern: String? = null,
            isRegex: Boolean = false,
            scope: String? = null
        ): Intent {
            val intent = Intent(context, ReplaceEditActivity::class.java)
            intent.putExtra("id", id)
            intent.putExtra("pattern", pattern)
            intent.putExtra("isRegex", isRegex)
            intent.putExtra("scope", scope)
            return intent
        }

    }

    override val binding by lazy { ComposeRootBinding(this) }
    override val viewModel by viewModels<ReplaceEditViewModel>()

    private var rule by mutableStateOf(ReplaceRule())
    private var loaded by mutableStateOf(false)
    private var editingField by mutableStateOf(-1)

    private val textEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                val text = result.data?.getStringExtra("text")
                    ?: return@registerForActivityResult
                rule = when (editingField) {
                    0 -> rule.copy(pattern = text)
                    1 -> rule.copy(replacement = text)
                    else -> rule
                }
            }
            editingField = -1
        }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        viewModel.initData(intent) {
            rule = it
            loaded = true
        }
    }

    private fun initComposeContent() {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
            val colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = settings.primaryText,
                unfocusedTextColor = settings.primaryText,
                focusedContainerColor = androidx.compose.ui.graphics.Color(settings.row),
                unfocusedContainerColor = androidx.compose.ui.graphics.Color(settings.row),
                cursorColor = settings.accent,
                focusedBorderColor = settings.accent,
                unfocusedBorderColor = settings.divider
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // 标题栏躲开状态栏
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .background(settings.page)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { finish() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                            tint = settings.primaryText
                        )
                    }
                    Text(
                        text = stringResource(R.string.replace_rule_title),
                        modifier = Modifier.weight(1f),
                        color = settings.primaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    IconButton(onClick = { showMoreMenu() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_vert),
                            contentDescription = stringResource(R.string.more_menu),
                            tint = settings.primaryText
                        )
                    }
                    LegadoMiuixActionButton(
                        text = stringResource(R.string.action_save),
                        palette = palette.miuix,
                        primary = true,
                        onClick = { save() }
                    )
                }
                if (!loaded) {
                    Text(
                        text = stringResource(R.string.loading),
                        modifier = Modifier.padding(24.dp),
                        color = settings.secondaryText
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Field(
                                label = stringResource(R.string.name),
                                value = rule.name,
                                colors = colors,
                                onChange = { rule = rule.copy(name = it) }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.group),
                                value = rule.group,
                                colors = colors,
                                onChange = { rule = rule.copy(group = it) }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.replace_rule),
                                value = rule.pattern,
                                colors = colors,
                                minLines = 4,
                                onFullEdit = {
                                    editingField = 0
                                    openFullEdit(rule.pattern, getString(R.string.replace_rule))
                                },
                                onChange = { rule = rule.copy(pattern = it) }
                            )
                        }
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.use_regex),
                                checked = rule.isRegex,
                                onCheckedChange = { rule = rule.copy(isRegex = it) }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.replace_to),
                                value = rule.replacement,
                                colors = colors,
                                minLines = 4,
                                onFullEdit = {
                                    editingField = 1
                                    openFullEdit(rule.replacement, getString(R.string.replace_to))
                                },
                                onChange = { rule = rule.copy(replacement = it) }
                            )
                        }
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.scope_title),
                                checked = rule.scopeTitle,
                                onCheckedChange = { rule = rule.copy(scopeTitle = it) }
                            )
                        }
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.scope_content),
                                checked = rule.scopeContent,
                                onCheckedChange = { rule = rule.copy(scopeContent = it) }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.replace_scope),
                                value = rule.scope,
                                colors = colors,
                                onChange = { rule = rule.copy(scope = it) }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.replace_exclude_scope),
                                value = rule.excludeScope,
                                colors = colors,
                                onChange = { rule = rule.copy(excludeScope = it) }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.timeout_millisecond),
                                value = rule.timeoutMillisecond.toString(),
                                colors = colors,
                                onChange = {
                                    rule = rule.copy(timeoutMillisecond = it.toLongOrNull() ?: 3000L)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Field(
        label: String,
        value: String?,
        colors: androidx.compose.material3.TextFieldColors,
        minLines: Int = 1,
        onFullEdit: (() -> Unit)? = null,
        onChange: (String) -> Unit
    ) {
        val palette = rememberAppManagementPalette()
        Column {
            OutlinedTextField(
                value = value.orEmpty(),
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(label) },
                minLines = minLines,
                maxLines = if (minLines > 1) 12 else 1,
                shape = RoundedCornerShape(10.dp),
                colors = colors
            )
            if (onFullEdit != null) {
                Text(
                    text = "全屏编辑",
                    modifier = Modifier.padding(top = 2.dp, start = 4.dp),
                    color = palette.settings.accent,
                    fontSize = 12.sp
                )
            }
        }
    }

    private fun openFullEdit(text: String?, title: String) {
        textEditLauncher.launch(
            Intent(this, CodeEditActivity::class.java).apply {
                putExtra("text", text.orEmpty())
                putExtra("title", title)
            }
        )
    }

    private fun showMoreMenu() {
        showComposeActionListDialog(
            title = getString(R.string.replace_rule_title),
            labels = listOf(
                getString(R.string.copy_source),
                getString(R.string.paste_source),
                getString(R.string.help)
            )
        ) { index ->
            when (index) {
                0 -> sendToClip(GSON.toJson(getReplaceRule()))
                1 -> viewModel.pasteRule {
                    rule = it
                    loaded = true
                }

                2 -> showHelp("regexHelp")
            }
        }
    }

    private fun getReplaceRule(): ReplaceRule {
        return rule.copy(timeoutMillisecond = rule.timeoutMillisecond.coerceAtLeast(0))
    }

    private fun save() {
        viewModel.save(getReplaceRule()) {
            setResult(android.app.Activity.RESULT_OK)
            finish()
        }
    }
}
