package io.legado.app.ui.book.audio

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.viewbinding.ViewBinding
import com.dirror.lyricviewx.LyricViewX
import com.google.android.material.floatingactionbutton.FloatingActionButton
import io.legado.app.R
import io.legado.app.lib.theme.view.ThemeProgressBar
import io.legado.app.lib.theme.view.ThemeSeekBar
import io.legado.app.ui.widget.TitleBar
import io.legado.app.ui.widget.image.CircleImageView
import io.legado.app.ui.widget.image.ImageButton

/**
 * 音频播放页的编程式布局（替代 activity_audio_play.xml）。
 */
class AudioPlayRootBinding(val context: Context) : ViewBinding {

    val root: FrameLayout
    val ivBg: ImageView
    val vwBg: View
    val titleBar: TitleBar
    val tvTimer: TextView
    val tvSpeed: TextView
    val ivCover: CircleImageView
    val lyricViewX: LyricViewX
    val tvSubTitle: TextView
    val llPlayerProgress: LinearLayout
    val tvDurTime: TextView
    val playerProgress: ThemeSeekBar
    val tvAllTime: TextView
    val llPlayMenu: LinearLayout
    val ivTimer: ImageButton
    val ivSpeedControl: ImageButton
    val ivSkipPrevious: ImageButton
    val fabPlayStop: FloatingActionButton
    val progressLoading: ThemeProgressBar
    val ivSkipNext: ImageButton
    val ivCache: ImageButton
    val ivChapter: ImageButton

