package io.legado.app.ui.book.read

import android.content.Context
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.legado.app.constant.PreferKey
import io.legado.app.utils.GSON
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefString

object ReadMenuButtonConfig {

    const val TYPE_BUILTIN = "builtin"
    const val TYPE_CUSTOM = "custom"

    object Builtin {
        const val SEARCH = "search"
        const val AUTO_PAGE = "autoPage"
        const val REPLACE_RULE = "replaceRule"
        const val NIGHT_THEME = "nightTheme"
        const val CATALOG = "catalog"
        const val READ_ALOUD = "readAloud"
        const val READ_STYLE = "readStyle"
        const val SETTING = "setting"
        const val READ_ASSISTANT = "readAssistant"
        const val AI_SUMMARY = "aiSummary"
        const val PARAGRAPH_RULES = "paragraphRules"
        const val CHARACTERS = "characters"
        const val BUBBLE = "bubble"

        val ids = setOf(
            SEARCH,
            AUTO_PAGE,
            REPLACE_RULE,
            NIGHT_THEME,
            CATALOG,
            READ_ALOUD,
            READ_STYLE,
            SETTING,
            READ_ASSISTANT,
            AI_SUMMARY,
            PARAGRAPH_RULES,
            CHARACTERS,
            BUBBLE
        )
    }

    data class ButtonRef(
        val type: String = TYPE_BUILTIN,
        val id: String = "",
        val titleOverride: String = "",
        val iconPath: String = "",
        val nightIconPath: String = ""
    )

    data class ButtonLayout(
        val firstRow: List<ButtonRef> = emptyList(),
        val secondRow: List<ButtonRef> = emptyList()
    )

    fun load(context: Context): ButtonLayout {
        val raw = context.getPrefString(PreferKey.readMenuButtonLayout).orEmpty()
        val parsed = if (raw.isBlank()) null else runCatching {
            parseLayout(raw)
        }.getOrNull()
        val layout = sanitize(parsed ?: defaultLayout())
        return when {
            layout.isMisplacedAiDefault() -> defaultLayout()
            parsed != null && layout.isLegacyDefaultBeforeBubble() -> defaultLayout()
            parsed != null && layout.isDefaultWithBubbleInSecondRow() -> defaultLayout()
            else -> layout
        }
    }

    /**
     * 手动解析布局 JSON，不依赖 Gson 反射和字段名：
     * R8 会把 ButtonLayout / ButtonRef 的字段改名（firstRow->a、type->a ...），
     * Gson 反射解析会拿到 LinkedTreeMap 或 null；这里同时兼容未混淆字段名和被混淆后的字段名。
     */
    private fun parseLayout(raw: String): ButtonLayout {
        val root = JsonParser.parseString(raw)
        if (!root.isJsonObject) return defaultLayout()
        val obj = root.asJsonObject
        return ButtonLayout(
            firstRow = parseRow(obj, "firstRow", "a"),
            secondRow = parseRow(obj, "secondRow", "b")
        )
    }

    private fun parseRow(obj: JsonObject, vararg keys: String): List<ButtonRef> {
        val array = keys.firstNotNullOfOrNull { key ->
            obj.get(key)?.takeIf { it.isJsonArray }?.asJsonArray
        } ?: return emptyList()
        return array.mapNotNull { parseButtonRef(it) }
    }

    private fun parseButtonRef(element: JsonElement): ButtonRef? {
        if (!element.isJsonObject) return null
        val obj = element.asJsonObject
        fun str(vararg keys: String): String = keys.firstNotNullOfOrNull { key ->
            obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString
        }.orEmpty()
        val type = str("type", "a").ifBlank { TYPE_BUILTIN }
        val id = str("id", "b")
        if (id.isBlank()) return null
        return ButtonRef(
            type = type,
            id = id,
            titleOverride = str("titleOverride", "c"),
            iconPath = str("iconPath", "d"),
            nightIconPath = str("nightIconPath", "e")
        )
    }

    fun save(context: Context, layout: ButtonLayout) {
        context.putPrefString(PreferKey.readMenuButtonLayout, GSON.toJson(sanitize(layout)))
    }

    fun defaultLayout(): ButtonLayout {
        return ButtonLayout(defaultFirstRow(), defaultSecondRow())
    }

    private fun defaultFirstRow(): List<ButtonRef> {
        return listOf(
            builtin(Builtin.SEARCH),
            builtin(Builtin.AUTO_PAGE),
            builtin(Builtin.REPLACE_RULE),
            builtin(Builtin.NIGHT_THEME),
            builtin(Builtin.CHARACTERS),
            builtin(Builtin.PARAGRAPH_RULES),
            builtin(Builtin.BUBBLE),
            builtin(Builtin.READ_ASSISTANT),
            builtin(Builtin.AI_SUMMARY)
        )
    }

