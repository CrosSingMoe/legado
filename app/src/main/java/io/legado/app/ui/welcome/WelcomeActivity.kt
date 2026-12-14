package io.legado.app.ui.welcome

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import com.bumptech.glide.Glide
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.databinding.ActivityWelcomeBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.ui.book.read.ReadBookActivity
import io.legado.app.ui.main.MainActivity
import io.legado.app.utils.fullScreen
import io.legado.app.utils.getPrefBoolean
import io.legado.app.utils.getPrefInt
import io.legado.app.utils.getPrefString
import io.legado.app.utils.setStatusBarColorAuto
import io.legado.app.utils.startActivity
import io.legado.app.utils.viewbindingdelegate.viewBinding
import java.io.File

open class WelcomeActivity : BaseActivity<ActivityWelcomeBinding>(imageBg = false) {

    override val binding by viewBinding(ActivityWelcomeBinding::inflate)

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

        binding.tvLegado.visibility = if (showText) View.VISIBLE else View.GONE
        binding.tvGzh.visibility = if (showText) View.VISIBLE else View.GONE
        binding.ivBook.visibility = if (showIcon) View.VISIBLE else View.GONE

        val file = imagePath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.isFile }
        if (file != null) {
            // 有启动图：全屏铺满，隐藏文字/图标
            binding.tvLegado.visibility = View.GONE
            binding.tvGzh.visibility = View.GONE
            binding.ivBook.visibility = View.GONE
            val root = binding.root as? android.view.ViewGroup
            if (root != null) {
                val scaleType = getPrefString(PreferKey.welcomeImageScaleType) ?: "crop"
                val splashImage = android.widget.ImageView(this).apply {
                    layoutParams = android.view.ViewGroup.LayoutParams(
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                        android.view.ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                root.addView(splashImage, 0)
                when (scaleType) {
                    "fit" -> {
                        splashImage.scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                        Glide.with(this).load(file).into(splashImage)
                    }
                    "nine_slice" -> {
                        splashImage.scaleType = android.widget.ImageView.ScaleType.FIT_XY
                        Glide.with(this).load(file).into(splashImage)
                        // 九宫格：等图片加载后替换为九宫格绘制
                        splashImage.post {
                            val bmp = (splashImage.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                            if (bmp != null) {
                                val l = getPrefString(PreferKey.welcomeNineSliceLeft)?.toFloatOrNull() ?: (1f / 3f)
                                val r = getPrefString(PreferKey.welcomeNineSliceRight)?.toFloatOrNull() ?: (1f / 3f)
                                val t = getPrefString(PreferKey.welcomeNineSliceTop)?.toFloatOrNull() ?: (1f / 3f)
                                val b = getPrefString(PreferKey.welcomeNineSliceBottom)?.toFloatOrNull() ?: (1f / 3f)
                                val m = getPrefString(PreferKey.welcomeNineSliceStretch) ?: "all"
                                splashImage.setImageDrawable(NineSliceBitmapDrawable(bmp, l, r, t, b, m))
                            }
                        }
                    }
                    else -> {
                        splashImage.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                        Glide.with(this).load(file).into(splashImage)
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