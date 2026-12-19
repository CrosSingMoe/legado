@file:Suppress("DEPRECATION")

package io.legado.app.ui.rss.article

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentStatePagerAdapter
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.base.VMBaseActivity
import io.legado.app.help.source.sortUrls
import io.legado.app.lib.theme.accentColor
import io.legado.app.lib.theme.primaryTextColor
import io.legado.app.lib.theme.uiTypeface
import io.legado.app.ui.login.SourceLoginActivity
import io.legado.app.ui.rss.source.edit.RssSourceEditActivity
import io.legado.app.ui.widget.dialog.VariableDialog
import io.legado.app.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.viewpager.widget.ViewPager
import io.legado.app.utils.startActivity

class RssSortActivity : VMBaseActivity<RssSortRootBinding, RssSortViewModel>(),
    VariableDialog.Callback {

    override val binding by lazy { RssSortRootBinding(this) }
    override val viewModel by viewModels<RssSortViewModel>()
    private val adapter by lazy { TabFragmentPageAdapter() }
    private var sortUrls: List<Pair<String, String>>? = null
    private val sortList = mutableListOf<Pair<String, String>>()
    private val fragmentMap = hashMapOf<String, Fragment>()
    private val orientation by lazy { resources.configuration.orientation }
    private var shouldFocusSearch = false
    private var pureSearch = false
    private val editSourceResult = registerForActivityResult(
        StartActivityContract(RssSourceEditActivity::class.java)
    ) {
        if (it.resultCode == RESULT_OK) {
            viewModel.initData(intent) {
                sortUrls = null
                upFragments()
            }
        }
    }

    // 添加类属性
    // Compose 分类标签栏的状态
    private var tabTitles by androidx.compose.runtime.mutableStateOf<List<String>>(emptyList())
    private var selectedTab by androidx.compose.runtime.mutableStateOf(0)
    private var tabComposeView: androidx.compose.ui.platform.ComposeView? = null

    private fun setupMultiLineTabs() {
        tabTitles = sortList.map { it.first }
        if (tabTitles.isEmpty()) {
            binding.tabsContainer.gone()
            return
        }
        binding.tabsContainer.visible()
        val composeView = tabComposeView ?: androidx.compose.ui.platform.ComposeView(this).apply {
            setViewCompositionStrategy(
                androidx.compose.ui.platform.ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setContent {
                RssSortTabBar(
                    titles = tabTitles,
                    selectedIndex = selectedTab,
                    onSelect = { index ->
                        binding.viewPager.currentItem = index
                        selectedTab = index
                    }
                )
            }
            also { tabComposeView = it }
        }
        if (composeView.parent == null) {
            binding.tabsContainer.removeAllViews()
            binding.tabsContainer.addView(composeView)
        }
        selectedTab = binding.viewPager.currentItem
    }

    //更新选中状态
    private fun updateTabSelection(position: Int) {
        if (!isDestroyed && !isFinishing) {
            selectedTab = position
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent) // 更新当前intent
        shouldFocusSearch = intent.getBooleanExtra("focusSearch", false)
        pureSearch = intent.getBooleanExtra("pureSearch", false)
        // 重新初始化数据，复用时重建
        viewModel.initData(intent) {
            upFragments()
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        shouldFocusSearch = intent.getBooleanExtra("focusSearch", false)
        pureSearch = intent.getBooleanExtra("pureSearch", false)
        binding.viewPager.adapter = adapter
        binding.viewPager.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageSelected(position: Int) {
                updateTabSelection(position)
            }
        })
        viewModel.initData(intent) {
            upFragments()
        }
        onBackPressedDispatcher.addCallback(this) { //监听返回
            if (pureSearch) {
                finish()
                return@addCallback
            }
            if (viewModel.searchKey != null) {
                // 退出搜索
                viewModel.searchKey = null
                upFragments()
                return@addCallback
            }
            finish()
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_DOWN) {
            currentFocus?.let {
                if (it.shouldHideSoftInput(ev)) {
                    it.hideSoftInput()
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    // 保存当前选中位置
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("CURRENT_POSITION", binding.viewPager.currentItem)
    }

    // 恢复状态
    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        val position = savedInstanceState.getInt("CURRENT_POSITION", 0)
        binding.viewPager.currentItem = position
        updateTabSelection(position)
    }

    // 在onDestroy中释放资源
    override fun onDestroy() {
        super.onDestroy()
        fragmentMap.clear()
    }

    override fun onCompatCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.rss_articles, menu)
        if (pureSearch) {
            listOf(
                R.id.menu_login,
                R.id.menu_refresh_sort,
                R.id.menu_set_source_variable,
                R.id.menu_edit_source,
                R.id.menu_clear,
                R.id.menu_switch_layout,
                R.id.menu_read_record
            ).forEach { id ->
                menu.findItem(id)?.isVisible = false
            }
        }
        menu.findItem(R.id.menu_search)?.apply {
            val source = viewModel.rssSource
            val searchUrl = source?.searchUrl ?: return@apply
            val hasSearchUrl = searchUrl.isNotBlank()
            isVisible = hasSearchUrl
            if (hasSearchUrl) {
                (actionView as? SearchView)?.apply {
                    isSubmitButtonEnabled = true
                    queryHint = getString(R.string.rss_search_hint)
                    setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                        override fun onQueryTextSubmit(query: String): Boolean {
                            clearFocus()
                            start(this@RssSortActivity, null, source.sourceUrl, query, pureSearch = pureSearch)
                            return true
                        }

                        override fun onQueryTextChange(newText: String): Boolean {
                            return false
                        }
                    })
                    setOnQueryTextFocusChangeListener { _, hasFocus ->
                        if (!hasFocus) {
                            isIconified = true
                        }
                    }
                    if (shouldFocusSearch) {
                        shouldFocusSearch = false
                        post {
                            isIconified = false
                            requestFocus()
                            findFocus()?.let { focusView ->
                                (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                                    ?.showSoftInput(focusView, InputMethodManager.SHOW_IMPLICIT)
                            }
                        }
                    }
                }
            }
        }
        return super.onCompatCreateOptionsMenu(menu)
    }

    override fun onMenuOpened(featureId: Int, menu: Menu): Boolean {
        if (pureSearch) {
            return super.onMenuOpened(featureId, menu)
        }
        menu.findItem(R.id.menu_login)?.isVisible =
            !viewModel.rssSource?.loginUrl.isNullOrBlank()
        return super.onMenuOpened(featureId, menu)
    }

    override fun onCompatOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_login -> startActivity<SourceLoginActivity> {
                putExtra("type", "rssSource")
                putExtra("key", viewModel.rssSource?.sourceUrl)
            }

            R.id.menu_refresh_sort -> {
                sortUrls = null
                viewModel.clearSortCache { upFragments() }
            }
            R.id.menu_set_source_variable -> setSourceVariable()
            R.id.menu_edit_source -> viewModel.rssSource?.let {
                editSourceResult.launch {
                    putExtra("sourceUrl", it.sourceUrl)
                }
            }

            R.id.menu_clear -> {
                viewModel.url?.let {
                    viewModel.clearArticles()
                }
            }

            R.id.menu_switch_layout -> {
                viewModel.switchLayout()
                upFragments()
            }

            R.id.menu_read_record -> showDialogFragment(ReadRecordDialog(viewModel.rssSource?.sourceUrl))
        }
        return super.onCompatOptionsItemSelected(item)
    }

    private fun upFragments() {
        lifecycleScope.launch {
            val source = viewModel.rssSource ?: return@launch
            if (viewModel.searchKey != null) {
                sortList.apply {
                    val name = "搜索"
                    val url = source.searchUrl ?: return@apply
                    clear()
                    add(Pair(name, url))
                }
                upFragmentsView()
                return@launch
            }
            if (pureSearch) {
                sortList.clear()
                upFragmentsView()
                return@launch
            }
            viewModel.sortUrl?.takeIf { it.isNotBlank() }?.let { url ->
                val urls: List<Pair<String, String>> = try {
                    if (url.isJsonObject()) {
                        GSONStrict.fromJsonObject<Map<String, String>>(url)
                            .getOrThrow()
                            .map { Pair(it.key, it.value) }
                    } else {
                        listOf(Pair("", url))
                    }
                } catch (_: Exception) {
                    listOf(Pair("", url))
                }
                sortList.apply {
                    clear()
                    addAll(urls)
                }
                upFragmentsView()
                return@launch
            }
            if (sortUrls == null) {
                sortUrls = source.sortUrls()
            }
            sortUrls?.let { urls ->
                sortList.apply {
                    clear()
                    addAll(urls)
                }
                upFragmentsView()
                return@launch
            }
        }
    }
    private fun upFragmentsView() {
        if (pureSearch) {
            binding.titleBar.title = viewModel.searchKey ?: getString(R.string.rss_search_hint)
            binding.tabsContainer.gone()
            adapter.notifyDataSetChanged()
            return
        }
        if (sortList.size == 1) {
            sortList.first().first.takeIf { it.isNotEmpty() }?.let {
                binding.titleBar.title = viewModel.searchKey ?: it
            }
            binding.tabsContainer.gone()
        } else {
            binding.titleBar.title = viewModel.sourceName
            binding.tabsContainer.visible()
            setupMultiLineTabs()
        }
        adapter.notifyDataSetChanged()
        if (sortList.isNotEmpty()) {
            updateTabSelection(binding.viewPager.currentItem)
        }
    }

    private fun setSourceVariable() {
        lifecycleScope.launch {
            val source = viewModel.rssSource
            if (source == null) {
                toastOnUi("源不存在")
                return@launch
            }
            val comment =
                source.getDisplayVariableComment("源变量可在js中通过source.getVariable()获取")
            val variable = withContext(Dispatchers.IO) { source.getVariable() }
            showDialogFragment(
                VariableDialog(
                    getString(R.string.set_source_variable),
                    source.getKey(),
                    variable,
                    comment
                )
            )
        }
    }

    override fun setVariable(key: String, variable: String?) {
        viewModel.rssSource?.setVariable(variable)
    }

    private inner class TabFragmentPageAdapter :
        FragmentStatePagerAdapter(supportFragmentManager, BEHAVIOR_RESUME_ONLY_CURRENT_FRAGMENT) {

        override fun getItemPosition(`object`: Any): Int {
            return POSITION_NONE
        }

        override fun getPageTitle(position: Int): CharSequence {
            return sortList[position].first
        }

        override fun getItem(position: Int): Fragment {
            val sort = sortList[position]
            return RssArticlesFragment(sort.first, sort.second, viewModel.searchKey) //获取内容界面
        }

        override fun getCount(): Int {
            return sortList.size
        }

        override fun instantiateItem(container: ViewGroup, position: Int): Any {
            val fragment = super.instantiateItem(container, position) as Fragment
            fragmentMap[sortList[position].first] = fragment
            return fragment
        }
    }

    companion object {
        fun start(
            context: Context,
            sortUrl: String?,
            sourceUrl: String,
            key: String? = null,
            focusSearch: Boolean = false,
            pureSearch: Boolean = false
        ) {
            context.startActivity<RssSortActivity> {
                putExtra("sortUrl", sortUrl)
                putExtra("sourceUrl", sourceUrl)
                putExtra("key", key)
                putExtra("focusSearch", focusSearch)
                putExtra("pureSearch", pureSearch)
            }
        }
    }

}
