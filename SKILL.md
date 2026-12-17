# Compose Migration Skill Guide

## 目标
将"我的"页面及其衍生页面/弹窗从传统 View/XML 迁移到 Jetpack Compose。

## 分支
`codex/compose-dialog-ui-20260608`

## 设计规范速查

### 设置页 (AppSettingPalette 驱动)
- 背景色: palette.page
- 卡片色: palette.row (经 surfaceColor 处理)
- 卡片圆角: panelRadius (10dp × uiCornerScale)
- 卡片边距: 12dp horizontal
- 分组间距: 10dp vertical
- 分区标题: 14sp, accent, Medium, 16dp padding
- 行标题: 16sp, primaryText
- 行副标题: 14sp, secondaryText, max 2 行
- 行最小高度: 60dp, 内边距 16dp H / 10dp V
- 分割线: 16dp 两侧内缩

### 弹窗 (AppDialogStyle 驱动)
- 宽度: 92%~98%, maxWidth 560~760dp
- 框架: AppDialogFrame → LegadoMiuixCard, 阴影 14dp
- 标题: 20sp, SemiBold, titleFontFamily
- 消息: 14sp, secondaryText
- 内容: LazyColumn, maxHeight 520dp, 18dp horizontal padding
- 操作按钮: 右对齐, LegadoMiuixActionButton
- 弹出动画: 160ms tween, scale 0.96→1.0

### 可复用组件
- 基础: LegadoMiuixCard, LegadoMiuixSwitch, LegadoMiuixSlider, AppThemedStepperSlider, LegadoMiuixActionButton, LegadoMiuixSection, LegadoMiuixActionRow, LegadoMiuixChoiceRow, LegadoMiuixSelectField
- 弹窗: AppDialogFrame, AppDialogSliderRow/Grid, AppDialogSwitchRow, AppDialogOptionGroup
- Modifier: appSettingPanelBackground, appSettingRowDecoration
- 快捷函数: showComposeConfirmDialog, showComposeTextInputDialog, showComposeTextFormDialog, showComposeNumberPickerDialog, showComposeMultiChoiceDialog, showComposeSingleChoiceDialog, showComposeActionListDialog, showComposeChoiceListDialog
- 设置页框架: ComposeSettingFragment, SettingSpecScreen, SettingPageSpec/SettingSectionSpec/SettingItemSpec

## 迁移策略
1. 复用已有组件 > 抽象新组件 > 逐页替换
2. 管理类 Activity → LazyColumn + 分组卡片模式
3. legacy 弹窗 → showCompose*Dialog 或 ComposeDialogFragment
4. XML 外壳 → Compose TopAppBar

## 迁移阶段
- Phase 0: 基础设施补全（ComposeManageScreen 框架、ComposeEditDialog 基类、ComposeImportDialog 基类）
- Phase 1: 高收益低风险（AiConfigFragment 弹窗、通用弹窗、子弹窗补全）
- Phase 2: MyFragment + ConfigActivity 外壳去 XML
- Phase 3: 管理类 Activity 批量迁移（从简单到复杂）
- Phase 4: 收尾（AboutActivity 外壳、ReadRecordActivity、ReadStyleDialog）

## 每步要求
1. 迁移一个完整组件
2. 验证无编译错误
3. 提交代码
4. 可选：打包 debug APK 验证

## 实施进度

### Phase 0 ✅ 已完成
基础设施（io.legado.app.ui.widget.compose）：
- ComposeManageScreen / ManageSection / LazyListScope.manageSection — 管理类列表页统一框架
- ComposeEditDialog — 编辑对话框基类（标题/确认/取消/滚动统一）
- ComposeImportDialog — 导入对话框基类（选文件/进度/错误统一）

首个验证页：CoverCollectionDetailActivity 去掉 RecyclerView + Adapter，
改用 CoverCollectionDetailScreen（AppManagementScaffold + LazyVerticalGrid）。

### Phase 2（部分）✅ 已完成
新增 ComposeRootBinding：不依赖 XML 的 ViewBinding 替代品，让「整页都是 Compose」
的 Activity 彻底删掉内容仅为 ComposeView 的 XML 外壳。

已去 XML 外壳并删除布局文件的页面（7 个）：
- AiWorldBookManageActivity（activity_ai_world_book_manage.xml）
- BookshelfTagManageActivity（activity_bookshelf_tag_manage.xml）
- AiProviderManageActivity / AiImageProviderManageActivity（activity_ai_provider_manage.xml）
- AutoTaskActivity（activity_auto_task.xml）
- AutoTaskDebugActivity（activity_auto_task_debug.xml）
- AutoTaskEditActivity（activity_auto_task_edit.xml）
- AiChatActivity（activity_ai_chat.xml）

