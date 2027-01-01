package io.legado.app.ui.about

import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.ReadRecordShow
import com.google.gson.JsonParser
import io.legado.app.utils.GSON
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefString
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.fromJsonObject
import io.legado.app.receiver.ReadGoalWidgetProvider
import io.legado.app.receiver.ReadRankWidgetProvider
import splitties.init.appCtx

data class ReadRecentVisualSnapshot(
    val bookUrl: String,
    val name: String,
    val author: String = "",
    val coverUrl: String? = null,
    val customCoverUrl: String? = null,
    val lastRead: Long = System.currentTimeMillis()
) {
    fun displayCover(): String? = if (customCoverUrl.isNullOrBlank()) coverUrl else customCoverUrl
}

data class ReadRecentVisualItem(
    val snapshot: ReadRecentVisualSnapshot,
    val book: Book?
)

data class ReadRecordGoalConfig(
    val userName: String? = null,
    val avatar: String? = null,
    val dailyGoalMinutes: Int = 120
)

data class ReadRecordRankItem(
    val book: Book?,
    val snapshot: ReadRecentVisualSnapshot?,
    val displayName: String,
    val displayAuthor: String,
    val readTime: Long
)

object ReadRecordWidgetStore {

    private const val MAX_SNAPSHOTS = 24

    fun updateRecentSnapshot(book: Book, lastRead: Long) {
        val current = loadRecentSnapshots().toMutableList()
        current.removeAll { it.sameBook(book.name, book.author) || it.bookUrl == book.bookUrl }
        current.add(
            0,
            ReadRecentVisualSnapshot(
                bookUrl = book.bookUrl,
                name = book.name,
                author = book.author,
                coverUrl = book.coverUrl,
                customCoverUrl = book.customCoverUrl,
                lastRead = lastRead
            )
        )
        saveRecentSnapshots(current.take(MAX_SNAPSHOTS))
        updateAllWidgets()
    }

    fun loadRecentSnapshots(): List<ReadRecentVisualSnapshot> {
        val raw = appCtx.getPrefString(PreferKey.readRecordRecentSnapshots).orEmpty()
        if (raw.isBlank()) return emptyList()
        // 手动解析，避免 R8 改字段名后 Gson 产出 null 字段（identityKey/sameBook 里 name.trim() 会 NPE）。
        // 同时兼容标准字段名和 R8 混淆后的 a/b/c/d/e/f。
        val root = runCatching { JsonParser.parseString(raw) }.getOrNull() ?: return emptyList()
        if (!root.isJsonArray) return emptyList()
        return root.asJsonArray.mapNotNull { element ->
            if (!element.isJsonObject) return@mapNotNull null
            val obj = element.asJsonObject
            fun str(vararg keys: String): String = keys.firstNotNullOfOrNull { key ->
                obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString
            }.orEmpty()
            fun nullableStr(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
                obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
            }
            fun long(key1: String, key2: String): Long {
                val value = obj.get(key1) ?: obj.get(key2) ?: return 0L
                return runCatching { value.asLong }.getOrDefault(0L)
            }
            val bookUrl = str("bookUrl", "a")
            val name = str("name", "b")
            if (bookUrl.isBlank() && name.isBlank()) return@mapNotNull null
            ReadRecentVisualSnapshot(
                bookUrl = bookUrl,
                name = name,
                author = str("author", "c"),
                coverUrl = nullableStr("coverUrl", "d"),
                customCoverUrl = nullableStr("customCoverUrl", "e"),
                lastRead = long("lastRead", "f")
            )
        }
    }

    private fun saveRecentSnapshots(items: List<ReadRecentVisualSnapshot>) {
        appCtx.putPrefString(PreferKey.readRecordRecentSnapshots, GSON.toJson(items))
    }

    fun removeRecentSnapshot(bookUrl: String) {
        val current = loadRecentSnapshots()
            .filterNot { it.bookUrl == bookUrl }
        saveRecentSnapshots(current)
        updateAllWidgets()
    }

