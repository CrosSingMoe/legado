package io.legado.app.help.config

import androidx.annotation.Keep
import io.legado.app.help.AppFont
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.compress.SafeZipExtractor
import io.legado.app.utils.compress.SafeZipLimits
import io.legado.app.utils.compress.ZipUtils
import io.legado.app.utils.createFolderReplace
import io.legado.app.utils.externalCache
import io.legado.app.utils.externalFiles
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getFile
import io.legado.app.utils.normalizeFileName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.util.UUID

/**
 * 排版包存储 + 导入导出 + 应用。
 *
 * 目录结构：
 *   externalFiles/layoutProfiles/index.json   索引（List<LayoutProfile>）
 *   externalFiles/layoutProfiles/<id>/        每个包的资源（字体、背景图）
 */
object LayoutProfileStore {

    private const val INDEX_FILE = "index.json"
    private const val MAX_PROFILE_BYTES = 64L * 1024L * 1024L
    private val zipLimits = SafeZipLimits(
        maxEntries = 512,
        maxEntryBytes = MAX_PROFILE_BYTES,
        maxTotalBytes = MAX_PROFILE_BYTES,
        maxCompressionRatio = 500L
    )

    private val rootDir: File
        get() = appCtx.externalFiles.getFile("layoutProfiles").apply { mkdirs() }

    private val indexFile: File
        get() = File(rootDir, INDEX_FILE)

    private val tempDir: File
        get() = appCtx.externalCache.getFile("layoutProfileTemp").apply { mkdirs() }

    fun list(): List<LayoutProfile> {
        if (!indexFile.isFile) return emptyList()
        return runCatching {
            GSON.fromJsonArray<LayoutProfile>(indexFile.readText(Charsets.UTF_8)).getOrDefault(emptyList())
        }.getOrDefault(emptyList()).sortedBy { it.name }
    }

    fun find(id: String): LayoutProfile? = list().firstOrNull { it.id == id }

    private fun saveIndex(profiles: List<LayoutProfile>) {
        indexFile.parentFile?.mkdirs()
        indexFile.writeText(GSON.toJson(profiles.sortedBy { it.name }), Charsets.UTF_8)
    }

    fun save(profile: LayoutProfile): LayoutProfile {
        val next = profile.copy(updatedAt = System.currentTimeMillis())
        // 只按 id 去重：同名不同 id 的两个排版包必须各自独立存在（例如两个 red 主题生成的排版包）
        val all = list().filterNot { it.id == next.id } + next
        saveIndex(all)
        return next
    }

    fun delete(id: String): Boolean {
        val target = find(id) ?: return false
        saveIndex(list().filterNot { it.id == id })
        runCatching { FileUtils.delete(File(rootDir, target.id), deleteRootDir = true) }
        // 同步移除阅读页 configList 里对应的具名条目（保留至少 1 个预设）
        runCatching {
            val list = ReadBookConfig.configList
            val idx = list.indexOfFirst { it.name == target.name }
            if (idx >= 0 && list.size > 1) {
                list.removeAt(idx)
                if (ReadBookConfig.styleSelect >= list.size) {
                    ReadBookConfig.styleSelect = list.lastIndex
                }
                ReadBookConfig.save()
            }
        }
        return true
    }

    fun profileDir(id: String): File = File(rootDir, id)

    // ---------------------------------------------------------------- 导入

    /**
     * 导入一个 arc 排版包 zip（readConfig.json + 字体 + 背景图），转成 LayoutProfile。
     * @param renderMode 导入后默认渲染方式
     */
    suspend fun importPackage(file: File, name: String = "", renderMode: String = LayoutProfile.MODE_NATIVE): LayoutProfile =
        withContext(Dispatchers.IO) {
            val unzipDir = tempDir.getFile("import_${System.currentTimeMillis()}").apply {
                if (exists()) FileUtils.delete(this, deleteRootDir = true)
                mkdirs()
            }
            try {
                SafeZipExtractor.extract(file, unzipDir, zipLimits)
                val configFile = unzipDir.walkTopDown().firstOrNull { it.isFile && it.name == ReadBookConfig.configFileName }
                    ?: throw IllegalArgumentException("readConfig.json 不存在，不是排版包")
                val configJson = configFile.readText(Charsets.UTF_8)
                // 校验能解析
                GSON.fromJsonObject<ReadBookConfig.Config>(configJson).getOrThrow()

                val profileId = "layout_${UUID.randomUUID()}"
                val destDir = profileDir(profileId).apply { createFolderReplace() }

                // 复制字体/背景图等所有附属资源（除 readConfig.json 外）
                var fontFile = ""
                var bgFile = ""
                val config = GSON.fromJsonObject<ReadBookConfig.Config>(configJson).getOrThrow()
                unzipDir.walkTopDown().filter { it.isFile && it.name != ReadBookConfig.configFileName }.forEach { src ->
                    val dst = File(destDir, src.name)
                    src.copyTo(dst, overwrite = true)
                    if (src.name.equals(config.textFont, ignoreCase = true)) fontFile = src.name
                    if (src.name.equals(File(config.bgStr).name, ignoreCase = true)) bgFile = src.name
                }

                val profile = LayoutProfile(
                    id = profileId,
                    name = name.ifBlank { config.name.ifBlank { file.nameWithoutExtension } },
                    renderMode = renderMode,
                    readConfigJson = configJson,
                    fontFile = fontFile,
                    bgFile = bgFile
                )
                val saved = save(profile)
                try { syncToConfigList(saved) } catch (_: Exception) {}
                saved
            } finally {
                FileUtils.delete(unzipDir, deleteRootDir = true)
            }
        }

