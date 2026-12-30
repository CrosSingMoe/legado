package io.legado.app.ui.book.read

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import androidx.core.view.isVisible
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R
import io.legado.app.help.config.AppConfig
import io.legado.app.lib.theme.UiCorner
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.bottomBackground
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.themeCardColorOrDefault
import io.legado.app.lib.theme.themeMutedColorOrDefault
import io.legado.app.model.ReadBook
import io.legado.app.ui.book.searchContent.SearchResult
import io.legado.app.utils.ColorUtils
import io.legado.app.utils.activity
import io.legado.app.utils.getCompatColor
import io.legado.app.utils.invisible
import io.legado.app.utils.visible

/**
 * 搜索界面菜单（Compose 实现，外层保留 FrameLayout 以便阅读页做覆盖层与显隐控制）。
 */
class SearchMenu @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val callBack: CallBack get() = activity as CallBack
    private var onMenuOutEnd: (() -> Unit)? = null
    private var isMenuOutAnimating = false
    private var outGeneration = 0

    private val searchResultList: MutableList<SearchResult> = mutableListOf()
    private var menuVisible by mutableStateOf(false)
    private var currentSearchResultIndex by mutableIntStateOf(-1)
    private var lastSearchResultIndex by mutableIntStateOf(-1)
    private var searchInfoText by mutableStateOf("")
    private val hasSearchResult: Boolean
        get() = searchResultList.isNotEmpty()
    val selectedSearchResult: SearchResult?
        get() = searchResultList.getOrNull(currentSearchResultIndex)
    val previousSearchResult: SearchResult?
        get() = searchResultList.getOrNull(lastSearchResultIndex)
    val bottomMenuVisible get() = isVisible && menuVisible

    init {
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { SearchMenuContent() }
        }
        addView(composeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        updateSearchInfo()
    }

    fun upSearchResultList(resultList: List<SearchResult>) {
        searchResultList.clear()
        searchResultList.addAll(resultList)
        updateSearchInfo()
    }

    fun runMenuIn() {
        outGeneration++
        isMenuOutAnimating = false
        callBack.onMenuShow()
        this.visible()
        menuVisible = true
        callBack.upSystemUiVisibility()
    }

    fun runMenuOut(onMenuOutEnd: (() -> Unit)? = null) {
        if (isMenuOutAnimating || !isVisible) {
            return
        }
        this.onMenuOutEnd = onMenuOutEnd
        isMenuOutAnimating = true
        callBack.onMenuHide()
        val generation = ++outGeneration
        menuVisible = false
        postDelayed({
            if (generation != outGeneration) return@postDelayed
            isMenuOutAnimating = false
            this@SearchMenu.invisible()
            callBack.onMenuHidden()
            this.onMenuOutEnd?.invoke()
            this.onMenuOutEnd = null
            callBack.upSystemUiVisibility()
        }, if (AppConfig.isEInkMode) 0L else 180L)
    }

    @SuppressLint("SetTextI18n")
    fun updateSearchInfo() {
        val chapterTitle = ReadBook.curTextChapter?.title
        searchInfoText = if (chapterTitle != null) {
            """${context.getString(R.string.search_content_size)}: ${searchResultList.size} / 当前章节: $chapterTitle"""
        } else {
            ""
        }
    }

    fun updateSearchResultIndex(updateIndex: Int) {
        lastSearchResultIndex = currentSearchResultIndex
        currentSearchResultIndex = when {
            updateIndex < 0 -> 0
            updateIndex >= searchResultList.size -> searchResultList.size - 1
            else -> updateIndex
        }
    }

    @Composable
    private fun SearchMenuContent() {
        val accentColor = context.accentColor
        val bgColor = context.bottomBackground
        val textColor = context.primaryTextColor
        val isBgLight = ColorUtils.isColorLight(bgColor)
        val themeSurfaceColor = context.themeMutedColorOrDefault()
        val themeCardColor = context.themeCardColorOrDefault()
        val dividerColor = context.getCompatColor(R.color.divider)
        val panelBaseColor = ColorUtils.blendColors(
            bgColor,
            themeSurfaceColor,
            if (isBgLight) 0.90f else 0.82f
        )
        val panelInnerColor = ColorUtils.blendColors(
            bgColor,
            themeCardColor,
            if (isBgLight) 0.80f else 0.70f
        )
        val panelStrokeColor = ColorUtils.adjustAlpha(
            if (isBgLight) dividerColor else textColor,
            if (isBgLight) 1f else 0.14f
        )
        val menuOpacity = (AppConfig.readMenuAlpha / 100f).coerceIn(0.35f, 1f)
        val density = LocalDensity.current
        val panelRadius = with(density) { UiCorner.scaledDp(18f).toDp() }
        val infoRadius = with(density) { UiCorner.searchRadius(14f).toDp() }
        val panelColor = Color(ColorUtils.withAlpha(panelBaseColor, menuOpacity))
        val panelInner = Color(ColorUtils.withAlpha(panelInnerColor, menuOpacity))
        val stroke = Color(panelStrokeColor)
        val textCol = Color(textColor)
        val accent = Color(accentColor)
        val showButtons = menuVisible && hasSearchResult

        Box(modifier = Modifier.fillMaxSize()) {
            // 点击空白关闭菜单
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = null,
                        indication = null
                    ) { if (menuVisible) runMenuOut() }
            )

            // 左右切换按钮
            if (showButtons) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 18.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(panelInner)
                        .border(1.dp, stroke, CircleShape)
                        .clickable(
                            interactionSource = null,
                            indication = null
                        ) {
                            if (hasSearchResult) {
                                updateSearchResultIndex(currentSearchResultIndex - 1)
                                callBack.navigateToSearch(
                                    searchResultList[currentSearchResultIndex],
                                    currentSearchResultIndex
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_right),
                        contentDescription = "上个结果",
                        tint = accent,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = 180f }
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 18.dp)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(panelInner)
                        .border(1.dp, stroke, CircleShape)
                        .clickable(
                            interactionSource = null,
                            indication = null
                        ) {
                            if (hasSearchResult) {
                                updateSearchResultIndex(currentSearchResultIndex + 1)
                                callBack.navigateToSearch(
                                    searchResultList[currentSearchResultIndex],
                                    currentSearchResultIndex
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_right),
                        contentDescription = "下个结果",
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // 底部面板
            AnimatedVisibility(
                visible = menuVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = if (AppConfig.isEInkMode) tween(0) else tween(180)
                ),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = if (AppConfig.isEInkMode) tween(0) else tween(180)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp, top = 6.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(panelRadius))
                            .background(panelColor)
                            .border(1.dp, stroke, RoundedCornerShape(panelRadius))
                            .padding(top = 8.dp, bottom = 8.dp)
                    ) {
                        // 搜索结果信息行
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .clip(RoundedCornerShape(infoRadius))
                                .background(panelInner)
                                .border(1.dp, stroke, RoundedCornerShape(infoRadius))
                                .height(40.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clickable(
                                        interactionSource = null,
                                        indication = null
                                    ) {
                                        if (hasSearchResult) {
                                            updateSearchResultIndex(currentSearchResultIndex - 1)
                                            callBack.navigateToSearch(
                                                searchResultList[currentSearchResultIndex],
                                                currentSearchResultIndex
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_drop_up),
                                    contentDescription = "上一处",
                                    tint = accent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clickable(
                                        interactionSource = null,
                                        indication = null
                                    ) {
                                        if (hasSearchResult) {
                                            updateSearchResultIndex(currentSearchResultIndex + 1)
                                            callBack.navigateToSearch(
                                                searchResultList[currentSearchResultIndex],
                                                currentSearchResultIndex
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_drop_down),
                                    contentDescription = "下一处",
                                    tint = accent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text(
                                text = searchInfoText,
                                color = textCol,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // 底部三个按钮
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SearchMenuAction(
                                iconRes = R.drawable.ic_toc,
                                label = "结果",
                                tint = textCol,
                                onClick = {
                                    runMenuOut {
                                        callBack.openSearchActivity(selectedSearchResult?.query)
                                    }
                                }
                            )
                            SearchMenuAction(
                                iconRes = R.drawable.ic_menu,
                                label = context.getString(R.string.main_menu),
                                tint = textCol,
                                onClick = {
                                    runMenuOut {
                                        callBack.cancelSelect()
                                        callBack.showMenuBar()
                                        this@SearchMenu.invisible()
                                    }
                                }
                            )
                            SearchMenuAction(
                                iconRes = R.drawable.ic_auto_page_stop,
                                label = "退出",
                                tint = textCol,
                                onClick = {
                                    runMenuOut {
                                        callBack.exitSearchMenu()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun SearchMenuAction(
        iconRes: Int,
        label: String,
        tint: Color,
        onClick: () -> Unit
    ) {
        Column(
            modifier = Modifier
                .width(64.dp)
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = onClick
                )
                .padding(bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = tint,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(22.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                color = tint,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }

    interface CallBack {
        var isShowingSearchResult: Boolean
        fun openSearchActivity(searchWord: String?)
        fun showSearchSetting()
        fun upSystemUiVisibility()
        fun exitSearchMenu()
        fun showMenuBar()
        fun navigateToSearch(searchResult: SearchResult, index: Int)
        fun onMenuShow()
        fun onMenuHide()
        /** Called after the exit animation has made the complete menu invisible. */
        fun onMenuHidden() = Unit
        fun cancelSelect()
    }

}
