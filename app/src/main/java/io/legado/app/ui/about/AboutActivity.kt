package io.legado.app.ui.about

import android.os.Bundle
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.FragmentContainerView
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.utils.openUrl
import io.legado.app.utils.share

/**
 * 鍏充簬椤碉紙Compose 澶栧３ + AboutFragment 瀹瑰櫒锛夈€? *
 * 鍙栦唬 activity_about.xml銆? */
class AboutActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
            val shape = RoundedCornerShape(settings.panelRadiusPx)
            val summary = stringResource(R.string.about_description_sigma)
            val gzh = stringResource(R.string.legado_gzh)
            val annotatedSummary = remember(summary, gzh, settings.accent) {
                buildAnnotatedString {
                    append(summary)
                    val start = summary.indexOf(gzh)
                    if (start >= 0) {
                        addStyle(
                            SpanStyle(color = settings.accent),
                            start,
                            start + gzh.length
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .composeRootInsets()
                    .background(settings.page)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { finish() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                            tint = settings.primaryText
                        )
                    }
                    Text(
                        text = stringResource(R.string.about),
                        modifier = Modifier.weight(1f),
                        color = settings.primaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    IconButton(onClick = {
                        share(
                            getString(R.string.app_share_description_sigma),
                            getString(R.string.app_name)
                        )
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_share),
                            contentDescription = stringResource(R.string.share),
                            tint = settings.primaryText
                        )
                    }
                    IconButton(onClick = {
                        openUrl("market://details?id=$packageName")
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_scoring),
                            contentDescription = stringResource(R.string.scoring),
                            tint = settings.primaryText
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .background(Color(settings.row), shape)
                        .padding(14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name_sigma),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        color = settings.primaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = annotatedSummary,
                        color = settings.primaryText,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { ctx ->
                        FragmentContainerView(ctx).apply {
                            id = R.id.about_fragment_container
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            post {
                                if (isFinishing) return@post
                                val fTag = "aboutFragment"
                                val fm = supportFragmentManager
                                val fragment = fm.findFragmentByTag(fTag) ?: AboutFragment()
                                if (!fragment.isAdded) {
                                    fm.beginTransaction()
                                        .replace(id, fragment, fTag)
                                        .commitAllowingStateLoss()
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}