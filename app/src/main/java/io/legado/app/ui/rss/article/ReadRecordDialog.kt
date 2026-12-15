package io.legado.app.ui.rss.article

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.entities.RssReadRecord
import io.legado.app.databinding.ItemRssReadRecordBinding
import io.legado.app.ui.rss.read.ReadRss
import io.legado.app.ui.widget.compose.ComposeRecyclerDialogFragment
import io.legado.app.ui.widget.compose.showComposeConfirmDialog

/**
 * RSS 阅读记录弹窗（Compose 外壳版）。
 *
 * 取代 dialog_recycler_view.xml。
 */
class ReadRecordDialog() : ComposeRecyclerDialogFragment() {

    constructor(origin: String?) : this() {
        this.origin = origin
    }

    private var origin: String? = null
    private val viewModel by viewModels<RssSortViewModel>()
    private val adapter by lazy { ReadRecordAdapter(requireContext()) }

    override val recyclerTitle: String get() = getString(R.string.read_record)
    override val widthFraction: Float get() = 0.9f
    override val dialogHeight: Int = ViewGroup.LayoutParams.WRAP_CONTENT
    override val showTopAction: Boolean get() = true
    override val topActionText: String get() = getString(R.string.clear)

    override fun onTopActionClick() {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n" +
                viewModel.countRecords(origin) + " " + getString(R.string.read_record),
            positiveText = getString(R.string.yes),
            negativeText = getString(R.string.no),
            dangerPositive = true,
            onPositive = {
                viewModel.deleteAllRecord(origin)
                adapter.clearItems()
            }
        )
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        recyclerView.adapter = adapter
        adapter.setItems(viewModel.getRecords(origin))
        adapter.setOnRecordClickListener(object : OnRecordClickListener {
            override fun onRecordClick(record: RssReadRecord?) {
                record?.let { ReadRss.readRss(activity as AppCompatActivity, it) }
            }
        })
    }

    inner class ReadRecordAdapter(context: Context) :
        RecyclerAdapter<RssReadRecord, ItemRssReadRecordBinding>(context) {

        private var recordClickListener: OnRecordClickListener? = null
        fun setOnRecordClickListener(listener: OnRecordClickListener) {
            this.recordClickListener = listener
        }

        override fun getViewBinding(parent: ViewGroup): ItemRssReadRecordBinding {
            return ItemRssReadRecordBinding.inflate(inflater, parent, false)
        }

        override fun convert(
            holder: ItemViewHolder,
            binding: ItemRssReadRecordBinding,
            item: RssReadRecord,
            payloads: MutableList<Any>
        ) {
            binding.textTitle.text = item.title
            binding.textRecord.text = item.record
        }

        override fun registerListener(holder: ItemViewHolder, binding: ItemRssReadRecordBinding) {
            binding.textTitle.setOnClickListener {
                recordClickListener?.onRecordClick(getItem(holder.bindingAdapterPosition))
                dismiss()
            }
        }
    }

    interface OnRecordClickListener {
        fun onRecordClick(record: RssReadRecord?)
    }
}
