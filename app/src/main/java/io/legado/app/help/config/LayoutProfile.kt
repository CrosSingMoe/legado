package io.legado.app.help.config

import androidx.annotation.Keep
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import java.io.File

/**
 * 排版包：一个可命名、可导出导入的阅读排版配置。
 *
 * 对应导入的 arc 排版包（readConfig.json + 字体 + 背景图），并额外支持：
 * - 渲染方式：native（原生排版）/ epub（EPUB 加载模板渲染）
 * - 可选绑定：高级标题 / 高级页眉 / 高级页脚 / 高亮规则
 *
 * 存储：externalFiles/layoutProfiles/index.json + 每个包一个目录。
 */
@Keep
data class LayoutProfile(
    val id: String = "",
    val name: String = "",
    /** "native" 原生排版 / "epub" EPUB 渲染 */
    val renderMode: String = MODE_NATIVE,
    /** 原生排版：完整 ReadBookConfig.Config 的 JSON（即 readConfig.json 内容） */
    val readConfigJson: String = "",
    /** EPUB 渲染：选中的 EPUB 加载模板 id，空 = 默认 */
    val epubTemplateId: String = "",
    /** 可选绑定：高级标题包 id，null = 不绑定 */
    val advancedTitleId: String? = null,
    /** 可选绑定：高级页眉包 id，null = 不绑定 */
    val headerTipId: String? = null,
    /** 可选绑定：高级页脚包 id，null = 不绑定 */
    val footerTipId: String? = null,
    /** 可选绑定：高亮规则 id 列表，null = 不绑定；空列表 = 绑定但全部禁用 */
    val highlightRuleIds: List<String>? = null,
    /** 打包的字体文件名（相对包目录），空 = 无 */
    val fontFile: String = "",
    /** 打包的背景图文件名（相对包目录），空 = 无 */
    val bgFile: String = "",
    val updatedAt: Long = 0L
) {
    val isNative: Boolean get() = renderMode == MODE_NATIVE
    val isEpub: Boolean get() = renderMode == MODE_EPUB

    fun readConfig(): ReadBookConfig.Config? = runCatching {
        GSON.fromJsonObject<ReadBookConfig.Config>(readConfigJson).getOrThrow()
    }.getOrNull()

    companion object {
        const val MODE_NATIVE = "native"
        const val MODE_EPUB = "epub"
    }
}
