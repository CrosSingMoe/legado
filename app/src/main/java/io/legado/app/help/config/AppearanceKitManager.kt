package io.legado.app.help.config

import android.content.Context
import androidx.annotation.Keep
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.model.BookCover
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.compress.ZipUtils
import io.legado.app.utils.compress.SafeZipExtractor
import io.legado.app.utils.compress.SafeZipLimits
import io.legado.app.utils.compress.readTextLimited
import io.legado.app.utils.externalFiles
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getFile
import io.legado.app.utils.getPrefString
import io.legado.app.utils.isSameOrSubFileOf
import io.legado.app.utils.postEvent
import io.legado.app.utils.putPrefString
import io.legado.app.utils.normalizeFileName
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

object AppearanceKitManager {

    const val KIT_FLOATING = "builtin_floating"
    const val KIT_FLOATING_NO_SEARCH = "builtin_floating_no_search"
    const val KIT_REGULAR = "builtin_regular"
    const val KIT_SIDEBAR = "builtin_sidebar"
    /** 当前生效外观是用户单独改过的「自定义」状态，不对应任何套件 */
    const val KIT_CUSTOM = "__custom__"
    private const val kitManifestName = "appearance_kit.json"
    private const val kitVersion = 1
    private const val maxKitManifestBytes = 1024L * 1024L
    private val kitZipLimits = SafeZipLimits(
        maxEntries = 2_048,
        maxEntryBytes = 128L * 1024L * 1024L,
        maxTotalBytes = 512L * 1024L * 1024L,
        maxCompressionRatio = 500L
    )
    private val currentModeThemeMutex = Mutex()
    private val currentModeThemeGeneration = AtomicLong()

    private val rootDir: File
        get() = appCtx.externalFiles.getFile("appThemeKits").apply { mkdirs() }

    private val indexFile: File
        get() = rootDir.getFile("kits.json")

    private val tempDir: File
        get() = appCtx.externalFiles.getFile("appearanceKitTemp").apply { mkdirs() }

    fun builtinKits(): List<AppearanceKit> {
        return listOf(
            AppearanceKit(
                id = KIT_FLOATING,
                name = "悬浮底栏",
                summary = "悬浮底栏 + 默认顶栏",
                type = AppearanceKitType.BUILTIN,
                binding = KitBinding(
                    preset = MainLayoutPresetConfig.PRESET_DEFAULT,
                    floatingBottomBarHideSearch = false
                )
            ),
            AppearanceKit(
                id = KIT_FLOATING_NO_SEARCH,
                name = "无搜索悬浮底栏",
                summary = "悬浮底栏(隐藏搜索) + 顶栏显示搜索",
                type = AppearanceKitType.BUILTIN,
                binding = KitBinding(
                    preset = MainLayoutPresetConfig.PRESET_DEFAULT,
                    floatingBottomBarHideSearch = true
                )
            ),
            AppearanceKit(
                id = KIT_REGULAR,
                name = "常规底栏",
                summary = "常规底栏 + 常规顶栏",
                type = AppearanceKitType.BUILTIN,
                binding = KitBinding(preset = MainLayoutPresetConfig.PRESET_REGULAR)
            ),
            AppearanceKit(
                id = KIT_SIDEBAR,
                name = "侧边栏",
                summary = "侧边栏 + 默认顶栏",
                type = AppearanceKitType.BUILTIN,
                binding = KitBinding(preset = MainLayoutPresetConfig.PRESET_SIDEBAR)
            )
        )
    }

    suspend fun importedThemeKits(): List<AppearanceKit> {
        migrateLegacyThemeKits()
        val indexed = loadIndex().map { it.toAppearanceKit() }
        if (indexed.isNotEmpty()) return indexed.sortedBy { it.name }
        val day = ThemePackageManager.loadLocalOnly(false)
            .filter { it.source != ThemePackageManager.Source.BUILTIN }
        val night = ThemePackageManager.loadLocalOnly(true)
            .filter { it.source != ThemePackageManager.Source.BUILTIN }
        return (day + night)
            .groupBy { it.packageInfo.name }
            .map { (name, entries) ->
                val hasDay = entries.any { !it.packageInfo.isNightTheme }
                val hasNight = entries.any { it.packageInfo.isNightTheme }
                AppearanceKit(
                    id = "theme:${name}",
                    name = name,
                    summary = when {
                        hasDay && hasNight -> "已导入日间 / 夜间界面主题"
                        hasNight -> "已导入夜间界面主题"
                        else -> "已导入日间界面主题"
                    },
                    type = AppearanceKitType.IMPORTED_THEME,
                    binding = KitBinding().apply {
                        entries.forEach {
                            setTheme(it.packageInfo.isNightTheme, ComponentRef(it.dirName, it.packageInfo.name))
                        }
                    }
                )
            }
            .sortedBy { it.name }
    }

    fun currentKitId(): String {
        return appCtx.getPrefString(PreferKey.currentAppearanceKitId, "")
            ?.takeIf { it.isNotBlank() }
            ?: when (MainLayoutPresetConfig.currentPreset()) {
                MainLayoutPresetConfig.PRESET_REGULAR -> KIT_REGULAR
                MainLayoutPresetConfig.PRESET_SIDEBAR -> KIT_SIDEBAR
                else -> if (AppConfig.floatingBottomBarHideSearch) KIT_FLOATING_NO_SEARCH else KIT_FLOATING
            }
    }

    suspend fun apply(context: Context, kit: AppearanceKit) {
        currentModeThemeMutex.lock()
        try {
            currentModeThemeGeneration.incrementAndGet()
            val binding = kit.binding ?: loadIndex().firstOrNull { it.id == kit.id }?.binding
            applyBinding(context, binding ?: KitBinding(preset = MainLayoutPresetConfig.PRESET_DEFAULT))
            context.putPrefString(PreferKey.currentAppearanceKitId, kit.id)
            postEvent(EventBus.MAIN_APPEARANCE_KIT_CHANGED, true)
            postEvent(EventBus.RECREATE, "")
        } finally {
            currentModeThemeMutex.unlock()
        }
    }

    suspend fun applyCurrentModeTheme(
        context: Context,
        isNightTheme: Boolean = AppConfig.isNightTheme
    ): Boolean {
        val generation = currentModeThemeGeneration.incrementAndGet()
        currentModeThemeMutex.lock()
        try {
            currentCoroutineContext().ensureActive()
            if (generation != currentModeThemeGeneration.get()) return false
            val binding = loadIndex().firstOrNull { it.id == currentKitId() }?.binding
            currentCoroutineContext().ensureActive()
            if (generation != currentModeThemeGeneration.get()) return false
            if (binding != null) {
                applyCurrentThemeRef(context, binding, isNightTheme)
                applyCoverCollectionRef(binding, isNightTheme)
                applyShelfHeaderRef(binding, isNightTheme)
            }
            currentCoroutineContext().ensureActive()
            if (generation != currentModeThemeGeneration.get()) return false
            ThemeConfig.applyTheme(context, isNightTheme)
            BookCover.upDefaultCover()
            return true
        } finally {
            currentModeThemeMutex.unlock()
        }
    }

