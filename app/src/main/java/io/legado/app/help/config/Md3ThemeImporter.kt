package io.legado.app.help.config

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import io.legado.app.lib.theme.ThemeTokens
import io.legado.app.utils.FileUtils
import io.legado.app.utils.compress.SafeZipExtractor
import io.legado.app.utils.compress.SafeZipLimits
import io.legado.app.utils.externalCache
import io.legado.app.utils.getFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import splitties.init.appCtx
import java.io.File
import java.io.FileOutputStream

/**
 * MD3 主题包导入器。
 *
 * MD3 包结构（zip）：
 *   manifest.json          — assets 映射 + config 配色 + coverAlbums
 *   assets/background/light.png
 *   assets/container/item/light.jpg
 *   assets/navigation/xxx.png
 *   assets/fonts/app.ttf
 *   cover-albums/album_0/light/image_0.png
 *
 * 转换目标：Arc 的 AppearanceKit 组件
 *   主题（ThemeConfig.Config）+ 底栏图标 + 封面图集 + 字体
 */
object Md3ThemeImporter {

    private val zipLimits = SafeZipLimits(
        maxEntries = 4096,
        maxEntryBytes = 128L * 1024L * 1024L,
        maxTotalBytes = 512L * 1024L * 1024L,
        maxCompressionRatio = 500L
    )

    private val tempRoot: File
        get() = appCtx.externalCache.getFile("md3Import").apply { mkdirs() }

    /** 判断是否 MD3 主题包（zip 内含 manifest.json 且有 assets/config 字段） */
    fun isMd3Package(file: File): Boolean = runCatching {
        java.util.zip.ZipFile(file).use { zip ->
            val entry = zip.entries().asSequence()
                .firstOrNull { !it.isDirectory && it.name.trimEnd('/').substringAfterLast('/') == "manifest.json" }
                ?: return@runCatching false
            val text = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val obj = runCatching { JSONObject(text) }.getOrNull() ?: return@runCatching false
            obj.has("assets") && obj.has("config")
        }
    }.getOrDefault(false)

    data class ImportResult(
        val name: String,
        val theme: ThemePackageManager.Entry?,
        val nightTheme: ThemePackageManager.Entry?,
        val navigationBar: NavigationBarIconConfig.Entry?,
        val coverCollections: List<CoverCollectionManager.Collection>
    )

    /**
     * 导入 MD3 主题包，生成 Arc 主题（日/夜）+ 底栏 + 封面图集。
     */
    suspend fun import(file: File): ImportResult = withContext(Dispatchers.IO) {
        val unzipDir = File(tempRoot, "md3_${System.currentTimeMillis()}").apply {
            if (exists()) FileUtils.delete(this, deleteRootDir = true)
            mkdirs()
        }
        try {
            SafeZipExtractor.extract(file, unzipDir, zipLimits)
            val manifestFile = unzipDir.walkTopDown().firstOrNull {
                it.isFile && it.name == "manifest.json"
            } ?: throw IllegalArgumentException("manifest.json 不存在，不是 MD3 主题包")
            val root = manifestFile.parentFile ?: unzipDir
            val manifest = JSONObject(manifestFile.readText(Charsets.UTF_8))
            val name = manifest.optString("name").ifBlank { file.nameWithoutExtension }
            val assets = manifest.optJSONObject("assets") ?: JSONObject()
            val config = manifest.optJSONObject("config") ?: JSONObject()

            // 1. 日间主题
            val dayTheme = buildTheme(root, assets, config, name, false)
            val nightTheme = buildTheme(root, assets, config, name, true)

            // 2. 底栏
            val navBar = buildNavigationBar(root, assets, config, name)

            // 3. 封面图集
            val covers = buildCoverCollections(root, manifest, name)

            ImportResult(name, dayTheme, nightTheme, navBar, covers)
        } finally {
            FileUtils.delete(unzipDir, deleteRootDir = true)
        }
    }

