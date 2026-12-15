package io.legado.app.ui.rss.favorites

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import io.legado.app.R
import io.legado.app.data.entities.RssArticle
import io.legado.app.data.entities.RssStar
import io.legado.app.ui.widget.compose.AppDialogFrame
import io.legado.app.ui.widget.compose.ComposeDialogFragment
import io.legado.app.ui.widget.compose.LegadoMiuixActionButton
import io.legado.app.ui.widget.compose.rememberAppDialogStyle
import io.legado.app.ui.widget.compose.toMiuixPalette

/**
 * 收藏（星标）信息编辑弹窗。
 *
 * 已迁移到 Compose：去掉 dialog_rss_favorite_config.xml + Toolbar。
 */
class RssFavoritesDialog private constructor() : ComposeDialogFragment() {

    constructor(rssArticle: RssArticle) : this() {
        arguments = Bundle().apply {
            putString("title", rssArticle.title)
            putString("group", rssArticle.group)
        }
    }

    constructor(rssStar: RssStar) : this() {
        arguments = Bundle().apply {
            putString("title", rssStar.title)
            putString("group", rssStar.group)
        }
    }

    private val callback: Callback?
        get() = (parentFragment as? Callback) ?: (activity as? Callback)

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        val args = arguments ?: Bundle()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val style = rememberAppDialogStyle()
                val palette = style.toMiuixPalette()
                var title by remember { mutableStateOf(args.getString("title").orEmpty()) }
                var group by remember { mutableStateOf(args.getString("group").orEmpty()) }
                AppDialogFrame(
                    title = "收藏信息",
                    scrollContent = false,
                    content = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text(getString(R.string.title)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            )
                            OutlinedTextField(
                                value = group,
                                onValueChange = { group = it },
                                label = { Text(getString(R.string.group_name)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            )
                        }
                    },
                    actions = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            LegadoMiuixActionButton(
                                text = getString(R.string.delete),
                                palette = palette,
                                primary = false,
                                danger = true,
                                onClick = {
                                    callback?.deleteFavorite()
                                    dismissAllowingStateLoss()
                                }
                            )
                            Spacer(Modifier.weight(1f))
                            LegadoMiuixActionButton(
                                text = getString(R.string.cancel),
                                palette = palette,
                                primary = false,
                                onClick = { dismissAllowingStateLoss() }
                            )
                            Spacer(Modifier.size(8.dp))
                            LegadoMiuixActionButton(
                                text = getString(R.string.ok),
                                palette = palette,
                                primary = true,
                                onClick = {
                                    callback?.updateFavorite(
                                        title.takeIf { it.isNotBlank() },
                                        group.takeIf { it.isNotBlank() }
                                    )
                                    dismissAllowingStateLoss()
                                }
                            )
                        }
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.let { window ->
            val attr = window.attributes
            attr.gravity = Gravity.CENTER
            attr.width = (resources.displayMetrics.widthPixels * 0.92f).toInt()
            window.attributes = attr
            window.setBackgroundDrawableResource(R.color.transparent)
        }
    }

    interface Callback {
        fun updateFavorite(title: String?, group: String?)
        fun deleteFavorite()
    }
}