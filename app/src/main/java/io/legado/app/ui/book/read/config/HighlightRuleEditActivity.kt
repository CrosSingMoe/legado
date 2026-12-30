package io.legado.app.ui.book.read.config

import android.content.Intent
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.google.gson.Gson
import com.jaredrummler.android.colorpicker.ColorPickerDialog
import com.jaredrummler.android.colorpicker.ColorPickerDialogListener
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.help.book.highlight.HighlightDocument
import io.legado.app.help.book.highlight.HighlightMatcher
import io.legado.app.help.book.highlight.HighlightRule
import io.legado.app.help.book.highlight.HighlightRules
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.help.reader.ReaderAssetReferences
import io.legado.app.help.reader.ReaderAssets
import io.legado.app.ui.widget.compose.AppDialogSwitchRow
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.nodes.Document
import java.io.ByteArrayInputStream

class HighlightRuleEditActivity : BaseActivity<ComposeRootBinding>(), ColorPickerDialogListener {

    override val binding by lazy { ComposeRootBinding(this) }
    private var rule by mutableStateOf(HighlightRule())
    private var loaded by mutableStateOf(false)
    private var saving by mutableStateOf(false)
    private var selectingAsset by mutableStateOf(false)
    private var sampleState by mutableStateOf("")
    private var previewJob: Job? = null
    private var assetLabelJob: Job? = null
    private var pendingFont: String? = null
    private var pendingImage: String? = null
    private var typeLabel by mutableStateOf("")
    private var colorLabel by mutableStateOf("")
    private var fontLabel by mutableStateOf("")
    private var imageLabel by mutableStateOf("")
    private var underlineModeLabel by mutableStateOf("")
    private var imageFitLabel by mutableStateOf("")
    private var underlineWidthText by mutableStateOf("1")
    private var underlineOffsetText by mutableStateOf("3")
    private var imageScaleText by mutableStateOf("1")
    private var previewView: WebView? = null

