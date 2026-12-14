package io.legado.app.ui.autoTask

import androidx.appcompat.app.AppCompatActivity
import io.legado.app.data.entities.Book
import io.legado.app.help.book.isLocal

/**
 * 书籍自动更新任务编辑入口。
 *
 * 弹窗主体已迁移到 Compose（[BookAutoTaskComposeDialog]），此处保留原调用签名。
 */
fun AppCompatActivity.showBookAutoTaskDialog(
    book: Book,
    onSaved: (() -> Unit)? = null
) {
    if (book.isLocal || book.bookUrl.isBlank() || book.origin.isBlank()) return
    BookAutoTaskComposeDialog.forBook(this, book, onSaved)
}