package io.legado.app.databinding

import android.content.Context
import android.view.LayoutInflater
import io.legado.app.ui.config.ThemeManageRootBinding

/**
 * activity_theme_manage.xml 已删（改编程式布局 ThemeManageRootBinding）。
 *
 * 多个 Activity 仍引用 ActivityThemeManageBinding —— 这里留一个同名兼容壳，
 * 行为等价于 ThemeManageRootBinding。
 */
class ActivityThemeManageBinding(context: Context) : ThemeManageRootBinding(context) {
    companion object {
        fun inflate(inflater: LayoutInflater): ActivityThemeManageBinding =
            ActivityThemeManageBinding(inflater.context)
    }
}