    // ---------------------------------------------------------------- 导出

    /** 导出为 arc 排版包 zip（readConfig.json + 字体 + 背景图）。 */
    suspend fun exportPackage(profile: LayoutProfile): File = withContext(Dispatchers.IO) {
        val workDir = tempDir.getFile("export_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        try {
            val configJson = profile.readConfigJson.ifBlank {
                GSON.toJson(ReadBookConfig.getExportConfig())
            }
            File(workDir, ReadBookConfig.configFileName).writeText(configJson, Charsets.UTF_8)
            // 复制包目录里的资源
            val srcDir = profileDir(profile.id)
            if (srcDir.isDirectory) {
                srcDir.listFiles()?.forEach { src ->
                    if (src.isFile) src.copyTo(File(workDir, src.name), overwrite = true)
                }
            }
            val outZip = tempDir.getFile("${profile.name.normalizeFileName()}_${System.currentTimeMillis()}.zip")
            if (outZip.exists()) outZip.delete()
            if (!ZipUtils.zipFiles(workDir.listFiles()?.toList().orEmpty(), outZip)) {
                throw IllegalStateException("排版包导出失败")
            }
            outZip
        } finally {
            FileUtils.delete(workDir, deleteRootDir = true)
        }
    }

    // ---------------------------------------------------------------- 应用

    /**
     * 只把排版包的配置同步进阅读页的 configList（预设列表），并应用高级绑定。
     * 用于导入后让排版包立即出现在阅读页的"阅读排版"里。
     */
    suspend fun syncToConfigList(profile: LayoutProfile): Boolean {
        val config = profile.readConfig() ?: return false
        val dir = profileDir(profile.id)
        if (profile.fontFile.isNotBlank()) {
            val fontPath = File(dir, profile.fontFile)
            if (fontPath.isFile) {
                val target = File(appCtx.externalFiles, "font/${profile.fontFile}")
                if (!target.exists()) {
                    target.parentFile?.mkdirs()
                    runCatching { fontPath.copyTo(target, overwrite = true) }
                    AppFont.invalidateFontList()
                }
                config.textFont = target.absolutePath
            }
        }
        if (profile.bgFile.isNotBlank()) {
            ensureBgFile(profile, config)
        }
        config.name = profile.name
        config.normalizeUnderlineStyle()
        val list = ReadBookConfig.configList
        val existingIndex = list.indexOfFirst { it.name == profile.name }
        if (existingIndex >= 0) list[existingIndex] = config else list.add(config)
        ReadBookConfig.save()
        // 同步高级绑定（标题/页眉/页脚/高亮），让导入后立即生效
        applyAdvancedBindings(profile)
        runCatching {
            io.legado.app.utils.postEvent(io.legado.app.constant.EventBus.UP_CONFIG, arrayListOf(1, 2, 5, 6, 8))
        }
        return true
    }

    /**
     * 应用排版包：设置渲染方式、载入排版配置、应用高级绑定。
     * 调用后由上层负责 postEvent 刷新界面。
     */
    suspend fun apply(profile: LayoutProfile) = withContext(Dispatchers.IO) {
        // 1. 渲染方式
        ReadBookConfig.selectLayout(profile.isEpub)

        // 2. 排版配置（原生）
        if (profile.isNative) {
            profile.readConfig()?.let { config ->
                // 字体/背景指向包目录里的实际文件
                val dir = profileDir(profile.id)
                if (profile.fontFile.isNotBlank()) {
                    val fontPath = File(dir, profile.fontFile)
                    if (fontFileExists(fontPath)) {
                        val target = File(appCtx.externalFiles, "font/${profile.fontFile}")
                        if (!target.exists()) {
                            target.parentFile?.mkdirs()
                            runCatching { fontPath.copyTo(target, overwrite = true) }
                            AppFont.invalidateFontList()
                        }
                        config.textFont = target.absolutePath
                    }
                }
                if (profile.bgFile.isNotBlank()) {
                    ensureBgFile(profile, config)
                }
                // 关键：把排版包写进阅读页可见的 configList（预设列表），
                // 每个排版包对应一个独立具名条目，而不是覆盖当前选中项。
                config.name = profile.name
                config.normalizeUnderlineStyle()
                val list = ReadBookConfig.configList
                val existingIndex = list.indexOfFirst { it.name == profile.name }
                if (existingIndex >= 0) {
                    list[existingIndex] = config
                    ReadBookConfig.styleSelect = existingIndex
                } else {
                    list.add(config)
                    ReadBookConfig.styleSelect = list.lastIndex
                }
            }
        } else {
            // EPUB 渲染：设置加载模板
            if (profile.epubTemplateId.isNotBlank()) {
                runCatching {
                    val template = EpubLoadingTemplateStore.all(appCtx)
                        .firstOrNull { it.id == profile.epubTemplateId }
                    if (template != null) EpubLoadingTemplateStore.apply(appCtx, template)
                }
            }
        }

        // 3. 高级绑定
        applyAdvancedBindings(profile)

        ReadBookConfig.save()
        // 通知阅读页刷新（高级标题 5/8、页眉页脚 2/6、正文排版 1/2/5 一并触发）
        runCatching {
            io.legado.app.utils.postEvent(io.legado.app.constant.EventBus.UP_CONFIG, arrayListOf(1, 2, 5, 6, 8))
        }
    }

