# RootBinding 属性核对报告

对照每个 `*RootBinding.kt` 与其替代的原 `activity_*.xml`（从 git 历史导出，见 `D:\Legado_ARC\xml_audit\`）。

## 已修复

| 页面 | 修复内容 |
|---|---|
| **Main** | 补回 ConstraintLayout 约束（底栏 bottomToBottom=parent、底部玻璃 0dp+marginEnd+elevation+锚搜索按钮、侧栏 66% 宽+四边约束、scrim 全屏+遮罩色）；侧栏整体重写：content padding、header minHeight/padding、头像 CardView 54dp+圆角、头像/背景 scaleType/无无障碍、headerTexts 权重、目标文字颜色/字号/加粗、scroll 透明+clipToPadding+overScrollMode+padding；rowBuilder 补行高/margin/padding/图标尺寸/背景/文字权重+ellipsize+颜色+字号+加粗；书架分组 margin+gone；AI 行 gone+图标；搜索行高度/margin/padding/图标/文字；补匿名搜索文字；根 layoutParams、侧栏 elevation；硬编码色改主题色 |
| **BookSearch** | elevation 8f→8dp；FAB margin 四边 16dp |
| **ReadBook** | 光标左右 ImageView 补 wrap_content |
| **ImportBook** | lay_top elevation 1f→1dp；tv_go_back layout_gravity=center |
| **ThemeManage** | btn_add 加粗 |
| **RssSourceEdit** | 两个 Spinner 应用 R.style.Spinner；tab_layout 背景+elevation 3dp |
| **ReadManga** | 加载圈 改 CircularProgressIndicator（白色） |
| **ReadRecord** | iv_component_menu/iv_rank_more/iv_goal_edit 着色；tv_record_date/tv_heatmap_title/sectionTitle 宽度 wrap_content |
| **VideoPlayer** | tab_toc/tab_info 文字色 tv_text_summary；tv_name/tv_author/来源/来源名 去字体内边距；iv_chapter 着色；iconView 补 contentDescription+着色；accentBtn radius 5dp |
| **AudioPlay** | 根背景改 @color/background；封面加 accent 边框 2dp；FAB 背景/图标色/elevation/边距 16dp；进度条背景 tint |
| **BookInfo** | scrollView fitsSystemWindows；llInfo 透明+padding；arcView 背景；tvName 加粗/去内边距；tvAuthor margin/ellipsize/去内边距；ic_book_last 尺寸/着色；tvLasted/tvReadTime 权重/颜色/字号；分组/来源/目录图标+着色；tvGroup/tvOrigin/tvToc 样式；AccentBgTextView 补 radius/padding；tab 背景/字号/文字色；封面 CardView 圆角/无阴影；llInfoPage/llDetailContentPanel/llCatalogPanel/llTocPage/llIntroPage 背景+padding+权重；tocScrollView/tvTocFull/tvIntroContainer/tvIntroToggle；catalogHeader/tvCatalogTitle/tvCatalogPage/etCatalogSearch/rvCatalog；底部按钮 48dp+背景+radius；divider 颜色+gone |
| **BookSourceEdit** | tab_layout 高 36dp/elevation 3dp/背景；recyclerView 默认 LinearLayoutManager |
| **RssSort** | tabsContainer 背景色 |

## 未处理（低影响或结构性差异）

- 原 XML 用 ConstraintLayout，Kotlin 多用 LinearLayout 堆叠（约束不再适用，属迁移设计差异，非漏配）
- 匿名分隔 View / 匿名文字在部分页面未复刻（无 id，代码也未必引用）
- AudioPlay 歌词库 LyricViewX 的 `lrcCurrentTextColor`/`lrcPadding`（库无公开 setter，避免猜错 API）
- 部分 `includeFontPadding`（TextView 无公开属性，需 paint 层处理）
- `app:tint` 与 `setColorFilter` 在个别图标上等价但写法不同
