package io.legado.app.help.config

import android.content.Context
import androidx.annotation.Keep
import io.legado.app.help.AppFont
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplateStore
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.compress.SafeZipExtractor
import io.legado.app.utils.compress.SafeZipLimits
import io.legado.app.utils.compress.ZipUtils
import io.legado.app.utils.createFolderReplace
import io.legado.app.utils.externalCache
import io.legado.app.utils.externalFiles
import io.legado.app.utils.getFile
import io.legado.app.utils.fromJsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.util.UUID

/**
 * 套装包：把一个「应用主题包」和一个「阅读排版包」打成一个 zip，一次导出/导入。
 *
 * 设计原则：完全复用现有两套导出/导入逻辑，不改动它们。
 * 外层 zip 结构：
 *   suite.json            套装清单
 *   appearance_kit.zip    原样塞入 AppearanceKitManager.exportCurrent() 的产物
 *   read_config.zip       原样塞入排版包（readConfig.json + 字体 + 背景图）
 *
 * 导入时逐个子包喂回原管理器，各自走原有校验；缺哪个就跳过哪个。
 */
object ThemeSuitePackage {

    const val manifestName = "suite.json"
    const val appearanceKitEntry = "appearance_kit.zip"
    const val readConfigEntry = "read_config.zip"

    private const val maxSuiteBytes = 512L * 1024L * 1024L
    private val zipLimits = SafeZipLimits(
        maxEntries = 4_096,
        maxEntryBytes = 256L * 1024L * 1024L,
        maxTotalBytes = maxSuiteBytes,
        maxCompressionRatio = 500L
    )

    private val tempDir: File
        get() = appCtx.externalCache.getFile("themeSuiteTemp").apply { mkdirs() }

    @Keep
    data class Manifest(
        val schemaVersion: Int = 1,
        val name: String = "",
        val exportedAt: Long = 0L,
        val hasAppearanceKit: Boolean = false,
        val hasReadConfig: Boolean = false
    )

    data class ImportResult(
        val appearanceKitImported: Boolean = false,
        val readConfigImported: Boolean = false,
        val appearanceKitComponents: Int = 0
    )

    /**
     * 导出当前正在使用的「应用主题 + 阅读排版」为一个套装 zip。
     * @param name 套装名，空则用当前阅读样式名或时间戳
     */
    suspend fun exportCurrent(context: Context, name: String = ""): File = withContext(Dispatchers.IO) {
        val workDir = tempDir.getFile("export_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        try {
            val files = mutableListOf<File>()
            var hasKit = false
            var hasRead = false

            // 1. 应用主题包
            runCatching {
                val kitZip = AppearanceKitManager.exportCurrent(context)
                val target = File(workDir, appearanceKitEntry)
                kitZip.copyTo(target, overwrite = true)
                if (kitZip.parentFile == tempDir) kitZip.delete()
                files += target
                hasKit = true
            }

            // 2. 阅读排版包
            runCatching {
                val readZip = buildReadConfigZip(workDir)
                if (readZip != null) {
                    files += readZip
                    hasRead = true
                }
            }

            require(hasKit || hasRead) { "没有可导出的主题或排版" }

            val suiteName = name.trim().ifBlank {
                ReadBookConfig.config.name.ifBlank { "theme_suite_${System.currentTimeMillis()}" }
            }
            val manifest = Manifest(
                name = suiteName,
                exportedAt = System.currentTimeMillis(),
                hasAppearanceKit = hasKit,
                hasReadConfig = hasRead
            )
            File(workDir, manifestName).writeText(GSON.toJson(manifest), Charsets.UTF_8)

            val outZip = tempDir.getFile("${suiteName}_suite_${System.currentTimeMillis()}.zip")
            if (outZip.exists()) outZip.delete()
            val ok = ZipUtils.zipFiles(workDir.listFiles()?.toList().orEmpty(), outZip)
            if (!ok || !outZip.isFile || outZip.length() <= 0L) {
                throw IllegalStateException("套装包导出失败")
            }
            outZip
        } finally {
            FileUtils.delete(workDir, deleteRootDir = true)
        }
    }

