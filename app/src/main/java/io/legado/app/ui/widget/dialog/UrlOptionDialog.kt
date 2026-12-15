package io.legado.app.ui.widget.dialog

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.view.ViewGroup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.AppDialogStyle
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.LegadoComposeTheme
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.GSON
import io.legado.app.utils.setLayout

/**
 * URL 选项编辑弹窗（Compose 版）。
 *
 * 取代 dialog_url_option_edit.xml。
 */
class UrlOptionDialog(context: Context, private val success: (String) -> Unit) : Dialog(context) {

    private val state = UrlOptionState()

    override fun onStart() {
        super.onStart()
        setLayout(1f, ViewGroup.LayoutParams.MATCH_PARENT)
        window?.setBackgroundDrawableResource(R.color.transparent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val composeView = ComposeView(context).apply {
            setContent {
                LegadoComposeTheme {
                    val style = rememberAppDialogStyle()
                    val palette = style.toMiuixPalette()
                    val consumeClicks = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { dismiss() }
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = consumeClicks,
                                    indication = null
                                ) {}
                        ) {
                            AppDialogFrame(
                                title = stringResource(R.string.url_option),
                                scrollContent = true,
                                content = {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AppDialogSwitchRow(
                                            text = "useWebView",
                                            checked = state.useWebView,
                                            onCheckedChange = { state.useWebView = it }
                                        )
                                        UrlOptionField(
                                            value = state.method,
                                            onValueChange = { state.method = it },
                                            label = "method",
                                            placeholder = "POST / GET",
                                            style = style
                                        )
                                        UrlOptionField(
                                            value = state.charset,
                                            onValueChange = { state.charset = it },
                                            label = "charset",
                                            style = style
                                        )
                                        UrlOptionField(
                                            value = state.headers,
                                            onValueChange = { state.headers = it },
                                            label = "headers",
                                            style = style
                                        )
                                        UrlOptionField(
                                            value = state.body,
                                            onValueChange = { state.body = it },
                                            label = "body",
                                            style = style
                                        )
                                        UrlOptionField(
                                            value = state.type,
                                            onValueChange = { state.type = it },
                                            label = "type",
                                            style = style
                                        )
                                        UrlOptionField(
                                            value = state.retry,
                                            onValueChange = { state.retry = it },
                                            label = "retry",
                                            style = style
                                        )
                                        UrlOptionField(
                                            value = state.webJs,
                                            onValueChange = { state.webJs = it },
                                            label = "webJs",
                                            style = style
                                        )
                                        UrlOptionField(
                                            value = state.js,
                                            onValueChange = { state.js = it },
                                            label = "js",
                                            style = style
                                        )
                                        UrlOptionField(
                                            value = state.bodyJs,
                                            onValueChange = { state.bodyJs = it },
                                            label = "bodyJs",
                                            style = style
                                        )
                                        UrlOptionField(
                                            value = state.dnsIp,
                                            onValueChange = { state.dnsIp = it },
                                            label = "dnsIp",
                                            style = style
                                        )
                                    }
                                },
                                actions = {
                                    LegadoMiuixActionButton(
                                        text = stringResource(R.string.ok),
                                        palette = palette,
                                        primary = true,
                                        onClick = {
                                            success.invoke(GSON.toJson(getUrlOption()))
                                            dismiss()
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
        setContentView(composeView)
    }

    private fun getUrlOption(): AnalyzeUrl.UrlOption {
        val urlOption = AnalyzeUrl.UrlOption()
        urlOption.useWebView(state.useWebView)
        urlOption.setMethod(state.method)
        urlOption.setCharset(state.charset)
        urlOption.setHeaders(state.headers)
        urlOption.setBody(state.body)
        urlOption.setRetry(state.retry)
        urlOption.setType(state.type)
        urlOption.setWebJs(state.webJs)
        urlOption.setJs(state.js)
        urlOption.setJs(state.bodyJs)
        urlOption.setDnsIp(state.dnsIp)
        return urlOption
    }
}

private class UrlOptionState {
    var useWebView by mutableStateOf(false)
    var method by mutableStateOf("")
    var charset by mutableStateOf("")
    var headers by mutableStateOf("")
    var body by mutableStateOf("")
    var type by mutableStateOf("")
    var retry by mutableStateOf("")
    var webJs by mutableStateOf("")
    var js by mutableStateOf("")
    var bodyJs by mutableStateOf("")
    var dnsIp by mutableStateOf("")
}

@Composable
private fun UrlOptionField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    style: AppDialogStyle,
    placeholder: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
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
            unfocusedLabelColor = style.secondaryText,
            focusedPlaceholderColor = style.secondaryText,
            unfocusedPlaceholderColor = style.secondaryText
        ),
        textStyle = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(
            color = style.primaryText,
            fontFamily = style.bodyFontFamily
        )
    )
}
