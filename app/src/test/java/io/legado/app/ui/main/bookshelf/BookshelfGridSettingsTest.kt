package io.legado.app.ui.main.bookshelf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 旧布局值（视图与列数混在一个整数里）→ 新模型（视图 + 列数）的迁移口径。
 */
class BookshelfGridSettingsTest {

    @Test
    fun legacyGridValuesKeepTheirColumnCount() {
        assertEquals(
            BookshelfGridSettings.VIEW_GRID to 3,
            BookshelfGridSettings.migrateLegacy(3)
        )
        assertEquals(
            BookshelfGridSettings.VIEW_GRID to 6,
            BookshelfGridSettings.migrateLegacy(6)
        )
    }

    @Test
    fun legacyListViewsNeedNoMigration() {
        assertNull(BookshelfGridSettings.migrateLegacy(0))
        assertNull(BookshelfGridSettings.migrateLegacy(1))
        // 2 已经是「网格」本身，列数走默认值
        assertNull(BookshelfGridSettings.migrateLegacy(2))
    }

    @Test
    fun outOfRangeLegacyValueIsClamped() {
        assertEquals(
            BookshelfGridSettings.VIEW_GRID to 8,
            BookshelfGridSettings.migrateLegacy(99)
        )
    }
}