    // ---------------------------------------------------------------- 主题

    private fun buildTheme(
        root: File,
        assets: JSONObject,
        config: JSONObject,
        name: String,
        isNight: Boolean
    ): ThemePackageManager.Entry? {
        return runCatching {
            val suffix = if (isNight) "Night" else ""
            val themeColor = config.optInt("themeColor$suffix", 0)
            val bgColor = config.optInt("themeBackgroundColor$suffix", if (isNight) 0xFF121212.toInt() else 0xFFF5F5F5.toInt())
            val textColor = config.optInt("primaryTextColor$suffix", if (isNight) 0xFFE6E6E6.toInt() else 0xFF1C1C1C.toInt())
            val secondaryText = config.optInt("secondaryTextColor$suffix", if (isNight) 0xFFAAAAAA.toInt() else 0xFF666666.toInt())
            val containerColor = config.optInt("labelContainerColor$suffix", 0)
            val cardColor = config.optInt("bookshelfCardColor${if (isNight) "Dark" else ""}", bgColor)
            val borderColor = config.optInt("baseCardBorderColor$suffix", 0)

            // 背景图：只取日间（Arc 主题背景图按 config 存）
            val bgAssetKey = if (isNight) "background.dark" else "background.light"
            val bgImage = resolveAsset(root, assets, bgAssetKey)
                ?: resolveAsset(root, assets, "background.light")
            // 卡片壁纸
            val cardAssetKey = if (isNight) "container.item.dark" else "container.item.light"
            val cardImage = resolveAsset(root, assets, cardAssetKey)
                ?: resolveAsset(root, assets, "container.item.light")
            // 字体
            val fontAsset = resolveAsset(root, assets, "font.app")

            val cardHex = argbToHex(cardColor)
            val tokens = ThemeTokens(
                background = argbToHex(bgColor),
                foreground = argbToHex(textColor),
                card = cardHex,
                primary = argbToHex(themeColor),
                primaryForeground = null,
                muted = containerColor.takeIf { it != 0 }?.let(::argbToHex),
                mutedForeground = argbToHex(secondaryText),
                border = borderColor.takeIf { it != 0 }?.let(::argbToHex),
                reader = null,
                readerText = null
            )
            val cfg = ThemeConfig.Config(
                themeName = if (isNight) "$name-夜间" else name,
                isNightTheme = isNight,
                primaryColor = argbToHex(themeColor),
                accentColor = argbToHex(themeColor),
                backgroundColor = argbToHex(bgColor),
                bottomBackground = cardHex,
                transparentNavBar = false,
                backgroundImgPath = bgImage?.absolutePath,
                backgroundImgBlur = config.optInt(if (isNight) "bgImageNBlurring" else "bgImageBlurring", 0),
                panelBackgroundImgPath = cardImage?.absolutePath,
                panelBackgroundScaleType = ThemeConfig.PANEL_BG_CROP,
                panelBorderColor = borderColor.takeIf { it != 0 }?.let(::argbToHex),
                panelBorderAlpha = if (config.optBoolean("overrideBaseCardBorder", true)) 100 else 0,
                uiCornerScale = runCatching {
                    (config.optDouble("baseCardCornerRadius", 16.0) / 16.0).toFloat().coerceIn(0f, 3f)
                }.getOrDefault(1f),
                uiLayoutAlpha = config.optInt("containerOpacity", 100).coerceIn(0, 100),
                dialogAlpha = 100,
                cardColor = cardColor.takeIf { it != 0 }?.let(::argbToHex),
                mutedColor = containerColor.takeIf { it != 0 }?.let(::argbToHex),
                uiFontColor = argbToHex(textColor),
                titleFontColor = argbToHex(textColor),
                uiSecondTextColor = argbToHex(secondaryText),
                fontScale = config.optInt("fontScale", 0).coerceIn(0, 16),
                uiFontPath = fontAsset?.absolutePath,
                tokens = tokens
            )
            ThemePackageManager.saveConfigForImport(cfg)
        }.getOrNull()
    }

