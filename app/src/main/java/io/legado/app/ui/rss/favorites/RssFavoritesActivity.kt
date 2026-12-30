@file:Suppress("DEPRECATION")

package io.legado.app.ui.rss.favorites

import android.os.Bundle
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentStatePagerAdapter
import androidx.lifecycle.lifecycleScope
import androidx.viewpager.widget.ViewPager
import io.legado.app.R
import io.legado.app.base.BaseActivity
import io.legado.app.constant.AppLog
import io.legado.app.data.appDb
import io.legado.app.ui.widget.compose.ComposeRootBinding
import io.legado.app.ui.widget.compose.composeRootInsets
import io.legado.app.ui.widget.compose.rememberAppManagementPalette
import io.legado.app.ui.widget.compose.showComposeActionListDialog
import io.legado.app.ui.widget.compose.showComposeConfirmDialog
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * 收藏夹（Compose 顶栏 + TabRow，内容仍是 ViewPager）。
 *
 * 取代 activity_rss_favorites.xml。
 */
class RssFavoritesActivity : BaseActivity<ComposeRootBinding>() {

    override val binding by lazy { ComposeRootBinding(this) }
    private val adapter by lazy { TabFragmentPageAdapter() }
    private var groupList = mutableListOf<String>()
    private var currentGroup = ""

    private var selectedTab by mutableIntStateOf(0)
    private var tabsVisible by mutableStateOf(false)
    private val tabTitles = mutableStateListOf<String>()

    private val viewPager: ViewPager by lazy {
        ViewPager(this).apply {
            // FragmentStatePagerAdapter 要求 ViewPager 必须有稳定 id
            id = R.id.view_pager
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        initComposeContent()
        initView()
        upFragments()
    }

    override fun onResume() {
        super.onResume()
        // 从 ReadRssActivity 退出时，判断是否需要重新定位选中页
        if (currentGroup.isNotEmpty() && groupList.isNotEmpty()) {
            var item = groupList.indexOf(currentGroup)
            val currentItem = viewPager.currentItem
            if (item == currentItem) {
                return
            }
            if (item == -1) {
                item = currentItem
            }
            viewPager.setCurrentItem(item, false)
            selectedTab = item
        }
    }

    private fun initView() {
        viewPager.adapter = adapter
        viewPager.addOnPageChangeListener(object : ViewPager.OnPageChangeListener {
            override fun onPageScrolled(
                position: Int,
                positionOffset: Float,
                positionOffsetPixels: Int
            ) {
            }

            override fun onPageSelected(position: Int) {
                selectedTab = position
                currentGroup = groupList.getOrElse(position) { "" }
            }

            override fun onPageScrollStateChanged(state: Int) {}
        })
    }

    private fun initComposeContent() {
        binding.setContent {
            val palette = rememberAppManagementPalette()
            val settings = palette.settings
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
                        text = stringResource(R.string.favorites),
                        modifier = Modifier.weight(1f),
                        color = settings.primaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = { showMoreMenu() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_vert),
                            contentDescription = stringResource(R.string.more_menu),
                            tint = settings.primaryText
                        )
                    }
                }
                if (tabsVisible && tabTitles.isNotEmpty()) {
                    TabRow(
                        selectedTabIndex = selectedTab.coerceIn(0, tabTitles.lastIndex),
                        containerColor = settings.page,
                        contentColor = settings.accent
                    ) {
                        tabTitles.forEachIndexed { index, title ->
                            Tab(
                                selected = index == selectedTab,
                                onClick = { viewPager.setCurrentItem(index, true) },
                                text = {
                                    Text(
                                        text = title,
                                        color = if (index == selectedTab) {
                                            settings.accent
                                        } else {
                                            settings.secondaryText
                                        },
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { viewPager }
                )
            }
        }
    }

    private fun showMoreMenu() {
        showComposeActionListDialog(
            title = getString(R.string.favorites),
            labels = listOf(
                getString(R.string.group),
                getString(R.string.delete_select_group),
                getString(R.string.delete_all)
            )
        ) { index ->
            when (index) {
                0 -> showGroupPicker()
                1 -> deleteGroup()
                2 -> deleteAll()
            }
        }
    }

    private fun showGroupPicker() {
        if (groupList.isEmpty()) return
        showComposeActionListDialog(
            title = getString(R.string.group),
            labels = groupList.toList()
        ) { index ->
            viewPager.setCurrentItem(index, true)
            selectedTab = index
        }
    }

    private fun upFragments() {
        lifecycleScope.launch {
            appDb.rssStarDao.flowGroups().catch {
                AppLog.put("订阅分组数据获取失败\n${it.localizedMessage}", it)
            }.distinctUntilChanged().flowOn(IO).collect {
                groupList.clear()
                groupList.addAll(it)
                tabTitles.clear()
                tabTitles.addAll(it)
                tabsVisible = groupList.size > 1
                if (selectedTab > groupList.lastIndex) {
                    selectedTab = groupList.lastIndex.coerceAtLeast(0)
                }
                adapter.notifyDataSetChanged()
            }
        }
    }

    private fun deleteGroup() {
        if (groupList.isEmpty()) {
            return
        }
        val group = groupList.getOrElse(viewPager.currentItem) { return }
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n<" + group + ">" + getString(R.string.group),
            dangerPositive = true,
            onPositive = { appDb.rssStarDao.deleteByGroup(group) }
        )
    }

    private fun deleteAll() {
        showComposeConfirmDialog(
            title = getString(R.string.draw),
            message = getString(R.string.sure_del) + "\n<" + getString(R.string.all) + ">" +
                getString(R.string.favorite),
            dangerPositive = true,
            onPositive = { appDb.rssStarDao.deleteAll() }
        )
    }

    private inner class TabFragmentPageAdapter :
        FragmentStatePagerAdapter(supportFragmentManager, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT) {

        override fun getItemPosition(`object`: Any): Int {
            return POSITION_NONE
        }

        override fun getPageTitle(position: Int): CharSequence {
            return groupList[position]
        }

        override fun getItem(position: Int): Fragment {
            val group = groupList[position]
            return RssFavoritesFragment(group)
        }

        override fun getCount(): Int {
            return groupList.size
        }
    }
}
