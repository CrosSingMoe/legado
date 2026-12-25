package io.legado.app.help.config

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.util.DisplayMetrics
import androidx.annotation.Keep
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.graphics.toColorInt
import androidx.core.graphics.ColorUtils as AndroidColorUtils
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.constant.Theme
import io.legado.app.help.DefaultData
import io.legado.app.lib.theme.CenterInsideBitmapDrawable
import io.legado.app.lib.theme.NineSliceDrawable
import io.legado.app.lib.theme.ThemeStore
import io.legado.app.lib.theme.ThemeRuntimeKeys
import io.legado.app.lib.theme.ThemeTokens
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.defaultThemeTextColor
import io.legado.app.lib.theme.defaultThemeTextColorHex
import io.legado.app.model.BookCover
import io.legado.app.utils.BitmapUtils
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.externalFiles
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.getCompatColor
import io.legado.app.utils.getFile
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import io.legado.app.utils.hexString
import io.legado.app.utils.normalizeFileName
import io.legado.app.utils.postEvent
import io.legado.app.utils.printOnDebug
import io.legado.app.utils.putPrefInt
import io.legado.app.utils.putPrefString
import io.legado.app.utils.removePref
import io.legado.app.utils.stackBlur
import splitties.init.appCtx
import java.io.File
import java.io.FileInputStream
import androidx.core.graphics.drawable.toDrawable
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.help.http.newCallResponse
import io.legado.app.help.http.imageHttpClient as okHttpClient
import io.legado.app.utils.CenterCropBitmapDrawable
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@Keep
object ThemeConfig {

    private const val MAX_REMOTE_BACKGROUND_BYTES = 32L * 1024L * 1024L
    private const val MAX_REMOTE_BACKGROUND_PIXELS = 100_000_000L
    private const val MAX_NINE_PATCH_BACKGROUND_PIXELS = 4_000_000L
    private const val MAX_NINE_PATCH_DIMENSION = 4096
    private const val VALIDATION_DECODE_PIXELS = 1_000_000L
    private val backgroundDownloadLocks = ConcurrentHashMap<String, Mutex>()
    private var usableBgImageCacheKey: String? = null
    private var usableBgImageCacheValue: Boolean = false
    const val configFileName = "themeConfig.json"
    const val PANEL_BG_CROP = "crop"
    const val PANEL_BG_FIT = "fit"
    const val PANEL_BG_NINE_SLICE = "nine_slice"
    val configFilePath = FileUtils.getPath(appCtx.filesDir, configFileName)
    private val configMutationLock = Any()
    private val configStore by lazy { AtomicTextFileStore(File(configFilePath)) }

    @Volatile
    private var configSnapshot: List<Config>? = null
    val configList: List<Config>
        get() = configSnapshot ?: synchronized(configMutationLock) {
            configSnapshot ?: normalizeConfigList(getConfigs() ?: DefaultData.themeConfigs).also {
                configSnapshot = it
            }
        }

    private var needClearImg = true

    private fun clearUsableBgImageCache() {
        usableBgImageCacheKey = null
        usableBgImageCacheValue = false
    }

    fun getTheme() = when {
        AppConfig.isEInkMode -> Theme.EInk
        AppConfig.isNightTheme -> Theme.Dark
        else -> Theme.Light
    }

    fun isDarkTheme(): Boolean {
        return getTheme() == Theme.Dark
    }

    fun applyDayNight(context: Context, isNightTheme: Boolean = AppConfig.isNightTheme) {
        clearUsableBgImageCache()
        applyTheme(context, isNightTheme)
        initNightMode(isNightTheme)
        BookCover.upDefaultCover()
        postEvent(EventBus.MAIN_THEME_BACKGROUND_CHANGED, isNightTheme)
        postEvent(EventBus.RECREATE, "")
    }

    fun applyDayNightInit(context: Context) {
        val isNightTheme = AppConfig.isNightTheme
        applyTheme(context, isNightTheme)
        initNightMode(isNightTheme)
    }

    private fun initNightMode(isNightTheme: Boolean = AppConfig.isNightTheme) {
        val targetMode =
            if (isNightTheme) {
                AppCompatDelegate.MODE_NIGHT_YES
            } else {
                AppCompatDelegate.MODE_NIGHT_NO
            }
        AppCompatDelegate.setDefaultNightMode(targetMode)
    }

    /**
     * 鑾峰彇閾炬帴鑾峰彇鍥剧墖鏂囦欢锟?
     */
    private fun getUrlToFile(url: String): String {
        val suffix = when {
            url.contains(".9.png", ignoreCase = true) -> ".9.png"
            url.contains(".png", ignoreCase = true) -> ".png"
            url.contains(".gif", ignoreCase = true) -> ".gif"
            url.contains("webp", ignoreCase = true) -> ".webp"
            else -> ".jpg"
        }
        return MD5Utils.md5Encode16(url) + suffix
    }

    fun getBgImage(context: Context, metrics: DisplayMetrics): Drawable? {
        val themeMode = getTheme()
        val preferenceKey = when (themeMode) {
            Theme.Light -> PreferKey.bgImage
            Theme.Dark -> PreferKey.bgImageN
            else -> return  null
        }
        var path = context.getPrefString(preferenceKey)
        if (path.isNullOrBlank()) return null
        if (path.startsWith("http")) {
            val name = getUrlToFile(path)
            val fileRoot = context.externalFiles
            val filePath = FileUtils.getPath(fileRoot, preferenceKey, name)
            if (!isUsableThemeImage(File(filePath))) return null
            path = filePath
        }
        if (path.endsWith(".9.png")) {
            val bgDrawable = BitmapUtils.decodeNinePatchDrawable(path)
            return bgDrawable
        }
        val bgImgBlu = when (themeMode) {
            Theme.Light -> context.getPrefInt(PreferKey.bgImageBlurring, 0)
            Theme.Dark -> context.getPrefInt(PreferKey.bgImageNBlurring, 0)
            else -> 0
        }
        val bgImage = BitmapUtils
            .decodeBitmap(path, metrics.widthPixels, metrics.heightPixels)
        val night = themeMode == Theme.Dark
        val scaleType = context.getPrefString(
            if (night) PreferKey.bgImageScaleTypeN else PreferKey.bgImageScaleType
        ) ?: PANEL_BG_CROP
        if (bgImgBlu == 0) {
            return bgImage?.let { makeBgDrawable(context, it, scaleType, night) }
        }
        val source = bgImage ?: return null
        val blurred = try {
            source.stackBlur(bgImgBlu)
        } catch (error: Throwable) {
            if (!source.isRecycled) source.recycle()
            throw error
        }
        if (blurred !== source && !source.isRecycled) source.recycle()
        return makeBgDrawable(context, blurred, scaleType, night)
    }

    /** 按显示方式构造背景 Drawable。 */
    private fun makeBgDrawable(context: Context, bitmap: Bitmap, scaleType: String, night: Boolean): Drawable {
        val alpha = context.getPrefInt(
            if (night) PreferKey.bgImageAlphaN else PreferKey.bgImageAlpha, 100
        ).coerceIn(0, 100)
        val drawable = when (scaleType) {
            PANEL_BG_FIT -> CenterInsideBitmapDrawable(context.resources, bitmap)
            PANEL_BG_NINE_SLICE -> NineSliceDrawable(
                bitmap,
                context.getPrefString(if (night) PreferKey.bgNineSliceLeftN else PreferKey.bgNineSliceLeft)
                    ?.toFloatOrNull() ?: (1f / 3f),
                context.getPrefString(if (night) PreferKey.bgNineSliceRightN else PreferKey.bgNineSliceRight)
                    ?.toFloatOrNull() ?: (1f / 3f),
                context.getPrefString(if (night) PreferKey.bgNineSliceTopN else PreferKey.bgNineSliceTop)
                    ?.toFloatOrNull() ?: (1f / 3f),
                context.getPrefString(if (night) PreferKey.bgNineSliceBottomN else PreferKey.bgNineSliceBottom)
                    ?.toFloatOrNull() ?: (1f / 3f),
                context.getPrefString(if (night) PreferKey.bgNineSliceStretchN else PreferKey.bgNineSliceStretch)
                    ?: "all"
            )
            else -> CenterCropBitmapDrawable(context.resources, bitmap)
        }
        if (alpha < 100) drawable.alpha = (alpha * 255 / 100).coerceIn(0, 255)
        return drawable
    }

    fun hasUsableBgImage(context: Context): Boolean {
        val preferenceKey = when (getTheme()) {
            Theme.Light -> PreferKey.bgImage
            Theme.Dark -> PreferKey.bgImageN
            else -> return false
        }
        val path = context.getPrefString(preferenceKey)?.takeIf { it.isNotBlank() } ?: return false
        if (path.startsWith("http", ignoreCase = true)) {
            val file = File(FileUtils.getPath(context.externalFiles, preferenceKey, getUrlToFile(path)))
            val cacheKey = "$preferenceKey|$path|${file.length()}|${file.lastModified()}"
            if (usableBgImageCacheKey == cacheKey) return usableBgImageCacheValue
            return isUsableThemeImage(file).also {
                usableBgImageCacheKey = cacheKey
                usableBgImageCacheValue = it
            }
        }
        val cacheKey = "$preferenceKey|$path"
        if (usableBgImageCacheKey == cacheKey) return usableBgImageCacheValue
        return isReadableThemeFile(path).also {
            usableBgImageCacheKey = cacheKey
            usableBgImageCacheValue = it
        }
    }

