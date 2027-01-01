# legado lyre

[中文](README.md) · [English](English.md)

<p align="center"><img width="125" height="125" src="docs/lyre_icon.png" alt="legado lyre"></p>

legado lyre 基于 [legado-Arc](https://github.com/Rimchars/legado) 第十五版（`3.26.09242230`）继续维护，上游依次来自 [Luoyacheng/legado](https://github.com/Luoyacheng/legado) 与 [gedoor/legado](https://github.com/gedoor/legado)。

应用不内置书籍内容。你可以自行添加书源，也可以导入本地 TXT、EPUB 书籍。

## 下载与更新

- [GitHub Releases](https://github.com/CrosSingMoe/legado/releases)：公开版本、安装包和更新说明。
- 当前源码版本为 `3.26.123022`（基于 ARC 第十五版 `3.26.09242230`），Debug 构建命令：`./gradlew :app:assembleAppDebug`。

## 相对 ARC 的改动

- 应用名改为 **legado lyre**，新图标（adaptive icon + 各密度图标）。
- 修复换界面主题/应用主题套件后，卡片壁纸、启动页、顶栏壁纸仍然沿用上一个主题的问题；主题中缺省的界面效果字段清回默认；保存/导入主题包不再兜底拷贝当前壁纸。
- 切换排版包时把阅读排版改动（边距、行距、段距、字体、背景等）写回排版包快照，不再切走就丢；排版包导入同名自动去重。
- 高亮规则按排版包精确绑定（多选勾选，不再误绑全部规则）；修复高亮/背景图跨排版串图。
- 修复自定义字体下「字体粗细」不生效（单字重字体退回系统粗体合成）。
- 书源正文格式化时清理 `<?xml ...?>` 声明、`<head>`、`<style>`、`<script>` 等废信息。
- 阅读菜单顶栏、章节栏、底部面板和目录弹窗统一走弹窗外观控制（不透明度/背景色/圆角/字体/字号），顶栏改为左/右/下三边细边框；亮度滑块并入进度条行（点击亮度按钮在上方弹出竖条）。
- 移除阅读 → 界面 → 外观里重复的「预设管理」；方案管理仍保留在方案页。
- 文件关联支持从 QQ 等应用用 ARC 打开 `.red`（高亮规则/主题包）和 `.ttf`/`.otf` 字体，字体导入后可一键设为阅读字体。

## 本轮更新

第十五版新增阅读主题与加载模板，并改善分页、翻页和详情页体验：

- 新增 Minecraft、明日香、诡秘之主、哆啦 A 梦四套内置阅读主题。
- 新增固定画框的滚动模板，四周装饰保持固定，正文在中央阅读框连续滚动；分页模板可单独设置翻页方式。
- 新增独立 EPUB 加载模板，默认「山茶花」，支持预览、复制编辑和导入导出，背景延伸至状态栏并适配日夜模式。
- 页面模板统一管理字体、配色、页眉页脚和布局，隐藏不适用的原生排版设置。
- 修复引号、反引号及段评图片提前跳页引起的大片留白，优化前后页快照、连续翻页与跨章衔接。
- 优化详情页加载、刷新和网页简介，定时任务入口统一放到「更多」菜单。

[查看第十五版完整更新文案](docs/releases/2026-09-24-v15.md) · [更新日志](CHANGELOG.md)

## 功能总览

| 方向 | 主要能力 |
| --- | --- |
| 阅读 | 书源与本地书籍、原生与 EPUB 排版、翻页动画、阅读样式、书签与进度 |
| 书架与详情 | 列表和网格、分组、标签、批量管理、沉浸详情、目录与定时更新 |
| 高亮与模板 | 本地 RED 规则、图案高亮、字体选择、页面 HTML/CSS/JavaScript、横排与竖排 |
| 素材与主题 | 共用图片字体库、日夜主题、背景、高级标题、页眉页脚与气泡 |
| 听书与多媒体 | 系统和网络 TTS、原文跟随、跨应用悬浮控件、漫画与视频入口 |
| AI | 可配置 AI 服务、书源搜索、书籍与章节读取、阅读记录查询及联网工具 |
| 自动化与数据 | 定时任务、缓存、备份恢复、WebDAV、对象存储与容器管理 |
| 网络 | DNS/DoH 选择、按功能分流、域名例外、服务配置与测速 |

[查看详细功能及模式差异](docs/features.md)

## 使用文档

- [页面模板：应用、分享与编写](docs/reader-templates.md)
- [网络与 DNS](docs/doh-network.md)
- [高级标题等视觉资源包](docs/visual-resource-packages.md)
- [段落规则和气泡包导入](docs/online-package-import.md)
- [Web 与 Content Provider API](api.md)
- [上游帮助文档](https://www.yuque.com/legado/wiki)

高亮规则使用本地 `.red` 文件导入。完整图片图案与复杂 CSS 效果使用 EPUB 渲染；普通正文的 EPUB 模式当前不启用段落规则与 `pclick`，原始图片 `click` 和替换净化继续支持。页面模板库提供独立备份。

本版已完成自动化与浏览器检查，尚未完成 Android 真机显示、触控和整机帧率验收。问题反馈请提供版本、渲染模式和复现步骤。

## 开源与致谢

legado lyre 是站在前辈们肩膀上的改版，感谢上游与同人改版作者们的积累：

- [gedoor/legado](https://github.com/gedoor/legado) — 最初的 Legado
- [Luoyacheng/legado](https://github.com/Luoyacheng/legado) — 阅读 Archive（ARC）的直接上游
- [Rimchars/legado](https://github.com/Rimchars/legado) — legado-Arc，lyre 的起点
- [LLLLHO/legado-yu](https://github.com/LLLLHO/legado-yu) — 书架顶部布局（书封 / 书脊 / 轮播图）与书架轮播图图集管理参考
- legado-E、legado-ng、legado-T、legado-md3 等改版的作者们 — 高亮规则、JS 单文件书源、主题/排版/导入兼容等思路与代码参考
- 以及所有书源、主题、排版包作者与测试反馈的朋友们

本项目遵循 GNU GPL-3.0，与上游许可保持一致。定时任务功能感谢明月的贡献与支持。

项目使用了 Rhino、Jsoup、OkHttp、Glide、Miuix、Paged.js 等开源组件；各组件保留各自许可。项目许可见 [LICENSE](LICENSE)，应用内使用的组件说明见 [开源许可](app/src/main/assets/LICENSE.md)。

历史说明保存在 [2026 年 7 月更新记录](docs/changelog/2026-07.md) 和 [上游历史日志](docs/changelog/upstream-2022.md)。