    fun removeRecentSnapshot(book: Book) {
        val current = loadRecentSnapshots()
            .filterNot { it.sameBook(book.name, book.author) || it.bookUrl == book.bookUrl }
        saveRecentSnapshots(current)
        updateAllWidgets()
    }

    fun clearRecentSnapshots() {
        saveRecentSnapshots(emptyList())
        updateAllWidgets()
    }

    fun loadRecentVisualItems(limit: Int): List<ReadRecentVisualItem> {
        val snapshots = loadRecentSnapshots()
            .sortedByDescending { it.lastRead }
            .distinctBy { it.identityKey() }
            .take(limit)
        val booksByUrl = loadDisplayInfosByUrls(snapshots.map { it.bookUrl })
            .associateBy { it.bookUrl }
        return snapshots
            .map { ReadRecentVisualItem(it, booksByUrl[it.bookUrl]?.toBook()) }
    }

    fun loadGoalConfig(): ReadRecordGoalConfig {
        val raw = appCtx.getPrefString(PreferKey.readRecordGoalConfig).orEmpty()
        if (raw.isBlank()) return ReadRecordGoalConfig()
        return GSON.fromJsonObject<ReadRecordGoalConfig>(raw).getOrDefault(ReadRecordGoalConfig())
    }

    fun saveGoalConfig(config: ReadRecordGoalConfig) {
        appCtx.putPrefString(PreferKey.readRecordGoalConfig, GSON.toJson(config))
        updateAllWidgets()
    }

    fun buildRankItems(limit: Int? = null): List<ReadRecordRankItem> {
        val readRecords = appDb.readRecordDao.allShow.sortedByDescending { it.readTime }
        val booksByName = loadLatestDisplayInfosByNames(readRecords.map { it.bookName })
            .groupBy { it.name }
            .mapValues { entry -> entry.value.maxByOrNull { it.durChapterTime } }
        val snapshotsByName = loadRecentSnapshots()
            .sortedByDescending { it.lastRead }
            .associateBy { it.name }
        val result = readRecords.map { record: ReadRecordShow ->
            val book = booksByName[record.bookName]
            val snapshot = snapshotsByName[record.bookName]
            ReadRecordRankItem(
                book = book?.toBook(),
                snapshot = snapshot,
                displayName = record.bookName,
                displayAuthor = book?.author ?: snapshot?.author.orEmpty(),
                readTime = record.readTime
            )
        }
        return if (limit != null) result.take(limit) else result
    }

    private const val SQLITE_IN_CHUNK_SIZE = 500

    private fun loadDisplayInfosByUrls(bookUrls: List<String>) = bookUrls
        .filter { it.isNotBlank() }
        .distinct()
        .chunked(SQLITE_IN_CHUNK_SIZE)
        .flatMap { appDb.bookDao.getDisplayInfosByUrls(it) }

    private fun loadLatestDisplayInfosByNames(names: List<String>) = names
        .filter { it.isNotBlank() }
        .distinct()
        .chunked(SQLITE_IN_CHUNK_SIZE)
        .flatMap { appDb.bookDao.getLatestDisplayInfosByNames(it) }

    private fun ReadRecentVisualSnapshot.identityKey(): String {
        val normalizedName = name.orEmpty().trim()
        val normalizedAuthor = author.orEmpty().trim()
        return if (normalizedName.isNotEmpty()) {
            "$normalizedName\n$normalizedAuthor"
        } else {
            bookUrl.orEmpty()
        }
    }

    private fun ReadRecentVisualSnapshot.sameBook(name: String, author: String?): Boolean {
        val normalizedName = name.orEmpty().trim()
        if (normalizedName.isEmpty()) return false
        return this.name.orEmpty().trim() == normalizedName &&
            this.author.orEmpty().trim() == author.orEmpty().trim()
    }

    private fun updateAllWidgets() {
        ReadGoalWidgetProvider.updateAll(appCtx, force = true)
        ReadRankWidgetProvider.updateAll(appCtx, force = true)
    }
}
