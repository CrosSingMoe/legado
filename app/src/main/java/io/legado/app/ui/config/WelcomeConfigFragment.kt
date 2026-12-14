package io.legado.app.ui.config

import io.legado.app.help.http.dns.DnsScope
import android.net.Uri
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.SplashProfileStore
import io.legado.app.help.config.SplashProfile
import io.legado.app.help.http.addHeaders
import io.legado.app.help.http.newCallResponse
import io.legado.app.help.http.imageHttpClient as okHttpClient
import io.legado.app.model.BookCover
import io.legado.app.model.analyzeRule.AnalyzeUrl
import io.legado.app.ui.config.compose.ComposeSettingFragment
import io.legado.app.ui.config.compose.SettingActionSpec
import io.legado.app.ui.config.compose.SettingChoiceOption
import io.legado.app.ui.config.compose.SettingChoiceSpec
import io.legado.app.ui.config.compose.SettingPageSpec
import io.legado.app.ui.config.compose.SettingSectionSpec
import io.legado.app.ui.config.compose.SettingSliderSpec
import io.legado.app.ui.config.compose.SettingSwitchSpec
import io.legado.app.ui.file.HandleFileContract
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import io.legado.app.ui.widget.compose.showComposeTextInputDialog
import io.legado.app.utils.FileUtils
import io.legado.app.utils.MD5Utils
import io.legado.app.utils.externalFiles
import io.legado.app.utils.inputStream
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefString
import io.legado.app.utils.readUri
import io.legado.app.utils.removePref
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.launch
import splitties.init.appCtx
import java.io.File
import java.io.FileOutputStream

class WelcomeConfigFragment : ComposeSettingFragment() {

    override val titleRes: Int = R.string.welcome_style

