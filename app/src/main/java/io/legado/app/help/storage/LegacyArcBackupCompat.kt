package io.legado.app.help.storage

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.legado.app.constant.AppLog
import io.legado.app.utils.externalFiles
import splitties.init.appCtx
import java.io.File

/**
 * 旧版 ARC（包名 io.legado.app / io.legado.app.Archive / io.legado.app.debug）的备份兼容。
 *
 * 旧备份里的 readConfig / themeConfig / bookshelf / config.xml 存的是旧包名下的绝对路径：
 *   /storage/emulated/0/Android/data/io.legado.app.Archive/files/...
 * 而 lyre 现在的包名是 io.github.crossingmoe.lyre，外部目录也跟着换了，直接恢复后
 * 字体、背景、封面、主题包都指向不存在的路径，看起来就是"旧备份用不了"。
 *
 * 这里在恢复前把旧包名路径统一改写到新包名的 externalFiles 下；如果旧文件还能读到，
 * 顺手复制到新目录，读不到就保留新路径并清掉字体等会导致显示异常的失效字段。
 */
internal object LegacyArcBackupCompat {

    private val oldPathRegex = Regex(
        "/?(?:storage/emulated/\\d+|storage/[A-Za-z0-9_]+|sdcard)/Android/data/" +
            "io\\.legado\\.app(?:\\.Archive|\\.debug)?/files/"
    )

    fun migrate(backupDir: File) {
        if (!backupDir.isDirectory) return
        val newRoot = appCtx.externalFiles.absolutePath.trimEnd('/')
        val newPrefix = "$newRoot/"
        backupDir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            val ext = file.extension.lowercase()
            if (ext != "json" && ext != "xml") return@forEach
            runCatching { migrateTextFile(file, newRoot, newPrefix) }
                .onFailure { AppLog.put("旧版ARC备份路径迁移失败 ${file.name}\n${it.localizedMessage}", it) }
        }
        normalizeMissingPaths(backupDir, newPrefix)
    }

    private fun migrateTextFile(file: File, newRoot: String, newPrefix: String) {
        var text = file.readText(Charsets.UTF_8)
        if (!oldPathRegex.containsMatchIn(text)) return
        // 旧路径对应的文件如果现在还能读到（旧版 ARC 还没卸载/数据还在），先复制到新包目录
        val pathRegex = Regex(oldPathRegex.pattern + "[^\"\\\\\\s<]+")
        pathRegex.findAll(text).forEach { match ->
            val oldPath = match.value
            val relative = oldPath.replaceFirst(oldPathRegex, "")
            if (relative.isBlank()) return@forEach
            runCatching {
                val storageRoot = oldPath.substringBefore("/Android/data/") + "/Android/data/"
                val oldFile = File(storageRoot + oldPackageOf(oldPath) + "/files/$relative")
                if (oldFile.isFile) {
                    val target = File(newRoot, relative)
                    if (!target.exists()) {
                        target.parentFile?.mkdirs()
                        oldFile.copyTo(target, overwrite = true)
                    }
                }
            }
        }
        text = oldPathRegex.replace(text, newPrefix)
        file.writeText(text, Charsets.UTF_8)
    }

    private fun oldPackageOf(oldPath: String): String {
        val m = Regex("/Android/data/([^/]+)/files/").find(oldPath) ?: return "io.legado.app.Archive"
        return m.groupValues[1]
    }

    private fun normalizeMissingPaths(backupDir: File, newPrefix: String) {
        listOf(
            "readConfig.json", "shareReadConfig.json",
            "epubReadConfig.json", "epubShareReadConfig.json"
        ).forEach { name ->
            val file = File(backupDir, name)
            if (!file.isFile) return@forEach
            runCatching {
                val root = JsonParser.parseString(file.readText(Charsets.UTF_8))
                val configs = when {
                    root.isJsonArray -> root.asJsonArray
                    root.isJsonObject -> JsonArray().apply { add(root) }
                    else -> return@runCatching
                }
                var changed = false
                configs.forEach { element ->
                    if (!element.isJsonObject) return@forEach
                    val obj = element.asJsonObject
                    val font = obj.get("textFont")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                    if (font.isNotBlank() && font.startsWith(newPrefix) && !File(font).isFile) {
                        obj.addProperty("textFont", "")
                        changed = true
                    }
                }
                if (changed) file.writeText(configs.toString(), Charsets.UTF_8)
            }
        }
        val themeFile = File(backupDir, "themeConfig.json")
        if (themeFile.isFile) {
            runCatching {
                val root = JsonParser.parseString(themeFile.readText(Charsets.UTF_8))
                if (!root.isJsonArray) return@runCatching
                var changed = false
                root.asJsonArray.forEach { element ->
                    if (!element.isJsonObject) return@forEach
                    val obj = element.asJsonObject
                    listOf(
                        "backgroundImgPath", "bookInfoBackgroundImgPath",
                        "panelBackgroundImgPath", "cardBackgroundImgPath"
                    ).forEach { key ->
                        val value = obj.get(key)?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                        if (value.startsWith(newPrefix) && !File(value).isFile) {
                            obj.add(key, JsonNull.INSTANCE)
                            changed = true
                        }
                    }
                }
                if (changed) themeFile.writeText(root.toString(), Charsets.UTF_8)
            }
        }
    }

    /** 恢复旧 config.xml 时用：路径迁移后在旧版资源缺失的情况下返回可用的字符串值。 */
    fun sanitizePrefValue(key: String, value: String): String {
        val newPrefix = appCtx.externalFiles.absolutePath.trimEnd('/') + "/"
        if (!value.startsWith(newPrefix)) return value
        if (!File(value).exists() && key.lowercase().contains("font")) return ""
        return value
    }
}