    fun getFallbackBackgroundColor(context: Context): Int {
        return when {
            AppConfig.isEInkMode -> Color.WHITE
            AppConfig.isNightTheme -> context.getPrefInt(
                PreferKey.cNBackground,
                context.getCompatColor(R.color.md_grey_900)
            )
            else -> context.getPrefInt(
                PreferKey.cBackground,
                context.getCompatColor(R.color.md_grey_100)
            )
        }
    }

    fun upConfig() {
        synchronized(configMutationLock) {
            val refreshed = normalizeConfigList(getConfigs() ?: DefaultData.themeConfigs)
            configSnapshot = refreshed
        }
    }

    fun save() {
        synchronized(configMutationLock) {
            commitConfigList(configList.toList())
        }
    }

    fun delConfig(index: Int) {
        synchronized(configMutationLock) {
            val candidate = configList.toMutableList()
            candidate.removeAt(index)
            commitConfigList(candidate)
        }
    }

    fun addConfig(json: String): Boolean {
        GSON.fromJsonObject<Config>(json.trim { it < ' ' }).getOrNull()
            ?.let {
                if (validateConfig(it)) {
                    addConfig(it)
                    return true
                }
            }
        return false
    }

    fun addConfig(newConfig: Config) {
        if (!validateConfig(newConfig)) {
            return
        }
        synchronized(configMutationLock) {
            val candidate = configList.toMutableList()
            val existingIndex = candidate.indexOfFirst {
                newConfig.themeName == it.themeName &&
                    newConfig.isNightTheme == it.isNightTheme
            }
            if (existingIndex >= 0) {
                candidate[existingIndex] = newConfig
            } else {
                candidate.add(newConfig)
            }
            commitConfigList(candidate)
        }
    }

    fun addConfigs(newConfigs: List<Config>?) {
        val newConfigs = newConfigs?.filter{
            validateConfig(it)
        }
        if (newConfigs.isNullOrEmpty()) {
            return
        }
        synchronized(configMutationLock) {
            val candidate = configList.toMutableList()
            newConfigs.forEach { newConfig ->
                val existingIndex = candidate.indexOfFirst {
                    it.themeName == newConfig.themeName &&
                        it.isNightTheme == newConfig.isNightTheme
                }
                if (existingIndex != -1) {
                    candidate[existingIndex] = newConfig
                } else {
                    candidate.add(newConfig)
                }
            }
            commitConfigList(candidate)
        }
    }

    internal fun replaceImportedConfig(
        newConfig: Config,
        replacedThemeName: String?,
        replacedDirName: String?
    ) {
        require(validateConfig(newConfig)) { "invalid imported theme config" }
        synchronized(configMutationLock) {
            val oldName = replacedThemeName?.trim().orEmpty()
            val oldDirName = replacedDirName?.trim().orEmpty()
            val candidate = configList.filterNot { config ->
                config.isNightTheme == newConfig.isNightTheme &&
                    (config.themeName == newConfig.themeName ||
                        (oldName.isNotEmpty() && config.themeName == oldName) ||
                        (oldDirName.isNotEmpty() && config.themeName.normalizeFileName() == oldDirName))
            } + newConfig
            commitConfigList(candidate)
        }
    }

    internal fun removePersistedConfig(
        isNightTheme: Boolean,
        themeName: String,
        dirName: String
    ): Boolean = synchronized(configMutationLock) {
        val normalizedName = themeName.trim()
        val normalizedDirName = dirName.trim().ifBlank { normalizedName.normalizeFileName() }
        val candidate = configList.filterNot { config ->
            config.isNightTheme == isNightTheme &&
                (config.themeName == normalizedName ||
                    config.themeName.normalizeFileName() == normalizedDirName)
        }
        if (candidate.size == configList.size) {
            false
        } else {
            commitConfigList(candidate)
            true
        }
    }

    private fun commitConfigList(candidate: List<Config>) {
        val previous = configSnapshot.orEmpty()
        // 编辑器只回写旧字段：同名日夜条目若原来带 tokens，继承 token 声明（reader 两键只在 token 里）。
        val withInheritedTokens = candidate.map { config ->
            if (config.tokens == null) {
                previous.firstOrNull {
                    it.themeName == config.themeName && it.isNightTheme == config.isNightTheme
                }?.tokens?.let { config.copy(tokens = ThemeTokens.fromConfig(config).fillFrom(it)) }
                    ?: config
            } else {
                config
            }
        }.map { config ->
            if (config.tokens == null) config
            else config.copy(tokens = ThemeTokens.fromConfig(config))
        }
        val normalized = normalizeConfigList(withInheritedTokens)
        val json = GSON.toJson(normalized)
        configStore.writeVerified(json) { persistedJson ->
            val persisted = GSON.fromJsonArray<Config>(persistedJson).getOrNull()
            persisted != null && normalizeConfigList(persisted) == normalized
        }
        configSnapshot = normalized
    }

    private fun validateConfig(config: Config): Boolean {
        try {
            config.primaryColor.toColorInt()
            config.accentColor.toColorInt()
            config.backgroundColor.toColorInt()
            config.bottomBackground.toColorInt()
            return true
        } catch (_: Exception) {
            return false
        }
    }

    private fun normalizeConfigList(configs: List<Config>): List<Config> {
        val normalized = linkedMapOf<Pair<String, Boolean>, Config>()
        configs.forEach { config ->
            if (validateConfig(config)) {
                normalized[config.themeName to config.isNightTheme] = config
            }
        }
        return normalized.values.toList()
    }

    private fun getConfigs(): List<Config>? {
        val configFile = File(configFilePath)
        configStore.recoverInterruptedCommit()
        if (configFile.exists()) {
            kotlin.runCatching {
                val json = configFile.readText()
                return GSON.fromJsonArray<Config>(json).getOrThrow()
            }.onFailure {
                it.printOnDebug()
            }
        }
        return null
    }