    private fun fontFileExists(f: File): Boolean = f.isFile

    /**
     * 把排版包内的背景图复制到 externalFiles/bg/，文件名加排版包 id 前缀，
     * 避免不同 red 主题的 bg.img 互相覆盖，并把 config.bgStr 指向该唯一文件。
     */
    private fun ensureBgFile(profile: LayoutProfile, config: ReadBookConfig.Config) {
        val dir = profileDir(profile.id)
        val bgPath = File(dir, profile.bgFile)
        if (!bgPath.isFile) return
        // 唯一文件名：<profileId>_<原文件名>，保留扩展名判断（.9.png 需要保留）
        val uniqueName = "${profile.id}_${profile.bgFile}"
        val target = File(appCtx.externalFiles, "bg/$uniqueName")
        if (!target.exists()) {
            target.parentFile?.mkdirs()
            runCatching { bgPath.copyTo(target, overwrite = true) }
        }
        config.bgType = 2
        config.bgStr = target.absolutePath
    }

    private suspend fun applyAdvancedBindings(profile: LayoutProfile) {
        // 高级标题：激活包 + 切换标题模式为"高级"
        profile.advancedTitleId?.let { id ->
            try {
                AdvancedTitlePackageManager.loadEntries().firstOrNull { it.id == id }?.let {
                    AdvancedTitlePackageManager.apply(it)
                    ReadBookConfig.titleMode = AdvancedTitleConfig.TITLE_MODE_ADVANCED
                }
            } catch (_: Exception) {
            }
        }
        // 高级页眉：激活包 + 切换页眉模式为"高级"
        profile.headerTipId?.let { id ->
            try {
                AdvancedTipPackageManager.header.loadEntries().firstOrNull { it.id == id }?.let {
                    AdvancedTipPackageManager.header.apply(it)
                    ReadTipConfig.headerMode = ReadTipConfig.HEADER_MODE_ADVANCED
                }
            } catch (_: Exception) {
            }
        }
        // 高级页脚：激活包 + 切换页脚模式为"高级"
        profile.footerTipId?.let { id ->
            try {
                AdvancedTipPackageManager.footer.loadEntries().firstOrNull { it.id == id }?.let {
                    AdvancedTipPackageManager.footer.apply(it)
                    ReadTipConfig.footerMode = ReadTipConfig.FOOTER_MODE_ADVANCED
                }
            } catch (_: Exception) {
            }
        }
        // 高亮规则：非破坏性——先恢复到基线（用户原始启用状态），再只启用绑定的规则。
        // 这样切换排版包不会累积污染，切回不绑定时规则回到用户原本状态。
        profile.highlightRuleIds?.let { ids ->
            try {
                val wanted = ids.toSet()
                val store = io.legado.app.help.book.highlight.HighlightRules.store
                val baseline = loadHighlightBaseline(store)
                store.all().forEach { rule ->
                    val baseEnabled = baseline[rule.id] ?: rule.enabled
                    // 绑定的启用；未绑定的恢复基线状态
                    val target = if (rule.id in wanted) true else baseEnabled
                    if (rule.enabled != target) {
                        store.update(rule.id) { it.copy(enabled = target) }
                    }
                }
                store.invalidate()
            } catch (_: Exception) {
            }
        }
    }

    /** 高亮规则基线快照：记录用户原始 enabled 状态，首次访问时生成。 */
    private fun loadHighlightBaseline(store: io.legado.app.help.book.highlight.HighlightRuleStore): Map<String, Boolean> {
        val file = File(appCtx.filesDir, "highlightBaseline.json")
        if (file.isFile) {
            runCatching {
                @Suppress("UNCHECKED_CAST")
                val map = GSON.fromJsonObject<Map<String, Boolean>>(file.readText(Charsets.UTF_8)).getOrThrow()
                return map
            }
        }
        // 首次：用当前状态作为基线
        val baseline = store.all().associate { it.id to it.enabled }
        runCatching { file.writeText(GSON.toJson(baseline), Charsets.UTF_8) }
        return baseline
    }
}
