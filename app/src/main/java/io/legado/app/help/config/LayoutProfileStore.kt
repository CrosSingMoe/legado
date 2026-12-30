package io.legado.app.help.config

import androidx.annotation.Keep
import io.legado.app.help.AppFont
import io.legado.app.help.book.highlight.HighlightRules
import io.legado.app.help.book.highlight.HighlightPackageParser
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
import io.legado.app.utils.getPrefString
import io.legado.app.utils.removePref
import io.legado.app.utils.putPrefString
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
@Keep
private data class LayoutBindingsManifest(
    val version: Int = 1,
    val advancedTitle: LayoutTitleBinding? = null,
    val headerTip: LayoutTipBinding? = null,
    val footerTip: LayoutTipBinding? = null,
    val highlightRulesFile: String? = null
)

@Keep
private data class LayoutTitleBinding(
    val name: String,
    val template: String,
    val splitMode: Int? = null,
    val delimiter: String? = null,
    val regex: String? = null,
    val heightFactor: Int? = null
)

@Keep
private data class LayoutTipBinding(
    val name: String,
    val template: String
)

private data class ImportedLayoutBindings(
    val advancedTitleId: String? = null,
    val headerTipId: String? = null,
    val footerTipId: String? = null,
    val highlightRuleIds: List<String>? = null
)

object LayoutProfileStore {

    private const val INDEX_FILE = "index.json"
    private const val BINDINGS_FILE = "lyre_layout_bindings.json"
    private const val BINDINGS_HIGHLIGHT_FILE = "lyre_highlight_rules.red"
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
        val wasApplied = appCtx.getPrefString(io.legado.app.constant.PreferKey.currentLayoutProfileId) == id
        saveIndex(list().filterNot { it.id == id })
        runCatching { FileUtils.delete(File(rootDir, target.id), deleteRootDir = true) }
        if (wasApplied) {
            appCtx.removePref(io.legado.app.constant.PreferKey.currentLayoutProfileId)
        }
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

                val configHighlightIds = try {
                    importConfigHighlightRules(configJson, unzipDir)
                } catch (_: Exception) {
                    null
                }
                val bindings = try {
                    importBindingsManifest(unzipDir)
                } catch (_: Exception) {
                    ImportedLayoutBindings()
                }
                val highlightRuleIds = bindings.highlightRuleIds ?: configHighlightIds

