package io.legado.app.ui.widget.compose

import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.DialogFragment
import io.legado.app.R
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.utils.externalFiles
import io.legado.app.utils.getFile
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * 统一的「导入」对话框基类（Phase 0 基础设施）。
 *
 * 取代各页面自己写的 XML 导入弹窗。统一处理：选择本地文件、导入进度、结果与错误提示。
 * 子类只需实现 [doImport] 完成实际导入逻辑。
 */
abstract class ComposeImportDialog : DialogFragment() {

    /** 对话框标题 */
    protected open val dialogTitle: String get() = "导入"

    /** 允许的文件扩展名（不含点） */
    protected open val extensions: Array<String> get() = arrayOf("json", "txt", "zip")

    /** 选择文件按钮文案 */
    protected open val pickText: String get() = "选择文件"

    /** 说明文字（可空） */
    protected open val hintText: String? get() = null

    /** 导入用的临时文件子目录名 */
    protected open val tempDirName: String get() = "imports"

    /** 实际导入逻辑；返回展示给用户的结果文案 */
    protected abstract suspend fun doImport(file: File): String

    /** 导入成功后是否自动关闭 */
    protected open val dismissOnSuccess: Boolean get() = true

    private var selectedUri by mutableStateOf<Uri?>(null)

    private val fileLauncher = registerForActivityResult(HandleFileContract()) { result ->
        result.uri?.let { selectedUri = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NO_TITLE, R.style.Theme_Legado_ComposeDialog_Center)
    }

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                LegadoComposeTheme {
                    val style = rememberAppDialogStyle()
                    val miuixPalette = style.toMiuixPalette()
                    var importing by remember { mutableStateOf(false) }
                    var message by remember { mutableStateOf<String?>(null) }

                    LaunchedEffect(selectedUri) {
                        val uri = selectedUri ?: return@LaunchedEffect
                        selectedUri = null
                        importing = true
                        message = null
                        val ctx = requireContext().applicationContext
                        val result = runCatching {
                            withContext(Dispatchers.IO) {
                                val target = ctx.externalFiles.getFile(
                                    tempDirName,
                                    "import_${System.currentTimeMillis()}.${extensions.firstOrNull() ?: "tmp"}"
                                )
                                target.parentFile?.mkdirs()
                                val input = requireNotNull(
                                    ctx.contentResolver.openInputStream(uri)
                                ) { "无法读取文件" }
                                input.use { source ->
                                    FileOutputStream(target).use { output -> source.copyTo(output) }
                                }
                                doImport(target)
                            }
                        }
                        importing = false
                        result.onSuccess {
                            message = it
                            if (dismissOnSuccess) {
                                toastOnUi(it)
                                dismissAllowingStateLoss()
                            }
                        }.onFailure {
                            message = "导入失败：${it.localizedMessage}"
                        }
                    }

                    AppDialogFrame(
                        title = dialogTitle,
                        scrollContent = false,
                        content = {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                hintText?.let {
                                    Text(
                                        text = it,
                                        color = style.secondaryText,
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                                if (importing) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text("正在导入…", color = style.secondaryText, fontSize = 14.sp)
                                    }
                                }
                                message?.let {
                                    Text(
                                        text = it,
                                        color = style.secondaryText,
                                        fontSize = 14.sp,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Spacer(Modifier.weight(1f))
                                LegadoMiuixActionButton(
                                    text = "取消",
                                    palette = miuixPalette,
                                    onClick = { dismissAllowingStateLoss() },
                                    primary = false
                                )
                                Spacer(Modifier.width(8.dp))
                                LegadoMiuixActionButton(
                                    text = pickText,
                                    palette = miuixPalette,
                                    onClick = {
                                        if (!importing) {
                                            fileLauncher.launch {
                                                mode = HandleFileContract.FILE
                                                title = dialogTitle
                                                allowExtensions = extensions
                                            }
                                        }
                                    },
                                    primary = true
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.let { window ->
            val attr = window.attributes
            attr.gravity = Gravity.CENTER
            attr.width = (resources.displayMetrics.widthPixels * 0.92f).toInt()
            window.attributes = attr
            window.setBackgroundDrawableResource(R.color.transparent)
        }
    }
}