package io.legado.app.model.webBook

import com.google.gson.annotations.SerializedName
import io.legado.app.constant.AppLog
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.SearchBook
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonArray
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** 详情页关联书籍：按书源 ruleBookInfo.relatedBooks 配置并行解析多个模块。 */
object RelatedBooks {

    suspend fun load(book: Book, source: BookSource): List<Module> = load(
        book = book,
        modulesJson = source.ruleBookInfo?.relatedBooks,
        explore = { url -> WebBook.exploreBookWithResolvedUrl(source, url, 1) },
        log = { message, error ->
            if (error != null) {
                AppLog.put("${source.bookSourceName}: $message", error)
            }
        },
    )

    internal suspend fun load(
        book: Book,
        modulesJson: String?,
        explore: suspend (String) -> Pair<String, List<SearchBook>>,
        log: (String, Throwable?) -> Unit,
    ): List<Module> {
        if (modulesJson.isNullOrBlank()) return emptyList()
        val definitions = GSON.fromJsonArray<Definition>(modulesJson).getOrElse {
            log("关联书籍 relatedBooks 配置解析失败", it)
            return emptyList()
        }
        return coroutineScope {
            definitions.mapIndexed { index, def ->
                async {
                    val label = "关联书籍 relatedBooks[${index + 1}] ${def.title.orEmpty()}"
                    val url = def.url?.trim()
                    if (url.isNullOrBlank()) {
                        log("$label: url 为空，跳过", IllegalArgumentException("url 不能为空"))
                        return@async null
                    }
                    try {
                        val (resolvedUrl, books) = explore(url)
                        val filtered = books.filter { it.bookUrl != book.bookUrl }
                        Module(
                            key = def.key ?: def.title.orEmpty(),
                            title = def.title.orEmpty(),
                            url = url,
                            resolvedUrl = resolvedUrl,
                            books = filtered
                        ).takeIf { filtered.isNotEmpty() }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        log("$label: 请求或解析失败", e)
                        null
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }

    data class Module(
        val key: String,
        val title: String,
        val url: String,
        val resolvedUrl: String,
        val books: List<SearchBook>,
    )

    private data class Definition(
        @SerializedName("key") val key: String? = null,
        @SerializedName("title") val title: String? = null,
        @SerializedName("url") val url: String? = null,
    )
}
