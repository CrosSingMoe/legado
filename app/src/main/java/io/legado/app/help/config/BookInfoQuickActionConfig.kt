package io.legado.app.help.config

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefString
import splitties.init.appCtx

enum class BookInfoQuickActionType {
    SOURCE,
    TOC,
    GALLERY,
    GROUP,
    CLOUD,
    CUSTOM_BUTTON,
    EDIT_INFO,
    SHELF,
    READ
}

data class BookInfoQuickActionItem(
    val type: BookInfoQuickActionType = BookInfoQuickActionType.SOURCE,
    val enabled: Boolean = true,
    val alias: String = ""
)

object BookInfoQuickActionConfig {

    private const val PREF_ACTIONS = "bookInfoQuickActions"
    private const val PREF_CUSTOM_ALIAS_PREFIX = "bookInfoQuickActionCustomAlias_"

    private val defaultItems = listOf(
        BookInfoQuickActionItem(BookInfoQuickActionType.SOURCE),
        BookInfoQuickActionItem(BookInfoQuickActionType.TOC),
        BookInfoQuickActionItem(BookInfoQuickActionType.GALLERY)
    )
    private val supportedTypes = listOf(
        BookInfoQuickActionType.SOURCE,
        BookInfoQuickActionType.TOC,
        BookInfoQuickActionType.GALLERY,
        BookInfoQuickActionType.GROUP,
        BookInfoQuickActionType.CLOUD,
        BookInfoQuickActionType.CUSTOM_BUTTON
    )

    fun load(): List<BookInfoQuickActionItem> {
        val raw = appCtx.getPrefString(PREF_ACTIONS).orEmpty()
        val stored = parseSettings(raw)
        return normalize(stored.ifEmpty { defaultItems })
    }

    /**
     * 手动解析 JSON，不依赖 Gson 反射和字段名。
     * R8 会把 Settings.actions / Item.type、enabled、alias 改名，Gson 反射会得到
     * List<LinkedTreeMap>，normalize 里取 item.type 就抛 ClassCastException。
     * 同时兼容字段名被混淆前的 actions/type/enabled/alias 和混淆后的 a/b/c。
     */
    private fun parseSettings(raw: String): List<BookInfoQuickActionItem> {
        if (raw.isBlank()) return emptyList()
        val root = runCatching { JsonParser.parseString(raw) }.getOrNull() ?: return emptyList()
        if (!root.isJsonObject) return emptyList()
        val obj = root.asJsonObject
        val actions = obj.get("actions")?.takeIf { it.isJsonArray }?.asJsonArray
            ?: obj.get("a")?.takeIf { it.isJsonArray }?.asJsonArray
            ?: return emptyList()
        return actions.mapNotNull(::parseItem)
    }

    private fun parseItem(element: JsonElement): BookInfoQuickActionItem? {
        if (!element.isJsonObject) return null
        val obj = element.asJsonObject
        fun str(vararg keys: String): String = keys.firstNotNullOfOrNull { key ->
            obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString
        }.orEmpty()
        val typeName = str("type", "a")
        val type = BookInfoQuickActionType.entries.firstOrNull { it.name == typeName } ?: return null
        fun bool(key1: String, key2: String, default: Boolean): Boolean {
            val v = obj.get(key1) ?: obj.get(key2) ?: return default
            return v.takeIf { it.isJsonPrimitive }?.asBoolean ?: default
        }
        return BookInfoQuickActionItem(
            type = type,
            enabled = bool("enabled", "b", true),
            alias = str("alias", "c")
        )
    }

    fun save(items: List<BookInfoQuickActionItem>) {
        appCtx.putPrefString(PREF_ACTIONS, GSON.toJson(Settings(normalize(items))))
    }

    fun reset() {
        save(defaultItems)
    }

    fun defaults(): List<BookInfoQuickActionItem> {
        return normalize(defaultItems)
    }

    fun customButtonAlias(sourceUrl: String): String {
        return appCtx.getPrefString(customAliasKey(sourceUrl)).orEmpty()
    }

    fun saveCustomButtonAlias(sourceUrl: String, alias: String) {
        appCtx.putPrefString(customAliasKey(sourceUrl), alias.trim())
    }

    private fun normalize(items: List<BookInfoQuickActionItem>): List<BookInfoQuickActionItem> {
        val used = hashSetOf<BookInfoQuickActionType>()
        val normalized = mutableListOf<BookInfoQuickActionItem>()
        items.forEach { item ->
            if (item.type in supportedTypes && used.add(item.type)) {
                normalized += item.copy(alias = item.alias.trim())
            }
        }
        supportedTypes.forEach { type ->
            if (used.add(type)) {
                normalized += BookInfoQuickActionItem(type, enabled = false)
            }
        }
        return normalized
    }

    private fun customAliasKey(sourceUrl: String): String {
        val key = sourceUrl.trim().ifBlank { "default" }
        return PREF_CUSTOM_ALIAS_PREFIX + key.hashCode().toString(16)
    }

    private data class Settings(
        val actions: List<BookInfoQuickActionItem> = emptyList()
    )
}
