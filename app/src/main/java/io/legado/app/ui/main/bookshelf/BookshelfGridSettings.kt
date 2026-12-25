package io.legado.app.ui.main.bookshelf

import io.legado.app.constant.PreferKey
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.BookshelfLimits
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.putPrefBoolean
import io.legado.app.utils.putPrefInt
import splitties.init.appCtx

/**
 * 书架网格设置：从「布局枚举里塞列数」升级成「视图 + 列数 + 封面宽」三件套。
 *
 * 旧版 `bookshelfLayout` 一个整数同时表示视图和列数（2..6 = 网格 N 列，横竖屏还共用一份）。
 * 现在：
 * - `bookshelfLayout` 只表示视图：0 列表 / 1 紧凑列表 / 2 网格
 * - 列数按横竖屏各存一份，可固定也可由封面宽推出
 * - 旧值在首次读取时一次性迁成「网格 + 列数」，迁移只跑一次（[PreferKey.bookshelfLayoutMigrated]）
 */
object BookshelfGridSettings {

    const val VIEW_LIST = 0
    const val VIEW_COMPACT_LIST = 1
    const val VIEW_GRID = 2

    /** 旧布局值 → (视图, 列数)；不需要迁移时返回 null。纯函数，便于单测。 */
    fun migrateLegacy(legacy: Int): Pair<Int, Int>? =
        if (legacy >= 3) VIEW_GRID to legacy.coerceIn(BookshelfLimits.gridColumns) else null

    /** 一次性迁移：旧「网格 3~6 列」变成「网格视图 + 对应列数」。重复调用安全。 */
    fun ensureMigrated() {
        if (appCtx.getPrefBoolean(PreferKey.bookshelfLayoutMigrated, false)) return
        val legacy = appCtx.getPrefInt(PreferKey.bookshelfLayout, 0)
        migrateLegacy(legacy)?.let { (view, columns) ->
            appCtx.putPrefInt(PreferKey.bookshelfLayout, view)
            appCtx.putPrefInt(PreferKey.bookshelfGridColumnsPortrait, columns)
            appCtx.putPrefInt(PreferKey.bookshelfGridColumnsLandscape, columns)
        }
        appCtx.putPrefBoolean(PreferKey.bookshelfLayoutMigrated, true)
    }

    fun view(): Int = AppConfig.bookshelfLayout

    fun isGrid(): Boolean = AppConfig.bookshelfLayout == VIEW_GRID

    /** 列数按方向各取一份：横屏、竖屏互不影响。 */
    fun columns(landscape: Boolean): Int =
        if (landscape) AppConfig.bookshelfGridColumnsLandscape
        else AppConfig.bookshelfGridColumnsPortrait

    /** 关闭「固定列数」后列数由封面宽推出（等价 md3 的 GridCells.Adaptive）。 */
    fun adaptiveColumns(): Boolean = !AppConfig.bookshelfGridFixedColumns

    fun coverWidthDp(): Int = AppConfig.bookshelfGridCoverWidth

    /** 沉浸网格只在网格视图下有意义。 */
    fun immersive(): Boolean = isGrid() && AppConfig.bookshelfGridImmersive
}
