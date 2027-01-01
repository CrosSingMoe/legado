package io.legado.app.ui.config

import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import androidx.core.view.MenuProvider
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.constant.PreferKey
import io.legado.app.help.LauncherIconHelp
import io.legado.app.help.config.AppConfig
import io.legado.app.help.config.AdvancedTipSlot
import io.legado.app.help.config.EpubLoadingTemplateStore
import io.legado.app.help.config.ReadBookConfig
import io.legado.app.model.localBook.epubcore.template.EpubReaderTemplateStore
import io.legado.app.ui.book.read.config.HighlightRuleManageActivity
import io.legado.app.help.config.ThemeConfig
import io.legado.app.ui.config.compose.ComposeSettingFragment
import io.legado.app.ui.config.compose.SettingActionSpec
import io.legado.app.ui.config.compose.SettingChoiceOption
import io.legado.app.ui.config.compose.SettingChoiceSpec
import io.legado.app.ui.config.compose.SettingPageSpec
import io.legado.app.ui.config.compose.SettingSectionSpec
import io.legado.app.ui.config.compose.SettingSwitchSpec
import io.legado.app.utils.applyTint
import io.legado.app.utils.postEvent
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.startActivity

class ThemeConfigFragment : ComposeSettingFragment(), MenuProvider {