                val baseName = name.ifBlank { config.name.ifBlank { file.nameWithoutExtension } }
                val existingNames = list().map { it.name }.toHashSet()
                var effectiveName = baseName
                var suffix = 2
                while (effectiveName in existingNames) {
                    effectiveName = "$baseName ($suffix)"
                    suffix++
                }
                val profile = LayoutProfile(
                    id = profileId,
                    name = effectiveName,
                    renderMode = renderMode,
                    readConfigJson = configJson,
                    fontFile = fontFile,
                    bgFile = bgFile,
                    advancedTitleId = bindings.advancedTitleId,
                    headerTipId = bindings.headerTipId,
                    footerTipId = bindings.footerTipId,
                    highlightRuleIds = highlightRuleIds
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
    /**
     * Import highlightRules embedded in readConfig.json (md3 pattern style or ARC keyword style).
     * bgImage is resolved from files inside the same package, then rules are imported into the
     * global rule store; returns the rule ids to bind to the layout profile.
     */
    private fun importConfigHighlightRules(configJson: String, resourceDir: File): List<String>? {
        val root = runCatching {
            com.google.gson.JsonParser.parseString(configJson).asJsonObject
        }.getOrNull() ?: return null
        val array = runCatching { root.getAsJsonArray("highlightRules") }.getOrNull() ?: return null
        if (array.size() == 0) return null
        val resolver: (String) -> ByteArray? = { imageName ->
            val file = File(resourceDir, imageName).takeIf { it.isFile }
                ?: resourceDir.walkTopDown().firstOrNull { it.isFile && it.name == imageName }
            file?.let { runCatching { it.readBytes() }.getOrNull() }
        }
        val pack = if (io.legado.app.help.book.highlight.HighlightMd3Rules.isMd3Array(array)) {
            io.legado.app.help.book.highlight.HighlightMd3Rules.parse(array, resolver)
        } else {
            io.legado.app.help.book.highlight.HighlightPackageParser.parse(
                GSON.toJson(array).toByteArray(Charsets.UTF_8)
            )
        }
        if (pack.rules.isEmpty()) return null
        io.legado.app.help.book.highlight.HighlightRules.store.importPackage(pack)
        val all = io.legado.app.help.book.highlight.HighlightRules.store.all()
        val ids = pack.rules.mapNotNull { imported ->
            all.firstOrNull { existing ->
                existing.keyword == imported.keyword &&
                    existing.styleCssText == imported.styleCssText &&
                    existing.asset == imported.asset &&
                    existing.textColor == imported.textColor &&
                    existing.bgColor == imported.bgColor &&
                    existing.targetScope == imported.targetScope
            }?.id
        }.distinct()
        if (ids.isNotEmpty()) {
            registerHighlightBaselineIfAbsent(ids.associateWith { false })
        }
        return ids.takeIf { it.isNotEmpty() }
    }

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
            runCatching { writeBindingsManifest(profile, workDir) }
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

    // ---------------------------------------------------------------- 绑定组件导出/导入

    private suspend fun writeBindingsManifest(profile: LayoutProfile, workDir: File) {
        var titleBinding: LayoutTitleBinding? = null
        profile.advancedTitleId?.takeIf { it.isNotBlank() }?.let { id ->
            runCatching {
                val entry = AdvancedTitlePackageManager.loadEntries()
                    .firstOrNull { !it.isBuiltin && it.id == id } ?: return@runCatching
                titleBinding = LayoutTitleBinding(
                    name = entry.config.name,
                    template = AdvancedTitlePackageManager.readTemplate(entry),
                    splitMode = entry.config.splitMode,
                    delimiter = entry.config.delimiter,
                    regex = entry.config.regex,
                    heightFactor = entry.config.heightFactor
                )
            }
        }
        suspend fun tipBinding(id: String?, manager: AdvancedTipPackageManager): LayoutTipBinding? {
            if (id.isNullOrBlank()) return null
            return runCatching {
                val entry = manager.loadEntries()
                    .firstOrNull { !it.isBuiltin && it.id == id } ?: return@runCatching null
                LayoutTipBinding(name = entry.config.name, template = manager.readTemplate(entry))
            }.getOrNull()
        }
        val headerBinding = tipBinding(profile.headerTipId, AdvancedTipPackageManager.header)
        val footerBinding = tipBinding(profile.footerTipId, AdvancedTipPackageManager.footer)
        var highlightFile: String? = null
        val ruleIds = profile.highlightRuleIds
        if (!ruleIds.isNullOrEmpty()) {
            runCatching {
                val rules = HighlightRules.store.all().filter { it.id in ruleIds }
                if (rules.isNotEmpty()) {
                    File(workDir, BINDINGS_HIGHLIGHT_FILE)
                        .writeBytes(HighlightRules.store.export(rules))
                    highlightFile = BINDINGS_HIGHLIGHT_FILE
                }
            }
        }
        if (titleBinding != null || headerBinding != null || footerBinding != null || highlightFile != null) {
            File(workDir, BINDINGS_FILE).writeText(
                GSON.toJson(
                    LayoutBindingsManifest(
                        advancedTitle = titleBinding,
                        headerTip = headerBinding,
                        footerTip = footerBinding,
                        highlightRulesFile = highlightFile
                    )
                ),
                Charsets.UTF_8
            )
        }
    }

    private suspend fun importBindingsManifest(resourceDir: File): ImportedLayoutBindings {
        val manifestFile = File(resourceDir, BINDINGS_FILE)
        if (!manifestFile.isFile) return ImportedLayoutBindings()
        val manifest = runCatching {
            GSON.fromJsonObject<LayoutBindingsManifest>(manifestFile.readText(Charsets.UTF_8)).getOrNull()
        }.getOrNull() ?: return ImportedLayoutBindings()
        var titleId: String? = null
        manifest.advancedTitle?.let { binding ->
            runCatching {
                require(binding.name.isNotBlank() && binding.template.isNotBlank())
                val existing = AdvancedTitlePackageManager.loadEntries()
                    .firstOrNull { !it.isBuiltin && it.name == binding.name }
                val splitRule = if (binding.splitMode != null || binding.delimiter != null || binding.regex != null) {
                    AdvancedTitleConfig.SplitRule(
                        mode = if (binding.splitMode == AdvancedTitleConfig.SPLIT_REGEX) {
                            AdvancedTitleConfig.SPLIT_REGEX
                        } else {
                            AdvancedTitleConfig.SPLIT_DELIMITER
                        },
                        delimiter = binding.delimiter ?: " ",
                        regex = binding.regex ?: AdvancedTitleConfig.DEFAULT_REGEX
                    )
                } else null
                titleId = AdvancedTitlePackageManager.addOrUpdate(
                    binding.name, binding.template, existing, splitRule, binding.heightFactor
                ).id
            }
        }
        suspend fun importTip(binding: LayoutTipBinding?, manager: AdvancedTipPackageManager): String? {
            if (binding == null) return null
            return runCatching {
                require(binding.name.isNotBlank() && binding.template.isNotBlank())
                val existing = manager.loadEntries().firstOrNull { !it.isBuiltin && it.name == binding.name }
                manager.addOrUpdate(binding.name, binding.template, existing).id
            }.getOrNull()
        }
        val headerId = importTip(manifest.headerTip, AdvancedTipPackageManager.header)
        val footerId = importTip(manifest.footerTip, AdvancedTipPackageManager.footer)
        var highlightIds: List<String>? = null
        manifest.highlightRulesFile?.let { name ->
            runCatching {
                val file = File(resourceDir, name)
                if (!file.isFile) return@runCatching
                val pack = HighlightPackageParser.parse(file.readBytes())
                if (pack.rules.isEmpty()) return@runCatching
                HighlightRules.store.importPackage(pack)
                val all = HighlightRules.store.all()
                val ids = pack.rules.mapNotNull { imported ->
                    all.firstOrNull { existing ->
                        existing.keyword == imported.keyword &&
                            existing.styleCssText == imported.styleCssText &&
                            existing.asset == imported.asset &&
                            existing.textColor == imported.textColor &&
                            existing.bgColor == imported.bgColor &&
                            existing.targetScope == imported.targetScope
                    }?.id
                }.distinct()
                if (ids.isNotEmpty()) {
                    registerHighlightBaselineIfAbsent(ids.associateWith { false })
                    highlightIds = ids
                }
            }
        }
        return ImportedLayoutBindings(
            advancedTitleId = titleId,
            headerTipId = headerId,
            footerTipId = footerId,
            highlightRuleIds = highlightIds
        )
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
        appCtx.putPrefString(io.legado.app.constant.PreferKey.currentLayoutProfileId, profile.id)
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
        applyHighlightBinding(profile.highlightRuleIds)
    }

    /**
     * 高亮绑定：绑定里的规则启用，其余规则恢复到用户基线状态（不受任何排版影响）。
     * 没有绑定的排版包（highlightRuleIds 为 null/空）也会把之前被绑定打开的规则关回基线。
     */
    fun applyHighlightBinding(ids: List<String>?) {
        try {
            val wanted = ids.orEmpty().toSet()
            val store = io.legado.app.help.book.highlight.HighlightRules.store
            val baseline = loadHighlightBaseline(store).toMutableMap()
            var baselineChanged = false
            store.all().forEach { rule ->
                var baseEnabled = baseline[rule.id]
                if (baseEnabled == null) {
                    // 基线里还没有的新规则：默认不全局开启，避免切走排版还留着高亮
                    baseEnabled = false
                    baseline[rule.id] = false
                    baselineChanged = true
                }
                val target = if (rule.id in wanted) true else baseEnabled
                if (rule.enabled != target) {
                    store.update(rule.id) { it.copy(enabled = target) }
                }
            }
            if (baselineChanged) saveHighlightBaseline(baseline)
            store.invalidate()
        } catch (_: Exception) {
        }
    }

    /** 阅读页切换阅读样式（预设）时，按样式名找同名排版包的高亮绑定并同步。 */
    fun applyHighlightBindingsForConfigName(configName: String) {
        val ids = runCatching {
            val profiles = list()
            val currentId = appCtx.getPrefString(
                io.legado.app.constant.PreferKey.currentLayoutProfileId
            ).orEmpty()
            val profile = profiles.firstOrNull { it.id == currentId && it.name == configName }
                ?: profiles.firstOrNull { it.name == configName }
            profile?.highlightRuleIds
        }.getOrNull()
        applyHighlightBinding(ids)
    }

    /** 用户手动开关高亮规则时更新基线（未绑定排版时的状态）。 */
    fun setHighlightBaseline(ruleId: String, enabled: Boolean) {
        val baseline = loadHighlightBaselineMap().toMutableMap()
        if (baseline[ruleId] != enabled) {
            baseline[ruleId] = enabled
            saveHighlightBaseline(baseline)
        }
    }

    /** 新导入的规则登记基线（只登记还没有基线的 id）。 */
    fun registerHighlightBaselineIfAbsent(entries: Map<String, Boolean>) {
        if (entries.isEmpty()) return
        val baseline = loadHighlightBaselineMap().toMutableMap()
        var changed = false
        entries.forEach { (id, enabled) ->
            if (!baseline.containsKey(id)) {
                baseline[id] = enabled
                changed = true
            }
        }
        if (changed) saveHighlightBaseline(baseline)
    }

    /** 高亮规则基线快照：记录用户原始 enabled 状态，首次访问时生成。 */
    private fun loadHighlightBaseline(store: io.legado.app.help.book.highlight.HighlightRuleStore): Map<String, Boolean> {
        val file = highlightBaselineFile()
        if (file.isFile) return loadHighlightBaselineMap()
        // 首次：用当前状态作为基线
        val baseline = store.all().associate { it.id to it.enabled }
        saveHighlightBaseline(baseline)
        return baseline
    }

    private fun highlightBaselineFile(): File = File(appCtx.filesDir, "highlightBaseline.json")

    private fun loadHighlightBaselineMap(): Map<String, Boolean> {
        val file = highlightBaselineFile()
        if (!file.isFile) return emptyMap()
        return runCatching {
            @Suppress("UNCHECKED_CAST")
            GSON.fromJsonObject<Map<String, Boolean>>(file.readText(Charsets.UTF_8)).getOrThrow()
        }.getOrDefault(emptyMap())
    }

    private fun saveHighlightBaseline(map: Map<String, Boolean>) {
        runCatching {
            highlightBaselineFile().writeText(GSON.toJson(map), Charsets.UTF_8)
        }
    }
}