    init {
        val ctx = context
        root = FrameLayout(ctx).apply {
            setBackgroundColor(
                androidx.core.content.ContextCompat.getColor(ctx, R.color.background)
            )
        }

        ivBg = ImageView(ctx).apply {
            id = R.id.iv_bg
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(ivBg)

        vwBg = View(ctx).apply {
            id = R.id.vw_bg
            setBackgroundColor(0x90000000.toInt())
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(vwBg)

        val flow = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        titleBar = TitleBar(ctx).apply { id = R.id.title_bar }
        flow.addView(titleBar)

        // 计时/倍速 行
        val timerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tvTimer = TextView(ctx).apply {
            id = R.id.tv_timer
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(ctx, 16), dp(ctx, 16), 0, 0) }
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.shape_fillet_btn_press)
            setPadding(dp(ctx, 6), 0, dp(ctx, 6), 0)
            visibility = View.INVISIBLE
        }
        timerRow.addView(tvTimer)
        timerRow.addView(Space(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(0, 0, 1f)
        })
        tvSpeed = TextView(ctx).apply {
            id = R.id.tv_speed
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(ctx, 16), dp(ctx, 16), 0) }
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.shape_fillet_btn_press)
            setPadding(dp(ctx, 6), 0, dp(ctx, 6), 0)
            visibility = View.INVISIBLE
        }
        timerRow.addView(tvSpeed)
        flow.addView(timerRow)

        // 封面
        ivCover = CircleImageView(ctx).apply {
            id = R.id.iv_cover
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 260), dp(ctx, 260)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = ctx.getString(R.string.img_cover)
            borderColor = androidx.core.content.ContextCompat.getColor(ctx, R.color.accent)
            borderWidth = dp(ctx, 2)
        }
        flow.addView(ivCover)

        // 歌词
        lyricViewX = LyricViewX(ctx).apply {
            id = R.id.lyricViewX
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            visibility = View.GONE
        }
        flow.addView(lyricViewX)

        tvSubTitle = TextView(ctx).apply {
            id = R.id.tv_sub_title
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(ctx, 16), dp(ctx, 6), dp(ctx, 16), dp(ctx, 6))
        }
        flow.addView(tvSubTitle)

        // 进度行
        llPlayerProgress = LinearLayout(ctx).apply {
            id = R.id.ll_player_progress
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 16), 0, dp(ctx, 16), 0)
        }
        tvDurTime = TextView(ctx).apply {
            id = R.id.tv_dur_time
            text = "00:00"
            setTextColor(Color.WHITE)
        }
        llPlayerProgress.addView(tvDurTime)
        playerProgress = ThemeSeekBar(ctx).apply {
            id = R.id.player_progress
            layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 25), 1f)
            setProgressBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                    androidx.core.content.ContextCompat.getColor(ctx, R.color.md_dark_secondary)
                )
            )
        }
        llPlayerProgress.addView(playerProgress)
        tvAllTime = TextView(ctx).apply {
            id = R.id.tv_all_time
            text = "00:00"
            setTextColor(Color.WHITE)
        }
        llPlayerProgress.addView(tvAllTime)
        flow.addView(llPlayerProgress)

        // 底部播放菜单
        llPlayMenu = LinearLayout(ctx).apply {
            id = R.id.ll_play_menu
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 6), 0, dp(ctx, 6), 0)
        }
        ivTimer = menuButton(ctx, R.id.iv_timer, R.drawable.ic_timer_black_24dp, R.string.set_timer)
        llPlayMenu.addView(ivTimer)
        llPlayMenu.addView(space(ctx))
        ivSpeedControl = menuButton(ctx, R.id.iv_speed_control, R.drawable.ic_speed_control, R.string.speed_control)
        llPlayMenu.addView(ivSpeedControl)
        llPlayMenu.addView(space(ctx))
        ivSkipPrevious = menuButton(ctx, R.id.iv_skip_previous, R.drawable.ic_skip_previous, R.string.skip_previous)
        llPlayMenu.addView(ivSkipPrevious)

        // fab + loading 容器
        val fabBox = FrameLayout(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        fabPlayStop = FloatingActionButton(ctx).apply {
            id = R.id.fab_play_stop
            contentDescription = ctx.getString(R.string.audio_play)
            setImageResource(R.drawable.ic_play_24dp)
            size = FloatingActionButton.SIZE_NORMAL
            setColorFilter(Color.BLACK)
            backgroundTintList = android.content.res.ColorStateList.valueOf(
                androidx.core.content.ContextCompat.getColor(ctx, R.color.md_white_1000)
            )
            elevation = dp(ctx, 2).toFloat()
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16)) }
        }
        fabBox.addView(fabPlayStop)
        progressLoading = ThemeProgressBar(ctx).apply {
            id = R.id.progress_loading
            visibility = View.INVISIBLE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        fabBox.addView(progressLoading)
        llPlayMenu.addView(fabBox)

        ivSkipNext = menuButton(ctx, R.id.iv_skip_next, R.drawable.ic_skip_next, R.string.skip_next)
        llPlayMenu.addView(ivSkipNext)
        llPlayMenu.addView(space(ctx))
        ivCache = menuButton(ctx, R.id.iv_cache, R.drawable.ic_download_line, R.string.offline_cache)
        llPlayMenu.addView(ivCache)
        llPlayMenu.addView(space(ctx))
        ivChapter = menuButton(ctx, R.id.iv_chapter, R.drawable.ic_chapter_list, R.string.chapter_list)
        llPlayMenu.addView(ivChapter)

        flow.addView(llPlayMenu)
        root.addView(flow)
    }

    private fun menuButton(ctx: Context, id: Int, src: Int, desc: Int) = ImageButton(ctx).apply {
        this.id = id
        layoutParams = LinearLayout.LayoutParams(dp(ctx, 46), dp(ctx, 46))
        setBackgroundResource(R.drawable.selector_circle_btn_bg)
        contentDescription = ctx.getString(desc)
        setPadding(dp(ctx, 5), dp(ctx, 5), dp(ctx, 5), dp(ctx, 5))
        setImageResource(src)
        setColorFilter(Color.WHITE)
    }

    private fun space(ctx: Context) = Space(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(0, 0, 1f)
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