    private val requestWelcomeImage = 221
    private val requestWelcomeImageDark = 222
    private val selectImage = registerForActivityResult(HandleFileContract()) {
        it.uri?.let { uri ->
            when (it.requestCode) {
                requestWelcomeImage -> setCoverFromUri(PreferKey.welcomeImage, uri)
                requestWelcomeImageDark -> setCoverFromUri(PreferKey.welcomeImageDark, uri)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val welcomeShowTime = intSetting(PreferKey.welcomeShowTime, 0)
        val safeWelcomeShowTime = welcomeShowTime.coerceIn(0, 800)
        if (welcomeShowTime != safeWelcomeShowTime) {
            updateIntSetting(PreferKey.welcomeShowTime, safeWelcomeShowTime)
        }
    }

    override fun buildPageSpec(): SettingPageSpec {
        val splashProfiles = SplashProfileStore.list()
        return SettingPageSpec(
            titleRes = titleRes,
            sections = listOf(
                // 启动页包（导入 red 自动生成，可切换）
                SettingSectionSpec(
                    title = "启动页包",
                    items = listOf(
                        SettingActionSpec(
                            key = "splash_profile_new",
                            title = "新建启动页包",
                            summary = "把当前启动页设置保存为一个可切换的包",
                            onClick = { showNewSplashProfileDialog() }
                        )
                    ) + if (splashProfiles.isEmpty()) {
                        listOf(
                            SettingActionSpec(
                                key = "splash_profile_empty",
                                title = "暂无启动页包",
                                summary = "导入带启动页的 red 主题后会自动生成",
                                onClick = {}
                            )
                        )
                    } else {
                        splashProfiles.map { profile ->
                            SettingActionSpec(
                                key = "splash_profile_${profile.id}",
                                title = profile.name,
                                summary = "点击应用，长按删除",
                                onClick = {
                                    lifecycleScope.launch {
                                        runCatching { SplashProfileStore.apply(profile) }
                                            .onSuccess { toastOnUi("已应用：${profile.name}") }
                                            .onFailure { toastOnUi(it.localizedMessage ?: "应用失败") }
                                    }
                                },
                                onLongClick = { confirmDeleteSplashProfile(profile) }
                            )
                        }
                    }
                ),
                SettingSectionSpec(
                    items = listOf(
                        SettingSliderSpec(
                            key = PreferKey.welcomeShowTime,
                            title = getString(R.string.welcome_show_time),
                            summary = getString(R.string.welcome_show_time_summary),
                            value = intSetting(PreferKey.welcomeShowTime, 0).coerceIn(0, 800),
                            valueRange = 0..800,
                            onValueChange = {
                                updateIntSetting(PreferKey.welcomeShowTime, it)
                            }
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.customWelcome,
                            title = getString(R.string.custom_welcome),
                            summary = getString(R.string.custom_welcome_summary),
                            checked = booleanSetting(PreferKey.customWelcome, false),
                            onCheckedChange = {
                                updateBooleanSetting(PreferKey.customWelcome, it)
                            }
                        ),
                        SettingChoiceSpec(
                            key = PreferKey.welcomeImageScaleType,
                            title = "启动图显示方式",
                            summary = scaleTypeLabel(stringSetting(PreferKey.welcomeImageScaleType, "crop")),
                            options = listOf(
                                SettingChoiceOption("crop", "裁切填充"),
                                SettingChoiceOption("fit", "适应显示"),
                                SettingChoiceOption("nine_slice", "9-slice 拉伸")
                            ),
                            selectedValue = stringSetting(PreferKey.welcomeImageScaleType, "crop"),
                            onSelected = { value ->
                                updateStringSetting(PreferKey.welcomeImageScaleType, value)
                                if (value == "nine_slice") showNineSliceEditor()
                            }
                        )
                    )
                ),
                SettingSectionSpec(
                    title = getString(R.string.day),
                    items = listOf(
                        SettingActionSpec(
                            key = PreferKey.welcomeImage,
                            title = getString(R.string.background_image),
                            summary = imageSummary(AppConfig.welcomeImage),
                            onClick = {
                                showImageActions(
                                    key = PreferKey.welcomeImage,
                                    requestCode = requestWelcomeImage
                                )
                            }
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.welcomeShowText,
                            title = getString(R.string.show_welcome_text),
                            summary = getString(R.string.welcome_text),
                            checked = booleanSetting(PreferKey.welcomeShowText, true),
                            onCheckedChange = {
                                updateBooleanSetting(PreferKey.welcomeShowText, it)
                            }
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.welcomeShowIcon,
                            title = getString(R.string.show_icon),
                            summary = getString(R.string.show_default_book_icon),
                            checked = booleanSetting(PreferKey.welcomeShowIcon, true),
                            onCheckedChange = {
                                updateBooleanSetting(PreferKey.welcomeShowIcon, it)
                            }
                        )
                    )
                ),
                SettingSectionSpec(
                    title = getString(R.string.night),
                    items = listOf(
                        SettingActionSpec(
                            key = PreferKey.welcomeImageDark,
                            title = getString(R.string.background_image),
                            summary = imageSummary(AppConfig.welcomeImageDark),
                            onClick = {
                                showImageActions(
                                    key = PreferKey.welcomeImageDark,
                                    requestCode = requestWelcomeImageDark
                                )
                            }
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.welcomeShowTextDark,
                            title = getString(R.string.show_welcome_text),
                            summary = getString(R.string.welcome_text),
                            checked = booleanSetting(PreferKey.welcomeShowTextDark, true),
                            onCheckedChange = {
                                updateBooleanSetting(PreferKey.welcomeShowTextDark, it)
                            }
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.welcomeShowIconDark,
                            title = getString(R.string.show_icon),
                            summary = getString(R.string.show_default_book_icon),
                            checked = booleanSetting(PreferKey.welcomeShowIconDark, true),
                            onCheckedChange = {
                                updateBooleanSetting(PreferKey.welcomeShowIconDark, it)
                            }
                        )
                    )
                )
            )
        )
    }

    private fun showNewSplashProfileDialog() {
        showComposeTextInputDialog(
            title = "新建启动页包",
            hint = "输入包名称",
            onPositive = { name ->
                val trimmed = name.trim()
                if (trimmed.isNotBlank()) {
                    lifecycleScope.launch {
                        runCatching { saveCurrentAsSplashProfile(trimmed) }
                            .onSuccess { toastOnUi("已保存：$trimmed") }
                            .onFailure { toastOnUi(it.localizedMessage ?: "保存失败") }
                    }
                }
            }
        )
    }

    /** 把当前启动页设置（图片路径等）存成一个新包。 */
    private suspend fun saveCurrentAsSplashProfile(name: String) {
        val id = SplashProfileStore.newId()
        val dir = SplashProfileStore.profileDir(id).apply { mkdirs() }
        fun copyImage(src: String?): String {
            if (src.isNullOrBlank()) return ""
            val srcFile = File(src)
            if (!srcFile.isFile) return ""
            val ext = srcFile.extension.ifBlank { "png" }
            val targetName = "splash_${System.currentTimeMillis()}.$ext"
            runCatching { srcFile.copyTo(File(dir, targetName), overwrite = true) }
            return targetName
        }
        val profile = SplashProfile(
            id = id,
            name = name,
            dayImage = copyImage(AppConfig.welcomeImage),
            nightImage = copyImage(AppConfig.welcomeImageDark),
            showTime = intSetting(PreferKey.welcomeShowTime, 0).coerceIn(0, 800),
            showText = booleanSetting(PreferKey.welcomeShowText, true),
            showIcon = booleanSetting(PreferKey.welcomeShowIcon, true),
            scaleType = stringSetting(PreferKey.welcomeImageScaleType, "crop")
        )
        SplashProfileStore.save(profile)
    }

    private fun confirmDeleteSplashProfile(profile: SplashProfile) {
        showComposeConfirmDialog(
            title = "删除",
            message = "删除启动页包「${profile.name}」？",
            positiveText = "删除",
            negativeText = "取消",
            dangerPositive = true,
            onPositive = {
                SplashProfileStore.delete(profile.id)
                toastOnUi("已删除")
                // 刷新页面
                activity?.recreate()
            }
        )
    }

    private fun scaleTypeLabel(value: String): String = when (value) {
        "fit" -> "适应显示"
        "nine_slice" -> "9-slice 拉伸"
        else -> "裁切填充"
    }

    private fun showNineSliceEditor() {
        val path = AppConfig.welcomeImage?.takeIf { it.isNotBlank() }
            ?: AppConfig.welcomeImageDark?.takeIf { it.isNotBlank() }
        val dialog = NineSliceEditorDialog.create(
            path = path,
            left = stringSetting(PreferKey.welcomeNineSliceLeft, (1f / 3f).toString()).toFloatOrNull() ?: (1f / 3f),
            right = stringSetting(PreferKey.welcomeNineSliceRight, (1f / 3f).toString()).toFloatOrNull() ?: (1f / 3f),
            top = stringSetting(PreferKey.welcomeNineSliceTop, (1f / 3f).toString()).toFloatOrNull() ?: (1f / 3f),
            bottom = stringSetting(PreferKey.welcomeNineSliceBottom, (1f / 3f).toString()).toFloatOrNull() ?: (1f / 3f),
            mode = stringSetting(PreferKey.welcomeNineSliceStretch, "all")
        )
        dialog.onResult = { l, r, t, b, m ->
            updateStringSetting(PreferKey.welcomeNineSliceLeft, l.toString())
            updateStringSetting(PreferKey.welcomeNineSliceRight, r.toString())
            updateStringSetting(PreferKey.welcomeNineSliceTop, t.toString())
            updateStringSetting(PreferKey.welcomeNineSliceBottom, b.toString())
            updateStringSetting(PreferKey.welcomeNineSliceStretch, m)
        }
        dialog.show(childFragmentManager, "welcomeNineSlice")
    }

    private fun imageSummary(value: String?): String {        return if (value.isNullOrBlank()) {
            getString(R.string.select_image)
        } else {
            value
        }
    }

    private fun showImageActions(
        key: String,
        requestCode: Int
    ) {
        if (stringSetting(key, "").isBlank()) {
            launchImagePicker(requestCode)
            return
        }
        showComposeActionListDialog(
            title = getString(R.string.select_image),
            labels = listOf(
                getString(R.string.delete),
                getString(R.string.select_image)
            ),
            dangerIndices = setOf(0),
            negativeText = getString(R.string.cancel),
            onSelected = { index ->
                if (index == 0) {
                    removePref(key)
                    BookCover.upDefaultCover()
                } else {
                    launchImagePicker(requestCode)
                }
            }
        )
    }

    private fun launchImagePicker(requestCode: Int) {
        selectImage.launch {
            this.requestCode = requestCode
            mode = HandleFileContract.IMAGE
        }
    }

    private fun setCoverFromUri(preferenceKey: String, uri: Uri) {
        putPrefBoolean(PreferKey.customWelcome, true)
        if (uri.scheme?.lowercase() in listOf("http", "https")) {
            lifecycleScope.launch {
                kotlin.runCatching {
                    appCtx.toastOnUi("下载图片中...")
                    val analyzeUrl = AnalyzeUrl(uri.toString(), dnsScope = DnsScope.IMAGE)
                    val url = analyzeUrl.urlNoQuery
                    var file = requireContext().externalFiles
                    val res = okHttpClient.newCallResponse(0) {
                        addHeaders(analyzeUrl.headerMap)
                        url(url)
                    }
                    val contentType = res.header("Content-Type") ?: "image/jpeg"
                    val imageType = when {
                        contentType.contains("png", ignoreCase = true) -> "png"
                        contentType.contains("gif", ignoreCase = true) -> "gif"
                        contentType.contains("webp", ignoreCase = true) -> "webp"
                        else -> "jpg"
                    }
                    val suffix = if (url.contains(".9.png", true)) {
                        ".9.png"
                    } else {
                        ".$imageType"
                    }
                    val fileName = MD5Utils.md5Encode(url) + suffix
                    file = FileUtils.createFileIfNotExist(file, "covers", fileName)
                    res.body.byteStream().use { inputStream ->
                        FileOutputStream(file).use { outputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
                    putPrefString(preferenceKey, file.absolutePath)
                }.onSuccess {
                    appCtx.toastOnUi("设定成功")
                }.onFailure {
                    appCtx.toastOnUi(it.localizedMessage)
                }
            }
            return
        }
        readUri(uri) { fileDoc, inputStream ->
            kotlin.runCatching {
                var file = requireContext().externalFiles
                val suffix = if (fileDoc.name.contains(".9.png", true)) {
                    ".9.png"
                } else {
                    "." + fileDoc.name.substringAfterLast(".")
                }
                val fileName = uri.inputStream(requireContext()).getOrThrow().use {
                    MD5Utils.md5Encode(it) + suffix
                }
                file = FileUtils.createFileIfNotExist(file, "covers", fileName)
                FileOutputStream(file).use {
                    inputStream.copyTo(it)
                }
                putPrefString(preferenceKey, file.absolutePath)
            }.onFailure {
                appCtx.toastOnUi(it.localizedMessage)
            }
        }
    }
}