### 后续
按上文 Phase 1~4 继续，每步要求：迁移一个完整组件 → 编译通过 → 本地提交。
### Phase 1 · 弹窗迁移 ✅ 全部完成（dialog_*.xml 清零）

`app/src/main/res/layout/dialog_*.xml` 从 28 个降到 **0 个**。

迁移方式分三档：
1. **纯 Compose 重写**（表单/列表型）：DictDialog、ContentEditDialog、SettingsDialog、SelectSectionExportDialog、ImageAlphaBlurDialog、SimulatedReadingDialog、TxtTocRuleEditDialog、TxtTocRuleDialog、ChangeCoverDialog、UrlOptionDialog、SelectionSearchEngineManageDialog、AiImagePreviewDialog、ReadSelectionImageDialog 等
2. **Compose 外壳 + AndroidView/RecyclerView**（保留复杂列表与交互）：ChangeBookSourceDialog、ChangeChapterSourceDialog、CacheChapterDialog、SourceLoginDialog、FilePickerDialog、SelectionWebSearchDialog、ReadAloudDialog、PhotoDialog、CodeDialog、KeyboardAssistsConfig、ServersDialog、EffectiveReplacesDialog、ReadRecordDialog，统一由 ComposeRecyclerDialogFragment 提供标题/底栏/空态
3. **代码构建容器**（体量过大、逻辑与 XML 深度耦合）：ThemePackageEditView（主题编辑表单）、BottomWebViewSheetView（网页浮层容器）——XML 已删，内部仍为 View，后续可继续 Compose 表单化

新增基础设施：
- ComposeRecyclerDialogFragment — 列表型弹窗 Compose 外壳（标题/副标题/顶部动作/底部按钮/RecyclerView 插槽）
- ComposeDialogFragment.execute — 对齐 BaseDialogFragment 的协程辅助
- ComposeTextInputDialog 增加 onCancel / onDismissAction
- ComposeDialogAdapters 增加 FragmentActivity 版 showComposeTextInputDialog / showComposeSuggestionTextInputDialog，并统一把 onPositive 放到末位以支持尾随 lambda

顺带清理不再使用的 item 布局与适配器：item_font.xml/FontAdapter、item_toc_regex、item_cover/CoverAdapter、item_path_picker、item_file_picker。

### 后续
- Phase 2 剩余：MyFragment、ConfigActivity 外壳（activity_config 等）去 XML
- Phase 3：管理类 Activity 逐个 Compose 化（书籍/书源/规则等管理页）
- Phase 4：AboutActivity、ReadRecordActivity、ReadStyleDialog
- 可继续：ThemePackageEditView / BottomWebViewSheetView 内部表单 Compose 化，替换临时 View 构造
### Phase 2 / Phase 3 · Activity 外壳去 XML（进行中）

已删除的 activity 布局（12 个）：
- activity_file_manage.xml（纯容器 → FileManageActivity 用 ComposeRootBinding）
- activity_welcome.xml（启动页整体 Compose 重写，含九宫格启动图）
- activity_s3_container_manage.xml（S3/Library 容器管理共用 → ComposeRootBinding）
- activity_ai_image_provider_edit.xml（内容已是 Compose → ComposeRootBinding）
- activity_cover_collection_detail.xml / activity_cover_collection_manage.xml（ComposeRootBinding，管理页补 Compose 顶栏）
- activity_chapter_list.xml（TocActivity → ComposeRootBinding）
- activity_source_login.xml（程序化 FrameLayout 容器 + ids.xml）
- activity_translucence.xml（新增 TranslucenceRootBinding，5 个透明 Activity 共用）
- activity_config.xml（确认无引用后删除，ConfigActivity 早就是程序化 ViewBinding）
- activity_qrcode_capture.xml（程序化 TitleBar + 容器）
- activity_reader_asset_preview.xml（整体 Compose 重写，WebView 走 AndroidView）

新增基础设施：
- TranslucenceRootBinding（透明加载层）
- ids.xml 补 config_frame_layout / source_login_container / qr_fragment_container
- 复用 ComposeRootBinding 的页面：文件管理、目录、封面图集、素材预览、启动页、容器管理、AI 图片供应商编辑

剩余 activity_*.xml：41 个（书籍信息、阅读器、书源管理/编辑、RSS、音频/视频、调试页等 View 深度耦合页面）。
### Phase 3 · 管理页去 XML（续）

