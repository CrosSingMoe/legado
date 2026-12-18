package io.legado.app.utils

import android.os.Build
import android.view.Window

/**
 * 弹窗 / 菜单背后的背景模糊。
 *
 * 用 Android 12 (API 31) 的原生背景模糊，低于该版本直接跳过（不影响弹窗本身）。
 * radius 单位是 dp，0 = 关闭。
 */
fun Window.applyBackgroundBlur(radiusDp: Int) {
    if (radiusDp <= 0) return
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    runCatching {
        setBackgroundBlurRadius(radiusDp.dpToPx())
    }
}