    fun applyConfig(
        context: Context,
        config: Config,
        switchNightMode: Boolean = true,
        notify: Boolean = true
    ) {
        try {
            clearUsableBgImageCache()
            if (needClearImg) {
                needClearImg = false
                clearBg(context)
            }
            val primary = config.primaryColor.toColorInt()
            val accent = config.accentColor.toColorInt()
            val background = config.backgroundColor.toColorInt()
            val bBackground = config.bottomBackground.toColorInt()
            val isNightTheme = config.isNightTheme
            val backgroundPath = config.backgroundImgPath
            val backgroundCrop = normalizeBackgroundCrop(config.backgroundImgCrop)
            val bookInfoBackgroundPath = config.bookInfoBackgroundImgPath
            val panelBackgroundPath = config.panelBackgroundImgPath
            val panelBackgroundScaleType = config.panelBackgroundScaleType?.takeIf {
                it == PANEL_BG_CROP || it == PANEL_BG_FIT || it == PANEL_BG_NINE_SLICE
            } ?: PANEL_BG_CROP
            val panelBorderColor = config.panelBorderColor?.takeIf { it.isNotBlank() }
            val panelBorderAlpha = config.panelBorderAlpha?.coerceIn(0, 100) ?: 100
            config.uiCornerScale?.let {
                context.putPrefString(ThemeRuntimeKeys.uiCornerScale(isNightTheme), it.coerceIn(0f, 3f).toPlainScale())
            }
            config.uiLayoutAlpha?.let {
                context.putPrefInt(ThemeRuntimeKeys.uiLayoutAlpha(isNightTheme), it.coerceIn(0, 100))
            }
            config.dialogAlpha?.let {
                context.putPrefInt(ThemeRuntimeKeys.dialogAlpha(isNightTheme), it.coerceIn(0, 100))
            }
            config.searchFieldAlpha?.let {
                context.putPrefInt(
                    ThemeRuntimeKeys.searchFieldAlpha(isNightTheme), it.coerceIn(0, 100)
                )
            }
            config.inputFieldAlpha?.let {
                context.putPrefInt(
                    ThemeRuntimeKeys.inputFieldAlpha(isNightTheme), it.coerceIn(0, 100)
                )
            }
            config.menuAlpha?.let {
                context.putPrefInt(ThemeRuntimeKeys.menuAlpha(isNightTheme), it.coerceIn(0, 100))
            }
            config.dialogFontScale?.let {
                context.putPrefString(
                    ThemeRuntimeKeys.dialogFontScale(isNightTheme),
                    it.coerceIn(0.6f, 2f).toPlainScale()
                )
            }
            // 语义 token：显式字段优先，缺省时用 token 推导，再缺省则清掉旧值，
            // 避免从带自定义卡片的主题切到普通主题时残留上一套颜色。
            applyTokenColors(context, config)
            applyReaderTokens(config)
            config.cardCorner?.let {
                context.putPrefInt(PreferKey.cardCorner, it)
            }
            config.cardPaddingH?.let {
                context.putPrefInt(PreferKey.cardPaddingH, it)
            }
            config.cardPaddingV?.let {
                context.putPrefInt(PreferKey.cardPaddingV, it)
            }
            config.dialogBlur?.let {
                context.putPrefInt(PreferKey.dialogBlur, it)
            }
            config.menuBlur?.let {
                context.putPrefInt(PreferKey.menuBlur, it)
            }
            config.cardBorder?.let {
                context.putPrefBoolean(PreferKey.cardBorder, it)
            }
            config.searchBorder?.let {
                context.putPrefBoolean(PreferKey.searchBorder, it)
            }
            config.switchBorder?.let {
                context.putPrefBoolean(PreferKey.switchBorder, it)
            }
            config.tabBorder?.let {
                context.putPrefBoolean(PreferKey.tabBorder, it)
            }
            config.cardBackgroundImgPath?.let {
                context.putPrefString(PreferKey.cardBackgroundImgPath, it)
            }
            applyExtendedInterfaceEffects(context, config)
            config.uiCornerSearchFollow?.let {
                context.putPrefBoolean(ThemeRuntimeKeys.uiCornerSearchFollow(isNightTheme), it)
            }
            config.uiCornerReplyFollow?.let {
                context.putPrefBoolean(ThemeRuntimeKeys.uiCornerReplyFollow(isNightTheme), it)
            }
            config.fontScale?.let {
                context.putPrefInt(ThemeRuntimeKeys.fontScale(isNightTheme), it.coerceIn(0, 16))
            }
            context.putPrefString(ThemeRuntimeKeys.uiFontPath(isNightTheme), config.uiFontPath.orEmpty())
            context.putPrefString(ThemeRuntimeKeys.titleFontPath(isNightTheme), config.titleFontPath.orEmpty())
            applyFontColorPrefs(context, config)
            if (backgroundPath != null && backgroundPath.startsWith("http")) {
                val fileRoot = context.externalFiles
                val preferenceKey = if (isNightTheme) {
                    PreferKey.bgImageN
                } else {
                    PreferKey.bgImage
                }
                val name = getUrlToFile(backgroundPath)
                val fileFold = File(fileRoot, preferenceKey)
                if (!fileFold.exists()) {
                    fileFold.mkdirs()
                }
                val fileImg = File(fileFold, name)
                if (!isUsableThemeImage(fileImg)) {
                    if (fileImg.exists()) {
                        fileImg.delete()
                        clearUsableBgImageCache()
                    }
                    appCtx.toastOnUi(R.string.theme_background_downloading)
                    Coroutine.async {
                        downloadThemeBackground(backgroundPath, fileImg)
                    }.onSuccess { downloaded ->
                        if (downloaded) {
                            appCtx.toastOnUi(R.string.theme_background_downloaded)
                            if (notify) {
                                postEvent(EventBus.MAIN_THEME_BACKGROUND_CHANGED, isNightTheme)
                                postEvent(EventBus.RECREATE, "")
                            }
                        }
                    }.onError {
                        appCtx.toastOnUi(it.localizedMessage)
                    }
                }
            }
            val backgroundBlur = config.backgroundImgBlur
            if (isNightTheme) {
                context.putPrefString(PreferKey.dNThemeName, config.themeName)
                context.putPrefInt(PreferKey.cNPrimary, primary)
                context.putPrefInt(PreferKey.cNAccent, accent)
                context.putPrefInt(PreferKey.cNBackground, background)
                context.putPrefInt(PreferKey.cNBBackground, bBackground)
                context.putPrefBoolean(PreferKey.tNavBarN, true)
                context.putPrefString(PreferKey.bgImageN, backgroundPath)
                context.putPrefInt(PreferKey.bgImageNBlurring, backgroundBlur)
                context.putPrefString(PreferKey.bgImageNCrop, backgroundCrop.orEmpty())
                context.putPrefString(PreferKey.bookInfoBgImageN, bookInfoBackgroundPath)
                context.putPrefString(PreferKey.panelBgImageN, panelBackgroundPath)
                context.putPrefString(PreferKey.panelBgScaleTypeN, panelBackgroundScaleType)
                context.putPrefString(PreferKey.panelNineSliceLeftN, (config.panelNineSliceLeft ?: 0.333f).toString())
                context.putPrefString(PreferKey.panelNineSliceRightN, (config.panelNineSliceRight ?: 0.333f).toString())
                context.putPrefString(PreferKey.panelNineSliceTopN, (config.panelNineSliceTop ?: 0.333f).toString())
                context.putPrefString(PreferKey.panelNineSliceBottomN, (config.panelNineSliceBottom ?: 0.333f).toString())
                context.putPrefString(PreferKey.panelNineSliceStretchN, config.panelNineSliceStretch ?: "all")
                context.putPrefString(PreferKey.panelBorderColorN, panelBorderColor.orEmpty())
                context.putPrefInt(PreferKey.panelBorderAlphaN, panelBorderAlpha)
            } else {
                context.putPrefString(PreferKey.dThemeName, config.themeName)
                context.putPrefInt(PreferKey.cPrimary, primary)
                context.putPrefInt(PreferKey.cAccent, accent)
                context.putPrefInt(PreferKey.cBackground, background)
                context.putPrefInt(PreferKey.cBBackground, bBackground)
                context.putPrefBoolean(PreferKey.tNavBar, true)
                context.putPrefString(PreferKey.bgImage, backgroundPath)
                context.putPrefInt(PreferKey.bgImageBlurring, backgroundBlur)
                context.putPrefString(PreferKey.bgImageCrop, backgroundCrop.orEmpty())
                context.putPrefString(PreferKey.bookInfoBgImage, bookInfoBackgroundPath)
                context.putPrefString(PreferKey.panelBgImage, panelBackgroundPath)
                context.putPrefString(PreferKey.panelBgScaleType, panelBackgroundScaleType)
                context.putPrefString(PreferKey.panelNineSliceLeft, (config.panelNineSliceLeft ?: 0.333f).toString())
                context.putPrefString(PreferKey.panelNineSliceRight, (config.panelNineSliceRight ?: 0.333f).toString())
                context.putPrefString(PreferKey.panelNineSliceTop, (config.panelNineSliceTop ?: 0.333f).toString())
                context.putPrefString(PreferKey.panelNineSliceBottom, (config.panelNineSliceBottom ?: 0.333f).toString())
                context.putPrefString(PreferKey.panelNineSliceStretch, config.panelNineSliceStretch ?: "all")
                context.putPrefString(PreferKey.panelBorderColor, panelBorderColor.orEmpty())
                context.putPrefInt(PreferKey.panelBorderAlpha, panelBorderAlpha)
            }
            if (switchNightMode) {
                AppConfig.isNightTheme = isNightTheme
            }
            if (!notify) {
                return
            }
            if (switchNightMode) {
                applyDayNight(context)
            } else {
                applyTheme(context)
                BookCover.upDefaultCover()
                postEvent(EventBus.MAIN_THEME_BACKGROUND_CHANGED, isNightTheme)
                postEvent(EventBus.RECREATE, "")
            }
        } catch (e: Exception) {
            AppLog.put("璁剧疆涓婚鍑洪敊\n$e", e, true)
        }
    }

    fun getDurConfig(context: Context): Config {
        val isNight = AppConfig.isNightTheme
        val name = if (isNight) {
            context.getPrefString(PreferKey.dNThemeName) ?: ""
        } else {
            context.getPrefString(PreferKey.dThemeName) ?: ""
        }
        return if (isNight) {
            getNightTheme(context, name)
        } else {
            getDayTheme(context, name)
        }
    }

    fun getThemeConfig(context: Context, isNightTheme: Boolean): Config {
        val name = if (isNightTheme) {
            context.getPrefString(PreferKey.dNThemeName) ?: ""
        } else {
            context.getPrefString(PreferKey.dThemeName) ?: ""
        }
        return if (isNightTheme) {
            getNightTheme(context, name)
        } else {
            getDayTheme(context, name)
        }
    }

    private fun Context.themeUiCornerScale(isNightTheme: Boolean): Float {
        return getPrefString(ThemeRuntimeKeys.uiCornerScale(isNightTheme), "1")
            ?.toFloatOrNull()
            ?.coerceIn(0f, 3f)
            ?: 1f
    }

    private fun Context.themeUiLayoutAlpha(isNightTheme: Boolean): Int {
        return getPrefInt(
            ThemeRuntimeKeys.uiLayoutAlpha(isNightTheme),
            getPrefInt(PreferKey.uiCornerEffectLevel, 100)
        ).coerceIn(0, 100)
    }

    private fun Context.themeDialogAlpha(isNightTheme: Boolean): Int {
        return getPrefInt(ThemeRuntimeKeys.dialogAlpha(isNightTheme), 100).coerceIn(0, 100)
    }

