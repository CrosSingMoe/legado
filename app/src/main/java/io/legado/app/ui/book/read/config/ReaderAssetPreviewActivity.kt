package io.legado.app.ui.book.read.config

import android.os.Bundle
import android.text.format.Formatter
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.help.reader.ReaderAssetReferences
import io.legado.app.help.reader.ReaderAssets
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.nodes.Document
import java.io.ByteArrayInputStream

/**
 * 阅读器素材预览（Compose 版）。
 *
 * 去掉 activity_reader_asset_preview.xml：标题/信息/WebView 预览全部 Compose 化。
 */
class ReaderAssetPreviewActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }

    private var titleText by mutableStateOf("")
    private var infoText by mutableStateOf("")

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .composeRootInsets()
                    .background(palette.settings.page)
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
                            tint = palette.settings.primaryText
                        )
                    }
                    Text(
                        text = titleText.ifBlank {
                            stringResource(R.string.reader_assets_preview)
                        },
                        modifier = Modifier.weight(1f),
                        color = palette.settings.primaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (infoText.isNotBlank()) {
                    Text(
                        text = infoText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        color = palette.settings.secondaryText,
                        fontSize = 13.sp
                    )
                }
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.apply {
                                javaScriptEnabled = false
                                allowFileAccess = false
                                allowContentAccess = false
                                blockNetworkLoads = true
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    view: WebView,
                                    request: WebResourceRequest
                                ): WebResourceResponse {
                                    val resource = if (request.method == "GET" || request.method == "HEAD") {
                                        runCatching {
                                            ReaderAssets.resource(
                                                request.url.toString(),
                                                request.method == "HEAD"
                                            )
                                        }.getOrNull()
                                    } else {
                                        null
                                    }
                                    return resource?.let {
                                        WebResourceResponse(
                                            it.mimeType,
                                            it.encoding,
                                            it.statusCode,
                                            it.reasonPhrase,
                                            it.headers,
                                            it.stream
                                        )
                                    } ?: WebResourceResponse(
                                        "text/plain",
                                        "UTF-8",
                                        ByteArrayInputStream(byteArrayOf())
                                    )
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest
                                ) = true
                            }
                            loadAsset(this)
                        }
                    }
                )
            }
        }
    }

    private fun loadAsset(webView: WebView) {
        lifecycleScope.launch {
            try {
                val asset = withContext(Dispatchers.IO) {
                    val id = intent.getStringExtra("assetId").orEmpty()
                    ReaderAssets.store.find(id)?.also { ReaderAssets.store.verifiedBytes(id) }
                        ?: error(getString(R.string.reader_assets_missing))
                }
                titleText = asset.name
                infoText = listOf(
                    asset.extension.uppercase(),
                    Formatter.formatFileSize(this@ReaderAssetPreviewActivity, asset.size),
                    if (asset.kind == "image") {
                        "${asset.width} × ${asset.height}"
                    } else {
                        getString(R.string.reader_assets_fonts)
                    }
                ).joinToString(" · ")
                val doc = Document.createShell("")
                doc.head().appendElement("meta")
                    .attr("name", "viewport")
                    .attr("content", "width=device-width,initial-scale=1")
                val family = ReaderAssetReferences.fontFamily(asset.id)
                val background = "#%06x".format(themeCardColorOrDefault() and 0xffffff)
                val foreground = "#%06x".format(primaryTextColor and 0xffffff)
                doc.head().appendElement("style").appendText(
                    "html,body{margin:0;min-height:100%;box-sizing:border-box;}" +
                        "body{padding:24px;background:$background;color:$foreground;}" +
                        "img{display:block;max-width:100%;max-height:80vh;margin:auto;object-fit:contain;}" +
                        ReaderAssetReferences.fontCss(family) +
                        "p{font-family:'$family',serif;font-size:24px;line-height:1.8;white-space:pre-wrap;}"
                )
                if (asset.kind == "image") {
                    doc.body().appendElement("img")
                        .attr("src", ReaderAssetReferences.url(asset.id))
                        .attr("alt", asset.name)
                } else {
                    doc.body().appendElement("p").text(getString(R.string.reader_assets_font_sample))
                }
                webView.loadDataWithBaseURL(
                    "https://reader-assets-preview.epub.local/",
                    doc.outerHtml(),
                    "text/html",
                    "UTF-8",
                    null
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                toastOnUi(error.localizedMessage)
                finish()
            }
        }
    }
}
