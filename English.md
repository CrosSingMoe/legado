# legado lyre

[English](English.md) · [中文](README.md)

legado lyre continues the legado-Arc branch (v15, `3.26.09242230`), which itself builds on [Luoyacheng/legado](https://github.com/Luoyacheng/legado) and upstream [gedoor/legado](https://github.com/gedoor/legado).

The app does not include books or book sources. Add your own sources or import local TXT and EPUB files.

## Downloads

- [GitHub Releases](https://github.com/CrosSingMoe/legado/releases)
- Current source version is `3.26.123022` (based on ARC v15 `3.26.09242230`). Debug build: `./gradlew :app:assembleAppDebug`

## Features

- Read from configurable book sources or local files, with bookmarks, chapter caching and reading progress.
- Organize books with groups, custom tags, batch management and an immersive details page.
- Use native rendering or EPUB rendering for ordinary text, with separate layout settings.
- Import local Reeden `.red` highlight rules, search and edit rules, and select fonts and background images.
- Customize first and continuation pages with HTML, CSS and JavaScript. Built-in themes include Minecraft, Asuka, Lord of the Mysteries and Doraemon. Scrolling templates keep the frame fixed while the text scrolls.
- Customize EPUB loading screens in My → Interface settings. Camellia is the default, with day/night palettes and artwork extending behind the status bar.
- Share locally imported images and fonts between highlight rules and page templates.
- Preload nearby chapters and reuse laid-out WebViews to reduce work during page turns. Smooth mode prepares up to four nearby chapters; Extreme mode prepares up to six.
- Configure themes, backgrounds, advanced headers and footers, comment bubbles and reading controls.
- Use system or network TTS, text following, floating playback controls, and comic or video entry points.
- Configure AI services and reading tools, scheduled tasks, backups, WebDAV and object storage.
- Configure DNS/DoH providers, routing by feature, domain exceptions and DNS measurements.

## Rendering differences

Complex highlight artwork and CSS use EPUB rendering; native text supports basic text highlighting. Ordinary text in EPUB mode currently does not run paragraph rules or `pclick`; original image `click` actions and replacement rules remain supported. Page templates apply to ordinary text in EPUB mode and have a separate library backup.

DoH is off by default and configuration changes require an app restart. Requests made internally by WebView pages and system or third-party TTS do not automatically follow native-client DNS routing.

## Documentation

- [Full feature guide (Chinese)](docs/features.md)
- [Version 15 release notes (Chinese)](docs/releases/2026-09-24-v15.md)
- [Page templates](docs/reader-templates.md)
- [Network and DNS](docs/doh-network.md)
- [Changelog](CHANGELOG.md)
- [API](api.md)

This release has passed automated checks, browser rendering comparisons and APK validation. Android device appearance, touch responsiveness and whole-app frame rate have not been measured.

## Credits

legado lyre stands on the work of upstream and community forks:

- [gedoor/legado](https://github.com/gedoor/legado) — the original Legado
- [Luoyacheng/legado](https://github.com/Luoyacheng/legado) — direct upstream of Reading Archive (ARC)
- [Rimchars/legado](https://github.com/Rimchars/legado) — legado-Arc, the starting point of lyre
- [LLLLHO/legado-yu](https://github.com/LLLLHO/legado-yu) — reference for the bookshelf top layouts (covers / spines / carousel) and bookshelf carousel collection management
- The authors of legado-E, legado-ng, legado-T, legado-md3 and other forks — for ideas and code reference on highlight rules, JS single-file book sources, themes, layouts and import compatibility
- All book source, theme and layout package authors, and friends who tested and reported issues

This project is licensed under GNU GPL-3.0, consistent with upstream. Thanks to Mingyue for the scheduled task contribution.

See [LICENSE](LICENSE) and the [third-party license notices](app/src/main/assets/LICENSE.md).