    private fun Context.themeAlphaOrDefault(key: String): Int {
        return getPrefInt(key, 100).coerceIn(0, 100)
    }

    private fun Context.themeDialogFontScale(isNightTheme: Boolean): Float {
        return getPrefString(ThemeRuntimeKeys.dialogFontScale(isNightTheme), "1")
            ?.toFloatOrNull()
            ?.coerceIn(0.6f, 2f)
            ?: 1f
    }

    private fun Context.themeUiCornerSearchFollow(isNightTheme: Boolean): Boolean {
        return getPrefBoolean(ThemeRuntimeKeys.uiCornerSearchFollow(isNightTheme), false)
    }

    private fun Context.themeUiCornerReplyFollow(isNightTheme: Boolean): Boolean {
        return getPrefBoolean(ThemeRuntimeKeys.uiCornerReplyFollow(isNightTheme), false)
    }

    private fun getDayTheme(context: Context, name: String): Config {
        val primary =
            context.getPrefInt(PreferKey.cPrimary, context.getCompatColor(R.color.md_brown_500))
        val accent =
            context.getPrefInt(PreferKey.cAccent, context.getCompatColor(R.color.md_red_600))
        val background =
            context.getPrefInt(PreferKey.cBackground, context.getCompatColor(R.color.md_grey_100))
        val bBackground =
            context.getPrefInt(PreferKey.cBBackground, context.getCompatColor(R.color.md_grey_200))
        val bgImgPath =
            context.getPrefString(PreferKey.bgImage)
        val bgImgBlur =
            context.getPrefInt(PreferKey.bgImageBlurring, 0)
        val bgImgCrop =
            context.getPrefString(PreferKey.bgImageCrop)
        val bookInfoBgImgPath =
            context.getPrefString(PreferKey.bookInfoBgImage)
        val panelBgImgPath =
            context.getPrefString(PreferKey.panelBgImage)
        val panelBgScaleType =
            context.getPrefString(PreferKey.panelBgScaleType) ?: PANEL_BG_CROP
        val panelBorderColor =
            context.getPrefString(PreferKey.panelBorderColor)
        val panelBorderAlpha =
            context.getPrefInt(PreferKey.panelBorderAlpha, 100)
        val stored = configList.firstOrNull {
            it.themeName == name && !it.isNightTheme
        }

        return mergeStoredThemeAssets(
            Config(
                themeName = name,
                isNightTheme = false,
                primaryColor = "#${primary.hexString}",
                accentColor = "#${accent.hexString}",
                backgroundColor = "#${background.hexString}",
                bottomBackground = "#${bBackground.hexString}",
                transparentNavBar = true,
                backgroundImgPath = bgImgPath,
                backgroundImgBlur = bgImgBlur,
                backgroundImgCrop = bgImgCrop,
                bookInfoBackgroundImgPath = bookInfoBgImgPath,
                panelBackgroundImgPath = panelBgImgPath,
                panelBackgroundScaleType = panelBgScaleType,
                panelBorderColor = panelBorderColor,
                panelBorderAlpha = panelBorderAlpha,
                uiCornerScale = stored?.uiCornerScale ?: context.themeUiCornerScale(false),
                uiLayoutAlpha = stored?.uiLayoutAlpha ?: context.themeUiLayoutAlpha(false),
                dialogAlpha = stored?.dialogAlpha ?: context.themeDialogAlpha(false),
        searchFieldAlpha = stored?.searchFieldAlpha ?: context.themeAlphaOrDefault(
            ThemeRuntimeKeys.searchFieldAlpha(false)
        ),
        inputFieldAlpha = stored?.inputFieldAlpha ?: context.themeAlphaOrDefault(
            ThemeRuntimeKeys.inputFieldAlpha(false)
        ),
        menuAlpha = stored?.menuAlpha ?: context.themeAlphaOrDefault(
            ThemeRuntimeKeys.menuAlpha(false)
        ),
                dialogFontScale = stored?.dialogFontScale ?: context.themeDialogFontScale(false),
                uiSecondTextColor = stored?.uiSecondTextColor ?: context.getPrefString(ThemeRuntimeKeys.uiSecondTextColor(false) )?.takeIf { it.isNotBlank() },
                themeDividerColor = stored?.themeDividerColor ?: context.getPrefString(ThemeRuntimeKeys.themeDividerColor(false) )?.takeIf { it.isNotBlank() },
                themeDialogBgColor = stored?.themeDialogBgColor ?: context.getPrefString(ThemeRuntimeKeys.themeDialogBgColor(false) )?.takeIf { it.isNotBlank() },
                themeMenuBgColor = stored?.themeMenuBgColor ?: context.getPrefString(ThemeRuntimeKeys.themeMenuBgColor(false) )?.takeIf { it.isNotBlank() },
                cardTextColor = stored?.cardTextColor ?: context.getPrefString(ThemeRuntimeKeys.cardTextColor(false) )?.takeIf { it.isNotBlank() },
                inputBgColor = stored?.inputBgColor ?: context.getPrefString(ThemeRuntimeKeys.inputBgColor(false) )?.takeIf { it.isNotBlank() },
                inputBorderColor = stored?.inputBorderColor ?: context.getPrefString(ThemeRuntimeKeys.inputBorderColor(false) )?.takeIf { it.isNotBlank() },
                cardCorner = stored?.cardCorner ?: context.getPrefInt(PreferKey.cardCorner, -1),
                cardPaddingH = stored?.cardPaddingH ?: context.getPrefInt(PreferKey.cardPaddingH, -1),
                cardPaddingV = stored?.cardPaddingV ?: context.getPrefInt(PreferKey.cardPaddingV, -1),
                dialogBlur = stored?.dialogBlur ?: context.getPrefInt(PreferKey.dialogBlur, 0),
                menuBlur = stored?.menuBlur ?: context.getPrefInt(PreferKey.menuBlur, 0),
                cardBorder = stored?.cardBorder ?: context.getPrefBoolean(PreferKey.cardBorder, false),
                searchBorder = stored?.searchBorder ?: context.getPrefBoolean(PreferKey.searchBorder, false),
                switchBorder = stored?.switchBorder ?: context.getPrefBoolean(PreferKey.switchBorder, false),
                tabBorder = stored?.tabBorder ?: context.getPrefBoolean(PreferKey.tabBorder, false),
                cardBackgroundImgPath = stored?.cardBackgroundImgPath ?: context.getPrefString(PreferKey.cardBackgroundImgPath),
                uiCornerSearchFollow = stored?.uiCornerSearchFollow ?: context.themeUiCornerSearchFollow(false),
                uiCornerReplyFollow = stored?.uiCornerReplyFollow ?: context.themeUiCornerReplyFollow(false),
                fontScale = stored?.fontScale ?: context.getPrefInt(ThemeRuntimeKeys.fontScale(false), 0),
                uiFontPath = stored?.uiFontPath ?: context.getPrefString(ThemeRuntimeKeys.uiFontPath(false)).orEmpty(),
                titleFontPath = stored?.titleFontPath ?: context.getPrefString(ThemeRuntimeKeys.titleFontPath(false)).orEmpty(),
                uiFontColor = stored?.uiFontColor ?: context.getPrefString(ThemeRuntimeKeys.uiFontColor(false)).orEmpty()
                    .takeIf { it.isNotBlank() } ?: defaultThemeTextColorHex(false),
                titleFontColor = stored?.titleFontColor ?: context.getPrefString(ThemeRuntimeKeys.titleFontColor(false)).orEmpty()
                    .takeIf { it.isNotBlank() } ?: defaultThemeTextColorHex(false),
                tokens = stored?.tokens
            )
        )
    }

    fun saveDayTheme(context: Context, name: String) {
        val config = getDayTheme(context, name)
        addConfig(config)
    }

