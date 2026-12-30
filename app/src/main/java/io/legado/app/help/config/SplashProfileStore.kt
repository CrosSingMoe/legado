package io.legado.app.help.config

import io.legado.app.constant.PreferKey
import io.legado.app.utils.FileUtils
import io.legado.app.utils.GSON
import io.legado.app.utils.externalFiles
import io.legado.app.utils.fromJsonArray
import io.legado.app.utils.getFile
import io.legado.app.utils.getPrefString
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt
import io.legado.app.utils.putPrefString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.util.UUID

/**
 * 启动页包存储 + 应用。
 *
 * 目录：externalFiles/splashProfiles/index.json + <id>/（图片）
 * 应用：把包字段写进现有全局启动页偏好（welcomeImage 等），图片复制到 externalFiles/welcome/。
 */
object SplashProfileStore {

    private const val INDEX_FILE = "index.json"

    private val rootDir: File
        get() = appCtx.externalFiles.getFile("splashProfiles").apply { mkdirs() }

    private val indexFile: File
        get() = File(rootDir, INDEX_FILE)

    fun list(): List<SplashProfile> {
        if (!indexFile.isFile) return emptyList()
        return runCatching {
            GSON.fromJsonArray<SplashProfile>(indexFile.readText(Charsets.UTF_8)).getOrDefault(emptyList())
        }.getOrDefault(emptyList()).sortedBy { it.name }
    }

    fun find(id: String): SplashProfile? = list().firstOrNull { it.id == id }

    private fun saveIndex(profiles: List<SplashProfile>) {
        indexFile.parentFile?.mkdirs()
        indexFile.writeText(GSON.toJson(profiles.sortedBy { it.name }), Charsets.UTF_8)
    }

    fun save(profile: SplashProfile): SplashProfile {
        val next = profile.copy(updatedAt = System.currentTimeMillis())
        val all = list().filterNot { it.id == next.id } + next
        saveIndex(all)
        return next
    }

    fun delete(id: String): Boolean {
        val target = find(id) ?: return false
        val wasApplied = appCtx.getPrefString(PreferKey.currentSplashProfileId) == id
        saveIndex(list().filterNot { it.id == id })
        runCatching { FileUtils.delete(File(rootDir, target.id), deleteRootDir = true) }
        if (wasApplied) clearApplied()
        return true
    }

    fun profileDir(id: String): File = File(rootDir, id)

    fun newId(): String = "splash_${UUID.randomUUID()}"

    /**
     * 应用启动页包：把图片复制到 externalFiles/welcome/，并写入全局偏好。
     */
    suspend fun apply(profile: SplashProfile) = withContext(Dispatchers.IO) {
        val dir = profileDir(profile.id)
        val welcomeDir = appCtx.externalFiles.getFile("welcome").apply { mkdirs() }

        fun resolveImage(name: String): String {
            if (name.isBlank()) return ""
            val src = File(dir, name)
            if (!src.isFile) return ""
            val target = File(welcomeDir, "${profile.id}_$name")
            if (!target.exists()) runCatching { src.copyTo(target, overwrite = true) }
            return target.absolutePath
        }

        val dayPath = resolveImage(profile.dayImage)
        val nightPath = resolveImage(profile.nightImage)

        appCtx.putPrefString(PreferKey.welcomeImage, dayPath)
        appCtx.putPrefString(PreferKey.welcomeImageDark, nightPath)
        appCtx.putPrefInt(PreferKey.welcomeShowTime, profile.showTime.coerceIn(0, 800))
        appCtx.putPrefBoolean(PreferKey.customWelcome, dayPath.isNotBlank() || nightPath.isNotBlank())
        appCtx.putPrefBoolean(PreferKey.welcomeShowText, profile.showText)
        appCtx.putPrefBoolean(PreferKey.welcomeShowIcon, profile.showIcon)
        appCtx.putPrefBoolean(PreferKey.welcomeShowTextDark, profile.showText)
        appCtx.putPrefBoolean(PreferKey.welcomeShowIconDark, profile.showIcon)
        appCtx.putPrefString(PreferKey.welcomeImageScaleType, profile.scaleType)
        appCtx.putPrefString(PreferKey.currentSplashProfileId, profile.id)
    }

    /** 回到「没有启动页」的默认状态，清掉上一个套件留下的启动页偏好。 */
    fun clearApplied() {
        appCtx.putPrefString(PreferKey.welcomeImage, "")
        appCtx.putPrefString(PreferKey.welcomeImageDark, "")
        appCtx.putPrefInt(PreferKey.welcomeShowTime, 0)
        appCtx.putPrefBoolean(PreferKey.customWelcome, false)
        appCtx.putPrefBoolean(PreferKey.welcomeShowText, true)
        appCtx.putPrefBoolean(PreferKey.welcomeShowIcon, true)
        appCtx.putPrefBoolean(PreferKey.welcomeShowTextDark, true)
        appCtx.putPrefBoolean(PreferKey.welcomeShowIconDark, true)
        appCtx.putPrefString(PreferKey.welcomeImageScaleType, "crop")
        appCtx.putPrefString(PreferKey.currentSplashProfileId, "")
    }
}
