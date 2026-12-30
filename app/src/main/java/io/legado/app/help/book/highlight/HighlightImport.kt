package io.legado.app.help.book.highlight

import android.net.Uri
import io.legado.app.utils.FileDoc
import io.legado.app.utils.openInputStream

object HighlightImport {
    /** ARC 的 .red 包，或 legado_md3 导出的裸 JSON 数组（pattern 字段那一套）。 */
    private fun isSupportedName(name: String): Boolean =
        name.endsWith(".red", true) || name.endsWith(".json", true)

    fun isHighlightFile(file: FileDoc): Boolean = isSupportedName(file.name) && runCatching {
        file.openInputStream().getOrThrow().use {
            HighlightPackageParser.resourceType(HighlightPackageParser.readLimited(it,
                HighlightPackageParser.MAX_PACKAGE_BYTES)) == "highlightRule"
        }
    }.getOrDefault(false)

    data class Report(
        var added: Int = 0,
        var duplicates: Int = 0,
        var skippedFiles: Int = 0,
        val messages: MutableList<String> = arrayListOf()
    ) {
        fun summary(): String = buildString {
            append("导入 ").append(added).append(" 条，重复 ").append(duplicates).append(" 条")
            if (skippedFiles > 0) append("，未导入文件 ").append(skippedFiles).append(" 个")
            if (messages.isNotEmpty()) append("\n\n").append(messages.distinct().joinToString("\n"))
        }
    }

    fun importUri(uri: Uri, bookUrl: String?): Report {
        require(uri.scheme == "content" || uri.scheme == "file") { "请选择本地 .red 或 .json 高亮规则文件" }
        val file = FileDoc.fromUri(uri, false)
        require(isSupportedName(file.name)) { "请选择 .red 或 .json 高亮规则文件" }
        val report = Report()
        file.openInputStream().getOrThrow().use { input ->
            runCatching {
                val bytes = HighlightPackageParser.readLimited(input, HighlightPackageParser.MAX_PACKAGE_BYTES)
                val pack = HighlightPackageParser.parse(bytes, bookUrl)
                val result = HighlightRules.store.importPackage(pack)
                io.legado.app.help.config.LayoutProfileStore.registerHighlightBaselineIfAbsent(
                    pack.rules.associate { it.id to it.enabled }
                )
                result
            }.onSuccess { result ->
                report.added += result.added
                report.duplicates += result.duplicates
                if (result.warnings.isNotEmpty()) {
                    // Keep the full per-rule notice on each management row.
                    report.messages.add(file.name + "：" +
                        result.warnings.size + " 条规则有兼容提示，可在管理页查看")
                }
            }.onFailure {
                report.skippedFiles++
                report.messages.add(file.name + "：" + (it.message ?: "无法读取"))
            }
        }
        return report
    }
}