    private fun getNightTheme(context: Context, name: String): Config {
        val primary =
            context.getPrefInt(
                PreferKey.cNPrimary,
                context.getCompatColor(R.color.md_blue_grey_600)
            )
        val accent =
            context.getPrefInt(
                PreferKey.cNAccent,
                context.getCompatColor(R.color.md_deep_orange_800)
            )
        val background =
            context.getPrefInt(PreferKey.cNBackground, context.getCompatColor(R.color.md_grey_900))
        val bBackground =
            context.getPrefInt(PreferKey.cNBBackground, context.getCompatColor(R.color.md_grey_850))
        val bgImgPath =
            context.getPrefString(PreferKey.bgImageN)
        val bgImgBlur =
            context.getPrefInt(PreferKey.bgImageNBlurring, 0)
        val bgImgCrop =
            context.getPrefString(PreferKey.bgImageNCrop)
        val bookInfoBgImgPath =
            context.getPrefString(PreferKey.bookInfoBgImageN)
        val panelBgImgPath =
            context.getPrefString(PreferKey.panelBgImageN)
        val panelBgScaleType =
            context.getPrefString(PreferKey.panelBgScaleTypeN) ?: PANEL_BG_CROP
        val panelBorderColor =
            context.getPrefString(PreferKey.panelBorderColorN)
        val panelBorderAlpha =
            context.getPrefInt(PreferKey.panelBorderAlphaN, 100)
        val stored = configList.firstOrNull {
            it.themeName == name && it.isNightTheme
        }
        return mergeStoredThemeAssets(
            Config(
                themeName = name,
                isNightTheme = true,
                primaryColor = "#${primary.hexString}",
                accentColor = "#${accent.hexString}",
                backgroundColor = "#${background.hexString}",
                bottomBackground = "#${bBackground.hexString}",
                transparentNavBar = true,
                backgroundImgPath = bgImgPath,
                backgroundImgBlur = bgImgBlur,
                backgroundImgCrop = bgImgCrop,
                bookInfoBackgroundImgPath = bookInfoBgImgPath,
                panelBackgroundImgPath = panelBgImgPath,
                panelBackgroundScaleType = panelBgScaleType,
                panelBorderColor = panelBorderColor,
                panelBorderAlpha = panelBorderAlpha,
                uiCornerScale = stored?.uiCornerScale ?: context.themeUiCornerScale(true),
                uiLayoutAlpha = stored?.uiLayoutAlpha ?: context.themeUiLayoutAlpha(true),
                dialogAlpha = stored?.dialogAlpha ?: context.themeDialogAlpha(true),
                dialogFontScale = stored?.dialogFontScale ?: context.themeDialogFontScale(true),
                uiSecondTextColor = stored?.uiSecondTextColor ?: context.getPrefString(ThemeRuntimeKeys.uiSecondTextColor(true) )?.takeIf { it.isNotBlank() },
                themeDividerColor = stored?.themeDividerColor ?: context.getPrefString(ThemeRuntimeKeys.themeDividerColor(true) )?.takeIf { it.isNotBlank() },
                themeDialogBgColor = stored?.themeDialogBgColor ?: context.getPrefString(ThemeRuntimeKeys.themeDialogBgColor(true) )?.takeIf { it.isNotBlank() },
                themeMenuBgColor = stored?.themeMenuBgColor ?: context.getPrefString(ThemeRuntimeKeys.themeMenuBgColor(true) )?.takeIf { it.isNotBlank() },
                cardTextColor = stored?.cardTextColor ?: context.getPrefString(ThemeRuntimeKeys.cardTextColor(true) )?.takeIf { it.isNotBlank() },
                inputBgColor = stored?.inputBgColor ?: context.getPrefString(ThemeRuntimeKeys.inputBgColor(true) )?.takeIf { it.isNotBlank() },
                inputBorderColor = stored?.inputBorderColor ?: context.getPrefString(ThemeRuntimeKeys.inputBorderColor(true) )?.takeIf { it.isNotBlank() },
                cardCorner = stored?.cardCorner ?: context.getPrefInt(PreferKey.cardCorner, -1),
                cardPaddingH = stored?.cardPaddingH ?: context.getPrefInt(PreferKey.cardPaddingH, -1),
                cardPaddingV = stored?.cardPaddingV ?: context.getPrefInt(PreferKey.cardPaddingV, -1),
                dialogBlur = stored?.dialogBlur ?: context.getPrefInt(PreferKey.dialogBlur, 0),
                menuBlur = stored?.menuBlur ?: context.getPrefInt(PreferKey.menuBlur, 0),
                cardBorder = stored?.cardBorder ?: context.getPrefBoolean(PreferKey.cardBorder, false),
                searchBorder = stored?.searchBorder ?: context.getPrefBoolean(PreferKey.searchBorder, false),
                switchBorder = stored?.switchBorder ?: context.getPrefBoolean(PreferKey.switchBorder, false),
                tabBorder = stored?.tabBorder ?: context.getPrefBoolean(PreferKey.tabBorder, false),
                cardBackgroundImgPath = stored?.cardBackgroundImgPath ?: context.getPrefString(PreferKey.cardBackgroundImgPath),
                uiCornerSearchFollow = stored?.uiCornerSearchFollow ?: context.themeUiCornerSearchFollow(true),
                uiCornerReplyFollow = stored?.uiCornerReplyFollow ?: context.themeUiCornerReplyFollow(true),
                fontScale = stored?.fontScale ?: context.getPrefInt(ThemeRuntimeKeys.fontScale(true), 0),
                uiFontPath = stored?.uiFontPath ?: context.getPrefString(ThemeRuntimeKeys.uiFontPath(true)).orEmpty(),
                titleFontPath = stored?.titleFontPath ?: context.getPrefString(ThemeRuntimeKeys.titleFontPath(true)).orEmpty(),
                uiFontColor = stored?.uiFontColor ?: context.getPrefString(ThemeRuntimeKeys.uiFontColor(true)).orEmpty()
                    .takeIf { it.isNotBlank() } ?: defaultThemeTextColorHex(true),
                titleFontColor = stored?.titleFontColor ?: context.getPrefString(ThemeRuntimeKeys.titleFontColor(true)).orEmpty()
                    .takeIf { it.isNotBlank() } ?: defaultThemeTextColorHex(true),
                tokens = stored?.tokens
            )
        )
    }

    private fun mergeStoredThemeAssets(config: Config): Config {
        if (config.themeName.isBlank()) return config
        val stored = configList.firstOrNull {
            it.themeName == config.themeName && it.isNightTheme == config.isNightTheme
        } ?: return config
        return config.copy(
            backgroundImgPath = preferThemeAsset(config.backgroundImgPath, stored.backgroundImgPath),
            bookInfoBackgroundImgPath = preferThemeAsset(
                config.bookInfoBackgroundImgPath,
                stored.bookInfoBackgroundImgPath
            ),
            panelBackgroundImgPath = preferThemeAsset(
                config.panelBackgroundImgPath,
                stored.panelBackgroundImgPath
            ),
            panelBackgroundScaleType = config.panelBackgroundScaleType ?: stored.panelBackgroundScaleType,
            panelBorderColor = config.panelBorderColor ?: stored.panelBorderColor,
            panelBorderAlpha = config.panelBorderAlpha ?: stored.panelBorderAlpha,
            backgroundImgBlur = if (config.backgroundImgPath.isNullOrBlank() && !stored.backgroundImgPath.isNullOrBlank()) {
                stored.backgroundImgBlur
            } else {
                config.backgroundImgBlur
            },
            backgroundImgCrop = if (config.backgroundImgPath.isNullOrBlank() && !stored.backgroundImgPath.isNullOrBlank()) {
                stored.backgroundImgCrop
            } else {
                normalizeBackgroundCrop(config.backgroundImgCrop) ?: stored.backgroundImgCrop
            },
            uiCornerScale = config.uiCornerScale ?: stored.uiCornerScale,
            uiLayoutAlpha = config.uiLayoutAlpha ?: stored.uiLayoutAlpha,
            dialogAlpha = config.dialogAlpha ?: stored.dialogAlpha,
        searchFieldAlpha = config.searchFieldAlpha ?: stored.searchFieldAlpha,
        inputFieldAlpha = config.inputFieldAlpha ?: stored.inputFieldAlpha,
        menuAlpha = config.menuAlpha ?: stored.menuAlpha,
            dialogFontScale = config.dialogFontScale ?: stored.dialogFontScale,
            uiSecondTextColor = config.uiSecondTextColor ?: stored.uiSecondTextColor,
            themeDividerColor = config.themeDividerColor ?: stored.themeDividerColor,
            themeDialogBgColor = config.themeDialogBgColor ?: stored.themeDialogBgColor,
            themeMenuBgColor = config.themeMenuBgColor ?: stored.themeMenuBgColor,
            cardTextColor = config.cardTextColor ?: stored.cardTextColor,
            inputBgColor = config.inputBgColor ?: stored.inputBgColor,
            inputBorderColor = config.inputBorderColor ?: stored.inputBorderColor,
            cardCorner = config.cardCorner ?: stored.cardCorner,
            cardPaddingH = config.cardPaddingH ?: stored.cardPaddingH,
            cardPaddingV = config.cardPaddingV ?: stored.cardPaddingV,
            dialogBlur = config.dialogBlur ?: stored.dialogBlur,
            menuBlur = config.menuBlur ?: stored.menuBlur,
            cardBorder = config.cardBorder ?: stored.cardBorder,
            searchBorder = config.searchBorder ?: stored.searchBorder,
            switchBorder = config.switchBorder ?: stored.switchBorder,
            tabBorder = config.tabBorder ?: stored.tabBorder,
            cardBackgroundImgPath = config.cardBackgroundImgPath ?: stored.cardBackgroundImgPath,
            cardColor = config.cardColor,
            mutedColor = config.mutedColor,
            searchFieldBackgroundColor = config.searchFieldBackgroundColor,
            tabBackgroundColor = config.tabBackgroundColor,
            shelfColor = config.shelfColor,
            cardShadow = config.cardShadow,
            cardBackgroundBlur = config.cardBackgroundBlur,
            uiCornerSearchFollow = config.uiCornerSearchFollow ?: stored.uiCornerSearchFollow,
            uiCornerReplyFollow = config.uiCornerReplyFollow ?: stored.uiCornerReplyFollow,
            fontScale = config.fontScale ?: stored.fontScale,
            uiFontPath = config.uiFontPath ?: stored.uiFontPath,
            titleFontPath = config.titleFontPath ?: stored.titleFontPath,
            uiFontColor = config.uiFontColor ?: stored.uiFontColor,
            titleFontColor = config.titleFontColor ?: stored.titleFontColor
        )
    }

