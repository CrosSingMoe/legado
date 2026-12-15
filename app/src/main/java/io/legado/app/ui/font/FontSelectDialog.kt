package io.legado.app.ui.font

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.dialogs.SelectItem
import io.legado.app.lib.permission.Permissions
import io.legado.app.lib.permission.PermissionsCompat
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.FileDoc
import io.legado.app.utils.FileUtils
import io.legado.app.utils.RealPathUtil
import io.legado.app.utils.cnCompare
import io.legado.app.utils.externalFiles
import io.legado.app.utils.getPrefString
import io.legado.app.utils.isContentScheme
import io.legado.app.utils.list
import io.legado.app.utils.listFileDocs
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.putPrefString
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder

/**
 * 字体选择弹窗（Compose 版）。
 *
 * 取代 dialog_font_select.xml：列表改用 LazyColumn，预览字体仍从文件加载 Typeface。
 */
class FontSelectDialog private constructor() : ComposeDialogFragment() {

    override val widthFraction: Float get() = 0.9f
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private val fontRegex = Regex("(?i).*\\.[ot]tf")

    private var fonts by mutableStateOf<List<FileDoc>>(emptyList())

    private val selectFontDir = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            io.legado.app.help.AppFont.invalidateFontList()
            if (uri.isContentScheme()) {
                putPrefString(PreferKey.fontFolder, uri.toString())
                val doc = DocumentFile.fromTreeUri(requireContext(), uri)
                if (doc != null) {
                    loadFontFiles(FileDoc.fromDocumentFile(doc))
                } else {
                    RealPathUtil.getPath(requireContext(), uri)?.let { path ->
                        loadFontFilesByPermission(path)
                    }
                }
            } else {
                uri.path?.let { path ->
                    putPrefString(PreferKey.fontFolder, path)
                    loadFontFilesByPermission(path)
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        loadInitialFontFiles()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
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
                            text = stringResource(R.string.select_font),
                            modifier = Modifier.weight(1f),
                            color = style.primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.default_font),
                            palette = palette,
                            onClick = { showDefaultTypefaceDialog() }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.other_folder),
                            palette = palette,
                            onClick = { openFolder() }
                        )
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val curName = curFontName()
                        items(fonts, key = { it.uri.toString() }) { doc ->
                            FontRow(
                                doc = doc,
                                selected = doc.name == curName,
                                style = style,
                                onClick = { onFontSelect(doc) }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun curFontName(): String? {
        val curFontPath = callBack?.curFontPath ?: return null
        return runCatching {
            URLDecoder.decode(curFontPath, "utf-8")
        }.getOrNull()?.substringAfterLast(File.separator)
    }

    private fun showDefaultTypefaceDialog() {
        val labels = requireContext().resources
            .getStringArray(R.array.system_typefaces)
            .toList()
        showComposeChoiceListDialog(
            title = getString(R.string.system_typeface),
            labels = labels,
            selectedIndex = AppConfig.systemTypefaces
        ) { index ->
            if (callBack?.applySystemTypefaceOnDefault != false) {
                AppConfig.systemTypefaces = index
            }
            onDefaultFontChange()
            dismissAllowingStateLoss()
        }
    }

    private fun openFolder() {
        lifecycleScope.launch {
            val defaultPath = "SD${File.separator}Fonts"
            selectFontDir.launch {
                otherActions = arrayListOf(SelectItem(defaultPath, -1))
            }
        }
    }

    private fun getLocalFonts(): ArrayList<FileDoc> {
        val path = FileUtils.getPath(requireContext().externalFiles, "font")
        return File(path).listFileDocs {
            it.name.matches(fontRegex)
        }
    }

    private fun loadInitialFontFiles() {
        val fontPath = getPrefString(PreferKey.fontFolder)
        if (fontPath.isNullOrEmpty()) {
            loadLocalFontFiles()
        } else {
            if (fontPath.isContentScheme()) {
                val doc = DocumentFile.fromTreeUri(requireContext(), Uri.parse(fontPath))
                if (doc?.canRead() == true) {
                    loadFontFiles(FileDoc.fromDocumentFile(doc))
                } else {
                    loadLocalFontFiles()
                }
            } else {
                if (File(fontPath).canRead()) {
                    loadFontFiles(FileDoc.fromFile(File(fontPath)))
                } else {
                    loadLocalFontFiles()
                }
            }
        }
    }

    private fun loadLocalFontFiles() {
        fonts = getLocalFonts().sortedWith { o1, o2 ->
            o1.name.cnCompare(o2.name)
        }
    }

    private fun loadFontFilesByPermission(path: String) {
        PermissionsCompat.Builder()
            .addPermissions(*Permissions.Group.STORAGE)
            .rationale(R.string.tip_perm_request_storage)
            .onGranted {
                loadFontFiles(FileDoc.fromFile(File(path)))
            }
            .request()
    }

    private fun loadFontFiles(fileDoc: FileDoc) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val fontItems = fileDoc.list {
                        it.name.matches(fontRegex)
                    } ?: ArrayList()
                    mergeFontItems(fontItems, getLocalFonts())
                }
            }.onSuccess {
                fonts = it
            }.onFailure {
                AppLog.put("加载字体文件失败\n${it.localizedMessage}", it)
                toastOnUi("getFontFiles:${it.localizedMessage}")
            }
        }
    }

    private fun mergeFontItems(
        items1: ArrayList<FileDoc>,
        items2: ArrayList<FileDoc>
    ): List<FileDoc> {
        val items = ArrayList(items1)
        items2.forEach { item2 ->
            var isInFirst = false
            items1.forEach for1@{ item1 ->
                if (item2.name == item1.name) {
                    isInFirst = true
                    return@for1
                }
            }
            if (!isInFirst) {
                items.add(item2)
            }
        }
        return items.sortedWith { o1, o2 ->
            o1.name.cnCompare(o2.name)
        }
    }

    private fun onFontSelect(docItem: FileDoc) {
        lifecycleScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    callBack?.selectFont(docItem.toString())
                }
            }.onSuccess {
                dismissAllowingStateLoss()
            }
        }
    }

    private fun onDefaultFontChange() {
        callBack?.selectFont("")
    }

    private val callBack: CallBack?
        get() = (parentFragment as? CallBack) ?: (activity as? CallBack)

    interface CallBack {
        fun selectFont(path: String)
        val curFontPath: String
        val applySystemTypefaceOnDefault: Boolean
            get() = true
    }
}

@Composable
private fun FontRow(
    doc: FileDoc,
    selected: Boolean,
    style: io.legado.app.ui.widget.compose.AppDialogStyle,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val typeface = remember(doc.uri) { loadFontTypeface(context, doc) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = doc.name,
            modifier = Modifier.weight(1f),
            color = style.primaryText,
            fontSize = 16.sp,
            fontFamily = typeface?.let { FontFamily(it) } ?: style.bodyFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = style.accent
            )
        }
    }
}

private fun loadFontTypeface(context: Context, item: FileDoc): Typeface? {
    return runCatching {
        if (item.isContentScheme) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.contentResolver.openFileDescriptor(item.uri, "r")?.use {
                    Typeface.Builder(it.fileDescriptor).build()
                }
            } else {
                Typeface.createFromFile(RealPathUtil.getPath(context, item.uri))
            }
        } else {
            Typeface.createFromFile(item.uri.path!!)
        }
    }.onFailure {
        it.printOnDebug()
        AppLog.put("读取字体 ${item.name} 出错\n${it.localizedMessage}", it, true)
    }.getOrNull()
}
