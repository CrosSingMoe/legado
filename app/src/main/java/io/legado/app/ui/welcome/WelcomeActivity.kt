package io.legado.app.ui.welcome

import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.main.MainActivity
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.utils.fullScreen
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import io.legado.app.utils.setStatusBarColorAuto
import io.legado.app.utils.startActivity
import java.io.File

/**
 * 启动页（Compose 版）。
 *
 * 去掉 activity_welcome.xml：文字/图标/启动图全部由 Compose 绘制，
 * 自定义启动图仍用 ImageView 承载以复用九宫格绘制。
 */
open class WelcomeActivity : BaseActivity<ComposeRootBinding>(imageBg = false) {

    override val binding by lazy { ComposeRootBinding(this) }

    override fun initTheme() {
        setTheme(R.style.AppTheme_Welcome)
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        if (intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT != 0) {
            // 避免从桌面启动程序后，会重新实例化入口类的 activity
            finish()
            return
        }
        showSplashThenMain()
    }

    /** 显示启动图（若配置了），按 welcomeShowTime 停留后进主页。 */
    private fun showSplashThenMain() {
        val night = AppConfig.isNightTheme
        val imagePath = if (night) {
            getPrefString(PreferKey.welcomeImageDark)
        } else {
            getPrefString(PreferKey.welcomeImage)
        }
        val showTime = getPrefInt(PreferKey.welcomeShowTime, 0).coerceIn(0, 800)
        val showText = getPrefBoolean(
            if (night) PreferKey.welcomeShowTextDark else PreferKey.welcomeShowText, true
        )
        val showIcon = getPrefBoolean(
            if (night) PreferKey.welcomeShowIconDark else PreferKey.welcomeShowIcon, true
        )
        val imageScaleType = getPrefString(PreferKey.welcomeImageScaleType) ?: "crop"
        val file = imagePath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.isFile }
        val accent = accentColor
        val textColor = primaryTextColor

        binding.setContent {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (file != null) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            ImageView(ctx).apply {
                                layoutParams = android.view.ViewGroup.LayoutParams(
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                when (imageScaleType) {
                                    "fit" -> {
                                        scaleType = ImageView.ScaleType.FIT_CENTER
                                        Glide.with(ctx).load(file).into(this)
                                    }

                                    "nine_slice" -> {
                                        scaleType = ImageView.ScaleType.FIT_XY
                                        Glide.with(ctx).load(file).into(this)
                                        post {
                                            val bmp = (drawable as? BitmapDrawable)?.bitmap
                                            if (bmp != null) {
                                                val l = getPrefString(PreferKey.welcomeNineSliceLeft)?.toFloatOrNull() ?: (1f / 3f)
                                                val r = getPrefString(PreferKey.welcomeNineSliceRight)?.toFloatOrNull() ?: (1f / 3f)
                                                val t = getPrefString(PreferKey.welcomeNineSliceTop)?.toFloatOrNull() ?: (1f / 3f)
                                                val b = getPrefString(PreferKey.welcomeNineSliceBottom)?.toFloatOrNull() ?: (1f / 3f)
                                                val m = getPrefString(PreferKey.welcomeNineSliceStretch) ?: "all"
                                                setImageDrawable(
                                                    NineSliceBitmapDrawable(bmp, l, r, t, b, m)
                                                )
                                            }
                                        }
                                    }

                                    else -> {
                                        scaleType = ImageView.ScaleType.CENTER_CROP
                                        Glide.with(ctx).load(file).into(this)
                                    }
                                }
                            }
                        }
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(modifier = Modifier.weight(0.32f))
                        if (showText) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Box(
                                    modifier = Modifier
                                        .width(6.dp)
                                        .height(52.dp)
                                        .background(Color(accent))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "阅读",
                                    color = Color(accent),
                                    fontSize = 49.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "享受美好时光",
                                    modifier = Modifier.padding(bottom = 8.dp),
                                    color = Color(textColor),
                                    fontSize = 16.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(32.dp))
                        if (showIcon) {
                            Image(
                                painter = painterResource(R.drawable.icon_read_book),
                                contentDescription = getString(R.string.welcome),
                                modifier = Modifier.size(120.dp)
                            )
                        }
                        Spacer(modifier = Modifier.weight(0.42f))
                        if (showText) {
                            Text(
                                text = "品读万千故事",
                                color = Color(textColor),
                                fontSize = 16.sp,
                                letterSpacing = 1.6.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }
        }

        val delay = if (file != null) showTime.toLong() else 0L
        if (delay > 0) {
            Handler(Looper.getMainLooper()).postDelayed({ startMainActivity() }, delay)
        } else {
            startMainActivity()
        }
    }

    override fun setupSystemBar() {
        fullScreen()
        setStatusBarColorAuto(backgroundColor, true, fullScreen)
        upNavigationBarColor()
    }

    override fun upBackgroundImage() {
        window.decorView.setBackgroundColor(backgroundColor)
    }

    private fun startMainActivity() {
        if (isFinishing || isDestroyed) return
        startActivity<MainActivity>()
        if (getPrefBoolean(PreferKey.defaultToRead) && appDb.bookDao.lastReadBook != null) {
            startActivity<ReadBookActivity>()
        }
        finish()
    }
}

class Launcher1 : WelcomeActivity()
class Launcher2 : WelcomeActivity()
class Launcher3 : WelcomeActivity()
class Launcher4 : WelcomeActivity()
class Launcher5 : WelcomeActivity()
class Launcher6 : WelcomeActivity()
class Launcher7 : WelcomeActivity()
