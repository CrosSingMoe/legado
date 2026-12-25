package io.legado.app.ui.book.info.edit

import android.net.Uri
import android.os.Bundle
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.constant.BookType
import io.legado.app.data.entities.Book
import io.legado.app.help.book.BookTagHelper
import io.legado.app.help.book.BookHelp
import io.legado.app.help.book.addType
import io.legado.app.help.book.isAudio
import io.legado.app.help.book.isImage
import io.legado.app.help.book.isLocal
import io.legado.app.help.book.isVideo
import io.legado.app.help.book.removeType
import io.legado.app.lib.dialogs.alert
import io.legado.app.ui.book.changecover.ChangeCoverDialog
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.image.CoverImageView
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.dpToPx
import io.legado.app.utils.externalFiles
import io.legado.app.utils.FileUtils
import io.legado.app.utils.inputStream
import io.legado.app.utils.readUri
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.launch
import splitties.init.appCtx
import java.io.FileOutputStream
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.secondaryTextColor

class BookInfoEditActivity :
    VMBaseActivity<ComposeRootBinding, BookInfoEditViewModel>(),
    ChangeCoverDialog.CallBack {

    private val selectCover = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            coverChangeTo(uri)
        }
    }

    override val binding by lazy { ComposeRootBinding(this) }
    override val viewModel by viewModels<BookInfoEditViewModel>()

    private var nameState by mutableStateOf("")
    private var authorState by mutableStateOf("")
    private var typeIndex by mutableIntStateOf(0)
    private var coverUrlState by mutableStateOf("")
    private var introState by mutableStateOf("")
    private var tagsState by mutableStateOf("")
    private var coverView: CoverImageView? = null

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        viewModel.bookData.observe(this) { upView(it) }
        if (viewModel.bookData.value == null) {
            intent.getStringExtra("bookUrl")?.let {
                viewModel.loadBook(it)
            }
        }
    }

    private fun initComposeContent() {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = settings.primaryText,
                unfocusedTextColor = settings.primaryText,
                focusedContainerColor = Color(settings.row),
                unfocusedContainerColor = Color(settings.row),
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
                        text = stringResource(R.string.book_info_edit),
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
                        onClick = { saveData() }
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AndroidView(
                                modifier = Modifier
                                    .width(90.dp)
                                    .height(130.dp),
                                factory = { context ->
                                    CoverImageView(context).also {
                                        it.setCoverStyle(CoverImageView.CoverStyle.DETAIL)
                                        coverView = it
                                        upCover()
                                    }
                                }
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = nameState,
                                    onValueChange = { nameState = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(R.string.book_name)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = fieldColors
                                )
                                OutlinedTextField(
                                    value = authorState,
                                    onValueChange = { authorState = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text(stringResource(R.string.author)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = fieldColors
                                )
                            }
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.book_type),
                                color = settings.primaryText,
                                fontSize = 14.sp
                            )
                            for (i in 0..4) {
                                val label = resources.getStringArray(R.array.book_type)[i]
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (typeIndex == i) Color(settings.rowPressed) else Color.Transparent,
                                    contentColor = if (typeIndex == i) settings.accent else settings.secondaryText,
                                    onClick = { typeIndex = i },
                                    modifier = Modifier.padding(start = 6.dp)
                                ) {
                                    Text(
                                        text = label,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = coverUrlState,
                            onValueChange = { coverUrlState = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.cover_path)) },
                            shape = RoundedCornerShape(10.dp),
                            colors = fieldColors
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinkButton(stringResource(R.string.select_local_image)) {
                                selectCover.launch { mode = HandleFileContract.IMAGE }
                            }
                            LinkButton(stringResource(R.string.change_cover_source)) {
                                viewModel.bookData.value?.let {
                                    showDialogFragment(ChangeCoverDialog(it.name, it.author))
                                }
                            }
                            LinkButton(stringResource(R.string.refresh_cover)) {
                                viewModel.book?.customCoverUrl = coverUrlState
                                upCover()
                            }
                        }
                    }
                    item {
                        Text(
                            text = tagsState.ifBlank { stringResource(R.string.bookshelf_tag_none) },
                            color = settings.primaryText,
                            fontSize = 14.sp
                        )
                    }
                    item {
                        LinkButton(stringResource(R.string.bookshelf_tag_edit)) {
                            viewModel.book?.let { showTagEditDialog(it) }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = introState,
                            onValueChange = { introState = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.book_intro)) },
                            minLines = 3,
                            maxLines = 10,
                            shape = RoundedCornerShape(10.dp),
                            colors = fieldColors
                        )
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun LinkButton(text: String, onClick: () -> Unit) {
        val palette = rememberAppManagementPalette()
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(palette.settings.row),
            contentColor = palette.settings.accent,
            onClick = onClick
        ) {
            Text(
                text = text,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                fontSize = 13.sp,
                maxLines = 1
            )
        }
    }

    private fun upView(book: Book) {
        nameState = book.name
        authorState = book.author
        typeIndex = when {
            book.isVideo -> 4
            book.isImage -> 2
            book.isAudio -> 1
            else -> 0
        }
        coverUrlState = book.getDisplayCover().orEmpty()
        introState = book.getDisplayIntro().orEmpty()
        upBookTags(book)
        upCover()
    }

    private fun upBookTags(book: Book) {
        val tags = BookTagHelper.parse(book.customTag)
        tagsState = tags.joinToString(" · ")
    }

    private fun showTagEditDialog(book: Book) {
        viewModel.loadTagCandidates(book) { candidates ->
            val currentTags = BookTagHelper.parse(book.customTag)
            val allTags = BookTagHelper.parse(BookTagHelper.join(currentTags + candidates))
            val checkBoxes = mutableListOf<Pair<String, android.widget.CheckBox>>()
            val container = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                setPadding(16.dpToPx(), 4.dpToPx(), 16.dpToPx(), 0)
            }
            if (allTags.isEmpty()) {
                container.addView(android.widget.TextView(this).apply {
                    setText(R.string.bookshelf_tag_none)
                    setTextColor(secondaryTextColor)
                })
            } else {
                val ctx = this
                allTags.forEach { tag ->
                    val checkBox = androidx.appcompat.widget.AppCompatCheckBox(ctx).apply {
                        text = tag
                        isChecked = currentTags.any { it.equals(tag, ignoreCase = true) }
                        setTextColor(primaryTextColor)
                        minHeight = 48.dpToPx()
                    }
                    checkBoxes += tag to checkBox
                    container.addView(checkBox)
                }
            }
            val newTagEdit = io.legado.app.lib.theme.view.ThemeEditText(this).apply {
                hint = getString(R.string.bookshelf_tag_new_hint)
                inputType = android.text.InputType.TYPE_CLASS_TEXT
                setSingleLine(false)
                minLines = 1
                setTextColor(primaryTextColor)
                setHintTextColor(secondaryTextColor)
            }
            container.addView(newTagEdit)
            val scrollView = androidx.core.widget.NestedScrollView(this).apply {
                isFillViewport = true
                addView(container)
            }
            alert(titleResource = R.string.bookshelf_tag_edit) {
                customView { scrollView }
                okButton {
                    val selected = checkBoxes
                        .filter { it.second.isChecked }
                        .map { it.first } + BookTagHelper.parse(newTagEdit.text?.toString())
                    book.customTag = BookTagHelper.join(selected)
                    upBookTags(book)
                }
                cancelButton()
            }
        }
    }

    private fun upCover() {
        viewModel.book?.let {
            coverView?.setCoverStyle(CoverImageView.CoverStyle.DETAIL)
            coverView?.load(it, false)
        }
    }

    private fun saveData() {
        val book = viewModel.book ?: return
        val oldBook = book.copy()
        book.name = nameState
        book.author = authorState
        val local = if (book.isLocal) BookType.local else 0
        val bookType = when (typeIndex) {
            4 -> BookType.video or local
            2 -> BookType.image or local
            1 -> BookType.audio or local
            else -> BookType.text or local
        }
        book.removeType(BookType.video, BookType.local, BookType.image, BookType.audio, BookType.text)
        book.addType(bookType)
        book.customCoverUrl = if (coverUrlState == book.coverUrl) null else coverUrlState
        book.customIntro = if (introState == book.intro) null else introState
        BookHelp.updateCacheFolder(oldBook, book)
        viewModel.saveBook(book) {
            setResult(RESULT_OK)
            finish()
        }
    }

    override fun coverChangeTo(coverUrl: String) {
        viewModel.book?.customCoverUrl = coverUrl
        coverUrlState = coverUrl
        upCover()
    }

    private fun coverChangeTo(uri: Uri) {
        if (uri.scheme?.lowercase() in listOf("http", "https")) {
            coverChangeTo(uri.toString())
            return
        }
        readUri(uri) { fileDoc, inputStream ->
            runCatching {
                inputStream.use {
                    var file = this.externalFiles
                    val suffix = if (fileDoc.name.contains(".9.png", true)) {
                        ".9.png"
                    } else {
                        "." + fileDoc.name.substringAfterLast(".")
                    }
                    val fileName = uri.inputStream(this).getOrThrow().use {
                        MD5Utils.md5Encode(it) + suffix
                    }
                    file = FileUtils.createFileIfNotExist(file, "covers", fileName)
                    FileOutputStream(file).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                    coverChangeTo(file.absolutePath)
                }
            }.onFailure {
                appCtx.toastOnUi(it.localizedMessage)
            }
        }
    }
}
