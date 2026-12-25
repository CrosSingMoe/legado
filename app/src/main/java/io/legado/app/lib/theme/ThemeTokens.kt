package io.legado.app.lib.theme

import android.graphics.Color
import androidx.annotation.Keep
import androidx.core.graphics.toColorInt
import io.legado.app.help.config.ThemeConfig
import io.legado.app.utils.ColorUtils

/**
 * 语义化主题 token（对齐 Reeden 的 colors 键）。
 *
 * 十个 key：background / foreground / card / primary / primaryForeground /
 * muted / mutedForeground / border / reader / readerText。
 *
 * 只写其中一部分也可以：缺失的 token 在 [resolved] 里按背景与前景推出来，
 * 这样一套主题最少只写 background + foreground + primary 就能跑完整界面。
 */
@Keep
data class ThemeTokens(
    val background: String? = null,
    val foreground: String? = null,
    val card: String? = null,
    val primary: String? = null,
    val primaryForeground: String? = null,
    val muted: String? = null,
    val mutedForeground: String? = null,
    val border: String? = null,
    val reader: String? = null,
    val readerText: String? = null
) {

    fun isEmpty(): Boolean = listOf(
        background, foreground, card, primary, primaryForeground,
        muted, mutedForeground, border, reader, readerText
    ).all { it.isNullOrBlank() }

    /** 只做格式归一，不推导。 */
    fun normalized(): ThemeTokens = ThemeTokens(
        background = background.normalizeTokenColor(),
        foreground = foreground.normalizeTokenColor(),
        card = card.normalizeTokenColor(),
        primary = primary.normalizeTokenColor(),
        primaryForeground = primaryForeground.normalizeTokenColor(),
        muted = muted.normalizeTokenColor(),
        mutedForeground = mutedForeground.normalizeTokenColor(),
        border = border.normalizeTokenColor(),
        reader = reader.normalizeTokenColor(),
        readerText = readerText.normalizeTokenColor()
    )

    /** 用 [fallback] 补空位（当前值优先）。 */
    fun fillFrom(fallback: ThemeTokens): ThemeTokens = ThemeTokens(
        background = background ?: fallback.background,
        foreground = foreground ?: fallback.foreground,
        card = card ?: fallback.card,
        primary = primary ?: fallback.primary,
        primaryForeground = primaryForeground ?: fallback.primaryForeground,
        muted = muted ?: fallback.muted,
        mutedForeground = mutedForeground ?: fallback.mutedForeground,
        border = border ?: fallback.border,
        reader = reader ?: fallback.reader,
        readerText = readerText ?: fallback.readerText
    )

    /**
     * 把缺失项按对比度/混色规则补齐，返回十个 token 都有值的版本。
     * 这是整套模型的核心：主题作者只写语义色，派生色由这里负责。
     */
    fun resolved(isNightTheme: Boolean): ThemeTokens {
        val normalized = normalized()
        val backgroundHex = normalized.background
            ?: if (isNightTheme) "#FF121212" else "#FFF5F5F5"
        val background = backgroundHex.safeTokenColor() ?: Color.WHITE
        val isLightBackground = ColorUtils.isColorLight(background)

        val foregroundHex = normalized.foreground
            ?: if (isLightBackground) "#FF000000" else "#FFFFFFFF"
        val foreground = foregroundHex.safeTokenColor() ?: Color.BLACK

        val primaryHex = normalized.primary
            ?: if (isNightTheme) "#FFD0BCFF" else "#FF6750A4"
        val primary = primaryHex.safeTokenColor() ?: Color.BLUE

        val card = normalized.card ?: blendHex(background, foreground, if (isLightBackground) 0.05f else 0.08f)
        val muted = normalized.muted ?: blendHex(background, foreground, if (isLightBackground) 0.10f else 0.14f)
        val mutedForeground = normalized.mutedForeground ?: withAlphaHex(foreground, 0.62f)
        val border = normalized.border ?: withAlphaHex(foreground, 0.12f)
        val primaryForeground = normalized.primaryForeground
            ?: if (ColorUtils.isColorLight(primary)) "#FF000000" else "#FFFFFFFF"

        return ThemeTokens(
            background = hex(background),
            foreground = hex(foreground),
            card = normalized.card ?: card,
            primary = hex(primary),
            primaryForeground = primaryForeground,
            muted = normalized.muted ?: muted,
            mutedForeground = mutedForeground,
            border = border,
            reader = normalized.reader ?: hex(background),
            readerText = normalized.readerText ?: hex(foreground)
        )
    }

    companion object {

        /** 从旧 Config 字段反向拼出 token，供保存/导入边界同步用。 */
        fun fromConfig(config: ThemeConfig.Config): ThemeTokens = ThemeTokens(
            background = config.backgroundColor,
            foreground = config.uiFontColor ?: config.titleFontColor,
            card = config.cardColor,
            primary = config.primaryColor,
            primaryForeground = config.tokens?.primaryForeground,
            muted = config.mutedColor,
            mutedForeground = config.uiSecondTextColor,
            border = config.themeDividerColor ?: config.panelBorderColor,
            reader = config.tokens?.reader,
            readerText = config.tokens?.readerText
        ).normalized()

        private fun String?.normalizeTokenColor(): String? {
            val raw = this?.trim()?.takeIf { it.isNotBlank() } ?: return null
            val hex = raw
                .removePrefix("#")
                .removePrefix("0x")
                .removePrefix("0X")
            if (hex.isEmpty() || hex.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) {
                return null
            }
            val argb = when (hex.length) {
                3 -> "FF" + hex.map { "$it$it" }.joinToString("")
                4 -> hex.map { "$it$it" }.joinToString("")
                6 -> "FF$hex"
                8 -> hex
                else -> return null
            }
            return "#${argb.uppercase()}"
        }

        private fun String.safeTokenColor(): Int? = runCatching { toColorInt() }.getOrNull()

        private fun hex(color: Int): String {
            val alpha = Color.alpha(color)
            return if (alpha == 255) {
                String.format("#%06X", 0xFFFFFF and color)
            } else {
                String.format("#%08X", color)
            }
        }

        private fun withAlphaHex(color: Int, alpha: Float): String {
            val a = (alpha.coerceIn(0f, 1f) * 255).toInt()
            return hex(Color.argb(a, Color.red(color), Color.green(color), Color.blue(color)))
        }

        private fun blendHex(base: Int, overlay: Int, ratio: Float): String {
            val r = ratio.coerceIn(0f, 1f)
            val blended = Color.argb(
                255,
                (Color.red(base) * (1 - r) + Color.red(overlay) * r).toInt(),
                (Color.green(base) * (1 - r) + Color.green(overlay) * r).toInt(),
                (Color.blue(base) * (1 - r) + Color.blue(overlay) * r).toInt()
            )
            return hex(blended)
        }

    }
}
