package io.legado.app.help.config

import androidx.annotation.Keep

/**
 * 启动页包：一个可命名、可导出导入的启动页配置。
 * 对应 red 主题里的 custom_splash，也支持用户自建。
 */
@Keep
data class SplashProfile(
    val id: String = "",
    val name: String = "",
    /** 日间启动图（相对包目录的文件名），空 = 无 */
    val dayImage: String = "",
    /** 夜间启动图（相对包目录的文件名），空 = 无 */
    val nightImage: String = "",
    /** 显示时长（毫秒） */
    val showTime: Int = 0,
    /** 是否显示文字（书名/标语） */
    val showText: Boolean = true,
    /** 是否显示图标 */
    val showIcon: Boolean = true,
    /** 显示方式：crop / fit / nine_slice */
    val scaleType: String = "crop",
    val updatedAt: Long = 0L
)