本轮去外壳的 activity（6 个）：
- activity_all_bookmark.xml（书签页，Compose 顶栏 + 导出菜单）
- activity_dict_rule.xml（词典规则，去掉隐藏的 SelectActionBar 死代码）
- activity_replace_rule.xml / activity_txt_toc_rule.xml / activity_rss_source.xml / activity_book_source.xml（管理页统一改造：ComposeRootBinding + AppManagementScaffold 已有顶栏，删除 TitleBar/SelectActionBar 与对应的 XML）
- activity_rule_sub.xml（规则订阅）

同时修复一个真实的启动闪退隐患：
- 所有程序化 ViewBinding（ComposeRootBinding / TranslucenceRootBinding / SourceLoginRootBinding / QrCodeRootBinding）从属性初始化改为 `by lazy`。
  原因：Activity 构造期（`newActivity`）还没 `attachBaseContext`、也没 `initTheme`，此时创建 ComposeView/TitleBar/RotateLoading 会解析主题属性失败，
  表现为 `Unable to instantiate activity ComponentInfo{...}`。lazy 后首次访问发生在 `onCreate` 的 `setContentView(binding.root)`，主题已就绪。

剩余 activity_*.xml：33 个（书籍信息/阅读器/书源编辑/RSS 编辑/音视频/调试页等 View 深度耦合页面）。
### Phase 3 · 列表页/WebView 页去 XML（续）

本轮去外壳的 activity（9 个）：
- activity_about.xml（关于页：Compose 顶栏 + 摘要卡片 + FragmentContainerView）
- activity_explore_show.xml（发现列表：Compose 顶栏 + 页码选择，屏幕已有 Compose 列表）
- activity_cache_manage.xml（缓存管理：Compose 顶栏/搜索/三模式 Tab/批量栏）
- activity_cache_book.xml（缓存列表：Compose 顶栏/副标题 + 动作列表菜单）
- activity_highlight_rule_manage.xml（高亮规则管理：Compose 搜索/摘要/空态/添加按钮）
- activity_rss_search.xml（RSS 搜索：Compose 搜索框 + FragmentContainerView）
- activity_rss_favorites.xml（RSS 收藏：Compose 顶栏 + TabRow 驱动 ViewPager）
- activity_web_view.xml（网页浏览：Compose 顶栏/进度/全屏，WebView 走 AndroidView）
- activity_rss_read.xml（RSS 阅读：Compose 顶栏/进度/全屏/收藏/朗读，WebView 走 AndroidView）

剩余 activity_*.xml：25 个，集中在表单页（书源/RSS 源/替换/段落/高亮编辑、主题管理、代码编辑）、阅读器家族（阅读/漫画/音频/视频/阅读记录）、书籍详情/搜索、调试页。
### 段评（本章说）规则 · 第一版

数据层：
- ReviewRule 扩展为 阅读T 结构：enabled + 段评统计（reviewSummaryUrl/summaryListRule/summaryParagraphIndexRule/summaryParagraphDataRule/summaryCountRule）+ 段评详情（reviewDetailUrl/nextPageUrl/detail* 八项）+ 子评论（reply* 六项），旧字段保留兼容。
- BookSource 的 ReviewRule TypeConverter 从占位（永远 null/"null"）改为真实 JSON 序列化/反序列化，ruleReview 现在能落库。

UI：
- 新增独立页 ReviewRuleEditActivity（Compose）：
  - 顶部胶囊快捷导航：段评统计URL / 段评统计列表 / 段落索引 / 段评数量，点击滚动到对应子项
  - 分组：启用开关、段评统计（5 项）、段评详情（8 项）、子评论（6 项），底部规则说明
  - 保存写回 BookSource 并通过 result 把最新 ReviewRule 回传编辑页，避免内存覆盖
- BookSourceEditActivity 菜单新增「段评规则」，先保存书源再进入段评页，返回后同步内存中的 ruleReview。

下一步（阅读侧）：按 ruleReview 抓取统计/详情，正文渲染段评气泡 + 详情弹窗（参考 阅读T 的 ReviewDetailDialog / JsSourceReview）。
### 段评（本章说）· 第二版：阅读侧 + 书源编辑 Tab

阅读侧：
- ReviewService（model/review）：AnalyzeUrl + AnalyzeRule 抓统计/详情，URL 模板变量 {{bookUrl}} {{bookName}} {{bookBaseUrl}} {{chapterUrl}} {{chapterTitle}} {{chapterIndex}} {{paraIndex}} {{paraData}}，支持子评论递归。
- ReviewListActivity（Compose）：独立段评页，章节段评统计列表 → 点击进详情（评论 + 子评论），加载/空/错误/规则未启用状态。
- 阅读页菜单 menu_enable_review 只有在书源 ruleReview.enabled 时才显示，点击进入段评页。

