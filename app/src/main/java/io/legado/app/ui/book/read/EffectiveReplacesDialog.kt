package io.legado.app.ui.book.read

import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.activityViewModels
import io.legado.app.R
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.databinding.Item1lineTextAndCloseBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.model.ReadBook
import io.legado.app.ui.replace.edit.ReplaceEditActivity
import io.legado.app.ui.widget.compose.ComposeRecyclerDialogFragment
import io.legado.app.ui.widget.compose.showComposeChoiceListDialog

/**
 * 起效的替换规则（Compose 外壳版）。
 *
 * 取代 dialog_recycler_view.xml。
 */
class EffectiveReplacesDialog : ComposeRecyclerDialogFragment() {

    private val viewModel by activityViewModels<ReadBookViewModel>()
    private val adapter by lazy { ReplaceAdapter(requireContext()) }
    private val chineseConvert by lazy { ReplaceRule(0, "繁简转换") }

    private var isEdit = false

    override val recyclerTitle: String get() = getString(R.string.effective_replaces)
    override val widthFraction: Float get() = 0.9f
    override val dialogHeight: Int = ViewGroup.LayoutParams.WRAP_CONTENT

    private val editActivity =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == AppCompatActivity.RESULT_OK) {
                isEdit = true
            }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        recyclerView.adapter = adapter
        val effectiveReplaceRules = ReadBook.curTextChapter?.effectiveReplaceRules ?: emptyList()
        if (AppConfig.chineseConverterType > 0) {
            adapter.setItems(effectiveReplaceRules + chineseConvert)
        } else {
            adapter.setItems(effectiveReplaceRules)
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (isEdit) {
            viewModel.replaceRuleChanged()
        }
    }

    private fun showChineseConvertAlert() {
        val labels = resources.getStringArray(R.array.chinese_mode).toList()
        showComposeChoiceListDialog(
            title = getString(R.string.chinese_converter),
            labels = labels,
            selectedIndex = AppConfig.chineseConverterType
        ) { index ->
            if (AppConfig.chineseConverterType != index) {
                AppConfig.chineseConverterType = index
                isEdit = true
            }
        }
    }

    private inner class ReplaceAdapter(context: Context) :
        RecyclerAdapter<ReplaceRule, Item1lineTextAndCloseBinding>(context) {

        override fun getViewBinding(parent: ViewGroup): Item1lineTextAndCloseBinding {
            return Item1lineTextAndCloseBinding.inflate(inflater, parent, false)
        }

        override fun registerListener(holder: ItemViewHolder, binding: Item1lineTextAndCloseBinding) {
            binding.root.setOnClickListener {
                getItem(holder.layoutPosition)?.let { item ->
                    if (item == chineseConvert) {
                        showChineseConvertAlert()
                        return@let
                    }
                    editActivity.launch(ReplaceEditActivity.startIntent(requireContext(), item.id))
                }
            }
            binding.icClose.setOnClickListener {
                getItem(holder.layoutPosition)?.let { item ->
                    isEdit = true
                    removeItem(holder.layoutPosition)
                    if (item == chineseConvert) {
                        AppConfig.chineseConverterType = 0
                        return@let
                    }
                    item.isEnabled = false
                    appDb.replaceRuleDao.insert(item)
                }
            }
        }

        override fun convert(
            holder: ItemViewHolder,
            binding: Item1lineTextAndCloseBinding,
            item: ReplaceRule,
            payloads: MutableList<Any>
        ) {
            binding.textView.text = item.name
        }
    }
}