    // ---------------------------------------------------------------- 底栏

    private fun buildNavigationBar(
        root: File,
        assets: JSONObject,
        config: JSONObject,
        name: String
    ): NavigationBarIconConfig.Entry? = runCatching {
        // key 映射：MD3 explore -> Arc discovery
        val mapping = linkedMapOf(
            "navigation.home" to "home",
            "navigation.bookshelf" to "bookshelf",
            "navigation.explore" to "discovery",
            "navigation.rss" to "rss",
            "navigation.my" to "my"
        )
        val icons = linkedMapOf<String, String>()
        var hasAny = false
        val tempIcons = mutableListOf<Pair<String, File>>()
        mapping.forEach { (mdKey, arcKey) ->
            val normalAsset = resolveAsset(root, assets, mdKey)
            val selectedAsset = resolveAsset(root, assets, "$mdKey.selected")
            if (normalAsset != null) {
                tempIcons += "${arcKey}_normal" to normalAsset
                hasAny = true
            }
            if (selectedAsset != null) {
                tempIcons += "${arcKey}_selected" to selectedAsset
                hasAny = true
            }
        }
        if (!hasAny) return@runCatching null

        val navConfig = NavigationBarIconConfig.Config(
            name = name,
            isNightMode = false,
            layoutMode = if (config.optBoolean("useFloatingBottomBar", false)) "floating" else "standard",
            opacity = config.optInt("bottomBarOpacity", 100).coerceIn(0, 100),
            icons = icons
        )
        val entry = NavigationBarIconConfig.addOrUpdate(navConfig)
        // 复制图标进包目录并登记
        val dir = entry.localDir ?: return@runCatching entry
        tempIcons.forEach { (key, src) ->
            val fileName = "$key.png"
            runCatching {
                // 统一转 PNG（保证透明通道）
                val bitmap = BitmapFactory.decodeFile(src.absolutePath) ?: return@runCatching
                FileOutputStream(File(dir, fileName)).use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                bitmap.recycle()
            }
            icons[key] = fileName
        }
        NavigationBarIconConfig.addOrUpdate(navConfig.copy(icons = icons), entry)
    }.getOrNull()

    // ---------------------------------------------------------------- 封面图集

    private suspend fun buildCoverCollections(
        root: File,
        manifest: JSONObject,
        name: String
    ): List<CoverCollectionManager.Collection> {
        val result = mutableListOf<CoverCollectionManager.Collection>()
        val albums = manifest.optJSONArray("coverAlbums") ?: return result
        for (i in 0 until albums.length()) {
            val album = albums.optJSONObject(i) ?: continue
            val albumName = album.optString("name").ifBlank { "$name-封面$i" }
            val ref = album.optString("ref").ifBlank { "album_$i" }
            val images = mutableListOf<File>()
            listOf("lightImages", "darkImages").forEach { key ->
                val arr = album.optJSONArray(key) ?: return@forEach
                for (j in 0 until arr.length()) {
                    val p = arr.optJSONObject(j)?.optString("path").orEmpty()
                    if (p.isNotBlank()) {
                        File(root, p).takeIf { it.isFile }?.let { images += it }
                    }
                }
            }
            if (images.isEmpty()) continue
            runCatching {
                val collection = CoverCollectionManager.create(albumName, false)
                CoverCollectionManager.addImageFromFiles(collection, images)
                result += collection
            }
        }
        return result
    }

    // ---------------------------------------------------------------- 工具

    private fun resolveAsset(root: File, assets: JSONObject, key: String): File? {
        val path = assets.optString(key, "").takeIf { it.isNotBlank() } ?: return null
        return File(root, path).takeIf { it.isFile }
    }

    // ARGB Int -> #AARRGGBB string
    private fun argbToHex(color: Int): String {
        return String.format("#%08X", color)
    }
}