书源编辑：
- 「段评」Tab（第 7 个）：19 条规则（统计 5 + 详情 8 + 子评论 6），共用顶部启用开关 cb_is_enable_review。
- Tab 下方 ComposeView 胶囊快捷导航（段评统计URL/统计列表/段落索引/段评数量），点击滚动到对应规则项。
- ReviewSubNav.kt（Compose 组件）；ReviewRule 与 BookSource 双向读写已接好。
### Phase 3 · 外壳清理续（RSS 调试 + 全文搜索）

- RssSourceDebugActivity：Compose 顶栏 + 搜索框 + 辅助面板（我的/系统/分类/内容页 chips）+ RecyclerView；菜单改动作列表。
- SearchContentActivity：Compose 顶栏 + 搜索框 + 底部信息条（计数/上/下/停止）+ RecyclerView；替换/正则开关收进动作列表，搜索逻辑改主线程状态更新。

剩下 activity_*.xml：23 个（主界面/书籍详情除外）。
### Phase 3 · 外壳清理（1/2/3 批）

本轮去 activity 外壳（9 个）：
- activity_reader_asset_manage（素材管理：Compose 顶栏+搜索+筛选 chips+汇总+RecyclerView+底部操作）
- activity_ai_image_gallery（AI 生图库：搜索+筛选 chips+Grid RecyclerView+批量条）
- activity_source_debug（书源调试：搜索+辅助 chips 面板+RecyclerView）
- activity_arrange_book（书架管理：顶栏+搜索+RecyclerView+SelectActionBar AndroidView）
- activity_paragraph_rule_edit（段落规则编辑，Compose 表单）
- activity_highlight_rule_edit（高亮规则编辑，Compose 表单+WebView 预览）
- activity_replace_edit（替换规则编辑，Compose 表单）
- activity_book_info_edit（书籍信息编辑，Compose 表单+CoverImageView）
- ReadMenuCustomButtonEditActivity 共用 activity_paragraph_rule_edit 的 layout，也一并改 Compose

注意：Compose 里不能用 stringResource() 于非 @Composable 函数（用 getString）；属性名 getRule()/getButton() 会与 var 属性的 getter 冲突，改名 buildRule()/buildButton()。

剩余 activity_*.xml：15 个（书源编辑、RSS 源编辑、代码编辑、主题管理、搜索页、导入页、阅读器/漫画/音视频、图片裁剪、阅读记录、RSS 文章、主界面、书籍详情）。
### Phase 3 · 外壳清理（4 批：搜索 / 导入 / 两源编辑）

本轮把 activity 外壳换成「编程式 ViewBinding」（RootBinding 类实现 ViewBinding，属性名与原 XML binding 一致，Activity 代码基本不改）：

- activity_book_search → BookSearchRootBinding（SearchView 组件 + ComposeView 结果/输入帮助 + 源分组条 + FAB）。
- activity_import_book → ImportBookRootBinding（TitleBar+view_search、tvPath、tvGoBack、RefreshProgressBar、RecyclerView、tvEmptyMsg、SelectActionBar 共用 Base/ImportBook/RemoteBook 三个 Activity）。
- activity_rss_source_edit → RssSourceEditRootBinding（4 个 CheckBox + 2 个 Spinner + TabLayout + RecyclerView）。
- activity_book_source_edit → BookSourceEditRootBinding（Spinner + 5 个 CheckBox + TabLayout + reviewSubNav ComposeView + RecyclerView）。

新增 ids.xml 条目：title_bar, lay_top, tv_path, tv_go_back, refresh_progress_bar, recycler_view, tv_empty_msg, select_action_bar, sp_type, ly_type, tab_layout, cb_* 等（原布局的 id 在删掉 XML 后要补到 ids.xml）。
注意：TitleBar 的 contentLayout 属性只在 XML 生效，代码里手动 `LayoutInflater.inflate(R.layout.view_search, titleBar)`。
StrokeTextView 构造要求 attrs 非空 → 传 null；ThemeCheckBox 同理（改用 AppCompatCheckBox）。

剩余 activity_*.xml：11 个（code_edit、theme_manage、image_crop、read_record、rss_artivles、audio_play、video_player、manga、book_read、book_info、main）。
### Phase 3 · 外壳清理（5 批：code_edit / theme_manage / image_crop）