    /** 复用 BgTextConfigDialog 的排版包结构：readConfig.json + 字体 + 三态背景图。 */
    private fun buildReadConfigZip(workDir: File): File? {
        val configDir = File(workDir, "read_config_src").apply { createFolderReplace() }
        val exportFiles = mutableListOf<File>()

        val config = ReadBookConfig.getExportConfig()

        // 页面模板（若有）
        if (config.readerTemplateId.isNotEmpty()) {
            runCatching {
                val templateFile = File(configDir, EpubReaderTemplateStore.singleTemplateFileName)
                templateFile.writeText(
                    EpubReaderTemplateStore.exportJson(config.readerTemplateId),
                    Charsets.UTF_8
                )
                exportFiles += templateFile
            }
        }

        // 字体
        val fontPath = ReadBookConfig.textFont
        if (fontPath.isNotEmpty()) {
            runCatching {
                val fontFile = File(fontPath)
                if (fontFile.isFile) {
                    val fontExport = File(configDir, fontFile.name)
                    fontFile.copyTo(fontExport, overwrite = true)
                    config.textFont = fontFile.name
                    exportFiles += fontExport
                }
            }
        }

        // 背景图（日/夜/墨三态）
        repeat(3) { idx ->
            runCatching {
                val path = ReadBookConfig.durConfig.getBgPath(idx) ?: return@runCatching
                val bgFile = File(path)
                if (bgFile.isFile) {
                    val bgExport = File(configDir, bgFile.name)
                    if (!bgExport.exists()) {
                        bgFile.copyTo(bgExport, overwrite = true)
                        exportFiles += bgExport
                    }
                }
            }
        }

        val configFile = File(configDir, ReadBookConfig.configFileName)
        configFile.writeText(GSON.toJson(config), Charsets.UTF_8)
        exportFiles += configFile

        if (exportFiles.isEmpty()) return null
        val readZip = File(workDir, readConfigEntry)
        if (!ZipUtils.zipFiles(exportFiles, readZip)) return null
        return readZip
    }

    /** 判断一个 zip 是否是套装包（含 suite.json）。 */
    fun isSuitePackage(file: File): Boolean = runCatching {
        java.util.zip.ZipFile(file).use { zip ->
            zip.entries().asSequence().any { !it.isDirectory && it.name.trimEnd('/').substringAfterLast('/') == manifestName }
        }
    }.getOrDefault(false)

    /**
     * 导入套装包：解压后把两个子包分别喂回原管理器。
     * 子包缺失则跳过，不报错。
     */
    suspend fun import(file: File): ImportResult = withContext(Dispatchers.IO) {
        val unzipDir = tempDir.getFile("import_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        try {
            SafeZipExtractor.extract(file, unzipDir, zipLimits)
            val manifestFile = unzipDir.walkTopDown().firstOrNull { it.isFile && it.name == manifestName }
                ?: throw IllegalArgumentException("suite.json 不存在，不是套装包")
            val root = manifestFile.parentFile ?: unzipDir

            var kitImported = false
            var kitComponents = 0
            var readImported = false

            // 1. 应用主题子包
            findEntry(root, unzipDir, appearanceKitEntry)?.let { kitZip ->
                runCatching {
                    val result = AppearanceKitManager.importPackage(kitZip)
                    kitImported = result.kitCount > 0
                    kitComponents = result.total
                }
            }

            // 2. 阅读排版子包
            findEntry(root, unzipDir, readConfigEntry)?.let { readZip ->
                runCatching {
                    val config = ReadBookConfig.import(readZip.readBytes())
                    ReadBookConfig.durConfig = config
                    AppFont.invalidateFontList()
                    readImported = true
                }
            }

            ImportResult(
                appearanceKitImported = kitImported,
                readConfigImported = readImported,
                appearanceKitComponents = kitComponents
            )
        } finally {
            FileUtils.delete(unzipDir, deleteRootDir = true)
        }
    }

    private fun findEntry(root: File, unzipRoot: File, name: String): File? {
        return listOf(File(root, name), File(unzipRoot, name))
            .firstOrNull { it.isFile && it.canonicalPath.startsWith(unzipRoot.canonicalPath) }
    }
}
