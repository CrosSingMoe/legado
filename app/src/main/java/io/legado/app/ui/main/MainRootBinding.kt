package io.legado.app.ui.main

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageButton
import androidx.appcompat.widget.AppCompatImageView
import androidx.cardview.widget.CardView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.widget.NestedScrollView
import androidx.compose.ui.platform.ComposeView
import androidx.viewbinding.ViewBinding
import io.legado.app.R
import io.legado.app.lib.theme.view.ThemeBottomNavigationVIew
import io.legado.app.ui.widget.LockableViewPager
import io.legado.app.ui.widget.StableLiquidGlassView
import io.legado.app.ui.widget.image.CircleImageView

/**
 * 主界面（书架）的编程式布局（替代 activity_main.xml）。
 */
class MainRootBinding(val context: Context) : ViewBinding {

    val root: ConstraintLayout
    val contentContainer: FrameLayout
    val liquidGlassSampleBackground: ComposeView
    val viewPagerMain: LockableViewPager
    val bottomControls: ConstraintLayout
    val bottomNavigationGlass: FrameLayout
    val bottomNavigationGlassView: StableLiquidGlassView
    val bottomNavigationShellOverlay: View
    val bottomNavigationWallpaper: ComposeView
    val bottomNavigationIndicatorContainer: FrameLayout
    val bottomNavigationIndicatorGlassView: StableLiquidGlassView
    val bottomNavigationIndicatorOverlay: View
    val bottomNavigationView: ThemeBottomNavigationVIew
    val searchButtonContainer: FrameLayout
    val searchButtonGlassView: StableLiquidGlassView
    val searchButtonShellOverlay: View
    val searchButton: FrameLayout
    val searchButtonIcon: AppCompatImageView
    val sideNavigationScrim: View
    val sideNavigationPanel: FrameLayout
    val sideNavigationBackground: ImageView
    val sideNavigationContent: LinearLayout
    val sideNavigationHeader: LinearLayout
    val sideGoalAvatar: CircleImageView
    val sideGoalUserName: TextView
    val sideGoalToday: TextView
    val sideNavigationScroll: NestedScrollView
    val sideNavigationView: LinearLayout
    val sideNavBookshelfRow: LinearLayout
    val sideNavBookshelf: AppCompatImageButton
    val sideNavBookshelfText: TextView
    val sideNavBookshelfGroups: LinearLayout
    val sideNavDiscoveryRow: LinearLayout
    val sideNavDiscovery: AppCompatImageButton
    val sideNavDiscoveryText: TextView
    val sideNavRssRow: LinearLayout
    val sideNavRss: AppCompatImageButton
    val sideNavRssText: TextView
    val sideNavReadRecordRow: LinearLayout
    val sideNavReadRecord: AppCompatImageButton
    val sideNavReadRecordText: TextView
    val sideNavMyConfigRow: LinearLayout
    val sideNavMyConfig: AppCompatImageButton
    val sideNavMyConfigText: TextView
    val sideNavAiRow: LinearLayout
    val sideNavAi: AppCompatImageButton
    val sideNavAiText: TextView
    val sideSearchRow: LinearLayout
    val sideSearchButton: AppCompatImageButton

    init {
        val ctx = context
        root = ConstraintLayout(ctx)

        contentContainer = FrameLayout(ctx).apply {
            id = R.id.content_container
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT,
                ConstraintLayout.LayoutParams.MATCH_PARENT
            )
        }
        liquidGlassSampleBackground = ComposeView(ctx).apply {
            id = R.id.liquid_glass_sample_background
            isClickable = false
            isFocusable = false
        }
        contentContainer.addView(liquidGlassSampleBackground)
        viewPagerMain = LockableViewPager(ctx).apply {
            id = R.id.view_pager_main
            clipToPadding = false
        }
        contentContainer.addView(viewPagerMain)
        root.addView(contentContainer)

