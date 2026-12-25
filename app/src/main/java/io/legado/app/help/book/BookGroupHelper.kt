package io.legado.app.help.book

import io.legado.app.data.appDb
import io.legado.app.data.entities.BookGroup

/**
 * 分组的写入口。
 *
 * 以前「分组显示开关」有两个入口、两条写库路径：筛选面板里直接
 * `appDb.bookGroupDao.update(...)`，分组管理对话框走 `GroupViewModel.upGroup(...)`。
 * 同样是改一行分组数据，刷新行为却不一样。写库统一到这里，调用方只负责自己这边的界面刷新。
 */
object BookGroupHelper {

    /** 必须在对主线程之外的协程里调用（Room 的非 suspend 写方法）。 */
    fun updateGroups(vararg groups: BookGroup) {
        if (groups.isEmpty()) return
        appDb.bookGroupDao.update(*groups)
    }

    /** 分组显示开关：改了它，标签页与筛选面板都要跟着重排。 */
    fun setGroupShow(group: BookGroup, show: Boolean) {
        if (group.show == show) return
        updateGroups(group.copy(show = show))
    }
}
