package io.legado.app.ui.book.read.config

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.data.entities.Book
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.ComposeEditDialog
import io.legado.app.ui.widget.compose.LegadoMiuixCard
import io.legado.app.utils.toastOnUi
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 模拟阅读设置弹窗（Compose 版）。
 *
 * 取代 dialog_simulated_reading.xml。
 */
class SimulatedReadingDialog : ComposeEditDialog() {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private var book: Book? = null
    private var onSaved: (() -> Unit)? = null

    private var enabled by mutableStateOf(false)
    private var startChapter by mutableStateOf("0")
    private var dailyChapters by mutableStateOf("1")
    private var startDate by mutableStateOf("")

    override val dialogTitle: String
        get() = getString(R.string.simulated_reading)

    fun setup(book: Book, onSaved: () -> Unit) {
        this.book = book
        this.onSaved = onSaved
        enabled = book.getReadSimulating()
        startChapter = book.getStartChapter().toString()
        dailyChapters = book.getDailyChapters().toString()
        startDate = book.getStartDate()?.format(dateFormatter).orEmpty()
    }

    @Composable
    override fun FormContent(style: AppDialogStyle) {
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = style.primaryText,
            unfocusedTextColor = style.primaryText,
            focusedContainerColor = style.fieldSurface,
            unfocusedContainerColor = style.fieldSurface,
            cursorColor = style.accent,
            focusedBorderColor = style.accent.copy(alpha = 0.55f),
            unfocusedBorderColor = style.stroke,
            focusedPlaceholderColor = style.secondaryText,
            unfocusedPlaceholderColor = style.secondaryText
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppDialogSwitchRow(
                text = getString(R.string.switch_on),
                checked = enabled,
                onCheckedChange = { enabled = it }
            )
            LegadoMiuixCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { pickDate() },
                color = style.fieldSurface,
                contentColor = style.primaryText,
                cornerRadius = style.actionRadius
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = getString(R.string.start_from),
                        modifier = Modifier.weight(1f),
                        color = style.primaryText,
                        fontSize = 15.sp
                    )
                    Text(
                        text = startDate.ifBlank { "Select date" },
                        color = style.secondaryText,
                        fontSize = 14.sp
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = startChapter,
                    onValueChange = { value ->
                        startChapter = value.filter { it.isDigit() }.take(5)
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text(getString(R.string.start_chapter)) },
                    placeholder = { Text(getString(R.string.start)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(style.actionRadius),
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = dailyChapters,
                    onValueChange = { value ->
                        dailyChapters = value.filter { it.isDigit() }.take(5)
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text(getString(R.string.daily_chapters)) },
                    placeholder = { Text("3") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(style.actionRadius),
                    colors = fieldColors
                )
            }
        }
    }

    private fun pickDate() {
        val current = startDate.toLocalDateOrNull() ?: LocalDate.now()
        DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                startDate = LocalDate.of(year, month + 1, dayOfMonth).format(dateFormatter)
            },
            current.year,
            current.monthValue - 1,
            current.dayOfMonth
        ).show()
    }

    private fun String.toLocalDateOrNull(): LocalDate? {
        if (isBlank()) return null
        return runCatching { LocalDate.parse(this, dateFormatter) }.getOrNull()
    }

    override fun onConfirm(): Boolean {
        val target = book ?: return true
        val start = startChapter.toIntOrNull() ?: 0
        val num = dailyChapters.toIntOrNull()
            ?: if (dailyChapters.isEmpty()) target.totalChapterNum else 0
        val date = startDate.toLocalDateOrNull() ?: LocalDate.now()
        target.setStartDate(date)
        target.setDailyChapters(num)
        target.setStartChapter(start)
        target.setReadSimulating(enabled)
        target.save()
        onSaved?.invoke()
        return true
    }

    companion object {
        fun show(activity: androidx.fragment.app.FragmentActivity, book: Book, onSaved: () -> Unit) {
            SimulatedReadingDialog().apply {
                setup(book, onSaved)
            }.show(activity.supportFragmentManager, "SimulatedReadingDialog")
        }
    }
}
