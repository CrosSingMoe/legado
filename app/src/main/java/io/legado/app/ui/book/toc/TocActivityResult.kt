package io.legado.app.ui.book.toc

import android.app.Activity.RESULT_OK
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract

/** 从阅读页底部抽屉（目录 / 批注 / 书签）选中的定位结果。 */
data class TocSelection(
    val chapterIndex: Int,
    val chapterPos: Int = 0,
    val chapterUrl: String = "",
    val chapterStartFragmentId: String? = null,
    val highlightId: Long = 0L
)

class TocActivityResult : ActivityResultContract<String, Array<Any>?>() {

    override fun createIntent(context: Context, input: String): Intent {
        return Intent(context, TocActivity::class.java)
            .putExtra("bookUrl", input)
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Array<Any>? {
        if (resultCode == RESULT_OK) {
            intent?.let {
                return arrayOf(
                    it.getIntExtra("index", 0),
                    it.getIntExtra("chapterPos", 0),
                    it.getBooleanExtra("chapterChanged", false),
                    it.getIntExtra("durVolumeIndex", 0),
                    it.getIntExtra("chapterInVolumeIndex", 0),
                    it.getStringExtra("chapterUrl").orEmpty(),
                    it.getStringExtra("chapterStartFragmentId").orEmpty(),
                    it.getLongExtra("highlightId", 0L)
                )
            }
        }
        return null
    }
}
