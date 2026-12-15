package io.legado.app.ui.book.import.remote

import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.constant.AppConst.DEFAULT_WEBDAV_ID
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.data.entities.Server
import io.legado.app.databinding.ItemServerSelectBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.ui.widget.compose.ComposeConfirmDialog
import io.legado.app.ui.widget.compose.ComposeRecyclerDialogFragment
import io.legado.app.ui.widget.recycler.VerticalDivider
import io.legado.app.utils.showDialogFragment
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * 服务器配置弹窗（Compose 外壳版）。
 *
 * 取代 dialog_recycler_view.xml。
 */
class ServersDialog : ComposeRecyclerDialogFragment() {

    val viewModel by viewModels<ServersViewModel>()

    private val callback get() = (activity as? Callback)
    private val adapter by lazy { ServersAdapter(requireContext()) }

    override val recyclerTitle: String get() = getString(R.string.server_config)
    override val fillDialogHeight: Boolean get() = true
    override val dialogHeight: Int = ViewGroup.LayoutParams.MATCH_PARENT
    override val showTopAction: Boolean get() = true
    override val topActionText: String get() = getString(R.string.create)
    override val showFooter: Boolean get() = true
    override val footerLeftText: String? get() = getString(R.string.text_default)
    override val showCancelButton: Boolean get() = true
    override val showOkButton: Boolean get() = true

    override fun onTopActionClick() {
        showDialogFragment(ServerConfigDialog())
    }

    override fun onFooterLeftClick() {
        AppConfig.remoteServerId = DEFAULT_WEBDAV_ID
        dismissAllowingStateLoss()
    }

    override fun onOkClick() {
        AppConfig.remoteServerId = adapter.selectServerId
        dismissAllowingStateLoss()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        recyclerView.addItemDecoration(VerticalDivider(requireContext()))
        recyclerView.adapter = adapter
        initData()
    }

    private fun initData() {
        lifecycleScope.launch {
            appDb.serverDao.observeAll().catch {
                AppLog.put("服务器配置界面获取数据失败\n${it.localizedMessage}", it)
            }.flowOn(IO).collect {
                adapter.setItems(it)
            }
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        callback?.onDialogDismiss("serversDialog")
    }

    inner class ServersAdapter(context: Context) :
        RecyclerAdapter<Server, ItemServerSelectBinding>(context) {

        var selectServerId: Long = AppConfig.remoteServerId

        override fun getViewBinding(parent: ViewGroup): ItemServerSelectBinding {
            return ItemServerSelectBinding.inflate(inflater, parent, false)
        }

        override fun registerListener(holder: ItemViewHolder, binding: ItemServerSelectBinding) {
            binding.rbServer.setOnUserCheckedChangeListener { isChecked ->
                if (isChecked) {
                    selectServerId = getItemByLayoutPosition(holder.layoutPosition)!!.id
                    adapter.updateItems(0, itemCount - 1, "upSelect")
                }
            }
            binding.ivEdit.setOnClickListener {
                getItemByLayoutPosition(holder.layoutPosition)?.let { server ->
                    showDialogFragment(ServerConfigDialog(server.id))
                }
            }
            binding.ivDelete.setOnClickListener {
                val server = getItemByLayoutPosition(holder.layoutPosition)
                    ?: return@setOnClickListener
                showDialogFragment(
                    ComposeConfirmDialog.create(
                        title = getString(R.string.draw),
                        message = getString(R.string.sure_del),
                        positiveText = getString(R.string.yes),
                        negativeText = getString(R.string.no),
                        dangerPositive = true,
                        onPositive = {
                            viewModel.delete(server)
                        }
                    )
                )
            }
        }

        override fun convert(
            holder: ItemViewHolder,
            binding: ItemServerSelectBinding,
            item: Server,
            payloads: MutableList<Any>
        ) {
            if (payloads.isEmpty()) {
                binding.root.setBackgroundColor(context.backgroundColor)
                binding.rbServer.text = item.name
                binding.rbServer.isChecked = item.id == selectServerId
            } else {
                binding.rbServer.isChecked = item.id == selectServerId
            }
        }
    }

    interface Callback {
        fun onDialogDismiss(tag: String)
    }
}
