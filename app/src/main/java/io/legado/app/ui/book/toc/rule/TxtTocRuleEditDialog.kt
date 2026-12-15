package io.legado.app.ui.book.toc.rule

import android.app.Application
import android.app.Dialog
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentDialog
import androidx.activity.OnBackPressedCallback
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.base.BaseViewModel
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.TxtTocRule
import io.legado.app.exception.NoStackTraceException
import io.legado.app.ui.widget.code.CodeView
import io.legado.app.ui.widget.code.addJsPattern
import io.legado.app.ui.widget.code.addJsonPattern
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getClipText
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.sendToClip
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/**
 * TXT 目录规则编辑弹窗（Compose 版）。
 *
 * 取代 dialog_toc_regex_edit.xml。
 */
class TxtTocRuleEditDialog() : ComposeDialogFragment() {

    constructor(id: Long?) : this() {
        id ?: return
        arguments = Bundle().apply {
            putLong("id", id)
        }
    }

    override val dialogWidth: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private val viewModel by viewModels<ViewModel>()
    private val callback get() = (parentFragment as? Callback) ?: activity as? Callback

    private var ruleName by mutableStateOf("")
    private var ruleRegex by mutableStateOf("")
    private var ruleReplacement by mutableStateOf("")
    private var ruleExample by mutableStateOf("")

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                handleClose()
                true
            } else {
                false
            }
        }
        (dialog as? ComponentDialog)?.onBackPressedDispatcher?.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleClose()
                }
            }
        )
        return dialog
    }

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
                    viewModel.initData(arguments?.getLong("id")) {
                        upRuleView(it)
                    }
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
                            text = stringResource(R.string.txt_toc_rule),
                            modifier = Modifier.weight(1f),
                            color = style.primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.copy_rule),
                            palette = palette,
                            onClick = {
                                requireContext().sendToClip(GSON.toJson(getRuleFromView()))
                            },
                            minWidth = 56.dp,
                            insidePadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 8.dp,
                                vertical = 8.dp
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.paste_rule),
                            palette = palette,
                            onClick = {
                                viewModel.pasteRule {
                                    upRuleView(it)
                                }
                            },
                            minWidth = 56.dp,
                            insidePadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 8.dp,
                                vertical = 8.dp
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.action_save),
                            palette = palette,
                            primary = true,
                            onClick = { save() },
                            minWidth = 56.dp,
                            insidePadding = androidx.compose.foundation.layout.PaddingValues(
                                horizontal = 8.dp,
                                vertical = 8.dp
                            )
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                    ) {
                        RuleField(
                            value = ruleName,
                            onValueChange = { ruleName = it },
                            label = stringResource(R.string.name),
                            style = style
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        RuleField(
                            value = ruleRegex,
                            onValueChange = { ruleRegex = it },
                            label = stringResource(R.string.regex),
                            style = style
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.replace_to_js),
                            color = style.secondaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            factory = { ctx ->
                                CodeView(ctx).apply {
                                    addJsonPattern()
                                    addJsPattern()
                                    setText(ruleReplacement)
                                    doAfterTextChanged { editable ->
                                        ruleReplacement = editable?.toString().orEmpty()
                                    }
                                }
                            },
                            update = { codeView ->
                                val current = codeView.text?.toString().orEmpty()
                                if (current != ruleReplacement) {
                                    codeView.setText(ruleReplacement)
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        RuleField(
                            value = ruleExample,
                            onValueChange = { ruleExample = it },
                            label = stringResource(R.string.example),
                            style = style
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }

    private fun upRuleView(tocRule: TxtTocRule?) {
        ruleName = tocRule?.name.orEmpty()
        ruleRegex = tocRule?.rule.orEmpty()
        ruleReplacement = tocRule?.replacement.orEmpty()
        ruleExample = tocRule?.example.orEmpty()
    }

    private fun getRuleFromView(): TxtTocRule {
        val tocRule = viewModel.tocRule ?: TxtTocRule().apply {
            viewModel.tocRule = this
        }
        tocRule.name = ruleName
        tocRule.rule = ruleRegex
        tocRule.replacement = ruleReplacement
        tocRule.example = ruleExample
        return tocRule
    }

    private fun isSame(): Boolean {
        val tocRule = viewModel.tocRule ?: return ruleName.isEmpty()
        return tocRule.name == ruleName &&
            tocRule.rule == ruleRegex &&
            tocRule.replacement == ruleReplacement &&
            tocRule.example == ruleExample
    }

    private fun save() {
        val tocRule = getRuleFromView()
        if (checkValid(tocRule)) {
            callback?.saveTxtTocRule(tocRule)
            dismissAllowingStateLoss()
        }
    }

    private fun handleClose() {
        if (!isSame()) {
            showComposeConfirmDialog(
                title = getString(R.string.exit),
                message = getString(R.string.exit_no_save),
                positiveText = getString(R.string.yes),
                negativeText = getString(R.string.no),
                onPositive = { dismissAllowingStateLoss() }
            )
        } else {
            dismissAllowingStateLoss()
        }
    }

    private fun checkValid(tocRule: TxtTocRule): Boolean {
        if (tocRule.name.isEmpty()) {
            toastOnUi("名称不能为空")
            return false
        }
        try {
            Pattern.compile(tocRule.rule, Pattern.MULTILINE)
        } catch (ex: PatternSyntaxException) {
            AppLog.put("正则语法错误或不支持(txt)：${ex.localizedMessage}", ex, true)
            return false
        }
        return true
    }

    class ViewModel(application: Application) : BaseViewModel(application) {

        var tocRule: TxtTocRule? = null

        fun initData(id: Long?, finally: (tocRule: TxtTocRule?) -> Unit) {
            if (tocRule != null) return
            execute {
                if (id == null) return@execute
                tocRule = appDb.txtTocRuleDao.get(id)
            }.onFinally {
                finally.invoke(tocRule)
            }
        }

        fun pasteRule(success: (TxtTocRule) -> Unit) {
            execute(context = Dispatchers.Main) {
                val text = context.getClipText()
                if (text.isNullOrBlank()) {
                    throw NoStackTraceException("剪贴板为空")
                }
                GSON.fromJsonObject<TxtTocRule>(text).getOrNull()
                    ?: throw NoStackTraceException("格式不对")
            }.onSuccess {
                success.invoke(it)
            }.onError {
                context.toastOnUi(it.localizedMessage ?: "Error")
                it.printOnDebug()
            }
        }
    }

    interface Callback {
        fun saveTxtTocRule(txtTocRule: TxtTocRule)
    }
}

@androidx.compose.runtime.Composable
private fun RuleField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    style: io.legado.app.ui.widget.compose.AppDialogStyle
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        shape = RoundedCornerShape(style.actionRadius),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = style.primaryText,
            unfocusedTextColor = style.primaryText,
            focusedContainerColor = style.fieldSurface,
            unfocusedContainerColor = style.fieldSurface,
            cursorColor = style.accent,
            focusedBorderColor = style.accent.copy(alpha = 0.55f),
            unfocusedBorderColor = style.stroke,
            focusedLabelColor = style.accent,
            unfocusedLabelColor = style.secondaryText
        ),
        textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
            color = style.primaryText,
            fontFamily = style.bodyFontFamily
        )
    )
}