    private val fontPicker =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                pendingFont = result.data?.getStringExtra("assetId")
                applyAssetSelection()
            }
        }
    private val imagePicker =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                pendingImage = result.data?.getStringExtra("assetId")
                applyAssetSelection()
            }
        }

    private val editingId get() = intent.getStringExtra("id")
    private val types = listOf(
        "textColor", "background", "underline", "doubleLine", "wavyLine", "strikethrough"
    )
    private val typeLabels = listOf("文字上色", "背景上色", "下划线", "双下划线", "波浪线", "删除线")
    private val colors = listOf(
        "accent", "red", "orange", "yellow", "green", "teal", "blue", "purple", "pink", "brown", "gray"
    )
    private val colorLabels = listOf(
        "阅读强调色", "红色", "橙色", "黄色", "绿色", "青色", "蓝色", "紫色", "粉色", "棕色", "灰色"
    )
    private val underlineModes = listOf(0, 1, 2, 3, 4, 5)
    private val underlineModeLabels = listOf("跟随样式", "实线", "虚线", "波浪线", "双线", "SVG 路径")
    private val imageFits = listOf(0, 1, 2, 3)
    private val imageFitLabels = listOf("平铺", "拉伸", "裁切填满", "九宫格")

    private companion object {
        const val COLOR_NIGHT_TEXT = 1301
        const val COLOR_NIGHT_BG = 1302
        const val COLOR_NIGHT_UNDERLINE = 1303
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        if (pendingFont == null) pendingFont = savedInstanceState?.getString("pendingFont")
        if (pendingImage == null) pendingImage = savedInstanceState?.getString("pendingImage")
        initComposeContent()
        lifecycleScope.launch {
            try {
                val saved = savedInstanceState?.getString("draft")
                rule = if (saved != null) Gson().fromJson(saved, HighlightRule::class.java)
                else {
                    val id = editingId
                    if (id == null) HighlightRule() else withContext(Dispatchers.IO) {
                        HighlightRules.store.all().find { it.id == id }
                            ?: error("此高亮规则已被删除，请返回管理页刷新")
                    }
                }
                sampleState = savedInstanceState?.getString("sample")
                    ?: getString(R.string.highlight_rule_sample_text)
                loaded = true
                underlineWidthText = formatNumber(rule.underlineWidth)
                underlineOffsetText = formatNumber(rule.underlineOffset)
                imageScaleText = formatNumber(rule.bgImageScale)
                updateButtons()
                applyAssetSelection()
                preview(showError = false)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
            }
        }
    }

    private fun initComposeContent() {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
            val colors2 = OutlinedTextFieldDefaults.colors(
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
                    // 和列表页一致：躲开状态栏与底部手势区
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
                        text = stringResource(R.string.highlight_rule_edit),
                        modifier = Modifier.weight(1f),
                        color = settings.primaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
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
                            OutlinedTextField(
                                value = rule.name,
                                onValueChange = { rule = rule.copy(name = it) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.name)) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = colors2
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = rule.groupName,
                                onValueChange = { rule = rule.copy(groupName = it) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.highlight_rule_group)) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = colors2
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = rule.keyword,
                                onValueChange = { rule = rule.copy(keyword = it) },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.highlight_rule_keyword)) },
                                minLines = 2,
                                maxLines = 6,
                                shape = RoundedCornerShape(10.dp),
                                colors = colors2
                            )
                        }
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.enable),
                                checked = rule.enabled,
                                onCheckedChange = { rule = rule.copy(enabled = it) }
                            )
                        }
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.highlight_rule_global),
                                checked = rule.global,
                                onCheckedChange = { rule = rule.copy(global = it) }
                            )
                        }
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.highlight_rule_regex),
                                checked = rule.isRegex,
                                onCheckedChange = { rule = rule.copy(isRegex = it) }
                            )
                        }
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.highlight_rule_multiline),
                                checked = rule.isMultiline,
                                onCheckedChange = { rule = rule.copy(isMultiline = it) }
                            )
                        }
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.highlight_rule_title),
                                checked = rule.resolvedTargetScope() == 1,
                                // 开关同时写两栏：只写老字段的话，导入进来 targetScope = 2 的规则
                                // 会把它盖掉，勾了没反应。
                                onCheckedChange = {
                                    rule = rule.copy(titleOnly = it, targetScope = if (it) 1 else 0)
                                }
                            )
                        }
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.highlight_rule_styled),
                                checked = rule.applyToStyledBooks,
                                onCheckedChange = { rule = rule.copy(applyToStyledBooks = it) }
                            )
                        }
                        item {
                            ActionRow(typeLabel) {
                                if (loaded && !saving) {
                                    showComposeChoiceListDialog(
                                        getString(R.string.highlight_rule_type),
                                        typeLabels
                                    ) {
                                        rule = rule.copy(styleType = types[it])
                                        updateButtons()
                                    }
                                }
                            }
                        }
                        item {
                            ActionRow(colorLabel) {
                                if (loaded && !saving) {
                                    showComposeChoiceListDialog(
                                        getString(R.string.highlight_rule_color),
                                        colorLabels
                                    ) {
                                        rule = rule.copy(styleColorType = colors[it])
                                        updateButtons()
                                    }
                                }
                            }
                        }
                        item {
                            ActionRow(fontLabel) {
                                if (loaded && !saving) fontPicker.launch(
                                    Intent(this@HighlightRuleEditActivity, ReaderAssetManageActivity::class.java)
                                        .putExtra("pickKind", "font")
                                        .putExtra(
                                            "selectedId",
                                            ReaderAssetReferences.selectedFont(rule.styleCssText)
                                        )
                                )
                            }
                        }
                        item {
                            ActionRow(imageLabel) {
                                if (loaded && !saving) imagePicker.launch(
                                    Intent(this@HighlightRuleEditActivity, ReaderAssetManageActivity::class.java)
                                        .putExtra("pickKind", "image")
                                        .putExtra("selectedId", rule.asset)
                                )
                            }
                        }
                        // ---------- 原生画线 ----------
                        item {
                            ActionRow(underlineModeLabel) {
                                if (loaded && !saving) {
                                    showComposeChoiceListDialog(
                                        getString(R.string.highlight_rule_underline_mode),
                                        underlineModeLabels
                                    ) {
                                        rule = rule.copy(underlineMode = underlineModes[it])
                                        updateButtons()
                                    }
                                }
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = underlineWidthText,
                                onValueChange = {
                                    underlineWidthText = it
                                    it.toFloatOrNull()?.let { value ->
                                        rule = rule.copy(underlineWidth = value.coerceIn(0.1f, 10f))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.highlight_rule_underline_width)) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = colors2
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = underlineOffsetText,
                                onValueChange = {
                                    underlineOffsetText = it
                                    it.toFloatOrNull()?.let { value ->
                                        rule = rule.copy(underlineOffset = value.coerceIn(0f, 20f))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.highlight_rule_underline_offset)) },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                colors = colors2
                            )
                        }
                        if (rule.underlineMode == 5) {
                            item {
                                OutlinedTextField(
                                    value = rule.underlineSvgPath.orEmpty(),
                                    onValueChange = { rule = rule.copy(underlineSvgPath = it) },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(R.string.highlight_rule_underline_svg)) },
                                    minLines = 2,
                                    maxLines = 6,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = colors2
                                )
                            }
                        }
                        // ---------- 背景图绘制 ----------
                        if (!rule.asset.isNullOrBlank()) {
                            item {
                                ActionRow(imageFitLabel) {
                                    if (loaded && !saving) {
                                        showComposeChoiceListDialog(
                                            getString(R.string.highlight_rule_image_fit),
                                            imageFitLabels
                                        ) {
                                            rule = rule.copy(bgImageFit = imageFits[it])
                                            updateButtons()
                                        }
                                    }
                                }
                            }
                            item {
                                OutlinedTextField(
                                    value = imageScaleText,
                                    onValueChange = {
                                        imageScaleText = it
                                        it.toFloatOrNull()?.let { value ->
                                            rule = rule.copy(bgImageScale = value.coerceIn(0.1f, 5f))
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(R.string.highlight_rule_image_scale)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = colors2
                                )
                            }
                            if (rule.bgImageFit == 3) {
                                item {
                                    NineSliceInsetsRow(
                                        left = rule.npLeft,
                                        right = rule.npRight,
                                        top = rule.npTop,
                                        bottom = rule.npBottom,
                                        onLeft = { rule = rule.copy(npLeft = it) },
                                        onRight = { rule = rule.copy(npRight = it) },
                                        onTop = { rule = rule.copy(npTop = it) },
                                        onBottom = { rule = rule.copy(npBottom = it) },
                                        colors = colors2
                                    )
                                }
                            }
                        }
                        // ---------- 逐通道夜间模式 ----------
                        item {
                            AppDialogSwitchRow(
                                text = stringResource(R.string.highlight_rule_night_follow_day),
                                checked = rule.nightFollowDay,
                                onCheckedChange = { rule = rule.copy(nightFollowDay = it) }
                            )
                        }
                        if (!rule.nightFollowDay) {
                            item {
                                ActionRow(nightColorLabel(rule.textColorNight, R.string.highlight_rule_night_text)) {
                                    pickNightColor(COLOR_NIGHT_TEXT, rule.textColorNight) {
                                        rule = rule.copy(textColorNight = it)
                                    }
                                }
                            }
                            item {
                                ActionRow(nightColorLabel(rule.bgColorNight, R.string.highlight_rule_night_bg)) {
                                    pickNightColor(COLOR_NIGHT_BG, rule.bgColorNight) {
                                        rule = rule.copy(bgColorNight = it)
                                    }
                                }
                            }
                            item {
                                ActionRow(nightColorLabel(rule.underlineColorNight, R.string.highlight_rule_night_underline)) {
                                    pickNightColor(COLOR_NIGHT_UNDERLINE, rule.underlineColorNight) {
                                        rule = rule.copy(underlineColorNight = it)
                                    }
                                }
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = rule.styleCssText,
                                onValueChange = {
                                    rule = rule.copy(styleCssText = it)
                                    if (loaded) updateAssetLabels()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.highlight_rule_css)) },
                                minLines = 4,
                                maxLines = 14,
                                shape = RoundedCornerShape(10.dp),
                                colors = colors2
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = sampleState,
                                onValueChange = { sampleState = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.highlight_rule_sample)) },
                                minLines = 2,
                                maxLines = 5,
                                shape = RoundedCornerShape(10.dp),
                                colors = colors2
                            )
                        }
                        item {
                            ActionRow(stringResource(R.string.highlight_rule_preview)) {
                                preview()
                            }
                        }
                        item {
                            AndroidView(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(240.dp),
                                factory = { context ->
                                    WebView(context).also { web ->
                                        web.settings.apply {
                                            javaScriptEnabled = false
                                            allowFileAccess = false
                                            allowContentAccess = false
                                            blockNetworkLoads = true
                                        }
                                        web.webViewClient = object : WebViewClient() {
                                            override fun shouldInterceptRequest(
                                                view: WebView,
                                                request: WebResourceRequest
                                            ): WebResourceResponse {
                                                val resource = runCatching {
                                                    if (request.method != "GET" && request.method != "HEAD") null
                                                    else if (request.url.host == "highlight-preview.epub.local")
                                                        HighlightRules.resource(
                                                            request.url.path.orEmpty().removePrefix("/"),
                                                            request.method == "HEAD"
                                                        )
                                                    else ReaderAssets.resource(
                                                        request.url.toString(),
                                                        request.method == "HEAD"
                                                    )
                                                }.getOrNull()
                                                return resource?.let {
                                                    WebResourceResponse(
                                                        it.mimeType, it.encoding, it.statusCode,
                                                        it.reasonPhrase, it.headers, it.stream
                                                    )
                                                } ?: WebResourceResponse(
                                                    "text/plain", "UTF-8",
                                                    ByteArrayInputStream(byteArrayOf())
                                                )
                                            }
                                        }
                                        previewView = web
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun ActionRow(text: String, onClick: () -> Unit) {
        val palette = rememberAppManagementPalette()
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(10.dp),
            color = androidx.compose.ui.graphics.Color(palette.settings.row),
            contentColor = palette.settings.accent,
            onClick = onClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                fontSize = 14.sp
            )
        }
    }

    @androidx.compose.runtime.Composable
    private fun NineSliceInsetsRow(
        left: Float,
        right: Float,
        top: Float,
        bottom: Float,
        onLeft: (Float) -> Unit,
        onRight: (Float) -> Unit,
        onTop: (Float) -> Unit,
        onBottom: (Float) -> Unit,
        colors: androidx.compose.material3.TextFieldColors
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NineSliceField(
                    label = stringResource(R.string.highlight_rule_np_left),
                    value = left, onValue = onLeft, modifier = Modifier.weight(1f), colors = colors
                )
                NineSliceField(
                    label = stringResource(R.string.highlight_rule_np_right),
                    value = right, onValue = onRight, modifier = Modifier.weight(1f), colors = colors
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NineSliceField(
                    label = stringResource(R.string.highlight_rule_np_top),
                    value = top, onValue = onTop, modifier = Modifier.weight(1f), colors = colors
                )
                NineSliceField(
                    label = stringResource(R.string.highlight_rule_np_bottom),
                    value = bottom, onValue = onBottom, modifier = Modifier.weight(1f), colors = colors
                )
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun NineSliceField(
        label: String,
        value: Float,
        onValue: (Float) -> Unit,
        modifier: Modifier,
        colors: androidx.compose.material3.TextFieldColors
    ) {
        var text by androidx.compose.runtime.remember(value) {
            androidx.compose.runtime.mutableStateOf(formatNumber(value))
        }
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                it.toFloatOrNull()?.let { input -> onValue(input.coerceIn(0f, 0.5f)) }
            },
            modifier = modifier,
            label = { Text(label, fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = colors
        )
    }

    private fun formatNumber(value: Float): String =
        if (value == value.toInt().toFloat()) value.toInt().toString() else value.toString()

    private fun nightColorLabel(current: Int?, labelRes: Int): String {
        val value = current?.let { String.format(java.util.Locale.ROOT, "#%06X", it and 0xFFFFFF) }
            ?: "跟随白天"
        return getString(R.string.highlight_rule_option_label, getString(labelRes), value)
    }

    private fun pickNightColor(dialogId: Int, current: Int?, onPicked: (Int?) -> Unit) {
        if (!loaded || saving) return
        showComposeChoiceListDialog(
            getString(R.string.highlight_rule_night_pick),
            listOf("选择颜色", "跟随白天")
        ) { index ->
            if (index == 1) {
                onPicked(null)
                return@showComposeChoiceListDialog
            }
            ColorPickerDialog.newBuilder()
                .setColor(current ?: 0xFF000000.toInt())
                .setShowAlphaSlider(true)
                .setDialogType(ColorPickerDialog.TYPE_CUSTOM)
                .setDialogId(dialogId)
                .show(this@HighlightRuleEditActivity)
        }
    }

    override fun onColorSelected(dialogId: Int, color: Int) {
        rule = when (dialogId) {
            COLOR_NIGHT_TEXT -> rule.copy(textColorNight = color)
            COLOR_NIGHT_BG -> rule.copy(bgColorNight = color)
            COLOR_NIGHT_UNDERLINE -> rule.copy(underlineColorNight = color)
            else -> rule
        }
    }

    override fun onDialogDismissed(dialogId: Int) = Unit

    private fun updateButtons() {
        typeLabel = getString(
            R.string.highlight_rule_option_label,
            getString(R.string.highlight_rule_type),
            typeLabels.getOrNull(types.indexOf(rule.styleType)) ?: rule.styleType
        )
        colorLabel = getString(
            R.string.highlight_rule_option_label,
            getString(R.string.highlight_rule_color),
            colorLabels.getOrNull(colors.indexOf(rule.styleColorType)) ?: rule.styleColorType
        )
        updateAssetLabels()
        underlineModeLabel = getString(
            R.string.highlight_rule_option_label,
            getString(R.string.highlight_rule_underline_mode),
            underlineModeLabels.getOrNull(underlineModes.indexOf(rule.underlineMode))
                ?: rule.underlineMode.toString()
        )
        imageFitLabel = getString(
            R.string.highlight_rule_option_label,
            getString(R.string.highlight_rule_image_fit),
            imageFitLabels.getOrNull(imageFits.indexOf(rule.bgImageFit))
                ?: rule.bgImageFit.toString()
        )
    }

    private fun updateAssetLabels() {
        assetLabelJob?.cancel()
        val css = rule.styleCssText
        val fontId = ReaderAssetReferences.selectedFont(css)
        val imageId = rule.asset
        assetLabelJob = lifecycleScope.launch {
            val names = withContext(Dispatchers.IO) {
                runCatching {
                    fontId?.let { ReaderAssets.store.find(it)?.name } to
                        imageId?.let { ReaderAssets.store.find(it)?.name }
                }.getOrDefault(null to null)
            }
            val font = names.first ?: when {
                fontId != null -> getString(R.string.reader_assets_missing)
                Regex("(?i)font-family\\s*:").containsMatchIn(css) &&
                    !css.contains("reeden-font:", true) -> "自定义 CSS 字体"

                else -> getString(R.string.reader_assets_follow_font)
            }
            fontLabel = getString(
                R.string.reader_assets_picker_label,
                getString(R.string.reader_assets_font_label), font
            )
            imageLabel = getString(
                R.string.reader_assets_picker_label,
                getString(R.string.reader_assets_background_label),
                names.second ?: if (imageId == null) getString(R.string.reader_assets_no_image)
                else "原规则背景"
            )
        }
    }

    private fun applyAssetSelection() {
        if (!loaded || saving || selectingAsset) return
        pendingFont?.let { id ->
            pendingFont = null
            rule = rule.copy(
                styleCssText = ReaderAssetReferences.withFont(rule.styleCssText, id.ifEmpty { null })
            )
            updateAssetLabels()
            preview(showError = false)
        }
        pendingImage?.let { id ->
            selectingAsset = true
            lifecycleScope.launch {
                try {
                    val asset = withContext(Dispatchers.IO) {
                        if (id.isEmpty()) null
                        else ReaderAssets.store.find(id)?.takeIf { it.kind == "image" }
                            ?: error(getString(R.string.reader_assets_missing))
                    }
                    rule = rule.copy(
                        asset = asset?.id,
                        imageWidth = asset?.width ?: 0,
                        imageHeight = asset?.height ?: 0
                    )
                    pendingImage = null
                    updateAssetLabels()
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    toastOnUi(error.localizedMessage)
                } finally {
                    selectingAsset = false
                    if (!isDestroyed) preview(showError = false)
                }
            }
        }
    }

    private fun draft(): HighlightRule = rule.copy(
        name = rule.name.trim(),
        groupName = rule.groupName.trim(),
        styleMode = if (rule.styleCssText.isBlank()) "" else "advanced",
        bookUrl = if (rule.global) null else rule.bookUrl ?: intent.getStringExtra("bookUrl")
    )

    private fun save() {
        if (!loaded || saving || selectingAsset) return
        val value = draft()
        val invalid = HighlightMatcher.validationError(value)
        if (value.enabled && invalid != null) {
            toastOnUi(invalid)
            return
        }
        if (!value.global && value.bookUrl == null) {
            toastOnUi(R.string.highlight_rule_bind_hint)
            return
        }
        val warnings = value.importWarning.split("；").filter { it.startsWith("背景图片未导入") } +
            listOfNotNull(
                invalid?.let { "表达式不可用：" + it },
                if (value.styleCssText.contains("reeden-font:", true))
                    "未附带 Reeden 字体，使用当前阅读字体" else null
            )
        saving = true
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val updated = value.copy(importWarning = warnings.joinToString("；"))
                    val id = editingId
                    if (id == null) {
                        HighlightRules.store.put(updated)
                        io.legado.app.help.config.LayoutProfileStore.setHighlightBaseline(updated.id, updated.enabled)
                    } else {
                        val old = HighlightRules.store.all().firstOrNull { it.id == id }
                        HighlightRules.store.update(id) { updated }
                        if (old == null || old.enabled != updated.enabled) {
                            io.legado.app.help.config.LayoutProfileStore.setHighlightBaseline(updated.id, updated.enabled)
                        }
                    }
                }
                setResult(RESULT_OK)
                finish()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
            } finally {
                saving = false
            }
        }
    }

    private fun preview(showError: Boolean = true) {
        if (!loaded || saving || selectingAsset) return
        previewJob?.cancel()
        val value = draft().copy(enabled = true)
        HighlightMatcher.validationError(value)?.let {
            if (showError) toastOnUi(it)
            return
        }
        val palette = HighlightRules.palette()
        val alignment = if (ReadBookConfig.textFullJustify) "justify" else "start"
        val title = getString(R.string.highlight_rule_sample_title)
        val sample = sampleState
        previewJob = lifecycleScope.launch {
            try {
                val html = withContext(Dispatchers.Default) {
                    val document = Document.createShell("")
                    document.head().appendElement("meta").attr("charset", "UTF-8")
                    document.head().appendElement("meta").attr("name", "viewport")
                        .attr("content", "width=device-width,initial-scale=1")
                    document.head().appendElement("style").appendText(
                        "body{--legado-highlight-room-left:20px;--legado-highlight-room-right:20px;" +
                            "font:18px/1.8 serif;padding:12px;overflow-wrap:break-word;text-align:$alignment;" +
                            "color:${palette.text};background:${palette.background}}" +
                            "h2{font-size:1.15em}p{margin:.8em 0}"
                    )
                    document.body().appendElement("h2").text(title)
                    sample.lineSequence().forEach { document.body().appendElement("p").text(it) }
                    HighlightDocument.apply(document.outerHtml(), listOf(value), palette) {
                        "https://highlight-preview.epub.local/highlight-asset/" + it
                    }
                }
                previewView?.loadDataWithBaseURL(
                    "https://highlight-preview.epub.local/", html, "text/html", "UTF-8", null
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (showError) toastOnUi(error.localizedMessage)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        pendingFont?.let { outState.putString("pendingFont", it) }
        pendingImage?.let { outState.putString("pendingImage", it) }
        if (loaded) {
            outState.putString("draft", Gson().toJson(draft()))
            outState.putString("sample", sampleState)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        previewJob?.cancel()
        previewView?.stopLoading()
        previewView?.destroy()
        previewView = null
        super.onDestroy()
    }
}