    private fun preferThemeAsset(current: String?, fallback: String?): String? {
        if (current != null) {
            if (current.isBlank()) return current
            if (current.startsWith("http", ignoreCase = true)) return current
            if (isReadableThemeFile(current)) return current
        }
        return fallback?.takeIf {
            it.startsWith("http", ignoreCase = true) || isReadableThemeFile(it)
        }
    }

    fun normalizeBackgroundCrop(value: String?): String? {
        val parts = value
            ?.split(',', '|', ';')
            ?.mapNotNull { it.trim().toFloatOrNull()?.coerceIn(0f, 1f) }
            ?: return null
        if (parts.size != 4) return null
        val (left, top, right, bottom) = parts
        if (right <= left || bottom <= top) return null
        return parts.joinToString(",") { crop ->
            String.format(Locale.US, "%.6f", crop).trimEnd('0').trimEnd('.')
        }
    }

    /**
     * 写入语义 token 派生的界面色。
     *
     * 优先级：Config 里的显式字段 > token 推导值 > 清空（回到资源默认）。
     * 旧主题没有 tokens，行为与之前一致：只有显式字段会写。
     */
    private fun applyTokenColors(context: Context, config: Config) {
        val isNightTheme = config.isNightTheme
        val tokens = config.resolvedTokens()
        context.putOrClearThemeColor(ThemeRuntimeKeys.themeCardColor(isNightTheme), config.cardColor ?: tokens?.card)
        context.putOrClearThemeColor(ThemeRuntimeKeys.themeMutedColor(isNightTheme), config.mutedColor ?: tokens?.muted)
        context.putOrClearThemeColor(
            ThemeRuntimeKeys.themeSearchFieldBackgroundColor(isNightTheme),
            config.searchFieldBackgroundColor ?: tokens?.muted
        )
        context.putOrClearThemeColor(
            ThemeRuntimeKeys.themeTabBackgroundColor(isNightTheme),
            config.tabBackgroundColor ?: tokens?.muted
        )
        context.putOrClearThemeColor(
            ThemeRuntimeKeys.themeShelfColor(isNightTheme),
            config.shelfColor ?: tokens?.background
        )
        context.putOrClearThemeColor(
            ThemeRuntimeKeys.uiSecondTextColor(isNightTheme),
            config.uiSecondTextColor ?: tokens?.mutedForeground
        )
        context.putOrClearThemeColor(
            ThemeRuntimeKeys.themeDividerColor(isNightTheme),
            config.themeDividerColor ?: tokens?.border
        )
        context.putOrClearThemeColor(
            ThemeRuntimeKeys.themeDialogBgColor(isNightTheme),
            config.themeDialogBgColor ?: tokens?.card
        )
        context.putOrClearThemeColor(
            ThemeRuntimeKeys.themeMenuBgColor(isNightTheme),
            config.themeMenuBgColor ?: tokens?.card
        )
        context.putOrClearThemeColor(
            ThemeRuntimeKeys.cardTextColor(isNightTheme),
            config.cardTextColor ?: tokens?.foreground
        )
        context.putOrClearThemeColor(
            ThemeRuntimeKeys.inputBgColor(isNightTheme),
            config.inputBgColor ?: tokens?.muted
        )
        context.putOrClearThemeColor(
            ThemeRuntimeKeys.inputBorderColor(isNightTheme),
            config.inputBorderColor ?: tokens?.border
        )
    }

    /**
     * 阅读页 token：只有主题**显式声明** reader / readerText 才接管阅读页颜色；
     * 推导出来的值不接管，避免每个 token 主题都把阅读页刷成界面底色。
     */
    private fun applyReaderTokens(config: Config) {
        val declared = config.tokens?.normalized()?.takeUnless { it.isEmpty() }
        val readerBg = declared?.reader?.let { runCatching { it.toColorInt() }.getOrNull() }
        val readerText = declared?.readerText?.let { runCatching { it.toColorInt() }.getOrNull() }
        ReadBookConfig.setThemeTokenOverride(readerBg, readerText)
    }

    private fun applyExtendedInterfaceEffects(context: Context, config: Config) {
        val isNightTheme = config.isNightTheme
        config.cardShadow?.let {
            context.putPrefInt(ThemeRuntimeKeys.themeCardShadow(isNightTheme), it.coerceIn(0, 24))
        } ?: context.removePref(ThemeRuntimeKeys.themeCardShadow(isNightTheme))
        config.cardBackgroundBlur?.let {
            context.putPrefInt(ThemeRuntimeKeys.themeCardBackgroundBlur(isNightTheme), (it * 10f).toInt().coerceIn(0, 250))
        } ?: context.removePref(ThemeRuntimeKeys.themeCardBackgroundBlur(isNightTheme))
    }

    private fun Context.putOrClearThemeColor(key: String, value: String?) {
        val normalized = value?.takeIf { it.isNotBlank() }
        if (normalized == null) {
            removePref(key)
        } else {
            putPrefString(key, normalized)
        }
    }

    private fun isReadableThemeFile(path: String): Boolean {
        val file = File(path)
        if (!file.isFile) return false
        if (isOtherAppExternalDataPath(path)) return false
        return runCatching {
            FileInputStream(file).use { true }
        }.getOrDefault(false)
    }

