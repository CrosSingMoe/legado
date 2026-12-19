package io.legado.app.ui.config

import android.content.Context
import android.content.Intent
import io.legado.app.help.config.ThemePackageManager

/**
 * 主题编辑独立页面。
 *
 * 复用 [ThemeManageActivity] 的全部表单逻辑（它开了 isEditPageMode 分支），
 * 这里只负责：拿到要编辑的条目、以整页方式显示表单。
 */
class ThemeEditActivity : ThemeManageActivity() {

    override fun isEditPageMode(): Boolean = true

    override fun consumeEditEntry(): ThemePackageManager.Entry? {
        val entry = pendingEntry
        pendingEntry = null
        return entry
    }

    companion object {
        private var pendingEntry: ThemePackageManager.Entry? = null

        fun launch(context: Context, entry: ThemePackageManager.Entry) {
            pendingEntry = entry
            context.startActivity(Intent(context, ThemeEditActivity::class.java))
        }
    }
}
