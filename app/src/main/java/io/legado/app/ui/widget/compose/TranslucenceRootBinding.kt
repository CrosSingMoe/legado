package io.legado.app.ui.widget.compose

import android.content.Context
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.viewbinding.ViewBinding

/**
 * 半透明加载层根视图（Compose 版，取代 activity_translucence.xml）。
 *
 * 用于文件关联、在线导入、验证码等「透明 Activity + 加载圈」场景。
 * 对外仍保留 rotateLoading.visible()/gone() 的调用接口（与旧版一致）。
 */
class TranslucenceRootBinding(context: Context) : ViewBinding {

    private val composeRoot = ComposeRootBinding(context)
    private val loading = mutableStateOf(false)

    class LoadingHandle internal constructor(private val state: MutableState<Boolean>) {
        fun visible() {
            state.value = true
        }

        fun gone() {
            state.value = false
        }
    }

    val rotateLoading: LoadingHandle

    init {
        rotateLoading = LoadingHandle(loading)
        composeRoot.setContent {
            TranslucenceLoadingScreen(loading.value)
        }
    }

    override fun getRoot(): View = composeRoot.root
}

@Composable
private fun TranslucenceLoadingScreen(loading: Boolean) {
    if (!loading) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x80FFFFFF)),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.fillMaxSize(0.08f),
            strokeWidth = 2.dp
        )
    }
}