- activity_code_edit → CodeEditRootBinding（TitleBar + Sora CodeEditor + 搜索/替换面板：Switch、两个 TextInputEditText、4 个 Button、2 个 ImageView）。
- activity_theme_manage → ThemeManageRootBinding（TitleBar + tabBar(btnDay/btnNight) + tvSummary + recyclerView + btnAdd + contentContainer）。
  ThemeManageActivity 的 initView 改：隐藏 tabBar/tvSummary/recyclerView/btnAdd，向 contentContainer 塞 ComposeView(ThemePackageManageScreen)。
  这个 layout 是 16 个 Activity 共用的（AppearanceKit/BubbleManage/TopBarManage/BookInfoManage/… 等）——
  加了一个兼容壳 io.legado.app.databinding.ActivityThemeManageBinding : ThemeManageRootBinding（带 companion inflate），
  其余 Activity 一个没改就继续能编译（仍用原 ActivityThemeManageBinding 名）。
- activity_image_crop → ImageCropRootBinding（PhotoView + ImageCropOverlayView + action_bar 的 cancel/confirm 按钮）。

剩余 activity_*.xml：8 个（read_record、rss_artivles、audio_play、video_player、manga、book_read、book_info、main）。
### Phase 3 · 外壳清理（6 批：read_record / rss_artivles / manga）

- activity_read_record → ReadRecordRootBinding（35 个 id：标题/日期头/6 个 ComposeView 面板 + 热力图 ReadHeatmapView 等）。
  ReadRecordFragment 也共用该 layout → 改 `BaseFragment(0)` + override onCreateView 返回 rootBinding.root（不再用 Fragment(layoutID)）。
- activity_rss_artivles → RssSortRootBinding（TitleBar + tabsContainer + ViewPager）。
- activity_manga → ReadMangaRootBinding（WebtoonFrame/WebtoonRecyclerView/ReaderInfoBarView/MangaMenu/loading 层）。

剩余 activity_*.xml：5 个（audio_play、video_player、book_read、book_info、main）。
### Phase 3 · 最终批：audio_play / video_player / book_read / book_info / main —— activity_*.xml 清零

- activity_audio_play → AudioPlayRootBinding（封面/歌词/进度条/底部控制；ThemeSeekBar/ThemeProgressBar 构造改可空 attrs）
- activity_video_player → VideoPlayerRootBinding（VideoPlayer + 底部 tab 面板 intro/toc/info）
- activity_book_read → ReadBookRootBinding（ReadView/EpubReadView/ReadMenu/SearchMenu/AI 面板/朗读面板；ReadView 构造改可空 attrs）
- activity_book_info → BookInfoRootBinding（45 id 的详情页：封面头/信息页/详情内容/目录面板/底部操作条）
- activity_main → MainRootBinding（48 id：ViewPager 主容器 + 底部导航玻璃 + 侧边导航）

至此 res/layout/activity_*.xml = 0（全部去 activity 外壳，改用编程式 ViewBinding）。

⚠️ 提醒：这批大页面（book_info/main 等）的编程式布局是**精简复刻**（结构/字段名一致，但部分 ConstraintLayout 约束与视觉细节可能和原 XML 有出入），后续要按真机逐页走查调一下视觉。
### 书源编辑页 UI 对齐 阅读T（2026-12-17）

- 新增 `io.legado.app.ui.widget.FieldNavBar`（从 T 移植，按 ARC 主题色适配）：每 tab 的字段快速定位胶囊条，点击滚到字段、滚动反向高亮。
- BookSourceEditRootBinding 重做：TitleBar → 可折叠「摘要卡片」（llTopHeader: tvTopSummary + ivTopArrow；llTopExpand: book_type ChipGroup（Text/Audio/Image/File/Video 5 chip）+ FlexboxLayout 的开关 Chip：cbIsEnable/Explore/Cookie/Review/EventListener/CustomButton）→ TabLayout → fieldNav → RecyclerView。
- BookSourceEditActivity：换成 ChipGroup checkedChipId 读写 bookSourceType（加 chip_type_video 保留 ARC 原 video 类型），chip 的 isChecked 直接读写（Chip 是 Checkable）；新增 toggleTopExpand/upTopSummary（折叠头摘要：类型 · 各开启项）；setEditEntities 里 fieldNav.setLabels(entities.hint)。
- 删除了旧的 ReviewSubNav（仅段评 tab 用的 Compose 胶囊）→ 所有 tab 统一用 FieldNavBar。