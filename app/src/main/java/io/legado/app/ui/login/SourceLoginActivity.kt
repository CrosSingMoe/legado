package io.legado.app.ui.login

import android.os.Bundle
import androidx.activity.viewModels
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.data.entities.BaseSource
import io.legado.app.utils.showDialogFragment


class SourceLoginActivity : VMBaseActivity<SourceLoginRootBinding, SourceLoginViewModel>() {

    override val binding by lazy { SourceLoginRootBinding(this) }
    override val viewModel by viewModels<SourceLoginViewModel>()

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        viewModel.initData(intent, success = { source ->
            initView(source)
        }, error = {
            finish()
        })
    }

    private fun initView(source: BaseSource) {
        if (source.loginUi.isNullOrEmpty()) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.source_login_container, WebViewLoginFragment(), "webViewLogin")
                .commit()
        } else {
            showDialogFragment<SourceLoginDialog>()
        }
    }

}
class SourceLoginRootBinding(context: android.content.Context) : androidx.viewbinding.ViewBinding {
    private val rootView = android.widget.FrameLayout(context).apply {
        id = R.id.source_login_container
    }

    override fun getRoot() = rootView
}