    private fun isUsableThemeImage(file: File, isNinePatchOverride: Boolean? = null): Boolean {
        if (!file.isFile || file.length() <= 0L || file.length() > MAX_REMOTE_BACKGROUND_BYTES) {
            return false
        }
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching false
            val pixels = bounds.outWidth.toLong() * bounds.outHeight.toLong()
            val isNinePatch = isNinePatchOverride
                ?: file.name.endsWith(".9.png", ignoreCase = true)
            if (isNinePatch) {
                if (bounds.outWidth > MAX_NINE_PATCH_DIMENSION ||
                    bounds.outHeight > MAX_NINE_PATCH_DIMENSION ||
                    pixels > MAX_NINE_PATCH_BACKGROUND_PIXELS
                ) {
                    return@runCatching false
                }
            } else if (pixels > MAX_REMOTE_BACKGROUND_PIXELS) {
                return@runCatching false
            }

            var sampleSize = 1
            while ((bounds.outWidth / sampleSize).toLong() *
                (bounds.outHeight / sampleSize).toLong() > VALIDATION_DECODE_PIXELS
            ) {
                sampleSize *= 2
            }
            val decoded = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            ) ?: return@runCatching false
            decoded.recycle()
            true
        }.getOrDefault(false)
    }

    private suspend fun downloadThemeBackground(url: String, target: File): Boolean {
        val mutex = backgroundDownloadLocks.getOrPut(target.absolutePath) { Mutex() }
        mutex.lock()
        try {
            if (isUsableThemeImage(target)) return false
            check(!target.exists() || target.delete()) { "failed to remove invalid theme background" }
            target.parentFile?.mkdirs()
            target.parentFile?.listFiles { file ->
                file.name.startsWith(".${target.name}.") && file.name.endsWith(".part")
            }?.forEach(File::delete)
            val temp = File(target.parentFile, ".${target.name}.${System.nanoTime()}.part")
            val isNinePatch = target.name.endsWith(".9.png", ignoreCase = true)
            try {
                okHttpClient.newCallResponse(0) { url(url) }.use { response ->
                    check(response.isSuccessful) { "HTTP ${response.code}" }
                    val contentLength = response.body.contentLength()
                    check(contentLength < 0L || contentLength <= MAX_REMOTE_BACKGROUND_BYTES) {
                        "theme background is too large"
                    }
                    response.body.byteStream().use { input ->
                        temp.outputStream().buffered().use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            var total = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                total += read
                                check(total <= MAX_REMOTE_BACKGROUND_BYTES) {
                                    "theme background is too large"
                                }
                                output.write(buffer, 0, read)
                            }
                            check(contentLength < 0L || total == contentLength) {
                                "incomplete theme background download"
                            }
                        }
                    }
                }
                check(isUsableThemeImage(temp, isNinePatch)) { "invalid theme background image" }
                check(temp.renameTo(target)) { "failed to install theme background" }
                if (!isUsableThemeImage(target, isNinePatch)) {
                    target.delete()
                    error("invalid installed theme background")
                }
                clearUsableBgImageCache()
                return true
            } finally {
                if (temp.exists()) temp.delete()
            }
        } finally {
            mutex.unlock()
        }
    }

    private fun isOtherAppExternalDataPath(path: String): Boolean {
        val marker = "/Android/data/"
        val normalized = path.replace('\\', '/')
        val start = normalized.indexOf(marker, ignoreCase = true)
        if (start < 0) return false
        val packageStart = start + marker.length
        val packageEnd = normalized.indexOf('/', packageStart).takeIf { it >= 0 } ?: normalized.length
        val ownerPackage = normalized.substring(packageStart, packageEnd)
        return ownerPackage.isNotBlank() && ownerPackage != appCtx.packageName
    }

    private fun Float.toPlainScale(): String {
        return if (this % 1f == 0f) {
            this.toInt().toString()
        } else {
            String.format(Locale.US, "%.2f", this).trimEnd('0').trimEnd('.')
        }
    }

    private fun applyFontColorPrefs(context: Context, config: Config) {
        val isNightTheme = config.isNightTheme
        // 文字主要落在主背景、卡片、底部背景上，字体色与这些表面撞色时文字会不可读；
        // 设置了背景图时主背景色被图片遮盖，不参与判断以免误杀
        val tokens = config.resolvedTokens()
        val surfaces = listOfNotNull(
            config.backgroundColor.toSurfaceColorOrNull()
                .takeIf { config.backgroundImgPath.isNullOrBlank() },
            (config.cardColor ?: tokens?.card)?.toSurfaceColorOrNull(),
            (config.mutedColor ?: tokens?.muted)?.toSurfaceColorOrNull(),
            config.bottomBackground.toSurfaceColorOrNull()
        )
        val defaultColor = tokens?.foreground ?: defaultThemeTextColorHex(isNightTheme)
        val uiColor = sanitizeFontColorAgainstSurfaces(
            normalizeThemeColor(config.uiFontColor) ?: defaultColor, isNightTheme, surfaces
        )
        val titleColor = sanitizeFontColorAgainstSurfaces(
            normalizeThemeColor(config.titleFontColor) ?: defaultColor, isNightTheme, surfaces
        )
        context.putPrefString(ThemeRuntimeKeys.uiFontColor(isNightTheme), uiColor)
        context.putPrefString(ThemeRuntimeKeys.titleFontColor(isNightTheme), titleColor)
    }

    private const val MIN_FONT_SURFACE_CONTRAST = 1.3

    private fun String.toSurfaceColorOrNull(): Int? {
        val normalized = normalizeThemeColor(this) ?: return null
        return runCatching { normalized.toColorInt() }.getOrNull()
    }

    private fun sanitizeFontColorAgainstSurfaces(
        colorHex: String,
        isNightTheme: Boolean,
        surfaces: List<Int>
    ): String {
        if (surfaces.isEmpty()) return colorHex
        val color = runCatching { colorHex.toColorInt() }.getOrNull() ?: return colorHex
        if (surfaces.none { fontSurfaceContrast(color, it) < MIN_FONT_SURFACE_CONTRAST }) {
            return colorHex
        }
        // 撞色：在日夜两个默认文字色里选与所有表面最小对比度更高的那个
        val fallbacks = listOf(
            defaultThemeTextColorHex(isNightTheme),
            defaultThemeTextColorHex(!isNightTheme)
        )
        return fallbacks.maxByOrNull { hex ->
            val c = hex.toColorInt()
            surfaces.minOf { fontSurfaceContrast(c, it) }
        } ?: defaultThemeTextColorHex(isNightTheme)
    }

    private fun fontSurfaceContrast(foreground: Int, surface: Int): Double {
        val opaqueSurface = AndroidColorUtils.setAlphaComponent(surface, 255)
        val opaqueForeground = if (Color.alpha(foreground) == 255) {
            foreground
        } else {
            AndroidColorUtils.compositeColors(foreground, opaqueSurface)
        }
        return AndroidColorUtils.calculateContrast(opaqueForeground, opaqueSurface)
    }

    private fun normalizeThemeColor(value: String?): String? {
        val raw = value?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val withoutPrefix = raw
            .removePrefix("#")
            .removePrefix("0x")
            .removePrefix("0X")
        val candidate = if (
            withoutPrefix.length in setOf(6, 8) &&
            withoutPrefix.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
        ) {
            "#$withoutPrefix"
        } else {
            raw
        }
        return kotlin.runCatching {
            "#${candidate.toColorInt().hexString}"
        }.getOrNull()
    }

    private fun ThemeStore.applyUiFontColor(context: Context, isNightTheme: Boolean): ThemeStore {
        val color = normalizeThemeColor(context.getPrefString(ThemeRuntimeKeys.uiFontColor(isNightTheme)))
            ?.toColorInt()
            ?: defaultThemeTextColor(isNightTheme)
        textColorPrimary(color)
        return this
    }

    fun saveNightTheme(context: Context, name: String) {
        val config = getNightTheme(context, name)
        addConfig(config)
    }

    /**
     * 鏇存柊涓婚
     */
    fun applyTheme(context: Context, isNightTheme: Boolean = AppConfig.isNightTheme) = with(context) {
        when {
            AppConfig.isEInkMode -> {
                ThemeStore.editTheme(this)
                    .primaryColor(Color.WHITE)
                    .accentColor(Color.BLACK)
                    .backgroundColor(Color.WHITE)
                    .bottomBackground(Color.WHITE)
                    .transparentNavBar(true)
                    .applyUiFontColor(this, isNightTheme)
                    .apply()
            }

            isNightTheme -> {
                val primary =
                    getPrefInt(PreferKey.cNPrimary, getCompatColor(R.color.md_blue_grey_600))
                val accent =
                    getPrefInt(PreferKey.cNAccent, getCompatColor(R.color.md_deep_orange_800))
                val background =
                    getPrefInt(PreferKey.cNBackground, getCompatColor(R.color.md_grey_900))
                val bBackground =
                    getPrefInt(PreferKey.cNBBackground, getCompatColor(R.color.md_grey_850))
                ThemeStore.editTheme(this)
                    .primaryColor(ColorUtils.withAlpha(primary, 1f))
                    .accentColor(ColorUtils.withAlpha(accent, 1f))
                    .backgroundColor(ColorUtils.withAlpha(background, 1f))
                    .bottomBackground(ColorUtils.withAlpha(bBackground, 1f))
                    .transparentNavBar(true)
                    .applyUiFontColor(this, isNightTheme)
                    .apply()
            }

            else -> {
                val primary =
                    getPrefInt(PreferKey.cPrimary, getCompatColor(R.color.md_brown_500))
                val accent =
                    getPrefInt(PreferKey.cAccent, getCompatColor(R.color.md_red_600))
                val background =
                    getPrefInt(PreferKey.cBackground, getCompatColor(R.color.md_grey_100))
                val bBackground =
                    getPrefInt(PreferKey.cBBackground, getCompatColor(R.color.md_grey_200))
                ThemeStore.editTheme(this)
                    .primaryColor(ColorUtils.withAlpha(primary, 1f))
                    .accentColor(ColorUtils.withAlpha(accent, 1f))
                    .backgroundColor(ColorUtils.withAlpha(background, 1f))
                    .bottomBackground(ColorUtils.withAlpha(bBackground, 1f))
                    .transparentNavBar(true)
                    .applyUiFontColor(this, isNightTheme)
                    .apply()
            }
        }
        Coroutine.async {
            UiCorner.warmPanelBitmap(this@with)
        }
    }

    fun clearBg(context: Context) {
        val (nightConfigs, dayConfigs) = configList.partition { it.isNightTheme }
        val fileRoot = context.externalFiles
        val nightBackgroundImgPaths = nightConfigs.mapNotNull {
            val path = it.backgroundImgPath ?: return@mapNotNull null
            if (path.startsWith("http")) {
                val name = getUrlToFile(path)
                FileUtils.getPath(fileRoot, PreferKey.bgImageN, name)
            } else {
                path
            }
        }
        val dayBackgroundImgPaths = dayConfigs.mapNotNull {
            val path = it.backgroundImgPath ?: return@mapNotNull null
            if (path.startsWith("http")) {
                val name = getUrlToFile(path)
                FileUtils.getPath(fileRoot, PreferKey.bgImage, name)
            } else {
                path
            }
        }
        appCtx.externalFiles.getFile(PreferKey.bgImage).listFiles()?.forEach {
            if (!dayBackgroundImgPaths.contains(it.absolutePath)) {
                it.delete()
            }
        }
        appCtx.externalFiles.getFile(PreferKey.bgImageN).listFiles()?.forEach {
            if (!nightBackgroundImgPaths.contains(it.absolutePath)) {
                it.delete()
            }
        }
    }

    /**
     * 编辑器只回写旧字段：如果同名条目原来声明过 tokens，这里把 token 声明接回来，
     * 避免保存主题包时把 tokens 丢掉。
     */
    internal fun inheritTokens(config: Config): Config {
        if (config.tokens != null) return config
        val stored = configList.firstOrNull {
            it.themeName == config.themeName && it.isNightTheme == config.isNightTheme
        } ?: return config
        val tokens = stored.tokens ?: return config
        return config.copy(tokens = ThemeTokens.fromConfig(config).fillFrom(tokens))
    }

    @Keep
    data class Config(
        var themeName: String,
        var isNightTheme: Boolean,
        var primaryColor: String,
        var accentColor: String,
        var backgroundColor: String,
        var bottomBackground: String,
        var transparentNavBar: Boolean,
        var backgroundImgPath: String?,
        var backgroundImgBlur: Int,
        var backgroundImgCrop: String? = null,
        var bookInfoBackgroundImgPath: String? = null,
        var panelBackgroundImgPath: String? = null,
        var panelBackgroundScaleType: String? = PANEL_BG_CROP,
        /** 9-slice 切片比例（0~1） */
        var panelNineSliceLeft: Float? = null,
        var panelNineSliceRight: Float? = null,
        var panelNineSliceTop: Float? = null,
        var panelNineSliceBottom: Float? = null,
        /** 9-slice 拉伸模式：all / horizontal / vertical */
        var panelNineSliceStretch: String? = null,
        var panelBorderColor: String? = null,
        var panelBorderAlpha: Int? = null,
        var uiCornerScale: Float? = null,
        var uiLayoutAlpha: Int? = null,
        var dialogAlpha: Int? = null,
        var searchFieldAlpha: Int? = null,
        var inputFieldAlpha: Int? = null,
        var menuAlpha: Int? = null,
        var dialogFontScale: Float? = null,
        var uiSecondTextColor: String? = null,
        var themeDividerColor: String? = null,
        var themeDialogBgColor: String? = null,
        var themeMenuBgColor: String? = null,
        var cardTextColor: String? = null,
        var inputBgColor: String? = null,
        var inputBorderColor: String? = null,
        var cardCorner: Int? = null,
        var cardPaddingH: Int? = null,
        var cardPaddingV: Int? = null,
        var dialogBlur: Int? = null,
        var menuBlur: Int? = null,
        var cardBorder: Boolean? = null,
        var searchBorder: Boolean? = null,
        var switchBorder: Boolean? = null,
        var tabBorder: Boolean? = null,
        var cardBackgroundImgPath: String? = null,
        var cardColor: String? = null,
        var mutedColor: String? = null,
        var searchFieldBackgroundColor: String? = null,
        var tabBackgroundColor: String? = null,
        var shelfColor: String? = null,
        var cardShadow: Int? = null,
        var cardBackgroundBlur: Float? = null,
        var uiCornerSearchFollow: Boolean? = null,
        var uiCornerReplyFollow: Boolean? = null,
        var fontScale: Int? = null,
        var uiFontPath: String? = null,
        var titleFontPath: String? = null,
        var uiFontColor: String? = null,
        var titleFontColor: String? = null,
        /**
         * 语义 token（Reeden 同款十键）。null = 旧主题，不启用推导，
         * 保持原有“只有显式字段生效”的行为。
         */
        var tokens: ThemeTokens? = null
    ) {

        /** token 声明经过归一 + 推导后的十个值；未声明 token 时返回 null。 */
        fun resolvedTokens(): ThemeTokens? {
            val declared = tokens?.normalized()?.takeUnless { it.isEmpty() } ?: return null
            val legacy = ThemeTokens.fromConfig(this)
            return declared.fillFrom(legacy).resolved(isNightTheme)
        }

        override fun hashCode(): Int {
            return GSON.toJson(this).hashCode()
        }

        override fun equals(other: Any?): Boolean {
            other ?: return false
            if (other is Config) {
                return other.themeName == themeName
                        && other.isNightTheme == isNightTheme
                        && other.primaryColor == primaryColor
                        && other.accentColor == accentColor
                        && other.backgroundColor == backgroundColor
                        && other.bottomBackground == bottomBackground
                        && other.transparentNavBar == transparentNavBar
                        && other.backgroundImgPath == backgroundImgPath
                        && other.backgroundImgBlur == backgroundImgBlur
                        && other.backgroundImgCrop == backgroundImgCrop
                        && other.bookInfoBackgroundImgPath == bookInfoBackgroundImgPath
                        && other.panelBackgroundImgPath == panelBackgroundImgPath
                        && other.panelBackgroundScaleType == panelBackgroundScaleType
                        && other.panelBorderColor == panelBorderColor
                        && other.panelBorderAlpha == panelBorderAlpha
                        && other.uiCornerScale == uiCornerScale
                        && other.uiLayoutAlpha == uiLayoutAlpha
                        && other.dialogAlpha == dialogAlpha
            && other.searchFieldAlpha == searchFieldAlpha
            && other.inputFieldAlpha == inputFieldAlpha
            && other.menuAlpha == menuAlpha
                        && other.dialogFontScale == dialogFontScale
                        && other.uiSecondTextColor == uiSecondTextColor
                        && other.themeDividerColor == themeDividerColor
                        && other.themeDialogBgColor == themeDialogBgColor
                        && other.themeMenuBgColor == themeMenuBgColor
                        && other.cardTextColor == cardTextColor
                        && other.inputBgColor == inputBgColor
                        && other.inputBorderColor == inputBorderColor
                        && other.cardCorner == cardCorner
                        && other.cardPaddingH == cardPaddingH
                        && other.cardPaddingV == cardPaddingV
                        && other.dialogBlur == dialogBlur
                        && other.menuBlur == menuBlur
                        && other.cardBorder == cardBorder
                        && other.searchBorder == searchBorder
                        && other.switchBorder == switchBorder
                        && other.tabBorder == tabBorder
                        && other.cardBackgroundImgPath == cardBackgroundImgPath
                        && other.cardColor == cardColor
                        && other.mutedColor == mutedColor
                        && other.searchFieldBackgroundColor == searchFieldBackgroundColor
                        && other.tabBackgroundColor == tabBackgroundColor
                        && other.shelfColor == shelfColor
                        && other.cardShadow == cardShadow
                        && other.cardBackgroundBlur == cardBackgroundBlur
                        && other.uiCornerSearchFollow == uiCornerSearchFollow
                        && other.uiCornerReplyFollow == uiCornerReplyFollow
                        && other.fontScale == fontScale
                        && other.uiFontPath == uiFontPath
                        && other.titleFontPath == titleFontPath
                        && other.uiFontColor == uiFontColor
                        && other.titleFontColor == titleFontColor
                        && other.tokens == tokens
            }
            return false
        }

        fun toMap() = mapOf(
            "themeName" to themeName,
            "isNightTheme" to isNightTheme,
            "primaryColor" to primaryColor,
            "accentColor" to accentColor,
            "backgroundColor" to backgroundColor,
            "bottomBackground" to bottomBackground,
            "transparentNavBar" to transparentNavBar,
            "backgroundImgPath" to backgroundImgPath,
            "backgroundImgBlur" to backgroundImgBlur,
            "backgroundImgCrop" to backgroundImgCrop,
            "bookInfoBackgroundImgPath" to bookInfoBackgroundImgPath,
            "panelBackgroundImgPath" to panelBackgroundImgPath,
            "panelBackgroundScaleType" to panelBackgroundScaleType,
            "panelBorderColor" to panelBorderColor,
            "panelBorderAlpha" to panelBorderAlpha,
            "uiCornerScale" to uiCornerScale,
            "uiLayoutAlpha" to uiLayoutAlpha,
            "dialogAlpha" to dialogAlpha,
            "searchFieldAlpha" to searchFieldAlpha,
            "inputFieldAlpha" to inputFieldAlpha,
            "menuAlpha" to menuAlpha,
            "dialogFontScale" to dialogFontScale,
            "uiSecondTextColor" to uiSecondTextColor,
            "themeDividerColor" to themeDividerColor,
            "themeDialogBgColor" to themeDialogBgColor,
            "themeMenuBgColor" to themeMenuBgColor,
            "cardTextColor" to cardTextColor,
            "inputBgColor" to inputBgColor,
            "inputBorderColor" to inputBorderColor,
            "cardCorner" to cardCorner,
            "cardPaddingH" to cardPaddingH,
            "cardPaddingV" to cardPaddingV,
            "dialogBlur" to dialogBlur,
            "menuBlur" to menuBlur,
            "cardBorder" to cardBorder,
            "searchBorder" to searchBorder,
            "switchBorder" to switchBorder,
            "tabBorder" to tabBorder,
            "cardBackgroundImgPath" to cardBackgroundImgPath,
            "cardColor" to cardColor,
            "mutedColor" to mutedColor,
            "searchFieldBackgroundColor" to searchFieldBackgroundColor,
            "tabBackgroundColor" to tabBackgroundColor,
            "shelfColor" to shelfColor,
            "cardShadow" to cardShadow,
            "cardBackgroundBlur" to cardBackgroundBlur,
            "uiCornerSearchFollow" to uiCornerSearchFollow,
            "uiCornerReplyFollow" to uiCornerReplyFollow,
            "fontScale" to fontScale,
            "uiFontPath" to uiFontPath,
            "titleFontPath" to titleFontPath,
            "uiFontColor" to uiFontColor,
            "titleFontColor" to titleFontColor,
            "tokens" to tokens
        )

    }

}