    suspend fun deleteImportedTheme(context: Context, kit: AppearanceKit): Boolean = withContext(IO) {
        if (kit.type != AppearanceKitType.IMPORTED_THEME) return@withContext false
        if (appCtx.getPrefString(PreferKey.currentAppearanceKitId, "") == kit.id) {
            throw IllegalArgumentException(context.getString(io.legado.app.R.string.theme_delete_applied_forbidden))
        }
        val kits = loadIndex()
        val target = kits.firstOrNull { it.id == kit.id } ?: return@withContext false
        deleteExclusiveComponents(target, kits.filterNot { it.id == target.id })
        saveIndex(kits.filterNot { it.id == target.id })
        true
    }

    suspend fun renameKit(kit: AppearanceKit, name: String): Boolean = withContext(IO) {
        if (kit.type != AppearanceKitType.IMPORTED_THEME) return@withContext false
        val nextName = name.trim().ifBlank { return@withContext false }
        val kits = loadIndex()
        val index = kits.indexOfFirst { it.id == kit.id }
        if (index < 0) return@withContext false
        if (kits.any { it.id != kit.id && it.name == nextName }) {
            throw IllegalArgumentException("应用主题名称已存在")
        }
        val next = kits.toMutableList()
        next[index] = next[index].copy(name = nextName, updatedAt = System.currentTimeMillis())
        saveIndex(next)
        if (appCtx.getPrefString(PreferKey.currentAppearanceKitId, "") == kit.id) {
            postEvent(EventBus.MAIN_APPEARANCE_KIT_CHANGED, true)
            postEvent(EventBus.RECREATE, "")
        }
        true
    }

    suspend fun importedKit(id: String): StoredAppearanceKit? = withContext(IO) {
        loadIndex().firstOrNull { it.id == id }
    }

    suspend fun createFromCurrent(context: Context, name: String): StoredAppearanceKit = withContext(IO) {
        val nextName = name.trim().ifBlank { appCtx.getString(io.legado.app.R.string.appearance_kit_manage) }
        val kits = loadIndex()
        if (kits.any { it.name == nextName }) {
            throw IllegalArgumentException(appCtx.getString(io.legado.app.R.string.theme_name_exists))
        }
        ThemePackageManager.ensureLocalAppliedTheme(context, false)
        ThemePackageManager.ensureLocalAppliedTheme(context, true)
        val now = System.currentTimeMillis()
        val kit = StoredAppearanceKit(
            id = "kit_${UUID.randomUUID()}",
            name = nextName,
            binding = currentBinding(context),
            importedAt = now,
            updatedAt = now
        )
        saveIndex(kits + kit)
        context.putPrefString(PreferKey.currentAppearanceKitId, kit.id)
        kit
    }

    suspend fun saveImportedKit(kit: StoredAppearanceKit, context: Context = appCtx): Boolean = withContext(IO) {
        val nextName = kit.name.trim().ifBlank { return@withContext false }
        val kits = loadIndex()
        if (kits.any { it.id != kit.id && it.name == nextName }) {
            throw IllegalArgumentException("应用主题名称已存在")
        }
        val target = kits.firstOrNull { it.id == kit.id } ?: return@withContext false
        val next = kit.copy(
            id = target.id,
            name = nextName,
            importedAt = target.importedAt,
            updatedAt = System.currentTimeMillis()
        )
        saveIndex(kits.map { if (it.id == target.id) next else it })
        if (appCtx.getPrefString(PreferKey.currentAppearanceKitId, "") == target.id) {
            applyBinding(context, next.binding)
            postEvent(EventBus.MAIN_APPEARANCE_KIT_CHANGED, true)
            postEvent(EventBus.RECREATE, "")
        }
        true
    }

    /** 单独改了界面主题/顶栏/底栏/封面图集后：当前生效状态变成「自定义」，但不动任何套件的绑定。 */
    fun markCustomAppearance() {
        appCtx.putPrefString(PreferKey.currentAppearanceKitId, KIT_CUSTOM)
    }

    suspend fun editableOptions(isNight: Boolean): AppearanceKitEditOptions = withContext(IO) {
        AppearanceKitEditOptions(
            themes = ThemePackageManager.loadLocalOnly(isNight)
                .filter { it.source != ThemePackageManager.Source.BUILTIN }
                .map { ComponentRef(it.dirName, it.packageInfo.name) },
            topBars = listOf(ComponentRef(TopBarConfig.DEFAULT_DIR_NAME, "默认顶栏")) +
                TopBarConfig.loadLocalOnlyForKit(isNight)
                    .filter { it.dirName != TopBarConfig.DEFAULT_DIR_NAME }
                    .map { ComponentRef(it.dirName, it.config.name) },
            navigationBars = NavigationBarIconConfig.loadLocalOnlyForKit(isNight)
                .filter { it.dirName != NavigationBarIconConfig.DEFAULT_DIR_NAME }
                .map { ComponentRef(it.dirName, it.config.name) },
            coverCollections = CoverCollectionManager.loadEntries(isNight)
                .filter { it.source != CoverCollectionManager.Source.REMOTE }
                .map { ComponentRef(it.collection.id, it.collection.name) },
            shelfHeaderCollections = listOf(
                ComponentRef(ShelfHeaderCollectionManager.NONE_ID, "无书架轮播图")
            ) + ShelfHeaderCollectionManager.load(isNight).map {
                ComponentRef(it.id, it.name)
            }
        )
    }

    suspend fun importPackage(file: File): ImportResult = withContext(IO) {
        // MD3 主题包优先识别
        if (Md3ThemeImporter.isMd3Package(file)) {
            return@withContext importMd3Package(file)
        }
        val kitZip = appearanceKitZipPayload(file)
        if (kitZip != null) {
            try {
                importAppearanceKit(kitZip)
            } finally {
                if (kitZip != file) kitZip.delete()
            }
        } else {
            val result = ThemePackageManager.importPackageDetailed(file)
            val kit = createKitFromImportResult(result)
            // 若为 Reeden(.red) 主题包，把其中的阅读排版数据也转成排版包，并默认绑定到该主题
            val layoutProfileId = try { importRedLayoutIfPresent(file, result.sourceName) } catch (_: Exception) { null }
            // 启动页：若 red 带 custom_splash，生成同名启动页包并绑定
            val splashProfileId = try { importRedSplashIfPresent(file, result.sourceName) } catch (_: Exception) { null }
            // 顶栏：为 red 生成同名顶栏包并绑定
            val redTopBar = try { createRedTopBarIfAbsent(result.sourceName) } catch (_: Exception) { null }
            if (kit != null && (!layoutProfileId.isNullOrBlank() || !splashProfileId.isNullOrBlank() || redTopBar != null)) {
                runCatching {
                    val newBinding = kit.binding.copy(
                        layoutProfileId = layoutProfileId ?: kit.binding.layoutProfileId,
                        splashProfileId = splashProfileId ?: kit.binding.splashProfileId,
                        dayTopBar = redTopBar?.let { ComponentRef(it.dirName, it.config.name) } ?: kit.binding.dayTopBar,
                        nightTopBar = redTopBarNightEntry?.let { ComponentRef(it.dirName, it.config.name) }
                            ?: kit.binding.nightTopBar
                    )
                    redTopBarNightEntry = null
                    saveOrReplaceKit(kit.copy(binding = newBinding))
                }
            }
            ImportResult(
                themeCount = result.themes.size,
                navigationBarCount = result.navigationBars.size,
                coverCollectionCount = result.coverCollections.size,
                kitCount = if (kit != null) 1 else 0
            )
        }
    }

