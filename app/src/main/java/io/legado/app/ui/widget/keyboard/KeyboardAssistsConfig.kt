package io.legado.app.ui.widget.keyboard

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.setPadding
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.constant.AppLog
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.KeyboardAssist
import io.legado.app.databinding.Item1lineTextAndDelBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.widget.compose.ComposeRecyclerDialogFragment
import io.legado.app.ui.widget.compose.showComposeNumberPickerDialog
import io.legado.app.ui.widget.compose.showComposeTextFormDialog
import io.legado.app.ui.widget.recycler.ItemTouchCallback
import io.legado.app.ui.widget.recycler.VerticalDivider
import io.legado.app.utils.dpToPx
import io.legado.app.utils.putPrefInt
import io.legado.app.utils.visible
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * 辅助按键配置（Compose 外壳版）。
 *
 * 取代 dialog_recycler_view.xml。
 */
class KeyboardAssistsConfig() : ComposeRecyclerDialogFragment() {

    constructor(callBack: CallBack) : this() {
        this.callBack = callBack
    }

    private var callBack: CallBack? = null
    private val adapter by lazy { KeyAdapter(requireContext()) }
    private var boardLine by mutableIntStateOf(AppConfig.showBoardLine)

    override val recyclerTitle: String get() = getString(R.string.assists_key_config)
    override val recyclerSubtitle: String?
        get() = boardLine.toLineStr(requireContext())
    override val widthFraction: Float get() = 0.9f
    override val fillDialogHeight: Boolean get() = true
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val showTopAction: Boolean get() = true
    override val topActionText: String get() = getString(R.string.add)

    override fun onTitleClick() {
        showComposeNumberPickerDialog(
            title = getString(R.string.setting_show_line_number),
            value = boardLine,
            minValue = 1,
            maxValue = 5,
            onValue = { value ->
                boardLine = value
                putPrefInt(PreferKey.showBoardLine, value)
                callBack?.requestLayout()
            }
        )
    }

    override fun onTopActionClick() {
        editKey(null)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        recyclerView.addItemDecoration(VerticalDivider(requireContext()))
        recyclerView.adapter = adapter
        val itemTouchCallback = ItemTouchCallback(adapter)
        itemTouchCallback.isCanDrag = true
        ItemTouchHelper(itemTouchCallback).attachToRecyclerView(recyclerView)
        initData()
    }

    private fun initData() {
        lifecycleScope.launch {
            appDb.keyboardAssistsDao.flowAll.catch {
                AppLog.put("辅助按键配置获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).collect {
                adapter.setItems(it)
            }
        }
    }

    private fun editKey(keyboardAssist: KeyboardAssist?) {
        showComposeTextFormDialog(
            title = "辅助按键",
            labels = listOf("key", "value"),
            initialValues = listOf(
                keyboardAssist?.key.orEmpty(),
                keyboardAssist?.value.orEmpty()
            )
        ) { values ->
            lifecycleScope.launch(IO) {
                val newKeyboardAssist = KeyboardAssist(
                    key = values.getOrNull(0).orEmpty(),
                    value = values.getOrNull(1).orEmpty()
                )
                if (keyboardAssist == null) {
                    newKeyboardAssist.serialNo = appDb.keyboardAssistsDao.maxSerialNo + 1
                    appDb.keyboardAssistsDao.insert(newKeyboardAssist)
                } else {
                    newKeyboardAssist.serialNo = keyboardAssist.serialNo
                    appDb.keyboardAssistsDao.delete(keyboardAssist)
                    appDb.keyboardAssistsDao.insert(newKeyboardAssist)
                }
            }
        }
    }

    private inner class KeyAdapter(context: Context) :
        RecyclerAdapter<KeyboardAssist, Item1lineTextAndDelBinding>(context),
        ItemTouchCallback.Callback {

        private var isMoved = false

        override fun getViewBinding(parent: ViewGroup): Item1lineTextAndDelBinding {
            return Item1lineTextAndDelBinding.inflate(inflater, parent, false).apply {
                root.setPadding(16.dpToPx())
                ivDelete.visible()
            }
        }

        override fun convert(
            holder: ItemViewHolder,
            binding: Item1lineTextAndDelBinding,
            item: KeyboardAssist,
            payloads: MutableList<Any>
        ) {
            binding.root.setBackgroundColor(context.backgroundColor)
            binding.textView.text = item.key
            binding.textView.typeface = context.uiTypeface()
        }

        override fun registerListener(holder: ItemViewHolder, binding: Item1lineTextAndDelBinding) {
            binding.root.setOnClickListener {
                getItemByLayoutPosition(holder.layoutPosition)?.let { keyboardAssist ->
                    editKey(keyboardAssist)
                }
            }
            binding.ivDelete.setOnClickListener {
                getItemByLayoutPosition(holder.layoutPosition)?.let { keyboardAssist ->
                    lifecycleScope.launch(IO) {
                        appDb.keyboardAssistsDao.delete(keyboardAssist)
                    }
                }
            }
        }

        override fun swap(srcPosition: Int, targetPosition: Int): Boolean {
            swapItem(srcPosition, targetPosition)
            isMoved = true
            return true
        }

        override fun onClearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
            if (isMoved) {
                for ((index, item) in getItems().withIndex()) {
                    item.serialNo = index + 1
                }
                lifecycleScope.launch(IO) {
                    appDb.keyboardAssistsDao.update(*getItems().toTypedArray())
                }
            }
            isMoved = false
        }
    }

    interface CallBack {
        /**通知布局管理器重新布局*/
        fun requestLayout()
    }

    private fun Int.toLineStr(context: Context): String {
        return context.getString(R.string.show_line_number, this)
    }
}
