package io.legado.app.ui.book.info

import io.legado.app.data.entities.SearchBook

data class RelatedBooksUi(
    val key: String,
    val title: String,
    val url: String,
    val resolvedUrl: String,
    val books: List<SearchBook>,
)
