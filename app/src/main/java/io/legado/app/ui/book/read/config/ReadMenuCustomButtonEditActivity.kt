package io.legado.app.ui.book.read.config

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.EventBus
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReadMenuCustomButton
import io.legado.app.ui.code.CodeEditActivity
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getClipText
import io.legado.app.utils.postEvent
import io.legado.app.utils.sendToClip
import io.legado.app.utils.showHelp
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 阅读菜单自定义按钮编辑（Compose 版）。
 */
class ReadMenuCustomButtonEditActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }
    private var button by mutableStateOf(ReadMenuCustomButton())
    private var loaded by mutableStateOf(false)
    private var editingField by mutableStateOf(-1)

    private val textEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val text = result.data?.getStringExtra("text")
                    ?: return@registerForActivityResult
                button = when (editingField) {
                    0 -> button.copy(script = text)
                    1 -> button.copy(jsLib = text)
                    else -> button
                }
            }
            editingField = -1
        }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        val id = intent.getLongExtra("id", 0L)
        lifecycleScope.launch {
            button = withContext(Dispatchers.IO) {
                appDb.readMenuCustomButtonDao.get(id)
            } ?: ReadMenuCustomButton()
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
                    .composeRootInsets()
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
                        text = stringResource(R.string.read_menu_custom_button_edit),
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
                                value = button.name,
                                colors = colors,
                                onChange = { button = button.copy(name = it) }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.login_url),
                                value = button.loginUrl,
                                colors = colors,
                                onChange = { button = button.copy(loginUrl = it) }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.login_ui),
                                value = button.loginUi,
                                colors = colors,
                                onChange = { button = button.copy(loginUi = it) }
                            )
                        }
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.auto_save_cookie),
                                checked = button.enabledCookieJar,
                                onCheckedChange = {
                                    button = button.copy(enabledCookieJar = it)
                                }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.timeout_millisecond),
                                value = button.validTimeout().toString(),
                                colors = colors,
                                onChange = {
                                    button = button.copy(
                                        timeoutMillisecond = it.toLongOrNull() ?: 3000L
                                    )
                                }
                            )
                        }
                        item {
                            Field(
                                label = stringResource(R.string.read_menu_button_script),
                                value = button.script,
                                colors = colors,
                                minLines = 6,
                                onFullEdit = {
                                    editingField = 0
                                    openFullEdit(
                                        button.script,
                                        getString(R.string.read_menu_button_script)
                                    )
                                },
                                onChange = { button = button.copy(script = it) }
                            )
                        }
                        item {
                            Field(
                                label = "jsLib",
                                value = button.jsLib,
                                colors = colors,
                                minLines = 4,
                                onFullEdit = {
                                    editingField = 1
                                    openFullEdit(button.jsLib, "jsLib")
                                },
                                onChange = { button = button.copy(jsLib = it) }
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
            title = getString(R.string.read_menu_custom_button_edit),
            labels = listOf(
                getString(R.string.copy_source),
                getString(R.string.paste_source),
                getString(R.string.help)
            )
        ) { index ->
            when (index) {
                0 -> sendToClip(GSON.toJson(buildButton()))
                1 -> pasteButton()
                2 -> showHelp("readMenuCustomButtonHelp")
            }
        }
    }

    private fun pasteButton() {
        val raw = getClipText()
        val imported = GSON.fromJsonObject<ReadMenuCustomButton>(raw).getOrNull()
        if (imported == null) {
            toastOnUi(R.string.wrong_format)
            return
        }
        button = imported.copy(
            id = button.id,
            order = button.order,
            updateTime = System.currentTimeMillis()
        )
        loaded = true
    }

    private fun buildButton(): ReadMenuCustomButton =
        button.copy(updateTime = System.currentTimeMillis())

    private fun save() {
        val edited = buildButton()
        if (edited.name.isBlank() || edited.script.isBlank()) {
            toastOnUi(R.string.read_menu_custom_button_save_invalid)
            return
        }
        lifecycleScope.launch {
            val id = withContext(Dispatchers.IO) {
                if (edited.id == 0L) {
                    val order = (appDb.readMenuCustomButtonDao.maxOrder() ?: 0) + 1
                    appDb.readMenuCustomButtonDao.insert(edited.copy(order = order))
                } else {
                    appDb.readMenuCustomButtonDao.update(edited)
                    edited.id
                }
            }
            postEvent(EventBus.READ_MENU_BUTTON_CHANGED, true)
            setResult(Activity.RESULT_OK, Intent().putExtra("id", id))
            finish()
        }
    }
}
