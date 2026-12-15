package io.legado.app.ui.file

import android.annotation.SuppressLint
import android.content.DialogInterface
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.ui.file.HandleFileContract.Companion.FILE
import io.legado.app.ui.file.utils.FilePickerIcon
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.ui.widget.compose.toMiuixPalette
import io.legado.app.utils.ConvertUtils
import io.legado.app.utils.FileUtils
import io.legado.app.utils.toastOnUi
import java.io.File

/**
 * 文件 / 文件夹选择弹窗（Compose 版）。
 *
 * 取代 dialog_file_chooser.xml：路径面包屑与文件列表改用 Compose。
 */
class FilePickerDialog : ComposeDialogFragment() {

    companion object {
        const val tag = "FileChooserDialog"

        fun show(
            manager: FragmentManager,
            mode: Int = FILE,
            title: String? = null,
            initPath: String? = null,
            isShowHideDir: Boolean = false,
            allowExtensions: Array<String>? = null,
        ) {
            FilePickerDialog().apply {
                val bundle = Bundle()
                bundle.putInt("mode", mode)
                bundle.putString("title", title)
                bundle.putBoolean("isShowHideDir", isShowHideDir)
                bundle.putString("initPath", initPath)
                bundle.putStringArray("allowExtensions", allowExtensions)
                arguments = bundle
            }.show(manager, tag)
        }
    }

    override val widthFraction: Float get() = 0.9f
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT

    private val viewModel by viewModels<FilePickerViewModel>()
    private val dirParent = ".."

    private var files by mutableStateOf<List<File>>(emptyList())
    private var subDocs by mutableStateOf<List<File>>(emptyList())
    private var selectFile by mutableStateOf<File?>(null)
    private var titleText by mutableStateOf("")

    override fun onStart() {
        super.onStart()
        dialog?.window?.let { window ->
            val dm = resources.displayMetrics
            window.setLayout((dm.widthPixels * 0.9f).toInt(), (dm.heightPixels * 0.8f).toInt())
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel.filesLiveData.observe(viewLifecycleOwner) {
            selectFile = null
            files = it
        }
        viewModel.initData(arguments)
        subDocs = viewModel.subDocs.toList()
        titleText = arguments?.getString("title") ?: if (viewModel.isSelectDir) {
            getString(R.string.folder_chooser)
        } else {
            getString(R.string.file_chooser)
        }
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
                val upBitmap = remember { loadIcon(FilePickerIcon.getUpDir()) }
                val folderBitmap = remember { loadIcon(FilePickerIcon.getFolder()) }
                val fileBitmap = remember { loadIcon(FilePickerIcon.getFile()) }
                val arrowBitmap = remember { loadIcon(FilePickerIcon.getArrow()) }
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
                            text = titleText,
                            modifier = Modifier.weight(1f),
                            color = style.primaryText,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.create_folder),
                            palette = palette,
                            onClick = {
                                showComposeTextInputDialog(
                                    title = getString(R.string.create_folder),
                                    hint = "文件夹名",
                                    validateInput = { text ->
                                        if (text.isBlank()) {
                                            toastOnUi("文件夹名不能为空")
                                            false
                                        } else {
                                            true
                                        }
                                    }
                                ) { text ->
                                    viewModel.createFolder(text.trim())
                                }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "root",
                            modifier = Modifier
                                .clickable {
                                    viewModel.subDocs.clear()
                                    subDocs = emptyList()
                                    viewModel.upFiles(viewModel.rootDoc)
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            color = style.primaryText,
                            fontSize = 14.sp
                        )
                        subDocs.forEachIndexed { index, doc ->
                            if (arrowBitmap != null) {
                                Image(
                                    bitmap = arrowBitmap,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = doc.name,
                                modifier = Modifier
                                    .clickable {
                                        viewModel.subDocs = viewModel.subDocs
                                            .subList(0, index + 1)
                                            .toMutableList()
                                        subDocs = viewModel.subDocs.toList()
                                        viewModel.upFiles(viewModel.subDocs.lastOrNull())
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                color = style.primaryText,
                                fontSize = 14.sp
                            )
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(style.fieldSurface)
                    ) {
                        items(files, key = { it.path }) { item ->
                            val isUpDir = item == viewModel.lastDir && item != viewModel.rootDoc
                            val isDir = item.isDirectory
                            val allowed = viewModel.isSelectFile && (
                                viewModel.allowExtensions.isNullOrEmpty() ||
                                    viewModel.allowExtensions!!.contains(FileUtils.getExtension(item.path))
                                )
                            val textColor = when {
                                isDir -> style.primaryText
                                viewModel.isSelectDir -> style.secondaryText
                                allowed -> style.primaryText
                                else -> style.secondaryText
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (item == selectFile) style.surface else Color.Transparent
                                    )
                                    .clickable { onFileClick(item) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val bitmap = when {
                                    isUpDir -> upBitmap
                                    isDir -> folderBitmap
                                    else -> fileBitmap
                                }
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (isUpDir) dirParent else item.name,
                                    color = textColor,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        LegadoMiuixActionButton(
                            text = stringResource(R.string.ok),
                            palette = palette,
                            primary = true,
                            onClick = {
                                if (viewModel.isSelectDir) {
                                    viewModel.lastDir?.let {
                                        setResultData(it.path)
                                        dismissAllowingStateLoss()
                                    }
                                } else {
                                    val file = selectFile
                                    if (file == null) {
                                        toastOnUi("请选择文件")
                                    } else {
                                        setResultData(file.path)
                                        dismissAllowingStateLoss()
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun loadIcon(bytes: ByteArray): ImageBitmap? {
        return runCatching {
            ConvertUtils.toDrawable(bytes)?.toBitmap()?.asImageBitmap()
        }.getOrNull()
    }

    private fun onFileClick(item: File) {
        if (item == viewModel.lastDir) {
            viewModel.subDocs.removeLastOrNull()
            subDocs = viewModel.subDocs.toList()
            viewModel.upFiles(viewModel.subDocs.lastOrNull() ?: viewModel.rootDoc)
        } else if (item.isDirectory) {
            viewModel.subDocs.add(item)
            subDocs = viewModel.subDocs.toList()
            viewModel.upFiles(item)
        } else if (viewModel.isSelectFile) {
            viewModel.allowExtensions.let {
                if (it.isNullOrEmpty() || it.contains(FileUtils.getExtension(item.path))) {
                    selectFile = item
                }
            }
        }
    }

    private fun setResultData(path: String) {
        val data = Intent().setData(Uri.fromFile(File(path)))
        (parentFragment as? CallBack)?.onResult(data)
        (activity as? CallBack)?.onResult(data)
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        activity?.finish()
    }

    interface CallBack {
        fun onResult(data: Intent)
    }
}