    override val titleRes: Int = R.string.theme_setting

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        activity?.addMenuProvider(this, viewLifecycleOwner)
    }

    override fun buildPageSpec(): SettingPageSpec {
        return SettingPageSpec(
            titleRes = titleRes,
            sections = listOf(
                // 界面设置
                SettingSectionSpec(
                    title = getString(R.string.section_interface_settings),
                    items = listOf(
                        SettingChoiceSpec(
                            key = PreferKey.launcherIcon,
                            title = getString(R.string.change_icon),
                            summary = getString(R.string.change_icon_summary),
                            options = iconOptions(),
                            selectedValue = stringSetting(PreferKey.launcherIcon, DEFAULT_LAUNCHER_ICON),
                            visible = Build.VERSION.SDK_INT >= 26,
                            onSelected = { updateStringSetting(PreferKey.launcherIcon, it) }
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.mainTransparentStatusBar,
                            title = getString(R.string.main_immersion_status_bar),
                            summary = getString(R.string.main_status_bar_immersion),
                            checked = booleanSetting(PreferKey.mainTransparentStatusBar, false),
                            onCheckedChange = {
                                updateBooleanSetting(PreferKey.mainTransparentStatusBar, it)
                            }
                        ),
                        SettingSwitchSpec(
                            key = PreferKey.immersiveManageBar,
                            title = getString(R.string.manage_bar_immersion),
                            summary = getString(R.string.manage_bar_immersion_summary),
                            checked = booleanSetting(PreferKey.immersiveManageBar, true),
                            onCheckedChange = {
                                updateBooleanSetting(PreferKey.immersiveManageBar, it)
                            }
                        ),
                        SettingActionSpec(
                            key = "appearance_kit_manage",
                            title = getString(R.string.appearance_kit_manage),
                            summary = getString(R.string.appearance_kit_summary),
                            searchKeys = listOf("应用主题", "界面包", "主题"),
                            onClick = { startActivity<AppearanceKitActivity>() }
                        ),
                        SettingActionSpec(
                            key = "welcome_config",
                            title = getString(R.string.welcome_style),
                            summary = getString(R.string.welcome_config_summary),
                            searchKeys = listOf("启动页面", "启动图", "启动页", "开屏"),
                            onClick = {
                                startActivity<ConfigActivity> {
                                    putExtra("configTag", ConfigTag.WELCOME_CONFIG)
                                }
                            }
                        ),
                        SettingActionSpec(
                            key = "bottom_bar_setting",
                            title = getString(R.string.bottom_bar_setting),
                            summary = getString(R.string.bottom_bar_setting_summary),
                            searchKeys = listOf("底栏", "底部导航", "书架 发现 订阅 统计 我的"),
                            onClick = { startActivity<BottomBarSettingActivity>() }
                        )
                    )
                ),
                // 主页面
                SettingSectionSpec(
                    title = getString(R.string.section_main_page),
                    items = listOf(
                        SettingActionSpec(
                            key = KEY_THEME_MANAGE,
                            title = getString(R.string.theme_list),
                            summary = getString(R.string.theme_list_summary),
                            onClick = { startActivity<ThemeManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = "shelf_header_collection_manage",
                            title = "书架轮播图设置",
                            summary = "管理书架轮播图的日间和夜间样式",
                            searchKeys = listOf("书架轮播图", "轮播图", "头图", "图集", "横幅"),
                            onClick = { startActivity<ShelfHeaderManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_NAVIGATION_BAR_MANAGE,
                            title = getString(R.string.navigation_bar_manage),
                            summary = getString(R.string.navigation_bar_manage_summary),
                            onClick = { startActivity<NavigationBarManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_TOP_BAR_MANAGE,
                            title = getString(R.string.top_bar_manage),
                            summary = getString(R.string.top_bar_manage_summary),
                            onClick = { startActivity<TopBarManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_BOOK_INFO_MANAGE,
                            title = getString(R.string.book_info_manage),
                            summary = getString(R.string.book_info_manage_summary),
                            onClick = { startActivity<BookInfoManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = ConfigTag.COVER_CONFIG,
                            title = getString(R.string.cover_config),
                            summary = getString(R.string.cover_config_summary),
                            onClick = {
                                startActivity<ConfigActivity> {
                                    putExtra("configTag", ConfigTag.COVER_CONFIG)
                                }
                            }
                        )
                    )
                ),
                // 阅读页
                SettingSectionSpec(
                    title = getString(R.string.section_reading_page),
                    items = listOf(
                        SettingActionSpec(
                            key = "layout_profile_manage",
                            title = getString(R.string.layout_profile_manage),
                            summary = getString(R.string.layout_profile_manage_summary),
                            searchKeys = listOf("排版包", "排版", "EPUB 渲染", "原生排版"),
                            onClick = { startActivity<LayoutProfileManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_BUBBLE_MANAGE,
                            title = getString(R.string.bubble_manage),
                            summary = getString(R.string.bubble_manage_summary),
                            onClick = { startActivity<BubbleManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_EPUB_LOADING_TEMPLATES,
                            title = getString(R.string.epub_loading_templates),
                            summary = getString(R.string.epub_loading_selected,
                                EpubLoadingTemplateStore.selected(requireContext()).name),
                            searchKeys = listOf("EPUB", "正文加载", "加载模板", "加载画面"),
                            onClick = { startActivity<EpubLoadingTemplateManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = "epub_reader_templates",
                            title = getString(R.string.epub_reader_templates),
                            summary = runCatching {
                                val id = ReadBookConfig.epubReaderTemplateId.ifEmpty { EpubReaderTemplateStore.defaultId }
                                val name = EpubReaderTemplateStore.resolve(id)?.name
                                    ?: getString(R.string.epub_reader_default)
                                getString(R.string.epub_reader_selected, name)
                            }.getOrElse { getString(R.string.epub_reader_templates_summary) },
                            searchKeys = listOf("EPUB", "渲染模板", "页面模板", "阅读模板"),
                            onClick = { startActivity<EpubReaderTemplateManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = KEY_SHARE_NOTE_TEMPLATE_MANAGE,
                            title = "摘录分享模板",
                            summary = "管理长按正文分享生成的图片模板",
                            searchKeys = listOf("分享模板", "摘录模板", "笔记模板", "正文分享"),
                            onClick = { startActivity<ShareNoteTemplateManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = "advanced_title_manage",
                            title = getString(R.string.advanced_title_manage),
                            summary = getString(R.string.advanced_title_manage_summary),
                            searchKeys = listOf("高级标题", "标题"),
                            onClick = { startActivity<AdvancedTitleManageActivity>() }
                        ),
                        SettingActionSpec(
                            key = "advanced_header_manage",
                            title = getString(R.string.advanced_header_manage),
                            summary = getString(R.string.advanced_header_manage_summary),
                            searchKeys = listOf("高级页眉", "页眉"),
                            onClick = {
                                AdvancedTipManageActivity.start(requireContext(), AdvancedTipSlot.HEADER)
                            }
                        ),
                        SettingActionSpec(
                            key = "advanced_footer_manage",
                            title = getString(R.string.advanced_footer_manage),
                            summary = getString(R.string.advanced_footer_manage_summary),
                            searchKeys = listOf("高级页脚", "页脚"),
                            onClick = {
                                AdvancedTipManageActivity.start(requireContext(), AdvancedTipSlot.FOOTER)
                            }
                        ),
                        SettingActionSpec(
                            key = "highlight_rule_manage",
                            title = getString(R.string.highlight_rule_manage_title),
                            summary = getString(R.string.highlight_rule_manage_summary),
                            searchKeys = listOf("高亮规则", "高亮"),
                            onClick = { startActivity<HighlightRuleManageActivity>() }
                        )
                    )
                )
            )
        )
    }

    override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
        menuInflater.inflate(R.menu.theme_config, menu)
        updateThemeModeMenu(menu)
        menu.applyTint(requireContext())
    }

    override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
        when (menuItem.itemId) {
            R.id.menu_theme_mode -> {
                AppConfig.isNightTheme = !AppConfig.isNightTheme
                menuItem.setIcon(themeModeIconRes())
                ThemeConfig.applyDayNight(requireContext())
                return true
            }
        }
        return false
    }

    override fun onSettingPreferenceChanged(key: String) {
        when (key) {
            PreferKey.launcherIcon -> LauncherIconHelp.changeIcon(
                stringSetting(PreferKey.launcherIcon, DEFAULT_LAUNCHER_ICON)
            )

            PreferKey.mainTransparentStatusBar,
            PreferKey.transparentStatusBar,
            PreferKey.immersiveManageBar,
            PreferKey.immNavigationBar -> recreateActivities()
        }
    }

    private fun updateThemeModeMenu(menu: Menu) {
        menu.findItem(R.id.menu_theme_mode)?.setIcon(themeModeIconRes())
    }

    private fun themeModeIconRes(): Int {
        return if (AppConfig.isNightTheme) {
            R.drawable.ic_daytime
        } else {
            R.drawable.ic_brightness
        }
    }

    private fun iconOptions(): List<SettingChoiceOption> {
        val entries = resources.getStringArray(R.array.icon_names)
        val values = resources.getStringArray(R.array.icons)
        return values.mapIndexed { index, value ->
            SettingChoiceOption(
                value = value,
                label = entries.getOrElse(index) { value },
                iconName = value
            )
        }
    }

    private fun recreateActivities() {
        postEvent(EventBus.RECREATE, "")
    }

    companion object {
        private const val DEFAULT_LAUNCHER_ICON = "ic_launcher"
        private const val KEY_THEME_MANAGE = "theme_manage"
        private const val KEY_NAVIGATION_BAR_MANAGE = "navigation_bar_manage"
            private const val KEY_TOP_BAR_MANAGE = "top_bar_manage"
        private const val KEY_BOOK_INFO_MANAGE = "book_info_manage"
        private const val KEY_BUBBLE_MANAGE = "bubble_manage"
        private const val KEY_SHARE_NOTE_TEMPLATE_MANAGE = "share_note_template_manage"
        private const val KEY_EPUB_LOADING_TEMPLATES = "epub_loading_templates"
    }
}
