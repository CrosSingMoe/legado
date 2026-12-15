package io.legado.app.ui.book.cache

import android.content.DialogInterface
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.help.book.getExportFileName
import io.legado.app.help.book.tryParesExportFileName
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.ComposeEditDialog
import io.legado.app.utils.verificationField

/**
 * 自定义导出章节弹窗（Compose 版）。
 *
 * 取代 dialog_select_section_export.xml。
 */
class SelectSectionExportDialog : ComposeEditDialog() {

    private var bookProvider: (() -> Book?)? = null
    private var onExportAll: (() -> Unit)? = null
    private var onExportSelected: ((Int, String) -> Unit)? = null

    private var allExport by mutableStateOf(false)
    private var selectExport by mutableStateOf(true)
    private var epubFilename by mutableStateOf("")
    private var epubSize by mutableStateOf("1")
    private var epubScope by mutableStateOf("")
    private var filenameHelper by mutableStateOf("Variable: name, author, epubIndex")
    private var scopeError by mutableStateOf<String?>(null)

    override val dialogTitle: String
        get() = getString(R.string.select_section_export)

    override val positiveText: String
        get() = getString(R.string.ok)

    override val negativeText: String
        get() = getString(R.string.cancel)

    fun setup(
        bookProvider: () -> Book?,
        onExportAll: () -> Unit,
        onExportSelected: (Int, String) -> Unit
    ) {
        this.bookProvider = bookProvider
        this.onExportAll = onExportAll
        this.onExportSelected = onExportSelected
        epubFilename = AppConfig.episodeExportFileName.orEmpty()
    }

    @Composable
    override fun FormContent(style: AppDialogStyle) {
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = style.primaryText,
            unfocusedTextColor = style.primaryText,
            disabledTextColor = style.secondaryText,
            focusedContainerColor = style.fieldSurface,
            unfocusedContainerColor = style.fieldSurface,
            disabledContainerColor = style.fieldSurface.copy(alpha = 0.58f),
            cursorColor = style.accent,
            focusedBorderColor = style.accent.copy(alpha = 0.55f),
            unfocusedBorderColor = style.stroke,
            disabledBorderColor = style.stroke.copy(alpha = 0.38f),
            focusedPlaceholderColor = style.secondaryText,
            unfocusedPlaceholderColor = style.secondaryText
        )
        val errorText = scopeError
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CheckOption(
                text = stringResource(R.string.export_all),
                checked = allExport,
                style = style,
                onCheckedChange = { checked ->
                    if (checked) {
                        allExport = true
                        selectExport = false
                    }
                }
            )
            CheckOption(
                text = stringResource(R.string.custom_export),
                checked = selectExport,
                style = style,
                onCheckedChange = { checked ->
                    if (checked) {
                        selectExport = true
                        allExport = false
                    }
                }
            )
            OutlinedTextField(
                value = epubFilename,
                onValueChange = { epubFilename = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = selectExport,
                singleLine = true,
                label = { Text(stringResource(R.string.export_file_name)) },
                trailingIcon = {
                    IconButton(
                        onClick = { analyzeFileName() },
                        enabled = selectExport
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_play_24dp),
                            contentDescription = "Execute script",
                            tint = if (selectExport) style.accent else style.secondaryText
                        )
                    }
                },
                supportingText = {
                    Text(text = filenameHelper, color = style.secondaryText)
                },
                shape = RoundedCornerShape(style.actionRadius),
                colors = fieldColors
            )
            OutlinedTextField(
                value = epubSize,
                onValueChange = { value ->
                    epubSize = value.filter { it.isDigit() }.take(6)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = selectExport,
                singleLine = true,
                label = { Text(stringResource(R.string.file_contains_number)) },
                shape = RoundedCornerShape(style.actionRadius),
                colors = fieldColors
            )
            OutlinedTextField(
                value = epubScope,
                onValueChange = { value ->
                    epubScope = value
                    if (scopeError != null) scopeError = null
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = selectExport,
                singleLine = true,
                label = { Text(stringResource(R.string.export_chapter_index)) },
                placeholder = { Text(text = "1-5,8,10-18") },
                isError = errorText != null,
                supportingText = if (errorText != null) {
                    { Text(text = errorText, color = style.danger) }
                } else {
                    null
                },
                shape = RoundedCornerShape(style.actionRadius),
                colors = fieldColors
            )
        }
    }

    @Composable
    private fun CheckOption(
        text: String,
        checked: Boolean,
        style: AppDialogStyle,
        onCheckedChange: (Boolean) -> Unit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(
                    checkedColor = style.accent,
                    uncheckedColor = style.secondaryText,
                    checkmarkColor = style.surface
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                color = style.primaryText,
                fontSize = 16.sp,
                fontFamily = style.bodyFontFamily
            )
        }
    }

    private fun analyzeFileName() {
        val js = epubFilename
        val book = bookProvider?.invoke()
        if (book != null && js.isNotEmpty() && tryParesExportFileName(js)) {
            filenameHelper = getString(R.string.result_analyzed) + ": " +
                book.getExportFileName("epub", 1, js)
        } else {
            filenameHelper = "Error"
        }
    }

    private fun persistFileName() {
        if (epubFilename.isNotEmpty() && tryParesExportFileName(epubFilename)) {
            AppConfig.episodeExportFileName = epubFilename
        }
    }

    override fun onConfirm(): Boolean {
        persistFileName()
        if (allExport) {
            onExportAll?.invoke()
            return true
        }
        if (!verificationField(epubScope)) {
            scopeError = getString(R.string.error_scope_input)
            return false
        }
        val size = epubSize.toIntOrNull() ?: 1
        onExportSelected?.invoke(size, epubScope)
        return true
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        persistFileName()
    }
}
