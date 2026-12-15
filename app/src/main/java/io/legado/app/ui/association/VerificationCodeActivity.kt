package io.legado.app.ui.association

import android.os.Bundle
import io.legado.app.base.BaseActivity
import io.legado.app.constant.SourceType
import io.legado.app.ui.widget.compose.TranslucenceRootBinding
import io.legado.app.utils.showDialogFragment

/**
 * 验证码
 */
class VerificationCodeActivity :
    BaseActivity<TranslucenceRootBinding>() {

    override val binding by lazy { TranslucenceRootBinding(this) }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        intent.getStringExtra("imageUrl")?.let {
            val sourceOrigin = intent.getStringExtra("sourceOrigin")
            val sourceName = intent.getStringExtra("sourceName")
            val sourceType = intent.getIntExtra("sourceType", SourceType.book)
            showDialogFragment(
                VerificationCodeDialog(it, sourceOrigin, sourceName, sourceType)
            )
        } ?: finish()
    }

}