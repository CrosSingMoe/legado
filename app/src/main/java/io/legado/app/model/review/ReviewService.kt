package io.legado.app.model.review

import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.rule.ReviewRule
import io.legado.app.model.analyzeRule.AnalyzeRule
import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.model.jsSource.JsSourceReview

/**
 * 段评抓取：按书源 ruleReview 用 AnalyzeUrl + AnalyzeRule 解析统计与详情。
 *
 * URL 模板支持变量：{{bookUrl}} {{bookName}} {{bookAuthor}} {{baseUrl}} {{origin}}
 * {{chapterUrl}} {{chapterTitle}} {{chapterIndex}} {{paraIndex}} {{paraData}}
 */
object ReviewService {

    data class SummaryItem(
        val paragraphIndex: Int,
        val paragraphData: String?,
        val count: Int
    )

    data class ReviewItem(
        val id: String?,
        val avatar: String?,
        val name: String?,
        val badge: String?,
        val content: String?,
        val replies: List<ReviewItem> = emptyList()
    )

    suspend fun fetchSummary(
        source: BookSource,
        book: Book,
        chapter: BookChapter
    ): List<SummaryItem> {
        if (source.isJsSource()) {
            val map = JsSourceReview.getReviewSummaryAwait(source, book, chapter)
            return map?.map { (index, pair) ->
                SummaryItem(paragraphIndex = index, paragraphData = pair.second, count = pair.first)
            } ?: emptyList()
        }
        val rule = source.ruleReview ?: return emptyList()
        if (!rule.enabled) return emptyList()
        val url = buildUrl(rule.reviewSummaryUrl, book, chapter) ?: return emptyList()
        val body = fetchBody(source, book, chapter, url) ?: return emptyList()
        val base = AnalyzeRule(book, source).setContent(body, url)
        val listRule = rule.summaryListRule
        val elements = if (listRule.isNullOrBlank()) {
            listOf(body)
        } else {
            base.getElements(listRule)
        }
        return elements.mapNotNull { element ->
            val analyze = AnalyzeRule(book, source).setContent(element, url)
            val index = analyze.getString(rule.summaryParagraphIndexRule)
                .trim()
                .toIntOrNull() ?: return@mapNotNull null
            val data = analyze.getString(rule.summaryParagraphDataRule)
                .takeIf { it.isNotBlank() }
            val count = analyze.getString(rule.summaryCountRule)
                .filter { it.isDigit() }
                .toIntOrNull() ?: 0
            SummaryItem(index, data, count)
        }
    }

    suspend fun fetchDetail(
        source: BookSource,
        book: Book,
        chapter: BookChapter,
        paragraphIndex: Int,
        paragraphData: String? = null
    ): List<ReviewItem> {
        if (source.isJsSource()) {
            val result = JsSourceReview.getReviewDetailAwait(
                source, book, chapter, paragraphIndex, paragraphData.orEmpty(), page = 1
            ) ?: return emptyList()
            return result.first.map { it.toReviewItem() }
        }
        val rule = source.ruleReview ?: return emptyList()
        if (!rule.enabled) return emptyList()
        val url = buildUrl(
            rule.reviewDetailUrl,
            book,
            chapter,
            mapOf(
                "paraIndex" to paragraphIndex.toString(),
                "paraData" to paragraphData.orEmpty()
            )
        ) ?: return emptyList()
        val body = fetchBody(source, book, chapter, url) ?: return emptyList()
        val base = AnalyzeRule(book, source).setContent(body, url)
        return parseReviewItems(base, rule, url, book, source, isReply = false)
    }

    private fun parseReviewItems(
        analyze: AnalyzeRule,
        rule: ReviewRule,
        url: String,
        book: Book,
        source: BookSource,
        isReply: Boolean
    ): List<ReviewItem> {
        val listRule = if (isReply) rule.replyListRule else rule.detailListRule
        if (listRule.isNullOrBlank()) return emptyList()
        val elements = analyze.getElements(listRule)
        return elements.map { element ->
            val itemAnalyze = AnalyzeRule(book, source).setContent(element, url)
            ReviewItem(
                id = itemAnalyze.getString(if (isReply) rule.replyIdRule else rule.detailIdRule)
                    .takeIf { it.isNotBlank() },
                avatar = itemAnalyze.getString(if (isReply) rule.replyAvatarRule else rule.detailAvatarRule)
                    .takeIf { it.isNotBlank() },
                name = itemAnalyze.getString(if (isReply) rule.replyNameRule else rule.detailNameRule)
                    .takeIf { it.isNotBlank() },
                badge = itemAnalyze.getString(if (isReply) rule.replyBadgeRule else rule.detailBadgeRule)
                    .takeIf { it.isNotBlank() },
                content = itemAnalyze.getString(if (isReply) rule.replyContentRule else rule.detailContentRule)
                    .takeIf { it.isNotBlank() },
                replies = if (isReply) emptyList() else parseReviewItems(itemAnalyze, rule, url, book, source, true)
            )
        }
    }

    private fun JsSourceReview.ReviewDetailItem.toReviewItem(): ReviewItem = ReviewItem(
        id = id,
        avatar = avatar,
        name = name,
        badge = badge,
        content = content,
        replies = replies.map { it.toReviewItem() }
    )

    private suspend fun fetchBody(
        source: BookSource,
        book: Book,
        chapter: BookChapter,
        url: String
    ): String? {
        return runCatching {
            AnalyzeUrl(
                mUrl = url,
                source = source,
                ruleData = book,
                chapter = chapter
            ).getStrResponseAwait(useWebView = false).body
        }.getOrNull()
    }

    private fun buildUrl(
        template: String?,
        book: Book,
        chapter: BookChapter,
        extra: Map<String, String> = emptyMap()
    ): String? {
        val raw = template?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val variables = mutableMapOf(
            "bookUrl" to book.bookUrl,
            "bookName" to book.name,
            "bookAuthor" to book.author,
            "baseUrl" to book.origin,
            "origin" to book.origin,
            "chapterUrl" to chapter.url,
            "chapterTitle" to chapter.title,
            "chapterIndex" to chapter.index.toString(),
            "title" to chapter.title
        )
        variables.putAll(extra)
        var result = raw
        variables.forEach { (key, value) ->
            result = result.replace("{{$key}}", value)
        }
        return result
    }
}