    private fun defaultSecondRow(): List<ButtonRef> {
        return listOf(
            builtin(Builtin.CATALOG),
            builtin(Builtin.READ_ALOUD),
            builtin(Builtin.READ_STYLE),
            builtin(Builtin.SETTING)
        )
    }

    fun builtin(id: String): ButtonRef {
        return ButtonRef(type = TYPE_BUILTIN, id = id)
    }

    fun supportsReplaceRules(isEpub: Boolean, directReader: Boolean): Boolean =
        !isEpub || !directReader

    fun supportsDirectReader(
        ref: ButtonRef,
        allowReplaceRules: Boolean = false,
        templateOnly: Boolean = false
    ): Boolean =
        ref.type != TYPE_BUILTIN || when (ref.id) {
            Builtin.REPLACE_RULE -> allowReplaceRules
            Builtin.NIGHT_THEME -> !templateOnly
            Builtin.SEARCH, Builtin.PARAGRAPH_RULES, Builtin.BUBBLE -> false
            else -> true
        }

    fun forDirectReader(
        layout: ButtonLayout,
        allowReplaceRules: Boolean = false,
        templateOnly: Boolean = false
    ): ButtonLayout =
        ButtonLayout(
            layout.firstRow.filter { supportsDirectReader(it, allowReplaceRules, templateOnly) },
            layout.secondRow.filter { supportsDirectReader(it, allowReplaceRules, templateOnly) }
        )

    private fun sanitize(layout: ButtonLayout): ButtonLayout {
        val first = sanitizeRow(layout.firstRow)
        val second = sanitizeRow(layout.secondRow)
        return ButtonLayout(first, second)
    }

    private fun sanitizeRow(row: List<ButtonRef>): List<ButtonRef> {
        return row.filter { ref ->
            when (ref.type) {
                TYPE_BUILTIN -> ref.id in Builtin.ids
                TYPE_CUSTOM -> ref.id.toLongOrNull() != null
                else -> false
            }
        }
    }

    private fun ButtonLayout.isMisplacedAiDefault(): Boolean {
        return firstRow.map { it.type to it.id } == defaultLegacyFirstRow().map { it.type to it.id } &&
                secondRow.map { it.type to it.id } == defaultAiShortcutRow().map { it.type to it.id }
    }

    private fun defaultLegacyFirstRow(): List<ButtonRef> {
        return listOf(
            builtin(Builtin.SEARCH),
            builtin(Builtin.AUTO_PAGE),
            builtin(Builtin.REPLACE_RULE),
            builtin(Builtin.NIGHT_THEME)
        )
    }

    private fun defaultAiShortcutRow(): List<ButtonRef> {
        return listOf(
            builtin(Builtin.CHARACTERS),
            builtin(Builtin.PARAGRAPH_RULES),
            builtin(Builtin.READ_ASSISTANT),
            builtin(Builtin.AI_SUMMARY)
        )
    }

    private fun ButtonLayout.isLegacyDefaultBeforeBubble(): Boolean {
        return firstRow.map { it.type to it.id } == listOf(
            builtin(Builtin.SEARCH),
            builtin(Builtin.AUTO_PAGE),
            builtin(Builtin.REPLACE_RULE),
            builtin(Builtin.NIGHT_THEME),
            builtin(Builtin.CHARACTERS),
            builtin(Builtin.PARAGRAPH_RULES),
            builtin(Builtin.READ_ASSISTANT),
            builtin(Builtin.AI_SUMMARY)
        ).map { it.type to it.id } &&
                secondRow.map { it.type to it.id } == listOf(
            builtin(Builtin.CATALOG),
            builtin(Builtin.READ_ALOUD),
            builtin(Builtin.READ_STYLE),
            builtin(Builtin.SETTING)
        ).map { it.type to it.id }
    }

    private fun ButtonLayout.isDefaultWithBubbleInSecondRow(): Boolean {
        return firstRow.map { it.type to it.id } == listOf(
            builtin(Builtin.SEARCH),
            builtin(Builtin.AUTO_PAGE),
            builtin(Builtin.REPLACE_RULE),
            builtin(Builtin.NIGHT_THEME),
            builtin(Builtin.CHARACTERS),
            builtin(Builtin.PARAGRAPH_RULES),
            builtin(Builtin.READ_ASSISTANT),
            builtin(Builtin.AI_SUMMARY)
        ).map { it.type to it.id } &&
                secondRow.map { it.type to it.id } == listOf(
            builtin(Builtin.CATALOG),
            builtin(Builtin.READ_ALOUD),
            builtin(Builtin.READ_STYLE),
            builtin(Builtin.BUBBLE),
            builtin(Builtin.SETTING)
        ).map { it.type to it.id }
    }
}