        bottomControls = ConstraintLayout(ctx).apply {
            id = R.id.bottom_controls
            clipChildren = false
            clipToPadding = false
            setPadding(
                ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_controls_horizontal_padding),
                0,
                ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_controls_horizontal_padding),
                ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_controls_bottom_padding)
            )
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT,
                ConstraintLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID }
        }
        root.addView(bottomControls)

        bottomNavigationGlass = FrameLayout(ctx).apply {
            id = R.id.bottom_navigation_glass
            elevation = ctx.resources.getDimension(R.dimen.main_bottom_bar_elevation).toFloat()
            layoutParams = ConstraintLayout.LayoutParams(
                0, ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_bar_height)
            ).apply {
                marginEnd = ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_bar_gap)
                bottomToBottom = R.id.search_button_container
                topToTop = R.id.search_button_container
                endToStart = R.id.search_button_container
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            }
        }
        bottomNavigationGlassView = StableLiquidGlassView(ctx).apply {
            id = R.id.bottom_navigation_glass_view
        }
        bottomNavigationGlass.addView(bottomNavigationGlassView)
        bottomNavigationShellOverlay = View(ctx).apply {
            id = R.id.bottom_navigation_shell_overlay
        }
        bottomNavigationGlass.addView(bottomNavigationShellOverlay)
        bottomNavigationWallpaper = ComposeView(ctx).apply {
            id = R.id.bottom_navigation_wallpaper
            visibility = View.GONE
        }
        bottomNavigationGlass.addView(bottomNavigationWallpaper)
        bottomNavigationIndicatorContainer = FrameLayout(ctx).apply {
            id = R.id.bottom_navigation_indicator_container
            layoutParams = FrameLayout.LayoutParams(
                ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_indicator_width),
                ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_indicator_height),
                Gravity.START or Gravity.CENTER_VERTICAL
            ).apply {
                marginStart = ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_indicator_margin_start)
            }
        }
        bottomNavigationIndicatorGlassView = StableLiquidGlassView(ctx).apply {
            id = R.id.bottom_navigation_indicator_glass_view
        }
        bottomNavigationIndicatorContainer.addView(bottomNavigationIndicatorGlassView)
        bottomNavigationIndicatorOverlay = View(ctx).apply {
            id = R.id.bottom_navigation_indicator_overlay
        }
        bottomNavigationIndicatorContainer.addView(bottomNavigationIndicatorOverlay)
        bottomNavigationGlass.addView(bottomNavigationIndicatorContainer)
        bottomNavigationView = ThemeBottomNavigationVIew(ctx).apply {
            id = R.id.bottom_navigation_view
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            minimumHeight = ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_bar_height)
            setPadding(
                ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_nav_horizontal_padding),
                0,
                ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_nav_horizontal_padding),
                0
            )
            itemIconSize = ctx.resources.getDimensionPixelSize(R.dimen.main_bottom_nav_icon_size)
            labelVisibilityMode = com.google.android.material.navigation.NavigationBarView.LABEL_VISIBILITY_UNLABELED
            inflateMenu(R.menu.main_bnv)
        }
        bottomNavigationGlass.addView(bottomNavigationView)
        bottomControls.addView(bottomNavigationGlass)

        searchButtonContainer = FrameLayout(ctx).apply {
            id = R.id.search_button_container
            val size = ctx.resources.getDimensionPixelSize(R.dimen.main_search_button_size)
            layoutParams = ConstraintLayout.LayoutParams(size, size).apply {
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
            }
            elevation = ctx.resources.getDimension(R.dimen.main_search_button_elevation).toFloat()
        }
        bottomControls.addView(searchButtonContainer)
        searchButtonGlassView = StableLiquidGlassView(ctx).apply {
            id = R.id.search_button_glass_view
        }
        searchButtonContainer.addView(searchButtonGlassView)
        searchButtonShellOverlay = View(ctx).apply {
            id = R.id.search_button_shell_overlay
        }
        searchButtonContainer.addView(searchButtonShellOverlay)
        searchButton = FrameLayout(ctx).apply {
            id = R.id.search_button
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundResource(R.drawable.bg_main_search_button)
            contentDescription = ctx.getString(R.string.search)
            isClickable = true
            isFocusable = true
        }
        searchButtonContainer.addView(searchButton)
        searchButtonIcon = AppCompatImageView(ctx).apply {
            id = R.id.search_button_icon
            val iconSize = ctx.resources.getDimensionPixelSize(R.dimen.main_search_button_icon_size)
            layoutParams = FrameLayout.LayoutParams(iconSize, iconSize).apply { gravity = Gravity.CENTER }
            contentDescription = null
            setImageResource(R.drawable.ic_search)
        }
        searchButton.addView(searchButtonIcon)

        sideNavigationScrim = View(ctx).apply {
            id = R.id.side_navigation_scrim
            visibility = View.GONE
            setBackgroundColor(0x66000000)
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.MATCH_PARENT,
                ConstraintLayout.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(sideNavigationScrim)

        sideNavigationPanel = FrameLayout(ctx).apply {
            id = R.id.side_navigation_panel
            visibility = View.GONE
            layoutParams = ConstraintLayout.LayoutParams(
                0, ConstraintLayout.LayoutParams.MATCH_PARENT
            ).apply {
                width = (ctx.resources.displayMetrics.widthPixels * 0.66f).toInt()
                horizontalBias = 0f
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            }
        }
        root.addView(sideNavigationPanel)

        sideNavigationBackground = ImageView(ctx).apply {
            id = R.id.side_navigation_background
        }
        sideNavigationPanel.addView(sideNavigationBackground)

        sideNavigationContent = LinearLayout(ctx).apply {
            id = R.id.side_navigation_content
            orientation = LinearLayout.VERTICAL
        }
        sideNavigationPanel.addView(sideNavigationContent)

        sideNavigationHeader = LinearLayout(ctx).apply {
            id = R.id.side_navigation_header
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val avatarCard = CardView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 64), dp(ctx, 64))
        }
        sideGoalAvatar = CircleImageView(ctx).apply { id = R.id.side_goal_avatar }
        avatarCard.addView(sideGoalAvatar)
        sideNavigationHeader.addView(avatarCard)
        val headerTexts = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        sideGoalUserName = TextView(ctx).apply { id = R.id.side_goal_user_name }
        sideGoalToday = TextView(ctx).apply { id = R.id.side_goal_today }
        headerTexts.addView(sideGoalUserName)
        headerTexts.addView(sideGoalToday)
        sideNavigationHeader.addView(headerTexts)
        sideNavigationContent.addView(sideNavigationHeader)

        sideNavigationScroll = NestedScrollView(ctx).apply {
            id = R.id.side_navigation_scroll
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0
            ).apply {
                weight = 1f
                topMargin = ctx.resources.getDimensionPixelSize(R.dimen.main_sidebar_scroll_margin_top)
            }
        }
        sideNavigationView = LinearLayout(ctx).apply {
            id = R.id.side_navigation_view
            orientation = LinearLayout.VERTICAL
        }
        sideNavigationScroll.addView(sideNavigationView)
        sideNavigationContent.addView(sideNavigationScroll)

        // 侧栏导航行
        val rowBuilder = { rowId: Int, btnId: Int, btnText: String, textId: Int, textStr: String ->
            val row = LinearLayout(ctx).apply {
                id = rowId
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val btn = AppCompatImageButton(ctx).apply {
                id = btnId
                contentDescription = btnText
            }
            row.addView(btn)
            val tv = TextView(ctx).apply {
                id = textId
                text = textStr
            }
            row.addView(tv)
            row to Pair(btn, tv)
        }

        val rb1 = rowBuilder(R.id.side_nav_bookshelf_row, R.id.side_nav_bookshelf, "书架", R.id.side_nav_bookshelf_text, "书架")
        sideNavBookshelfRow = rb1.first
        sideNavBookshelf = rb1.second.first
        sideNavBookshelfText = rb1.second.second
        sideNavigationView.addView(sideNavBookshelfRow)

        sideNavBookshelfGroups = LinearLayout(ctx).apply {
            id = R.id.side_nav_bookshelf_groups
            orientation = LinearLayout.VERTICAL
        }
        sideNavigationView.addView(sideNavBookshelfGroups)

        val rb2 = rowBuilder(R.id.side_nav_discovery_row, R.id.side_nav_discovery, "发现", R.id.side_nav_discovery_text, "发现")
        sideNavDiscoveryRow = rb2.first
        sideNavDiscovery = rb2.second.first
        sideNavDiscoveryText = rb2.second.second
        sideNavigationView.addView(sideNavDiscoveryRow)

        val rb3 = rowBuilder(R.id.side_nav_rss_row, R.id.side_nav_rss, "订阅", R.id.side_nav_rss_text, "订阅")
        sideNavRssRow = rb3.first
        sideNavRss = rb3.second.first
        sideNavRssText = rb3.second.second
        sideNavigationView.addView(sideNavRssRow)

        val rb4 = rowBuilder(R.id.side_nav_read_record_row, R.id.side_nav_read_record, "阅读记录", R.id.side_nav_read_record_text, "阅读记录")
        sideNavReadRecordRow = rb4.first
        sideNavReadRecord = rb4.second.first
        sideNavReadRecordText = rb4.second.second
        sideNavigationView.addView(sideNavReadRecordRow)

        val rb5 = rowBuilder(R.id.side_nav_my_config_row, R.id.side_nav_my_config, "我的", R.id.side_nav_my_config_text, "我的")
        sideNavMyConfigRow = rb5.first
        sideNavMyConfig = rb5.second.first
        sideNavMyConfigText = rb5.second.second
        sideNavigationView.addView(sideNavMyConfigRow)

        val rb6 = rowBuilder(R.id.side_nav_ai_row, R.id.side_nav_ai, "AI", R.id.side_nav_ai_text, "AI")
        sideNavAiRow = rb6.first
        sideNavAi = rb6.second.first
        sideNavAiText = rb6.second.second
        sideNavigationView.addView(sideNavAiRow)

        sideSearchRow = LinearLayout(ctx).apply {
            id = R.id.side_search_row
            orientation = LinearLayout.HORIZONTAL
        }
        sideSearchButton = AppCompatImageButton(ctx).apply { id = R.id.side_search_button }
        sideSearchRow.addView(sideSearchButton)
        sideNavigationContent.addView(sideSearchRow)
    }

    override fun getRoot(): View = root

    private fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density + 0.5f).toInt()
}