    /** 导入 MD3 主题包，生成应用主题 kit（主题+底栏+封面图集）。 */
    private suspend fun importMd3Package(file: File): ImportResult {
        val md3 = Md3ThemeImporter.import(file)
        val binding = KitBinding()
        md3.theme?.let { binding.setTheme(false, ComponentRef(it.dirName, it.packageInfo.name)) }
        md3.nightTheme?.let { binding.setTheme(true, ComponentRef(it.dirName, it.packageInfo.name)) }
        md3.navigationBar?.let { binding.setNavigationBar(false, ComponentRef(it.dirName, it.config.name)) }
        md3.coverCollections.firstOrNull { !it.isNight }?.let {
            binding.setCoverCollection(false, ComponentRef(it.id, it.name))
        }
        val name = md3.name.ifBlank { "MD3 主题" }
        val kit = saveOrReplaceKit(
            StoredAppearanceKit(
                id = "md3_${name.normalizeFileName()}",
                name = name,
                binding = binding,
                importedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        // 顺带生成同名顶栏（壁纸/标签栏都 0% 透明）
        val topBar = try { createRedTopBarIfAbsent(name) } catch (_: Exception) { null }
        if (topBar != null) {
            runCatching {
                saveOrReplaceKit(
                    kit.copy(
                        binding = kit.binding.copy(
                            dayTopBar = ComponentRef(topBar.dirName, topBar.config.name),
                            nightTopBar = redTopBarNightEntry?.let { ComponentRef(it.dirName, it.config.name) }
                                ?: kit.binding.nightTopBar
                        )
                    )
                )
                redTopBarNightEntry = null
            }
        }
        return ImportResult(
            themeCount = listOfNotNull(md3.theme, md3.nightTheme).size,
            navigationBarCount = if (md3.navigationBar != null) 1 else 0,
            coverCollectionCount = md3.coverCollections.size,
            kitCount = 1
        )
    }

    /**
     * 从 .red 包里提取 reader_schema 的排版数据，生成一个同名 LayoutProfile。
     * 失败静默忽略，不影响主界面主题导入。
     * @return 生成的排版包 id，失败返回 null
     */
    private suspend fun importRedLayoutIfPresent(file: File, fallbackName: String): String? {
        val zipFile = RedAssetPackage.zipPayload(file, tempDir) ?: return null
        val unzipDir = tempDir.getFile("red_layout_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        try {
            RedAssetPackage.unzipSecure(zipFile, unzipDir)
            val schemaFile = unzipDir.walkTopDown().firstOrNull {
                it.isFile && it.name == "schema.json"
            } ?: return null
            val schemaBg = File(schemaFile.parentFile, "bg.img").takeIf { it.isFile }
            val baseName = fallbackName.ifBlank { "RED 排版" }
            // 名字与已有排版包冲突时加序号，保证每个 red 生成独立排版包
            val existingNames = LayoutProfileStore.list().map { it.name }.toHashSet()
            var effectiveName = baseName
            var suffix = 2
            while (effectiveName in existingNames) {
                effectiveName = "$baseName ($suffix)"
                suffix++
            }
            val profile = RedLayoutImporter.buildProfile(
                schemaFile = schemaFile,
                profileName = effectiveName,
                resourceDir = unzipDir,
                schemaBgImage = schemaBg
            ) ?: return null
            val saved = LayoutProfileStore.save(profile)
            if (schemaBg != null) {
                runCatching {
                    val dir = LayoutProfileStore.profileDir(saved.id).apply { mkdirs() }
                    schemaBg.copyTo(File(dir, schemaBg.name), overwrite = true)
                }
            }
            // 立即同步进阅读页的"阅读排版"列表并应用高级绑定，导入后即可看到
            try { LayoutProfileStore.syncToConfigList(saved) } catch (_: Exception) {}
            return saved.id
        } finally {
            if (zipFile != file) zipFile.delete()
            FileUtils.delete(unzipDir, deleteRootDir = true)
        }
    }

    /** 为导入的 red 主题新建一个同名顶栏包：不设壁纸，标签栏不透明度 0%。 */
    private var redTopBarNightEntry: TopBarConfig.Entry? = null

    private suspend fun createRedTopBarIfAbsent(name: String): TopBarConfig.Entry? {
        val effectiveName = name.ifBlank { return null }
        // 已存在同名顶栏包则复用（日/夜各取一个）；但导入的 red/MD3 主题本身没有顶栏壁纸，
        // 若旧同名顶栏包里还带着壁纸，必须先清掉，否则换套件后会沿用上一个主题的顶栏壁纸。
        var dayEntry: TopBarConfig.Entry? = null
        var nightEntry: TopBarConfig.Entry? = null
        listOf(false, true).forEach { isNight ->
            TopBarConfig.loadLocalOnlyForKit(isNight).firstOrNull { it.config.name == effectiveName }
                ?.let { old ->
                    val entry = if (!old.config.wallpaperPath.isNullOrBlank()) {
                        runCatching {
                            TopBarConfig.addOrUpdate(
                                old.config.copy(
                                    name = effectiveName,
                                    wallpaperPath = null,
                                    wallpaperAlpha = 0,
                                    tagBarAlpha = 0
                                ),
                                oldEntry = old
                            )
                        }.getOrNull() ?: old
                    } else old
                    if (isNight) nightEntry = entry else dayEntry = entry
                }
        }
        if (dayEntry == null) {
            val base = TopBarConfig.defaultConfig(appCtx, false)
            dayEntry = TopBarConfig.addOrUpdate(
                base.copy(
                    name = effectiveName,
                    isNightMode = false,
                    wallpaperPath = null,
                    wallpaperAlpha = 0,
                    tagBarAlpha = 0
                )
            )
        }
        if (nightEntry == null) {
            val base = TopBarConfig.defaultConfig(appCtx, true)
            nightEntry = TopBarConfig.addOrUpdate(
                base.copy(
                    name = effectiveName,
                    isNightMode = true,
                    wallpaperPath = null,
                    wallpaperAlpha = 0,
                    tagBarAlpha = 0
                )
            )
        }
        redTopBarNightEntry = nightEntry
        return dayEntry
    }

    /**
     * 从 .red 包里提取 custom_splash 启动页，生成一个同名 SplashProfile。
     * @return 生成的启动页包 id，失败返回 null
     */
    private suspend fun importRedSplashIfPresent(file: File, fallbackName: String): String? {
        val zipFile = RedAssetPackage.zipPayload(file, tempDir) ?: return null
        val unzipDir = tempDir.getFile("red_splash_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        try {
            RedAssetPackage.unzipSecure(zipFile, unzipDir)
            // 找 custom_splash/<id>/ 目录
            val splashDir = unzipDir.walkTopDown().firstOrNull {
                it.isDirectory && it.parentFile?.name == "custom_splash"
            } ?: return null
            val asset = splashDir.listFiles()?.firstOrNull {
                it.isFile && it.name != "meta.json" && (it.name.endsWith(".png") || it.name.endsWith(".jpg") || it.name.endsWith(".webp"))
            } ?: return null
            // 读 meta.json 拿名称和时长
            var splashName = fallbackName.ifBlank { "启动页" }
            var showTime = 0
            val metaFile = File(splashDir, "meta.json")
            if (metaFile.isFile) {
                runCatching {
                    val meta = org.json.JSONObject(metaFile.readText(Charsets.UTF_8))
                    meta.optString("name").takeIf { it.isNotBlank() }?.let { splashName = it }
                    // red 的 fixedDurationMs 是毫秒，Arc welcomeShowTime 上限 800
                    val fixed = meta.optInt("fixedDurationMs", 0)
                    if (fixed > 0) showTime = fixed.coerceIn(0, 800)
                }
            }
            // 名称去重
            val existingNames = SplashProfileStore.list().map { it.name }.toHashSet()
            var effectiveName = splashName
            var suffix = 2
            while (effectiveName in existingNames) {
                effectiveName = "$splashName ($suffix)"
                suffix++
            }
            val id = SplashProfileStore.newId()
            val destDir = SplashProfileStore.profileDir(id).apply { mkdirs() }
            val destName = "splash.${asset.extension.ifBlank { "png" }}"
            asset.copyTo(File(destDir, destName), overwrite = true)
            val profile = SplashProfile(
                id = id,
                name = effectiveName,
                dayImage = destName,
                nightImage = destName,
                showTime = showTime,
                showText = false,
                showIcon = false
            )
            val saved = SplashProfileStore.save(profile)
            return saved.id
        } finally {
            if (zipFile != file) zipFile.delete()
            FileUtils.delete(unzipDir, deleteRootDir = true)
        }
    }

    suspend fun exportCurrent(context: Context): File = withContext(IO) {
        val packageDir = tempDir.getFile("export_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        val components = mutableListOf<KitComponent>()
        try {
            exportThemes(context, packageDir, components)
            exportTopBars(context, packageDir, components)
            exportNavigationBars(packageDir, components)
            exportCoverCollections(packageDir, components)
            exportSplashProfile(context, packageDir, components)
            exportLayoutProfile(context, packageDir, components)
            val manifest = AppearanceKitPackage(
                id = UUID.randomUUID().toString(),
                name = currentKitName(),
                version = kitVersion,
                exportedAt = System.currentTimeMillis(),
                binding = currentBinding(context),
                components = components
            )
            File(packageDir, kitManifestName).writeText(GSON.toJson(manifest))
            val zipFile = tempDir.getFile("appearance_kit_${System.currentTimeMillis()}.zip")
            if (zipFile.exists()) zipFile.delete()
            val packageFiles = packageDir.listFiles()?.toList().orEmpty()
            if (!ZipUtils.zipFiles(packageFiles, zipFile) || !zipFile.isFile || zipFile.length() <= 0L) {
                throw IllegalStateException("Export failed")
            }
            zipFile
        } finally {
            FileUtils.delete(packageDir, deleteRootDir = true)
        }
    }

    fun isAppearanceKitPackage(file: File): Boolean {
        val kitZip = appearanceKitZipPayload(file) ?: return false
        if (kitZip != file) kitZip.delete()
        return true
    }

    private suspend fun importAppearanceKit(file: File): ImportResult {
        val unzipDir = tempDir.getFile("import_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        var result = ImportResult()
        try {
            unzipSecure(file, unzipDir)
            val manifestFile = findKitManifestFile(unzipDir)
                ?: throw IllegalArgumentException(appCtx.getString(io.legado.app.R.string.appearance_kit_manifest_missing))
            val packageRoot = manifestFile.parentFile ?: unzipDir
            val manifest = GSON.fromJsonObject<AppearanceKitPackage>(
                manifestFile.readTextLimited(maxKitManifestBytes)
            ).getOrThrow()
            val importedBinding = KitBinding()
            manifest.components.forEach { component ->
                val componentFile = resolveKitComponentFile(packageRoot, unzipDir, component.path) ?: return@forEach
                when (component.type) {
                    KitComponentType.THEME.name -> {
                        val entry = ThemePackageManager.importZip(componentFile)
                        importedBinding.setTheme(component.isNight, ComponentRef(entry.dirName, entry.packageInfo.name))
                        result = result.copy(themeCount = result.themeCount + 1)
                    }
                    KitComponentType.TOP_BAR.name -> {
                        val entry = TopBarConfig.importZip(componentFile)
                        importedBinding.setTopBar(component.isNight, ComponentRef(entry.dirName, entry.config.name))
                        result = result.copy(topBarCount = result.topBarCount + 1)
                    }
                    KitComponentType.NAVIGATION_BAR.name -> {
                        val entry = NavigationBarIconConfig.importZip(componentFile)
                        importedBinding.setNavigationBar(component.isNight, ComponentRef(entry.dirName, entry.config.name))
                        result = result.copy(navigationBarCount = result.navigationBarCount + 1)
                    }
                    KitComponentType.COVER_COLLECTION.name -> {
                        val collection = CoverCollectionManager.importZip(appCtx, componentFile, component.isNight)
                        importedBinding.setCoverCollection(component.isNight, ComponentRef(collection.id, collection.name))
                        result = result.copy(coverCollectionCount = result.coverCollectionCount + 1)
                    }
                    KitComponentType.SPLASH_PROFILE.name -> {
                        if (importSplashProfile(componentFile, importedBinding)) {
                            result = result.copy(splashProfileCount = result.splashProfileCount + 1)
                        }
                    }
                    KitComponentType.LAYOUT_PROFILE.name -> {
                        if (importLayoutProfile(componentFile, importedBinding)) {
                            result = result.copy(layoutProfileCount = result.layoutProfileCount + 1)
                        }
                    }
                }
            }
            val finalBinding = manifest.binding.mergeImported(importedBinding)
            // 名字：manifest 名有效则用，否则用文件名；"应用主题"这类默认名也改用文件名
            val manifestName = manifest.name.trim()
            val preferred = manifestName.takeIf {
                it.isNotBlank() && it != "应用主题" && it != "App Theme"
            } ?: file.nameWithoutExtension.trim().ifBlank { "应用主题" }
            val finalName = uniqueKitName(preferred)
            saveOrReplaceKit(
                StoredAppearanceKit(
                    id = manifest.id.ifBlank { "kit_${finalName.normalizeFileName()}_${System.currentTimeMillis()}" },
                    name = finalName,
                    previewPath = manifest.previewPath,
                    binding = finalBinding,
                    importedAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis()
                )
            )
            result = result.copy(kitCount = result.kitCount + 1)
            return result
        } finally {
            FileUtils.delete(unzipDir, deleteRootDir = true)
        }
    }

    private fun appearanceKitZipPayload(file: File): File? {
        if (hasKitManifest(file)) return file
        val payload = RedAssetPackage.zipPayload(file, tempDir) ?: return null
        if (hasKitManifest(payload)) return payload
        payload.delete()
        return null
    }

    private fun hasKitManifest(file: File): Boolean {
        return runCatching {
            ZipFile(file).use { zip -> zip.findKitManifestEntry() != null }
        }.getOrDefault(false)
    }

    private fun ZipFile.findKitManifestEntry(): ZipEntry? {
        return entries().asSequence().firstOrNull { entry ->
            !entry.isDirectory && entry.name.isKitManifestPath()
        }
    }

    private fun String.isKitManifestPath(): Boolean {
        val normalized = replace('\\', '/').trim('/')
        return normalized == kitManifestName || normalized.endsWith("/$kitManifestName")
    }

    private fun findKitManifestFile(root: File): File? {
        return root.walkTopDown().firstOrNull { it.isFile && it.name == kitManifestName }
    }

    private fun resolveKitComponentFile(packageRoot: File, unzipRoot: File, path: String): File? {
        val normalized = path.replace('\\', '/').trim('/').takeIf { it.isNotBlank() } ?: return null
        if (File(normalized).isAbsolute) return null
        return listOf(
            File(packageRoot, normalized),
            File(unzipRoot, normalized)
        ).firstOrNull { it.isFile && it.isSameOrSubFileOf(unzipRoot) }
    }

    private suspend fun applyBinding(context: Context, binding: KitBinding) {
        val currentNight = AppConfig.isNightTheme
        val resolvedPreset = binding.preset?.takeIf { it.isNotBlank() } ?: MainLayoutPresetConfig.PRESET_REGULAR
        MainLayoutPresetConfig.apply(context, resolvedPreset, notify = false)
        // Apply only the active mode. The other mode remains an independent
        // theme reference and is projected when day/night mode switches.
        applyCurrentThemeRef(context, binding, currentNight)
        applyTopBarRef(false, binding.dayTopBar)
        applyTopBarRef(true, binding.nightTopBar)
        applyNavigationRef(false, binding.dayNavigationBar)
        applyNavigationRef(true, binding.nightNavigationBar)
        applyCoverCollectionRef(binding, false)
        applyCoverCollectionRef(binding, true)
        applyShelfHeaderRef(binding, false)
        applyShelfHeaderRef(binding, true)
        if (AppConfig.isNightTheme != currentNight) {
            AppConfig.isNightTheme = currentNight
        }
        NavigationBarIconConfig.applyCurrentBottomConfig(currentNight)
        // 主题包显式携带的"底栏隐藏悬浮搜索"覆盖在底栏配置之后生效(隐藏时顶栏会自动显示搜索)。
        binding.floatingBottomBarHideSearch?.let { AppConfig.floatingBottomBarHideSearch = it }
        // 绑定的排版包：一并应用（渲染方式 + 排版 + 高级绑定）。
        binding.layoutProfileId?.takeIf { it.isNotBlank() }?.let { id ->
            LayoutProfileStore.find(id)?.let { profile ->
                runCatching { LayoutProfileStore.apply(profile) }
            }
        }
        // 绑定的启动页包：一并应用；套件没绑启动页就清回默认，避免沿用上一个套件的启动页。
        val splashProfile = binding.splashProfileId?.takeIf { it.isNotBlank() }
            ?.let { id -> SplashProfileStore.find(id) }
        if (splashProfile != null) {
            runCatching { SplashProfileStore.apply(splashProfile) }
        } else {
            SplashProfileStore.clearApplied()
        }
        ThemeConfig.applyTheme(context)
        BookCover.upDefaultCover()
    }

    private suspend fun applyThemeRef(context: Context, isNight: Boolean, ref: ComponentRef?) {
        val entry = ref?.let { findThemeEntry(isNight, it) } ?: ThemePackageManager.builtinEntryForKit(isNight)
        ThemePackageManager.apply(context, entry, switchNightMode = false, notify = false)
    }

    private suspend fun applyCurrentThemeRef(context: Context, binding: KitBinding, isNight: Boolean) {
        applyThemeRef(context, isNight, if (isNight) binding.nightTheme else binding.dayTheme)
    }

    private fun applyShelfHeaderRef(binding: KitBinding, isNight: Boolean) {
        val ref = (if (isNight) binding.nightShelfHeaderCollection else binding.dayShelfHeaderCollection)
            ?: (if (isNight) binding.dayShelfHeaderCollection else binding.nightShelfHeaderCollection)
            ?: return
        when (ref.dirName) {
            ShelfHeaderCollectionManager.NONE_ID ->
                ShelfHeaderCollectionManager.setSelected(isNight, ShelfHeaderCollectionManager.NONE_ID)
            else -> ShelfHeaderCollectionManager.setSelected(isNight, ref.dirName)
        }
    }

    private fun applyCoverCollectionRef(binding: KitBinding, isNight: Boolean) {
        val ref = (if (isNight) binding.nightCoverCollection else binding.dayCoverCollection)
            ?: (if (isNight) binding.dayCoverCollection else binding.nightCoverCollection)
            ?: return
        CoverCollectionManager.setSelected(isNight, ref.dirName)
    }

    private suspend fun applyTopBarRef(isNight: Boolean, ref: ComponentRef?) {
        val entry = when (ref?.dirName) {
            TopBarConfig.DEFAULT_DIR_NAME -> TopBarConfig.defaultEntryForKit(appCtx, isNight)
            else -> ref?.let { findTopBarEntry(isNight, it) }
        }
        // 缺省顶栏样式由 MainLayoutPresetConfig.apply 写入的 defaultTopBarStyle 决定，
        // apply() 仅持久化 dirName(=DEFAULT)，故无需按 preset 区分 fallback entry。
        TopBarConfig.apply(entry ?: TopBarConfig.defaultEntryForKit(appCtx, isNight))
    }

    private suspend fun applyNavigationRef(isNight: Boolean, ref: ComponentRef?) {
        val entry = ref?.let { findNavigationEntry(isNight, it) }
        if (entry != null) {
            NavigationBarIconConfig.select(entry)
        } else {
            NavigationBarIconConfig.select(NavigationBarIconConfig.standardEntryForKit(isNight))
        }
    }

    private suspend fun findThemeEntry(isNight: Boolean, ref: ComponentRef): ThemePackageManager.Entry? {
        val entries = ThemePackageManager.loadLocalOnly(isNight)
        if (ref.dirName.isNotBlank()) {
            entries.firstOrNull { it.dirName == ref.dirName }?.let { return it }
        }
        return entries.firstOrNull { it.packageInfo.name == ref.name }
    }

    private suspend fun findTopBarEntry(isNight: Boolean, ref: ComponentRef): TopBarConfig.Entry? {
        return TopBarConfig.loadLocalOnlyForKit(isNight).firstOrNull {
            it.dirName == ref.dirName || it.config.name == ref.name
        }
    }

    private suspend fun findNavigationEntry(isNight: Boolean, ref: ComponentRef): NavigationBarIconConfig.Entry? {
        return NavigationBarIconConfig.loadLocalOnlyForKit(isNight).firstOrNull {
            it.dirName == ref.dirName || it.config.name == ref.name
        }
    }

    private fun createKitFromImportResult(result: ThemePackageManager.ThemeImportResult): StoredAppearanceKit? {
        if (result.themes.isEmpty()) return null
        val name = result.sourceName.ifBlank {
            result.themes.first().packageInfo.name.ifBlank { "应用主题" }
        }
        val binding = KitBinding()
        result.themes.forEach {
            binding.setTheme(it.packageInfo.isNightTheme, ComponentRef(it.dirName, it.packageInfo.name))
        }
        result.navigationBars.forEach {
            binding.setNavigationBar(it.config.isNightMode, ComponentRef(it.dirName, it.config.name))
        }
        if (binding.dayNavigationBar == null) {
            result.navigationBars.firstOrNull { it.config.isNightMode }?.let { source ->
                NavigationBarIconConfig.copyEntryForMode(source, false)?.let {
                    binding.setNavigationBar(false, ComponentRef(it.dirName, it.config.name))
                }
            }
        }
        if (binding.nightNavigationBar == null) {
            result.navigationBars.firstOrNull { !it.config.isNightMode }?.let { source ->
                NavigationBarIconConfig.copyEntryForMode(source, true)?.let {
                    binding.setNavigationBar(true, ComponentRef(it.dirName, it.config.name))
                }
            }
        }
        result.coverCollections.forEach {
            binding.setCoverCollection(it.isNight, ComponentRef(it.id, it.name))
        }
        result.shelfHeaderCollections.forEach {
            binding.setShelfHeaderCollection(it.isNight, ComponentRef(it.id, it.name))
        }
        return saveOrReplaceKit(
            StoredAppearanceKit(
                id = "theme_${name.normalizeFileName()}",
                name = name,
                binding = binding,
                importedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun migrateLegacyThemeKits() {
        if (loadIndex().isNotEmpty()) return
        val day = ThemePackageManager.loadLocalOnly(false)
            .filter { it.source != ThemePackageManager.Source.BUILTIN }
        val night = ThemePackageManager.loadLocalOnly(true)
            .filter { it.source != ThemePackageManager.Source.BUILTIN }
        val kits = (day + night).groupBy { it.packageInfo.name }.map { (name, entries) ->
            val binding = KitBinding()
            entries.forEach {
                binding.setTheme(it.packageInfo.isNightTheme, ComponentRef(it.dirName, it.packageInfo.name))
            }
            StoredAppearanceKit(
                id = "theme_${name.normalizeFileName()}",
                name = name,
                binding = binding,
                importedAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        }
        if (kits.isNotEmpty()) saveIndex(kits)
    }

    private suspend fun currentBinding(context: Context): KitBinding {
        return KitBinding(
            preset = MainLayoutPresetConfig.currentPreset(),
            dayTheme = currentThemeRef(context, false),
            nightTheme = currentThemeRef(context, true),
            dayTopBar = currentTopBarRef(context, false),
            nightTopBar = currentTopBarRef(context, true),
            dayNavigationBar = currentNavigationRef(false),
            nightNavigationBar = currentNavigationRef(true),
            dayCoverCollection = currentCoverRef(false),
            nightCoverCollection = currentCoverRef(true),
            dayShelfHeaderCollection = currentShelfHeaderRef(false),
            nightShelfHeaderCollection = currentShelfHeaderRef(true),
            layoutProfileId = currentLayoutProfileRef(),
            splashProfileId = currentSplashProfileRef(),
            floatingBottomBarHideSearch = AppConfig.floatingBottomBarHideSearch
        )
    }

    private fun currentLayoutProfileRef(): String? {
        val id = appCtx.getPrefString(PreferKey.currentLayoutProfileId).orEmpty()
        if (id.isBlank()) return null
        return id.takeIf { LayoutProfileStore.find(it) != null }
    }

    private fun currentSplashProfileRef(): String? {
        val id = appCtx.getPrefString(PreferKey.currentSplashProfileId).orEmpty()
        if (id.isBlank()) return null
        return id.takeIf { SplashProfileStore.find(it) != null }
    }

    private fun currentThemeRef(context: Context, isNight: Boolean): ComponentRef? {
        val name = context.getPrefString(if (isNight) PreferKey.dNThemeName else PreferKey.dThemeName).orEmpty()
        if (name.isBlank() || ThemePackageManager.isBuiltinThemeForKit(isNight, name)) return null
        val dirName = context.getPrefString(
            if (isNight) PreferKey.dNThemeDirName else PreferKey.dThemeDirName
        ).orEmpty().ifBlank { name.normalizeFileName() }
        return ComponentRef(dirName, name)
    }

    private fun currentTopBarRef(context: Context, isNight: Boolean): ComponentRef? {
        val entry = TopBarConfig.currentEntry(context, isNight)
        if (entry.dirName == TopBarConfig.DEFAULT_DIR_NAME) return null
        return ComponentRef(entry.dirName, entry.config.name)
    }

    private fun currentNavigationRef(isNight: Boolean): ComponentRef? {
        val entry = NavigationBarIconConfig.currentEntry(isNight)
        if (entry.dirName == NavigationBarIconConfig.DEFAULT_DIR_NAME) return null
        return ComponentRef(entry.dirName, entry.config.name)
    }

    private suspend fun currentCoverRef(isNight: Boolean): ComponentRef? {
        val entry = CoverCollectionManager.selectedEntry(isNight) ?: return null
        return ComponentRef(entry.collection.id, entry.collection.name)
    }

    private fun currentShelfHeaderRef(isNight: Boolean): ComponentRef? {
        if (ShelfHeaderCollectionManager.isExplicitlyDisabled(isNight)) {
            return ComponentRef(ShelfHeaderCollectionManager.NONE_ID, "无书架轮播图")
        }
        val id = ShelfHeaderCollectionManager.selectedCollectionId(isNight) ?: return null
        val collection = ShelfHeaderCollectionManager.get(isNight, id) ?: return null
        return ComponentRef(collection.id, collection.name)
    }

    private suspend fun deleteExclusiveComponents(target: StoredAppearanceKit, others: List<StoredAppearanceKit>) {
        val usedThemeRefs = others.flatMap { listOfNotNull(it.binding.dayTheme, it.binding.nightTheme) }.map { it.key() }.toSet()
        val usedTopRefs = others.flatMap { listOfNotNull(it.binding.dayTopBar, it.binding.nightTopBar) }.map { it.key() }.toSet()
        val usedNavRefs = others.flatMap { listOfNotNull(it.binding.dayNavigationBar, it.binding.nightNavigationBar) }.map { it.key() }.toSet()
        val usedCoverRefs = others.flatMap { listOfNotNull(it.binding.dayCoverCollection, it.binding.nightCoverCollection) }.map { it.key() }.toSet()

        listOf(false to target.binding.dayTheme, true to target.binding.nightTheme).forEach { (isNight, ref) ->
            if (ref != null && ref.key() !in usedThemeRefs) {
                findThemeEntry(isNight, ref)?.let { ThemePackageManager.deleteLocal(it) }
            }
        }
        listOf(false to target.binding.dayTopBar, true to target.binding.nightTopBar).forEach { (isNight, ref) ->
            if (ref != null && ref.key() !in usedTopRefs) {
                findTopBarEntry(isNight, ref)?.let { TopBarConfig.deleteLocal(it) }
            }
        }
        listOf(false to target.binding.dayNavigationBar, true to target.binding.nightNavigationBar).forEach { (isNight, ref) ->
            if (ref != null && ref.key() !in usedNavRefs) {
                findNavigationEntry(isNight, ref)?.let { NavigationBarIconConfig.deleteLocal(it) }
            }
        }
        listOf(false to target.binding.dayCoverCollection, true to target.binding.nightCoverCollection).forEach { (isNight, ref) ->
            if (ref != null && ref.key() !in usedCoverRefs) {
                CoverCollectionManager.localEntryForKit(isNight, ref.dirName, ref.name)
                    ?.let { CoverCollectionManager.deleteLocal(it) }
            }
        }
        // 排版包：只删未被其他主题引用的
        val usedLayoutRefs = others.mapNotNull { it.binding.layoutProfileId }.toSet()
        target.binding.layoutProfileId?.takeIf { it.isNotBlank() && it !in usedLayoutRefs }?.let { id ->
            runCatching { LayoutProfileStore.delete(id) }
        }
        // 启动页包：只删未被其他主题引用的
        val usedSplashRefs = others.mapNotNull { it.binding.splashProfileId }.toSet()
        target.binding.splashProfileId?.takeIf { it.isNotBlank() && it !in usedSplashRefs }?.let { id ->
            runCatching { SplashProfileStore.delete(id) }
        }
    }

    /** 当前应用主题的名称（内置套件给中文名）。 */
    private fun currentKitName(): String {
        val id = currentKitId()
        loadIndex().firstOrNull { it.id == id }?.name?.takeIf { it.isNotBlank() }?.let { return it }
        return when (id) {
            KIT_FLOATING -> "悬浮底栏"
            KIT_FLOATING_NO_SEARCH -> "无搜索悬浮底栏"
            KIT_REGULAR -> "常规底栏"
            KIT_SIDEBAR -> "侧边栏"
            else -> "应用主题"
        }
    }

    /** 名字去重：已存在同名则加 (2)(3)… */
    private fun uniqueKitName(preferred: String): String {
        val existing = loadIndex().map { it.name }.toHashSet()
        if (preferred !in existing) return preferred
        var i = 2
        while ("$preferred ($i)" in existing) i++
        return "$preferred ($i)"
    }

    private fun loadIndex(): List<StoredAppearanceKit> {
        if (!indexFile.isFile) return emptyList()
        return GSON.fromJsonArray<StoredAppearanceKit>(indexFile.readText()).getOrDefault(emptyList())
    }

    private fun saveIndex(kits: List<StoredAppearanceKit>) {
        indexFile.parentFile?.mkdirs()
        indexFile.writeText(GSON.toJson(kits.sortedBy { it.name }))
    }

    private fun saveOrReplaceKit(kit: StoredAppearanceKit): StoredAppearanceKit {
        val list = loadIndex().filterNot { it.id == kit.id || it.name == kit.name } + kit
        saveIndex(list)
        return kit
    }

    /** 启动页包：导出当前绑定的启动页包（splash.json + 日/夜启动图）。 */
    private suspend fun exportSplashProfile(
        context: Context,
        packageDir: File,
        components: MutableList<KitComponent>
    ) {
        val binding = currentBinding(context)
        val id = binding.splashProfileId ?: return
        val profile = SplashProfileStore.find(id) ?: return
        val sourceDir = SplashProfileStore.profileDir(id)
        val stage = tempDir.getFile("splash_export_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        try {
            val files = mutableListOf<File>()
            val json = File(stage, "splash.json")
            json.writeText(GSON.toJson(profile), Charsets.UTF_8)
            files += json
            listOf(profile.dayImage, profile.nightImage).distinct()
                .filter { it.isNotBlank() }
                .forEach { name ->
                    val img = File(sourceDir, name)
                    if (img.isFile) {
                        img.copyTo(File(stage, name), overwrite = true)
                        files += File(stage, name)
                    }
                }
            val targetName = "splash_profile.zip"
            val zipFile = File(packageDir, targetName)
            if (ZipUtils.zipFiles(files, zipFile) && zipFile.isFile) {
                components += KitComponent(KitComponentType.SPLASH_PROFILE.name, false, targetName)
            }
        } finally {
            FileUtils.delete(stage, deleteRootDir = true)
        }
    }

    private suspend fun importSplashProfile(componentFile: File, importedBinding: KitBinding): Boolean {
        val unzipDir = tempDir.getFile("splash_import_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        return try {
            unzipSecure(componentFile, unzipDir)
            val jsonFile = unzipDir.walkTopDown()
                .firstOrNull { it.isFile && it.name == "splash.json" } ?: return false
            val root = jsonFile.parentFile ?: unzipDir
            val profile = GSON.fromJsonObject<SplashProfile>(
                jsonFile.readTextLimited(maxKitManifestBytes)
            ).getOrNull() ?: return false
            val newId = SplashProfileStore.newId()
            val destDir = SplashProfileStore.profileDir(newId)
            if (destDir.exists()) FileUtils.delete(destDir, deleteRootDir = true)
            destDir.mkdirs()
            listOf(profile.dayImage, profile.nightImage).distinct()
                .filter { it.isNotBlank() }
                .forEach { name ->
                    val img = File(root, name)
                    if (img.isFile) img.copyTo(File(destDir, name), overwrite = true)
                }
            val saved = SplashProfileStore.save(profile.copy(id = newId))
            importedBinding.splashProfileId = saved.id
            true
        } catch (_: Throwable) {
            false
        } finally {
            FileUtils.delete(unzipDir, deleteRootDir = true)
        }
    }

    /** 排版包：导出当前绑定的排版方案（LayoutProfileStore.exportPackage）。 */
    private suspend fun exportLayoutProfile(
        context: Context,
        packageDir: File,
        components: MutableList<KitComponent>
    ) {
        val binding = currentBinding(context)
        val id = binding.layoutProfileId ?: return
        val profile = LayoutProfileStore.find(id) ?: return
        runCatching {
            val zip = LayoutProfileStore.exportPackage(profile)
            val targetName = "layout_profile.zip"
            zip.copyTo(File(packageDir, targetName), overwrite = true)
            components += KitComponent(KitComponentType.LAYOUT_PROFILE.name, false, targetName)
        }
    }

    private suspend fun importLayoutProfile(componentFile: File, importedBinding: KitBinding): Boolean {
        return runCatching {
            val profile = LayoutProfileStore.importPackage(componentFile)
            importedBinding.layoutProfileId = profile.id
            true
        }.getOrDefault(false)
    }

    private fun unzipSecure(zipFile: File, targetDir: File) {
        SafeZipExtractor.extract(zipFile, targetDir, kitZipLimits)
    }

    private suspend fun exportThemes(
        context: Context,
        packageDir: File,
        components: MutableList<KitComponent>
    ) {
        listOf(false, true).forEach { isNight ->
            val entry = ThemePackageManager.ensureLocalAppliedTheme(context, isNight)
            if (entry.source == ThemePackageManager.Source.BUILTIN) return@forEach
            val zip = ThemePackageManager.exportZip(entry)
            val targetName = "theme_${if (isNight) "night" else "day"}.zip"
            zip.copyTo(File(packageDir, targetName), overwrite = true)
            components += KitComponent(KitComponentType.THEME.name, isNight, targetName)
        }
    }

    private suspend fun exportTopBars(
        context: Context,
        packageDir: File,
        components: MutableList<KitComponent>
    ) {
        listOf(false, true).forEach { isNight ->
            val entry = TopBarConfig.currentEntry(context, isNight)
            if (entry.dirName == TopBarConfig.DEFAULT_DIR_NAME) return@forEach
            val targetName = "top_bar_${if (isNight) "night" else "day"}.zip"
            TopBarConfig.exportZip(entry).copyTo(File(packageDir, targetName), overwrite = true)
            components += KitComponent(KitComponentType.TOP_BAR.name, isNight, targetName)
        }
    }

    private suspend fun exportNavigationBars(
        packageDir: File,
        components: MutableList<KitComponent>
    ) {
        listOf(false, true).forEach { isNight ->
            val entry = NavigationBarIconConfig.currentEntry(isNight)
            if (entry.dirName == NavigationBarIconConfig.DEFAULT_DIR_NAME) return@forEach
            val targetName = "navigation_bar_${if (isNight) "night" else "day"}.zip"
            NavigationBarIconConfig.exportZip(entry).copyTo(File(packageDir, targetName), overwrite = true)
            components += KitComponent(KitComponentType.NAVIGATION_BAR.name, isNight, targetName)
        }
    }

    private suspend fun exportCoverCollections(
        packageDir: File,
        components: MutableList<KitComponent>
    ) {
        listOf(false, true).forEach { isNight ->
            val entry = CoverCollectionManager.selectedEntry(isNight) ?: return@forEach
            val targetName = "cover_collection_${if (isNight) "night" else "day"}.zip"
            CoverCollectionManager.exportZip(entry).copyTo(File(packageDir, targetName), overwrite = true)
            components += KitComponent(KitComponentType.COVER_COLLECTION.name, isNight, targetName)
        }
    }
}

data class ImportResult(
    val themeCount: Int = 0,
    val topBarCount: Int = 0,
    val navigationBarCount: Int = 0,
    val coverCollectionCount: Int = 0,
    val splashProfileCount: Int = 0,
    val layoutProfileCount: Int = 0,
    val kitCount: Int = 0
) {
    val total: Int
        get() = themeCount + topBarCount + navigationBarCount + coverCollectionCount +
                splashProfileCount + layoutProfileCount + kitCount
}

@Keep
private data class AppearanceKitPackage(
    val id: String = "",
    val name: String = "",
    val version: Int = 0,
    val exportedAt: Long = 0L,
    val previewPath: String? = null,
    val binding: KitBinding = KitBinding(),
    val components: List<KitComponent> = emptyList()
)

@Keep
private data class KitComponent(
    val type: String = "",
    val isNight: Boolean = false,
    val path: String = ""
)

private enum class KitComponentType {
    THEME,
    TOP_BAR,
    NAVIGATION_BAR,
    COVER_COLLECTION,
    SPLASH_PROFILE,
    LAYOUT_PROFILE
}

data class AppearanceKit(
    val id: String,
    val name: String,
    val summary: String,
    val type: AppearanceKitType,
    val binding: KitBinding? = null,
    val previewPath: String? = null
)

enum class AppearanceKitType {
    BUILTIN,
    IMPORTED_THEME
}

@Keep
data class StoredAppearanceKit(
    val id: String = "",
    val name: String = "",
    val previewPath: String? = null,
    val binding: KitBinding = KitBinding(),
    val importedAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    fun toAppearanceKit(): AppearanceKit {
        val parts = listOfNotNull(
            binding.dayTheme?.let { "日间主题" },
            binding.nightTheme?.let { "夜间主题" },
            binding.dayNavigationBar?.let { "底栏" } ?: binding.nightNavigationBar?.let { "底栏" },
            binding.dayTopBar?.let { "顶栏" } ?: binding.nightTopBar?.let { "顶栏" },
            binding.dayCoverCollection?.let { "封面" } ?: binding.nightCoverCollection?.let { "封面" },
            binding.dayShelfHeaderCollection?.let { "书架轮播图" }
                ?: binding.nightShelfHeaderCollection?.let { "书架轮播图" }
        ).distinct()
        return AppearanceKit(
            id = id,
            name = name,
            summary = if (parts.isEmpty()) "应用后缺失组件将恢复默认" else parts.joinToString(" / "),
            type = AppearanceKitType.IMPORTED_THEME,
            binding = binding,
            previewPath = previewPath
        )
    }
}

@Keep
data class KitBinding(
    var preset: String? = null,
    var dayTheme: ComponentRef? = null,
    var nightTheme: ComponentRef? = null,
    var dayTopBar: ComponentRef? = null,
    var nightTopBar: ComponentRef? = null,
    var dayNavigationBar: ComponentRef? = null,
    var nightNavigationBar: ComponentRef? = null,
    var dayCoverCollection: ComponentRef? = null,
    var nightCoverCollection: ComponentRef? = null,
    var dayShelfHeaderCollection: ComponentRef? = null,
    var nightShelfHeaderCollection: ComponentRef? = null,
    // 绑定的排版包 id（null = 不绑定）。应用主题时一并应用该排版包。
    var layoutProfileId: String? = null,
    // 绑定的启动页包 id（null = 不绑定）。应用主题时一并应用该启动页。
    var splashProfileId: String? = null,
    // 悬浮底栏是否隐藏搜索按钮(隐藏时顶栏自动显示搜索)。可空：旧主题包无此字段时不改变现状。
    var floatingBottomBarHideSearch: Boolean? = null
) {
    fun mergeImported(imported: KitBinding): KitBinding {
        return copy(
            dayTheme = imported.dayTheme ?: dayTheme,
            nightTheme = imported.nightTheme ?: nightTheme,
            dayTopBar = imported.dayTopBar ?: dayTopBar,
            nightTopBar = imported.nightTopBar ?: nightTopBar,
            dayNavigationBar = imported.dayNavigationBar ?: dayNavigationBar,
            nightNavigationBar = imported.nightNavigationBar ?: nightNavigationBar,
            dayCoverCollection = imported.dayCoverCollection ?: dayCoverCollection,
            nightCoverCollection = imported.nightCoverCollection ?: nightCoverCollection,
            dayShelfHeaderCollection = imported.dayShelfHeaderCollection ?: dayShelfHeaderCollection,
            nightShelfHeaderCollection = imported.nightShelfHeaderCollection ?: nightShelfHeaderCollection,
            layoutProfileId = imported.layoutProfileId ?: layoutProfileId,
            splashProfileId = imported.splashProfileId ?: splashProfileId,
            floatingBottomBarHideSearch = imported.floatingBottomBarHideSearch ?: floatingBottomBarHideSearch
        )
    }

    fun setTheme(isNight: Boolean, ref: ComponentRef?) {
        if (isNight) {
            nightTheme = ref
        } else {
            dayTheme = ref
        }
    }

    fun setTopBar(isNight: Boolean, ref: ComponentRef?) {
        if (isNight) {
            nightTopBar = ref
        } else {
            dayTopBar = ref
        }
    }

    fun setNavigationBar(isNight: Boolean, ref: ComponentRef?) {
        if (isNight) {
            nightNavigationBar = ref
        } else {
            dayNavigationBar = ref
        }
    }

    fun setCoverCollection(isNight: Boolean, ref: ComponentRef?) {
        if (isNight) {
            nightCoverCollection = ref
        } else {
            dayCoverCollection = ref
        }
    }

    fun setShelfHeaderCollection(isNight: Boolean, ref: ComponentRef?) {
        if (isNight) {
            nightShelfHeaderCollection = ref
        } else {
            dayShelfHeaderCollection = ref
        }
    }
}

@Keep
data class AppearanceKitEditOptions(
    val themes: List<ComponentRef> = emptyList(),
    val topBars: List<ComponentRef> = emptyList(),
    val navigationBars: List<ComponentRef> = emptyList(),
    val coverCollections: List<ComponentRef> = emptyList(),
    val shelfHeaderCollections: List<ComponentRef> = emptyList()
)

@Keep
data class ComponentRef(
    val dirName: String = "",
    val name: String = ""
) {
    fun key(): String = dirName.ifBlank { name }
}
