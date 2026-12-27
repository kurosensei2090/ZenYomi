# Changelog

All notable changes to **ZenYomi** will be documented in this file.

---

## [v1.1.2] - 2026-12-24

### 🌟 Overview of Release 1.1.2 (Builds 181 – 187)
ZenYomi v1.1.2 adds persistent per-chapter translation badges (`文A %`) on manga chapter rows, switches the downloaded chapter menu to **Re-translate chapter** (`إعادة ترجمة الفصل` in Arabic) when translations already exist, and tracks per-chapter translation percentage (#103, Build 181), adds Android native `ImageDecoder` fallback, natural page-order sorting, and per-page error resilience in **Export translated CBZ**, alongside a high-contrast stylized-font OCR pass for distorted manga/manhwa lettering (#101, Build 182), hardens chapter translation against stalls with `TimeoutCancellationException` handling, 1-time auto-retry on slow/failing pages, and automatic cleanup of corrupted cache files (#103, Build 183), fixes incomplete subtitle file downloads by resolving/merging full HLS `.m3u8` WebVTT subtitle playlists, hardening FFmpeg subtitle extraction flags, and validating/flushing saved subtitle files (#104, Build 184), speeds up manga translation with chapter-level `AUTO` script detection, adaptive quadrant/stylized passes, next-page prefetching, bounded OCR concurrency + pixel-budget downsampling against OOM crashes, and caching of text-free pages without skipping low-dialogue pages (#101, Build 185), adds `MangaTranslationService` (`dataSync` foreground service + wake lock) so chapter translation continues reliably in the background when switching to other apps (#103, Build 186), and improves `.ass`/`.ssa` subtitle format detection and preservation when downloading, extracting, or exporting to Downloads (#104, Build 187).

### 🎨 New Features & Changes
- **Preserve `.ass` / `.ssa` Subtitle Format on Download & Extraction (Issue #104, Build 187)**:
  - Decoded subtitle bytes to UTF-8 before format sniffing (up to 16 KB) and expanded `detectFormat()` to recognize `[V4+ Styles]`, `[V4 Styles]`, and `Dialogue:` headers.
  - Updated `exportToDownloads()` `MediaStore.Downloads` MIME type to `application/octet-stream` so Android does not append `.txt` to `.ass` files.
  - Updated `extractEmbeddedSubtitleToDownloads()` to retry with `-c:s ass` (preserving `.ass`) before falling back to `.srt` when `copy` fails on ASS/SSA tracks.
- **True Background Chapter Translation Foreground Service (Issue #103, Build 186)**:
  - Added `MangaTranslationService` (`android:foregroundServiceType="dataSync"` with partial wake lock) started by `MangaPanelTranslator.startMultiChapterTranslation()` so chapter translation keeps running smoothly when switching to another app or turning off the screen, while preserving Pause / Resume / Cancel notification controls.
- **Faster, More Stable Manga Translation & Smart Text-Free Page Skipping (Issue #101, Build 185)**:
  - **Faster Without Quality Loss**: Cached the dominant chapter script in `OcrScript.AUTO` mode (with automatic fallback if a page has 0 hits), avoided redundant stylized quadrant passes when full-tile passes already detect text, and added next-page prefetching during chapter translation.
  - **Crash & OOM Prevention**: Bounded concurrent OCR tile processing (`Semaphore(2)`) and added a 16MP decode pixel budget (`MAX_DECODE_PIXELS`) with automatic `inSampleSize` / `ImageDecoder.setTargetSize` downsampling for oversized pages.
  - **Smart Page Skipping**: Cached empty `PageTranslationResult` entries after full + quadrant fallback verification so truly text-free pages are never retried twice or re-OCR'd, while pages with even a single small speech bubble are never skipped.
- **Complete Subtitle File Downloads & HLS Playlist Merging (Issue #104, Build 184)**:
  - Added HLS `.m3u8` subtitle playlist resolution (`resolveHlsSubtitleIfNeeded`) in `SubtitleTranslator` so segmented `.vtt` tracks are fetched and merged completely instead of saving only the playlist or a single chunk.
  - Hardened `runFfmpegSubtitleExtract()` with `-rw_timeout 30000000`, `-fflags +discardcorrupt+genpts`, removed premature `-reconnect_at_eof 1`, validated extracted subtitle cues (`hasValidSubtitleCues`), and flushed output streams in `exportToDownloads()`.
- **Anti-Stall Timeout Handling, Auto-Retry & Corrupt Cache Cleanup (Issue #103, Build 183)**:
  - Fixed `TimeoutCancellationException` in `startMultiChapterTranslation` so per-page `45s` timeouts are caught cleanly instead of cancelling the entire chapter queue, and added a 1-time automatic retry before continuing to the next page.
  - Added automatic deletion of corrupted/malformed translation cache files in `getCachedForPage()`.
- **Native ImageDecoder Fallback, Safe CBZ Export & Stylized Font OCR (Issue #101, Build 182)**:
  - Added Android platform `android.graphics.ImageDecoder` (API 28+, software-allocated) as a fallback in `MangaPanelTranslator.decodePageBitmap()` to fix `"Export failed: Unable to decode page image"` on modern image formats.
  - Updated `exportTranslatedCbz()` to sort pages in natural numeric order and preserve original page bytes if any individual page fails decoding.
  - Added a `1.55f` high-contrast grayscale stylized-font OCR pass (`prepareTileForOcr`) and increased upscaling up to `2.4x` on smaller tiles to improve recognition of distorted manga/manhwa fonts.
- **Chapter Translation Badge, Percentage & Re-translate Menu (Issue #103, Build 181)**:
  - Added persistent `ChapterTranslationStats` tracking (`chapter_meta_<id>.json` + `chapterStatsMap`) in `MangaPanelTranslator`.
  - Added a `文A <percent>%` pill badge on translated chapter rows (`MangaChapterListItem`) to clearly distinguish translated chapters from plain downloaded chapters and show partial vs. 100% progress.
  - Updated `ChapterDownloadIndicator` to display **Re-translate chapter** (`إعادة ترجمة الفصل`) instead of **Translate chapter** when translations are already cached, and show **Export translated CBZ** / **Delete translation** for translated chapters.

---

## [v1.1.1] - 2026-12-22

### 🌟 Overview of Release 1.1.1 (Builds 161 – 180)
ZenYomi v1.1.1 upgrades **In-Reader Manga Panel Translation** with non-blocking background chapter translation so users can keep reading while an entire chapter translates, complete with **Pause / Resume**, **Cancel**, and **current-page-first** priority queuing (#99, Build 161), makes **Light / Dark** bubble backgrounds 100% solid by default with a live **Background Opacity** slider (#99, Build 162), adds **Translate chapter** support directly on downloaded chapters from the Manga chapter list with unified cache keys across online and `.cbz` archive downloads (#99, Build 163), adds sequential **Translate downloaded chapters** in the top `⋮` menu, an Android progress notification, and live `文A` circular progress indicators on chapter rows (#99, Build 164), adds `tachiyomi.decoder.ImageDecoder` fallback so **AVIF**, **JXL**, and **HEIF** manga pages translate cleanly (#101, Build 165), introduces a lightweight **Floating Glass Navigation Bar** with a toggle in *Settings → Appearance* (#102, Build 166), adds **Pause / Resume / Cancel** notification actions, clearer pause state feedback, **Auto-translate downloads**, and single/all translation deletion synced with chapter deletion (#99, Build 167), converts **AVIF / JXL / HEIF** downloaded pages to JPEG so `.cbz` chapters open in external readers too (#101, Build 168), localizes ZenYomi's custom UI strings across all 67 supported `moko-resources` languages including Arabic (#102, Build 169), refreshes the main navigation, top bar action pills, Browse segmented tabs, and **More** screen cards to match a clean **Liquid Glass** aesthetic (Build 170), refines the floating pill into a true transparent overlay without any black background strip, wraps both icon and label in the active selection pill, adds clean spacing below the More logo, and brings rounded card styling into **Settings** and all inner preference screens (Build 171), fine-tunes the floating pill's width, height, and glass opacity, adds bottom scroll clearance across **Library / Updates / History / Browse**, and restyles the **Browse** `Anime | Manga | CloudStream` selector into a segmented glass pill (Build 172), fixes the **Discover** floating source selector clearance above the navigation pill, wraps top-bar Search icons in circular glass pills, restyles the **Discover | Library** switcher as a segmented glass pill, and tunes the navigation pill's frosted glass opacity (`0.84f`) and proportions (Build 173), adds bottom spacing to all Settings/Preference screens, updates **Player settings** with rounded cards and colorful icon badges, and replaces oversized search boxes in **Anime** and **CloudStream** Browse tabs with compact `GlassSearchField` pills (Build 174), brings circular glass back buttons, pill-shaped `Popular | Latest | Filter` source browse chips, and 2-column rounded metric cards in **Statistics** (Build 175), fixes the dangling divider line in **Data Saver** plus upgrades the **Upcoming** calendar UI with rounded cards and circular glass navigation buttons (Build 176), adds **Export translated CBZ** so cached manga panel translations can be baked directly into `.jpg` pages of a `.cbz` archive for external CBZ reader apps (#101, Build 177), makes single-page translation non-blocking while deduplicating repeated dialogue lines inside merged OCR/translation bubbles (#102, Build 178), parallelizes OCR script/quadrant passes with bounded per-tile/per-page timeouts and enhanced inverted-pass contrast (#101, Build 179), and updates **Download queue** tabs and **Custom Web Sites** with segmented glass tabs, circular glass back button, rounded cards, and colorful icon badges (Build 180).

### 🎨 New Features & Changes
- **Download Queue & Custom Web Sites Liquid Glass UI (Build 180)**:
  - Replaced `PrimaryTabRow` in `DownloadsTab` with a `24.dp` segmented glass pill (`Anime | Manga` with badge counts).
  - Updated `CustomWebSitesScreen` with `AppBar` (circular glass back button), `20.dp` rounded cards (`surfaceContainerLow`), `28.dp` blue globe icon badges, indented dividers, and a circular `+` FAB.
- **Parallel Full-Quality OCR, Enhanced Contrast & Anti-Stall Timeouts (Issue #101, Build 179)**:
  - Parallelized `AUTO` script detection and quadrant OCR passes (`runOcrOnBitmapTiled` & `runQuadrantPassOnBitmap`) on `Dispatchers.Default` for faster recognition with zero quality loss.
  - Added bounded `15s` ML Kit `Tasks.await` timeouts and `45s` per-page translation timeouts (`startMultiChapterTranslation`) so a stuck page or request never stalls the chapter queue.
  - Added `1.2f` contrast enhancement to inverted OCR passes (`prepareTileForOcr`) to improve recognition of stylized white-on-dark/gray text.
- **Non-Blocking Single-Page Translation & Duplicate Text Deduplication (Issue #102, Build 178)**:
  - Dismisses the *Manga Panel Translator* dialog immediately when **Translate page** is tapped (`ReaderActivity`) so single-page translation runs in the background using the non-blocking top status pill, just like **Translate chapter**.
  - Added `textsAreSimilar()`, `mergeTextWithoutDuplication()`, and `deduplicateRepeatedText()` in `MangaPanelTranslator` to prevent overlapping OCR passes from concatenating or repeating identical/similar sentences inside the same speech bubble.
- **Export Translated CBZ for External Readers (Issue #101, Build 177)**:
  - Added `MangaPanelTranslator.bakeTranslationsIntoBitmap()` and `MangaPanelTranslator.exportTranslatedCbz()` to burn cached speech-bubble translations directly onto downloaded chapter pages (encoding as `.jpg` and preserving `ComicInfo.xml`) into `Downloads/Translated/<Manga>/<Chapter> [Translated].cbz` non-destructively.
  - Added **Export translated CBZ** (`ChapterDownloadAction.EXPORT_TRANSLATED_CBZ`) to downloaded chapter menus in `ChapterDownloadIndicator` and wired it in `MangaScreenModel`.
- **Data Saver Divider Fix & Upcoming Calendar Glass UI (Build 176)**:
  - Filtered disabled items in `PreferenceScreen` before rendering group dividers, removing the stray divider bar at the bottom of **Data Saver** in *Settings → Advanced*.
  - Wrapped the **Upcoming** `Calendar` in a `20.dp` rounded card (`surfaceContainerLow`), styled the `<` / `>` month switcher arrows as `36.dp` circular glass buttons (`CalendarHeader`), and wrapped the Help action in `AppBarActions` glass pills (`UpcomingMangaScreenContent` / `UpcomingAnimeScreenContent`).
- **Circular Glass Back Buttons, Glass Menus, Source Filter Pills & Rounded Stats Cards (Build 175)**:
  - Wrapped `AppBar` navigation back buttons in circular glass `Surface` pills and styled `AppBarActions` overflow `DropdownMenu`s with `20.dp` rounded glass containers.
  - Added `GlassFilterPill` (`AppBar.kt`) and updated `BrowseMangaSourceScreen` and `BrowseAnimeSourceScreen` `Popular`, `Latest`, and `Filter` chips to match the Liquid Glass pill style.
  - Redesigned `MangaStatsScreenContent` and `AnimeStatsScreenContent` with 2-column `20.dp` rounded metric cards (`In Library`, `Completed`, `Started`, `Local`, etc.) and bottom navigation bar clearance.
- **Bottom Breathing Room, Player Settings Cards & Compact Search Pills (Build 174)**:
  - Added `24.dp` + `navigationBarsPadding()` bottom clearance in `PreferenceScreen` and `PlayerSettingsMainScreen` so the last card (such as **Export → Library List** in *Data and storage* and **Relative timestamps** in *Appearance*) sits cleanly above the system navigation bar.
  - Updated `PlayerSettingsMainScreen` with `20.dp` rounded cards, `28.dp` colorful rounded-square icon badges, indented dividers, and right chevrons matching `SettingsMainScreen` and `MoreScreen`.
  - Added a compact `42.dp` `GlassSearchField` pill (`AppBar.kt`) and replaced the oversized `OutlinedTextField` search boxes in `AnimeSourcesScreen`, `CloudStreamSourcesTab`, and `CloudStreamExtensionsTab`.
- **Discover Source Switcher Clearance, Search Glass Circles & Frosted Pill Polish (Build 173)**:
  - Passed `LocalFloatingBottomBarPadding` into `AnimeLibraryTab` (`AnimeDiscoverContent` + `AnimeLibraryContent`) and `MangaLibraryTab` (`MangaLibraryContent`) so the **Discover** floating source selector pill sits cleanly above the navigation bar and remains fully tappable.
  - Restyled the **Discover** source selector pill (`AnimeDiscoverContent`) and **Discover | Library** switcher (`AnimeLibraryTab`) to match the Liquid Glass aesthetic.
  - Wrapped the `SearchToolbar` search and reset icons (`AppBar.kt`) inside circular glass `Surface` pills across all tabs.
  - Tuned the floating navigation pill (`HomeScreen`) to `alpha = 0.84f` frosted dark glass with `16.dp` horizontal / `10.dp` vertical margins so underlying text no longer clashes with tab icons.
- **Sleek Glass Pill Sizing, Opacity, Browse Selector & Scroll Clearance (Build 172)**:
  - Matched the floating navigation pill's width (`horizontal = 12.dp`), compact height (`vertical = 5.dp` item padding), and translucent dark glass opacity (`alpha = 0.62f`) to the reference design.
  - Added `LocalFloatingBottomBarPadding` from `HomeScreen` into `TabbedScreen` so **Browse (Sources / Extensions / Migrate)**, **Library**, **Updates**, and **History** lists scroll cleanly above the floating navigation pill instead of getting stuck behind it.
  - Restyled the **Browse** `Anime | Manga | CloudStream` selector (`BrowseTab`) from Material 3 outlined segmented buttons into a segmented glass pill matching the reference UI.
- **Transparent Overlay Navigation Pill & Inner Settings Card UI (Build 171)**:
  - Moved the floating glass navigation pill (`HomeScreen`) into a true transparent overlay (`tonalElevation = 0.dp`, `alpha = 0.56f`) over screen content so there is no black background space behind it and lists scroll cleanly underneath.
  - Replaced the Material 3 indicator with a custom oval selection pill (`RoundedCornerShape(30.dp)`) wrapping both icon and label, matching the reference UI.
  - Added clean vertical spacing between `LogoHeader` and the first card in `MoreScreen`, plus bottom scroll clearance for the floating pill.
  - Updated `SettingsMainScreen` with rounded `20.dp` cards, `28.dp` colorful icon badges, indented dividers, and right chevrons, and wrapped preference groups in `PreferenceScreen` inside rounded `20.dp` cards across all inner Settings sub-screens.
- **Liquid Glass UI Polish Across Home, Top Bars, Browse Tabs & More Screen (Build 170)**:
  - Refined the floating bottom navigation capsule (`HomeScreen`) with a `36.dp` capsule shape, translucent frosted surface, subtle specular border, compact `64.dp` height, subtle oval indicator pill, and visibility on the **More** tab when floating navigation is enabled.
  - Grouped top app bar actions and overflow `⋮` buttons (`AppBarActions`) inside translucent `24.dp` glass capsules.
  - Redesigned non-scrollable `TabbedScreen` tab rows (e.g. **Browse → Sources | Extensions | Migrate**) as segmented glass pill bars.
  - Grouped **More** screen items (`MoreScreen`) into rounded `20.dp` cards with thin indented dividers, `28.dp` colorful rounded-square icon badges, and right chevrons.
- **Full Multi-Language & Arabic UI Localization (Issue #102, Build 169)**:
  - Extracted 46 custom ZenYomi UI strings (Manga Panel Translator dialog, status pills, chapter row progress, notification controls, chapter menu actions, Floating Glass Navigation Bar, and CBZ JPEG converter settings) into `moko-resources` (`MR.strings.zenyomi_*`) across all **67** locale `strings.xml` files (including curated **Arabic** `ar` translations).
- **Convert AVIF / JXL / HEIF Pages to JPEG on Download for External CBZ Readers (Issue #101, Build 168)**:
  - Added `DownloadPreferences.convertUnsupportedImagesToJpeg()` (enabled by default, toggleable in *Settings → Downloads*) and `MangaDownloader.convertUnsupportedImagesToJpeg()` so `.avif`, `.jxl`, and `.heif` pages are transcoded to `.jpg` before archiving to `.cbz`.
- **Translation Notification Controls, Auto-Translate Downloads & Deletion Sync (Issue #99, Build 167)**:
  - Added **Pause / Resume** and **Cancel** action buttons directly on the Android translation progress notification (`NotificationReceiver` + `MangaPanelTranslator`).
  - Updated `pauseChapterTranslation()` / `resumeChapterTranslation()` to immediately refresh the notification, show `"Translation paused"` / `"Translation resumed"` toasts, and switch the chapter row ring icon to `PlayArrow` when paused.
  - Added **Auto-translate downloads** (`SubtitlePreferences.mangaAutoTranslateDownloads()`) so newly downloaded chapters in `MangaDownloader` are automatically queued for sequential background translation.
  - Added **Delete translation** on individual downloaded chapters (`ChapterDownloadAction.DELETE_TRANSLATION`), **Delete all translations** in the Manga `⋮` menu, and automatic cleanup of cached chapter translations whenever a downloaded chapter is deleted.
- **Floating Glass-Like Bottom Navigation Bar (Issue #102, Build 166)**:
  - Redesigned the bottom tab bar in `HomeScreen` as a lightweight, translucent glass-style floating pill (`RoundedCornerShape(28.dp)`, subtle outline border, soft elevation, zero extra dependencies).
  - Added `UiPreferences.floatingBottomBar()` (enabled by default) and a **Floating glass navigation bar** toggle in *Settings → Appearance* (`SettingsAppearanceScreen`).
- **Support AVIF, JXL & HEIF Image Formats in Manga Panel Translator (Issue #101, Build 165)**:
  - Added `decodePageBitmap()` in `MangaPanelTranslator` with `tachiyomi.decoder.ImageDecoder` fallback when `BitmapFactory.decodeByteArray()` returns `null`, fixing `"Translation failed: Unable to decode page image"` on `.avif` and other modern image formats.
- **Sequential Multi-Chapter Translation, System Notification & Chapter Row Progress (Issue #99, Build 164)**:
  - Added **Translate downloaded chapters** (and **Cancel chapter translation** when active) to the top-right `⋮` overflow menu in `EntryToolbar` / `MangaScreen`, translating all downloaded chapters sequentially in the background via `MangaPanelTranslator.startMultiChapterTranslation()`.
  - Added a lightweight Android progress notification (`Notifications.ID_TRANSLATE_CHAPTER_PROGRESS`) showing current chapter, `done/total pages · pct%`, and completion status.
  - Added a live `Translate` (`文A`) circular progress ring and `"Translating — done/total pages · pct%"` status line directly on the active chapter row in `MangaChapterListItem`.
- **Downloaded Chapter Translation Support & Unified Cache Keys (Issue #99, Build 163)**:
  - Unified `MangaPanelTranslator.pageKey()` to `${chId}_${page.index}` so translations work identically across online chapters, directory-downloaded chapters, and `.cbz` archive chapters.
  - Added **Translate chapter** (`ChapterDownloadAction.TRANSLATE`) to the downloaded chapter menu in `DownloadedIndicator` (`MangaScreenModel.translateDownloadedChapter()`), allowing downloaded chapters to be translated in the background directly from the Manga chapter list using `DownloadPageLoader`.
- **Solid Bubble Backgrounds & Opacity Slider (Issue #99, Build 162)**:
  - Changed the default **Light** and **Dark** bubble background opacity from `95%` (`alpha = 242`) to **`100%` solid (`alpha = 255`)** in `PanelTranslationOverlayView` (`ReaderPageImageView`) so original text underneath no longer bleeds through.
  - Added `SubtitlePreferences.mangaOverlayAlpha()`, `MangaPanelTranslator.overlayAlpha`, and a **Background Opacity** slider (`50%–100%`) in the **Manga Panel Translator** dialog (`ReaderActivity`).
- **Non-Blocking Background Chapter Translation with Pause / Resume / Cancel (Issue #99, Build 161)**:
  - Added `startChapterTranslation()`, `pauseChapterTranslation()`, `resumeChapterTranslation()`, and `cancelChapterTranslation()` in `MangaPanelTranslator` with `chapterTranslationState` (`StateFlow<ChapterTranslationState?>`) and `chapterBannerMessage`.
  - Tapping **Translate Chapter** now closes the modal dialog immediately so you can continue reading uninterrupted, and prioritizes translating from your **current page forward** first.
  - Added a floating non-blocking progress pill at the top-center of `ReaderActivity` with live `done / total` progress, **Pause / Resume**, and **Cancel** controls (also accessible inside the **Manga Panel Translator** dialog).

---

## [v1.1.0] - 2026-12-20

### 🌟 Overview of Release 1.1.0 (Builds 146 – 160)
ZenYomi v1.1.0 improves **Google Sign-In** WebView compatibility plus direct **Google Drive** video detection in Custom Web Sites (#97, Build 147), adds **In-Reader Manga Panel Translation** using on-device ML Kit OCR + ZenYomi's translation engines (#79, Build 148), improves full-panel manga/webtoon OCR detection with **Auto-detect (All Scripts)** and vertical image tiling (#79, Build 149), removes the experimental **Custom JSON Sources / Visual Source Builder** feature to keep the app clean and lightweight (#98, Build 150), adds an **Open in Browser** button to `CustomWebBrowserActivity` (#97, Build 151), optimizes B&W Japanese manga OCR with pre-OCR upscaling, contrast enhancement, furigana filtering, and right-to-left vertical column merging (Build 152), adds **Auto-translate pages**, **Translate Chapter (Offline)**, and **Engine / Bubble Style** selectors to Manga Panel Translation (#79, Build 153), fixes joined/adjacent speech bubbles mixing together via double-bubble line clustering and bubble-outline border detection (#79, Build 154), adds a color-inverted OCR pass to detect white-on-black/dark speech bubbles (#99, Build 155), fixes intra-bubble sentence fragmentation so stacked lines inside the same bubble stay connected (#99, Build 156), automatically reloads evicted `chapter_disk_cache` page images during panel/chapter translation (#100, Build 157), merges vertically stacked Latin/horizontal `TextBlock`s inside the same speech bubble with vertical bubble-border detection (#99, Build 158), adds an overlapping 2×2 quadrant OCR pass to catch small/corner speech bubbles in busy manga panels (#99, Build 159), and adds a live in-reader page translation status indicator pill (#99, Build 160).

### 🎨 New Features & Changes
- **Live Page Translation Status Indicator (Issue #99, Build 160)**:
  - Added `MangaPanelTranslator.translatingPages` (`StateFlow<Set<String>>`) to track active page translations across auto-translate, manual **Translate Page**, and **Translate Chapter**.
  - Added a floating status pill in `ReaderActivity` that shows `"Translating page…"` with a progress spinner while the current page is being processed, followed briefly by `"Translated"` (or `"No text detected"`) when finished.
- **Overlapping 2×2 Quadrant OCR Pass for Small & Corner Bubbles (Issue #99, Build 159)**:
  - Added `runQuadrantPassOnBitmap()` in `MangaPanelTranslator` to run an overlapping (15%) 2×2 quadrant OCR pass (with automatic `< 1200px` upscaling) and merge newly discovered blocks into `runOcrOnBitmapTiled()`, catching small or narrow speech bubbles in dense manga panels that full-page OCR can skip.
- **Merge Stacked Lines in Same Speech Bubble (Issue #99, Build 158)**:
  - Updated `mergeOverlappingBlocks()` in `MangaPanelTranslator` to merge vertically stacked horizontal/Latin `TextBlock`s within the same speech bubble (`overlapX / minW >= 0.30f` or centered alignment, and `gapY <= 70px`), joining lines in top-to-bottom order.
  - Added a vertical-gap dark-outline check (`>= 60%` dark-column coverage) in `hasDarkBorderBetween()` so stacked speech bubbles separated by a bubble outline or panel border still stay separate.
- **Auto-Reload Evicted Cache Pages in Manga Panel Translator (Issue #100, Build 157)**:
  - Added `loadPageBytes()` / `readPageBytesOrNull()` in `MangaPanelTranslator` so if a page's cached image file in `chapter_disk_cache` was evicted (causing `Translation failed: /data/user/0/.../cache/chapter_...`), it automatically triggers `page.chapter.pageLoader.loadPage(page)` in a child coroutine and waits for the refreshed image before running OCR and translation.
- **Keep Same-Bubble Sentences Connected (Issue #99, Build 156)**:
  - Removed vertical border/gap splitting inside `extractBlocksFromVisionText()` and `hasDarkBorderBetween()` so stacked lines within a single speech bubble always translate as one complete sentence, while only splitting side-by-side double bubbles separated by a continuous vertical outline or wide horizontal gap.
- **Color-Inverted OCR Pass for Dark / Black Speech Bubbles (Issue #99, Build 155)**:
  - Added a second color-inverted (`255 - RGB`) OCR pass (`runTileBothPasses()`) in `MangaPanelTranslator` and merged newly discovered non-overlapping blocks so white text inside black/dark narration boxes and speech bubbles is detected and translated accurately.
- **Separate Joined / Adjacent Speech Bubbles in Manga Translation (Issue #79, Build 154)**:
  - Split combined ML Kit `TextBlock`s into separate bubbles by line-cluster spacing and dark bubble-outline pixel detection (`hasDarkBorderBetween()`), tightened horizontal merge margin (`12px` → `2px`), and prevented adjacent bubbles from merging across outlines.
- **Auto-Translate Pages, Offline Whole-Chapter Translation & Bubble Style Options (Issue #79, Build 153)**:
  - Added **Auto-translate pages** (`SubtitlePreferences.mangaAutoTranslate`) in the Manga Reader so uncached pages translate automatically as you read.
  - Added **Translate Chapter** (`MangaPanelTranslator.translateChapter`) with live progress (`done / total`) to load, OCR, translate, and cache an entire chapter locally for offline reading (plus **Clear All**).
  - Added quick **Translation Engine** (`Google` / `Gemini` / `OpenAI`) and **Bubble Style** (`Light` / `Dark` / `Translucent`) selectors in `ReaderActivity` synced live with `PanelTranslationOverlayView`.
- **B&W Japanese Manga OCR & Vertical Column Grouping (Build 152)**:
  - Added pre-OCR upscaling (`< 1200px` → up to `2x`) and contrast enhancement (`prepareTileForOcr`) to sharpen Kanji/Kana on B&W manga scans.
  - Filtered tiny furigana outlier lines (`< 45%` of reference thickness) and merged adjacent vertical CJK speech-bubble columns in right-to-left order (`mergeOverlappingBlocks`) so full sentences translate cleanly and fit larger bubble overlays.
- **Open in External Browser in Custom Web Sites (Issue #97, Build 151)**:
  - Added an **Open in Browser** (`Icons.AutoMirrored.Outlined.OpenInNew`) action to `CustomWebBrowserActivity`'s top bar so pages requiring Google Account sign-in (which Google blocks in all embedded Android `WebView`s) can be opened in the system browser in one tap.
- **Remove Custom JSON Sources & Visual Source Builder (Issue #98, Build 150)**:
  - Removed `CustomAnimeSourceConfig`, `ConfigurableAnimeSource`, `CustomAnimeSourceManager`, `CustomAnimeSourcesScreen`, `VisualSourceBuilderActivity`, and the **More → Custom JSON Sources** entry per user feedback, keeping **Custom Web Sites** as the streamlined browser option.
- **Full-Panel & Webtoon Manga OCR Upgrade (Issue #79, Build 149)**:
  - Added **Auto-detect (All Scripts)** as the default OCR mode in `MangaPanelTranslator`, running Japanese, Korean, Chinese, and Latin recognizers and merging non-overlapping blocks so mixed-language or non-Japanese pages never miss speech bubbles.
  - Added overlapping vertical tiling (`1800px` strips with `200px` overlap) for tall Webtoon strips and high-res manga pages so ML Kit detects every bubble on the page, plus `AppCompatImageView` matrix fallback in `PanelTranslationOverlayView`.
- **In-Reader Manga Panel Translation (Issue #79, Build 148)**:
  - Added `MangaPanelTranslator` using **Google ML Kit Text Recognition** (Japanese, Korean, Chinese, and Latin) + ZenYomi's existing translation engines (Google Translate Free, Gemini, or OpenAI-Compatible) with local JSON caching.
  - Added `PanelTranslationOverlayView` on `ReaderPageImageView` (supporting both Pager and Webtoon readers with live zoom/pan sync, padded white speech-bubble masking, and binary-search auto-fitted text) and a **Translate** button in `BottomReaderBar` (`ReaderActivity`).
- **Google Sign-In WebView Compatibility & Google Drive Video Support (Issue #97, Build 147)**:
  - Cleaned the WebView `User-Agent` (`WebViewAdBlocker.cleanUserAgentForBrowser()`) in both `WebViewScreenContent` and `CustomWebBrowserActivity` by stripping `; wv)` / `Version/4.0 `, and allowed `accounts.google.com` / `drive.google.com` main-frame navigation in `CustomWebBrowserActivity`.
  - Added direct Google Drive file ID resolution (`drive.usercontent.google.com/download` & `drive.google.com/uc`) and `googlevideo.com/videoplayback` stream sniffing in `CustomWebBrowserActivity` so shared Google Drive videos can be played directly in MPV or ExoPlayer.
- **No-Code Visual Tap-to-Create Source Builder (Issue #96, Build 146)**:
  - Added `VisualSourceBuilderActivity` launched from the **Visual Builder** button in **More → Custom JSON Sources** (`CustomAnimeSourcesScreen`).
  - Step 1: Browse to an anime list page, tap **Pick Card**, and tap any anime card to auto-detect repeating card, title, link, cover, next-page, and search form selectors.
  - Step 2: Open an anime page, tap **Pick Episode**, and tap any episode link to auto-detect episode list and details selectors, then save with automatic headless WebView stream/subtitle sniffing (`video.mode = "webview"`).

### 📦 Build History for v1.1.0

| Build | Commit | Description |
|---|---|---|
| **Build 156** | `72add23` | Keep stacked lines inside the same speech bubble connected while still splitting side-by-side double bubbles (Issue #99) |
| **Build 155** | `e970528` | Add color-inverted OCR pass in `MangaPanelTranslator` to detect white-on-black/dark speech bubbles (Issue #99) |
| **Build 154** | `c6d1644` | Separate joined/adjacent speech bubbles via line clustering and bubble-outline border detection (Issue #79) |
| **Build 153** | `47b489d` | Add **Auto-translate pages**, **Translate Chapter (Offline)**, and **Engine / Bubble Style** selectors to Manga Panel Translation (Issue #79) |
| **Build 152** | `089a960` | Optimize B&W Japanese manga OCR with upscaling, contrast boost, furigana filtering, and RTL vertical column grouping |
| **Build 151** | `d124222` | Add **Open in Browser** button in `CustomWebBrowserActivity` for Google Account / external browser handoff (Issue #97) |
| **Build 150** | `0fb677e` | Remove experimental **Custom JSON Sources & Visual Source Builder** feature to keep the app clean and lightweight (Issue #98) |
| **Build 149** | `4148cba` | Add **Auto-detect (All Scripts)** OCR and vertical tiling for tall Webtoon/manga pages in `MangaPanelTranslator` (Issue #79) |
| **Build 148** | `ea2a101` | Add **In-Reader Manga Panel Translation** (`MangaPanelTranslator`, ML Kit OCR + speech-bubble overlay) in Pager & Webtoon readers (Issue #79) |
| **Build 147** | `ad3a693` | Improve Google Sign-In WebView compatibility and add direct **Google Drive** video detection in Custom Web Sites (Issue #97) |
| **Build 146** | `cec521a` | Add **No-Code Visual Source Builder** (`VisualSourceBuilderActivity`) in **More → Custom JSON Sources** (Issue #96) |

---

## [v1.0.9] - 2026-12-16

### 🌟 Overview of Release 1.0.9 (Builds 131 – 145)
ZenYomi v1.0.9 adds automatic background updates for installed CloudStream plugins on startup and repository refresh, matching the official CloudStream app's behavior (#91, Build 131), removes MPV's artificial server timeout timer while forwarding `CookieJar` cookies and fixing `AniyomiMPVView` `demuxer-lavf-o` options (#92, Build 132), adds centralized **Features & Memory** toggles in *Settings → Advanced* for Subtitle Translator, Low-Memory Player Buffer, CloudStream, Auto-update plugins, and TorrServer (#93, Build 133), fixes ExoPlayer subtitle vertical positioning so subtitles move smoothly up and down across all formats (#87, Build 134), removes MPV pre-probe buffer overrides and `reconnect_at_eof=1` that stalled HLS streams on 2Dhive (#92, Build 135), adds a site-agnostic **Custom Web Sites** browser with video stream sniffing and page episode detection (#94, Build 136), adds a direct **Untrust** button next to the Settings icon on installed Anime & Manga extensions (#95, Build 137), adds a toggleable **WebView Ad & Popup Blocker** across both Custom Web Sites and standard WebView mode (Build 138), adds **MPV** playback support alongside ExoPlayer for Custom Web Sites streams (#94, Build 139), lets users download detected `.ass`, `.srt`, and `.vtt` subtitle files in their original format from Custom Web Sites (#94, Build 140), upgrades WebView ad/popup blocking with a `MutationObserver`, expands episode/HLS quality/subtitle detection, and fixes MPV video surface sync for Custom Web Sites (Build 141), hardens WebView ad-blocker stealth + off-site popup redirect protection and one-tap site return (#96, Build 142), adds **Download source subtitle...** inside both MPV and ExoPlayer to save source-provided `.ass`/`.srt`/`.vtt` subtitles in their original format (#94, Build 143), adds inline **Download** buttons directly on detected embedded and external subtitle tracks inside both MPV and ExoPlayer (#96, Build 144), and adds **Custom JSON Sources** (`ConfigurableAnimeSource`) so users can import or create declarative `.json` anime source definitions without compiling APKs (#96, Build 145).

### 🎨 Player & UI Fixes
- **Custom JSON Anime Sources (Declarative Source Import) (Issue #96, Build 145)**:
  - Added `CustomAnimeSourceConfig`, `ConfigurableAnimeSource` (`AnimeHttpSource`), and `CustomAnimeSourceManager` wired into `AndroidAnimeSourceManager`, supporting catalog/latest/search, details, episodes, CSS/regex/iframe video extraction, and automatic headless WebView stream/subtitle sniffing.
  - Added **More → Custom JSON Sources** (`CustomAnimeSourcesScreen`) to import `.json` files (including from external Android source-builder apps), paste/edit JSON, copy the documented JSON template, export/share, and delete custom sources.
- **Download Detected & Embedded Subtitle Tracks Directly from Player (Issue #96, Build 144)**:
  - Added an inline **Download** icon button on every subtitle track row in MPV's `SubtitlesSheet` and ExoPlayer's `Audio & Subtitles` dialog (`ExoPlayerActivity`).
  - External/source subtitle tracks download directly via `SubtitleTranslator.downloadOriginalSubtitleToDownloads()`, while embedded/muxed container and HLS subtitle tracks are extracted via `SubtitleTranslator.extractEmbeddedSubtitleToDownloads()` (`FFmpegKit`) to `Downloads/ZenYomi/Subtitles/` in `.ass`, `.vtt`, or `.srt` format.
- **Download Source Subtitles in Original Format (MPV & ExoPlayer) (Issue #94, Build 143)**:
  - Added `SubtitleTranslator.downloadOriginalSubtitleToDownloads()` to fetch source-provided subtitle tracks with source/video headers and save them unchanged in `.ass`, `.srt`, or `.vtt` format to `Downloads/ZenYomi/Subtitles/`.
  - Wired **Download source subtitle...** into MPV (`SubtitleTracksSheet`, `PlayerViewModel`) and ExoPlayer (`ExoPlayerActivity`), accessible even when Subtitle Translator is turned off.
- **Anti-Adblock Stealth & Easy Popup Redirect Return (Issue #96, Build 142)**:
  - Updated `WebViewAdBlocker` with `emptyResponseFor()` (returning valid `application/javascript` stubs for blocked `.js` requests so `<script onerror>` anti-adblockers don't fire), removed generic `.ad-banner` / `.adsbygoogle` bait CSS collapsing, and added `window.canRunAds = true; window.adblock = false; window.isAdBlockActive = false;` stubs.
  - Blocked off-site main-frame popup redirects in `CustomWebBrowserActivity` when the ad/popup blocker is active, and added a **Return to Site (Home)** button plus `lastSafeSiteUrl` smart Back navigation.
- **WebView Ad/Popup Blocker Upgrade, Multi-Quality/Subtitle Detection & MPV Video Fix (Build 141)**:
  - Expanded `WebViewAdBlocker` with broader ad/popup URL rules and a `MutationObserver` in `POPUP_AND_AD_CLEANUP_JS` that strips `target="_blank"` and removes dynamically injected ad iframes and invisible clickjacking overlays.
  - Expanded `CustomWebBrowserActivity` episode detection (`[data-href]`, `[data-url]`, multi-language patterns, `SxxExx`, and accessible `<iframe>`s), added DOM `<video>`/`<source>`/`<track>` scanning, parsed `.m3u8` master playlists into selectable resolution options (`#EXT-X-STREAM-INF`) and subtitle tracks (`#EXT-X-MEDIA:TYPE=SUBTITLES`), and populated ExoPlayer's `hostersListState` with all detected streams/qualities.
  - Fixed MPV playing audio without video on Custom Web Sites direct streams by waiting for `AniyomiMPVView`'s `SurfaceHolder` to become valid and setting `vid=auto` before `setVideo()`.
- **Download Original Subtitles from Custom Web Sites (Issue #94, Build 140)**:
  - Listed detected `.ass`, `.srt`, and `.vtt` subtitle files in `CustomWebBrowserActivity`'s Streams & Subtitles dialog with a **Download** action that fetches the subtitle via `NetworkHelper` (preserving headers/cookies) and saves it unchanged in its original format to `Downloads/ZenYomi/`.
- **MPV Playback Option for Custom Web Sites (Issue #94, Build 139)**:
  - Added `PlayerActivity.newDirectStreamIntent()` and a **Choose Player** (**MPV** / **ExoPlayer**) dialog in `CustomWebBrowserActivity` so detected streams from Custom Web Sites can play in either MPV or ExoPlayer with forwarded headers, cookies, and subtitles.
- **Toggleable WebView Ad & Popup Blocker (Build 138)**:
  - Added `WebViewAdBlocker` blocking `window.open` / `onCreateWindow` popups, `intent://` / ad-network redirects, known ad/tracker network requests (while preserving video/subtitle streams and Cloudflare challenges), and ad banner/overlay elements via CSS cleanup.
  - Integrated into both `CustomWebBrowserActivity` (shield toggle in the top bar) and `WebViewScreenContent` (overflow menu toggle).
- **Inline Untrust Button on Installed Extensions (Issue #95, Build 137)**:
  - Added a direct **Untrust** icon button (`Icons.Outlined.GppBad`) right next to the Settings gear icon on installed extension rows in both `AnimeExtensionsScreen` and `MangaExtensionsScreen`, wired to `untrustExtension()`.
- **Custom Web Sites Browser, Stream Sniffer & Page Episode Detector (Issue #94, Build 136)**:
  - Added **More → Custom Web Sites** (`CustomWebSitesScreen`, `CustomWebBrowserActivity`) with zero preloaded URLs where users can bookmark their own websites locally, open them in an in-app `WebView`, scan the page for episode links for 1-tap switching, and play intercepted `.m3u8`/`.mp4`/`.mkv`/`.webm`/`.mpd` streams (with detected subtitles and `Referer`/`User-Agent`/`Cookie` headers) directly in `ExoPlayerActivity` (`newDirectStreamIntent`).
- **Fix MPV Pre-Probe Stall on 2Dhive / HLS Streams (Issue #92, Build 135)**:
  - Removed `reconnect_at_eof=1`, oversized `demuxer-lavf-buffersize` (`4 MB`), `stream-buffer-size` (`16 MB`), and `cache-pause-wait=2` from `AniyomiMPVView` and `PlayerActivity.setHttpOptions()` so `avformat_find_stream_info` / `fileLoaded()` completes immediately like stock Aniyomi while preserving background `demuxer-max-bytes` and `demuxer-readahead-secs` caching.
- **Fix ExoPlayer Subtitle Vertical Positioning (Issue #87, Build 134)**:
  - Disabled `setApplyEmbeddedStyles(false)` and `setApplyEmbeddedFontSizes(false)` on ExoPlayer's `SubtitleView`, applied vertical positioning via `translationY` (overriding embedded `Cue.line` offsets across SRT, VTT, and ASS), and wired `ExoSubtitleStyleDialog`'s `onStyleChanged` directly to `applyExoSubtitleStyle()` for instant live slider feedback.
- **Features & Memory Controls (Issue #93, Build 133)**:
  - Added `enableSubtitleTranslator` (`SubtitlePreferences`) and **Enable Subtitle Translator** toggle so users can hide/disable the in-player subtitle translator UI across MPV (`SubtitleTracksSheet`) and ExoPlayer (`ExoPlayerActivity`).
  - Added `lowMemoryPlayerBuffer` (`PlayerPreferences`) to reduce MPV stream/demuxer caches (`4 MB` stream buffer, `8 MB` max cache, `4 MB` back-buffer, `10s` readahead) on lower-RAM devices.
  - Added a centralized **Features & Memory** section in *Settings → Advanced* (`SettingsAdvancedScreen`) to toggle Subtitle Translator, Low-Memory Player Buffer, CloudStream in Browse (also skipping startup repo checks when disabled), Auto-update CloudStream plugins, and TorrServer (immediately stopping the service when disabled).
- **Remove MPV Server Timeout Timer & Forward Cookies (Issue #92, Build 132)**:
  - Removed `PlayerViewModel.loadWatchdogJob` so slow-responding servers are never cut off by an artificial timer; error notifications now appear only when MPV reports a genuine stream failure (`MPV_EVENT_END_FILE`).
  - Fixed `AniyomiMPVView.initOptions()` `demuxer-lavf-o` (removed the unescaped `,5xx` token and `http_persistent=1`) and forwarded matching `NetworkHelper.cookieJar` cookies to MPV in `PlayerActivity.setHttpOptions()`.

### 🔄 CloudStream & Extensions
- **Automatic CloudStream Plugin Updates (Issue #91, Build 131)**:
  - Added `autoUpdateCloudStreamPlugins` (`SourcePreferences`, enabled by default) and an **Auto-update CloudStream plugins** toggle in *Settings → Browse* (`SettingsBrowseScreen`).
  - Wired `CloudStreamManager.refreshRepositories()` to automatically download and install updates for installed `.cs3` plugins whenever newer versions are detected on startup or pull-to-refresh, with an `isAutoUpdating` concurrency guard and live status feedback.

### 📦 Build History for v1.0.9

| Build | Commit | Description |
|---|---|---|
| **Build 145** | `d95eed6` | Add **Custom JSON Sources** (`ConfigurableAnimeSource`, `CustomAnimeSourcesScreen`) for declarative `.json` anime source import/creation (Issue #96) |
| **Build 144** | `5c8626f` | Add inline **Download** buttons on detected external and embedded subtitle tracks in MPV and ExoPlayer (Issue #96) |
| **Build 143** | `9402183` | Add **Download source subtitle...** in MPV and ExoPlayer to save `.ass` / `.srt` / `.vtt` subtitles in original format (Issue #94) |
| **Build 142** | `8e7529e` | Bypass anti-adblock bait detection, block off-site popup redirects, and add Home/safe Back navigation in Custom Web Sites (Issue #96) |
| **Build 141** | `737cb99` | Upgrade WebView ad/popup blocker (`MutationObserver`), expand episode/HLS quality/subtitle detection, and fix MPV video surface sync |
| **Build 140** | `8770118` | Add original-format `.ass` / `.srt` / `.vtt` subtitle download to `Downloads/ZenYomi/` in Custom Web Sites (Issue #94) |
| **Build 139** | `837c761` | Add **MPV** playback option alongside ExoPlayer for Custom Web Sites streams (Issue #94) |
| **Build 138** | `b37a4ca` | Add toggleable WebView ad and popup blocker across Custom Web Sites and WebView mode |
| **Build 137** | `c6222b0` | Add inline **Untrust** button next to Settings on installed Anime & Manga extensions (Issue #95) |
| **Build 136** | `d0d6473` | Add site-agnostic **Custom Web Sites** browser, video stream sniffer, and page episode detector (Issue #94) |
| **Build 135** | `8a5025f` | Remove MPV pre-probe buffer overrides and `reconnect_at_eof=1` that stalled HLS streams (Issue #92) |
| **Build 134** | `ed9a318` | Fix ExoPlayer subtitle vertical positioning using `translationY` and disabling embedded overrides (Issue #87) |
| **Build 133** | `bfc5d8f` | Add **Features & Memory** toggles for Subtitle Translator, Low-Memory Player Buffer, CloudStream, and TorrServer (Issue #93) |
| **Build 132** | `4ad3b62` | Remove MPV artificial server timeout timer, fix `AniyomiMPVView` `demuxer-lavf-o`, and forward `CookieJar` cookies (Issue #92) |
| **Build 131** | `32a993b` | Add automatic CloudStream plugin updates on startup and repository refresh (Issue #91) |

---

## [v1.0.8] - 2026-12-13

### 🌟 Overview of Release 1.0.8 (Builds 116 – 130)
ZenYomi v1.0.8 improves the in-player subtitle translator dialog layout for landscape mode by splitting source subtitle tracks and target languages into two side-by-side columns (#81, Build 116), fixes MPV server switching after failures + MovieBox/CDN mid-playback disconnects (#82, Build 117), adds in-app deletion for saved translated subtitles, more natural full-sentence translation, and ASS vector-drawing protection (#80, Build 118), adds cross-cue sentence merging plus optional user-provided Gemini/OpenAI-compatible AI translation for natural, non-literal anime dialogue (#80, Build 119), restores/expands MPV's 16 MB stream buffer, 25s readahead, and persistent HTTP keep-alive connections for smoother server streaming (#83, Build 120), fixes a `NotSerializableException` crash in `PlayerSettingsMainScreen` when saving instance state (#84, Build 121), adds extension untrust / bulk trust-untrust for Aniyomi & Manga extensions plus multi-select bulk uninstall for CloudStream plugins (#85, Build 122), adds an in-player Translation Engine switcher plus a **Test AI API Key** button in Subtitle Settings (#86, Build 123), fixes MPV failing to resume from `last_second_seen` + adds 10-second periodic progress auto-save in ExoPlayer (#87, Build 124), hardens TorrServer startup/error handling in MPV + adds TorrServer `magnet:`/`.torrent` playback support to ExoPlayer (#83, Build 125), moves all subtitle translator options into a single **Translate** menu button in the MPV Subtitles sheet header (#86, Build 126), fixes half-translated/RTL-distorted subtitle translations while adding MPV-style subtitle font/color/position editing to ExoPlayer (#88, Build 127), fixes TorrServer HTTP 500 errors on remote `.torrent`/stream URLs with automatic largest-video file selection (#89, Build 128), fixes MPV timeouts on 2Dhive/CloudStream streams by removing duplicate HTTP headers, stopping fake `Referer` injection, fixing `demuxer-lavf-o` parsing, and starting the playback watchdog after extractor resolution (#90, Build 129), and adds an in-app **Report a bug / Request a feature** dialog in **More → About** with pre-filled GitHub issue submission and device info (#90, Build 130).

### 🎨 Player & UI Fixes
- **In-App Bug Report & Feature Request Dialog (Issue #90, Build 130)**:
  - Added **Report a bug / Request a feature** in *More → About* (`AboutScreen`, `FeedbackReportDialog`) allowing users to choose Bug Report or Feature Request, enter a title and details, optionally attach non-sensitive app/device debug info (`CrashLogUtil`), and open a pre-filled GitHub issue or copy the formatted report.
- **Fix MPV Timeouts on 2Dhive / CloudStream Streams (Issue #90, Build 129)**:
  - Excluded `User-Agent` and `Referer` from `http-header-fields` in `PlayerActivity.setHttpOptions()` when already passed via `user-agent`/`referrer` to prevent duplicate HTTP headers.
  - Stopped injecting `source?.baseUrl` as a fallback `Referer` for `CloudStreamAnimeSource` when the video extractor did not specify one.
  - Fixed `demuxer-lavf-o` by removing the unescaped `,5xx` token and `http_persistent=1` that could stall redirect CDNs, and moved `PlayerViewModel.loadWatchdogJob` (25s) to start after `HosterLoader.getResolvedVideo()` completes.
- **Fix TorrServer HTTP 500 & Multi-File Selection (Issue #89, Build 128)**:
  - Prevented already-resolved TorrServer `http://127.0.0.1:<port>/stream/...` URLs from being passed back into `addTorrent()`, downloaded remote HTTP/HTTPS `.torrent` files through the app's `NetworkHelper` (preserving headers/Cloudflare handling) before uploading to TorrServer, added automatic largest-video-file selection in `TorrentServerUtils` when no `index=` is specified, and surfaced full TorrServer error details with a startup retry.
- **Subtitle Translation Quality, RTL Direction & ExoPlayer Style/Position Controls (Issue #88, Build 127)**:
  - Enforced `responseMimeType: "application/json"` on Gemini requests, added AI sub-batch retry before falling back to Google Translate, removed cross-cue word-proportion splitting that distorted Arabic/non-English word order, added a post-translation retry pass for untranslated Latin words in non-Latin scripts, and added RTL (`\u200F`) directional anchoring for Arabic/Persian/Urdu cues in `SubtitleTranslator`.
  - Wired `ExoPlayerActivity`'s `SubtitleView` to `SubtitlePreferences` and added an in-player **Subtitle style & position...** editor (`ExoSubtitleStyleDialog`) in the Audio & Subtitles dialog for live font size, vertical position, font family, bold/italic, border/box style, and colors.
- **Decluttered Subtitles Sheet Translator Menu (Issue #86, Build 126)**:
  - Moved **Translate external subtitle...**, **Translate source subtitle...**, **Clear saved translations**, and **Engine** selection out of the subtitle track list into a single **Translate** button in the MPV `SubtitlesSheet` header (next to **Palette** and **Delay**).
- **TorrServer Startup Hardening & ExoPlayer Torrent Support (Issue #83, Build 125)**:
  - Added shared `TorrentServerService.isTorrentUrl()` and `TorrentServerService.resolvePlayableUrl()` waiting up to 15s for TorrServer readiness with proper error reporting and case-insensitive `magnet:` / `.torrent?...` matching.
  - Wired TorrServer `magnet:` / `.torrent` resolution into `ExoPlayerActivity` alongside `PlayerActivity` (MPV).
- **Fix Watch Progress Resume & Player Stability (Issue #87, Build 124)**:
  - Fixed `PlayerActivity.setVideo()` where `isFirstEpisodeLoad` always evaluated to `false` (because `currentVideo` was already set in `PlayerViewModel.loadVideo()`), restoring exact resume jumping to `episode.last_second_seen` when reopening an episode in MPV.
  - Added 10-second periodic `saveProgress()` auto-save during playback in `ExoPlayerActivity` and reset `isReplacingStream` on `MPV_EVENT_IDLE` in `PlayerActivity` for improved player stability.
- **In-Player Translation Engine Switcher & Test AI API Key (Issue #86, Build 123)**:
  - Added a quick **Engine** selector (`Google` / `Gemini` / `OpenAI`) directly in the MPV `SubtitlesSheet` header (next to **Palette** and **Delay**) and in ExoPlayer's Audio & Subtitles dialog (`TranslationEngineDialog`).
  - Added a **Test AI API Key** button in *Settings → Player → Subtitle settings* (`PlayerSettingsSubtitleScreen`, `SubtitleTranslator.testAiConnection()`) to verify API keys and custom model names with live pass/error feedback.
- **Extension Untrust, Trust All & CloudStream Bulk Uninstall (Issue #85, Build 122)**:
  - Added `untrust()` and `revokedExtensions` support to `TrustAnimeExtension`, `TrustMangaExtension`, `AnimeExtensionManager`, and `MangaExtensionManager` so users can withdraw trust from single or multiple installed extensions.
  - Added **Trust all** and a **Select** mode bar (**Select All**, **Trust**, **Untrust**) in `AnimeExtensionsScreen` and `MangaExtensionsScreen`.
  - Added long-press multi-selection with **Select All** and bulk **Uninstall** confirmation for installed CloudStream plugins in `CloudStreamExtensionsTab`.
- **Fix `PlayerSettingsMainScreen` State-Save Crash (Issue #84, Build 121)**:
  - Moved `Item` and `items` into `companion object` in `PlayerSettingsMainScreen` so Android's `onSaveInstanceState` no longer attempts to serialize non-serializable `ImageVector` / `@Composable` lambda fields (`BadParcelableException` / `NotSerializableException`).
- **MPV Stream Buffer & HTTP Persistence Optimization (Issue #83, Build 120)**:
  - Prevented `PlayerActivity.setHttpOptions()` from downgrading `AniyomiMPVView`'s buffers per stream, restoring `16 MB` `stream-buffer-size`, `4 MB` `demuxer-lavf-buffersize`, `25s` `demuxer-readahead-secs`, `32 MB` `demuxer-max-bytes`, `cache-pause-wait=2`, and `http_persistent=1` alongside `reconnect_streamed=1`.
- **Cross-Cue Sentence Merging & Optional AI Subtitle Translation (Issue #80, Build 119)**:
  - Added cross-cue sentence merging in `SubtitleTranslator` so incomplete sentences split across consecutive timed cues are translated together as complete, natural sentences and distributed back across cue timestamps.
  - Added optional **Translation Engine** (**Google Translate (Free)**, **Google Gemini**, or **OpenAI-Compatible**), **AI API Key**, and **AI Model Name** settings in *Settings → Player → Subtitle settings* (`PlayerSettingsSubtitleScreen`, `SubtitlePreferences`), with automatic fallback to Google Translate if no key is set or an AI request fails.
- **Subtitle Translator Cleanup, Quality & ASS Effects Protection (Issue #80, Build 118)**:
  - Added **Clear saved translations** inside both MPV (`SubtitlesSheet`) and ExoPlayer (`ExoPlayerActivity`) for the current episode, plus **Clear translated subtitles** (with file count & storage size) in *Settings → Data and storage* (`SettingsDataScreen`).
  - Improved translation naturalness by normalizing multi-line cues into full sentences and stripping/restoring inline HTML formatting tags (`<i>`, `<b>`, `<u>`, `<font>`).
  - Protected `.ass` vector drawing commands (`{\p1}...{\p0}`) and override/effect tags (`\pos`, `\move`, `\fad`, `\t`, `\clip`) from being altered during translation.
- **MPV Server Switching & Stream Reconnect Fix (Issue #82, Build 117)**:
  - Reset stale `referrer` and `http-header-fields` in `PlayerActivity.setHttpOptions()` before loading a new server so headers from a failed server never leak into the next server.
  - Guarded `PlayerObserver.efEvent()` during `loadfile ... replace` transitions (`isReplacingStream`) and cancelled `loadWatchdogJob` on `fileLoaded()` so outgoing stream-end events never fail the newly selected server.
  - Added `reconnect_streamed=1,reconnect_at_eof=1` and increased `network-timeout` to `30`s in MPV's `demuxer-lavf-o` options to recover from MovieBox/CDN mid-playback drops.
- **Two-Column Subtitle Translator Dialog (Issue #81, Build 116)**:
  - Widened `SubtitleTranslateDialog` for landscape playback and split **Source Subtitle Track** and **Target Language** into two independent side-by-side scrollable columns separated by a vertical divider.
  - Updated external subtitle file translation to display target languages in a 2-column grid for faster selection.

### 📦 Build History for v1.0.8

| Build | Commit | Description |
|---|---|---|
| **Build 130** | `3f55e35` | Add in-app **Report a bug / Request a feature** dialog in `More → About` with pre-filled GitHub issue submission (Issue #90) |
| **Build 129** | `92a42eb` | Fix MPV duplicate HTTP headers, CloudStream `Referer` fallback, `demuxer-lavf-o` parsing, and watchdog timing (Issue #90) |
| **Build 128** | `770bd98` | Fix TorrServer HTTP 500 on remote `.torrent`/stream URLs and auto-select largest video file (Issue #89) |
| **Build 127** | `eed55ba` | Fix half-translated/RTL-distorted subtitle translations and add MPV-style subtitle font/color/position editing to ExoPlayer (Issue #88) |
| **Build 126** | `d826c9d` | Move all subtitle translator actions into a single **Translate** menu button in the MPV Subtitles sheet header (Issue #86) |
| **Build 125** | `8b115fe` | Harden TorrServer startup/error handling in MPV and add TorrServer `magnet:`/`.torrent` playback support to ExoPlayer (Issue #83) |
| **Build 124** | `f34b4b2` | Fix MPV resume from `last_second_seen`, add 10s periodic progress auto-save in ExoPlayer, and reset `isReplacingStream` on `MPV_EVENT_IDLE` (Issue #87) |
| **Build 123** | `cf66c4f` | Add in-player Translation Engine selector (MPV + ExoPlayer) and Test AI API Key button in Subtitle Settings (Issue #86) |
| **Build 122** | `faca08f` | Add extension Untrust, Trust All, multi-select Trust/Untrust for Anime/Manga extensions, and multi-select bulk Uninstall for CloudStream plugins (Issue #85) |
| **Build 121** | `f194eb6` | Fix `NotSerializableException` crash in `PlayerSettingsMainScreen` on state save (Issue #84) |
| **Build 120** | `4ee744d` | Restore/expand MPV 16 MB stream buffer, 25s readahead, 32 MB cache, and `http_persistent=1` for smoother server streaming (Issue #83) |
| **Build 119** | `08d1aad` | Add cross-cue sentence merging and optional user-provided Gemini/OpenAI AI subtitle translation in Subtitle Settings (Issue #80) |
| **Build 118** | `95a7022` | Add in-app Clear saved translations (player + Data Settings), improve translation naturalness, and protect ASS vector drawings/effects (Issue #80) |
| **Build 117** | `263b430` | Fix MPV server switching after failures (clear stale headers, guard efEvent race) and add `reconnect_streamed=1` for MovieBox/CDN drops (Issue #82) |
| **Build 116** | `6223bed` | Split subtitle translator dialog into two side-by-side columns in landscape mode (Issue #81) |

---

## [v1.0.7] - 2026-11-28

### 🌟 Overview of Release 1.0.7 (Builds 101 – 115)
ZenYomi v1.0.7 adds direct `OkHttpClient` episode downloading for non-manifest HTTP streams with `Range` resume support (#67, #68), per-source preferred server and quality memory for watching, downloading, and server failover (#68, #72), restores standard `PackageInstaller`/`Legacy` extension installation, in-app self-updates, and Safe Browsing defaults without `PRIVATE` APK loading or Shizuku (Build 103), simplifies the Browse section into 3 main tabs (**Anime**, **Manga**, **CloudStream**) with segmented sub-options (Build 104), adds Appearance settings to toggle **Anime Home (Discover)** on/off and choose the default **Anime start page** (#69, Build 105), displays exact episode file sizes during download and after download (#71, Build 106), removes hardcoded CloudStream Quick Presets repository links (Build 108), isolates CloudStream plugins per repository with **Update All** support (#73, Build 109), fixes ExoPlayer external subtitle encoding/loading + adds MPV custom font file import (#74, Build 110), adds a functional **Website Domain / URL Override** in source Settings (#75, Build 111), adds an **Auto server switching** toggle (off by default) + timeout/freeze guards for server switching (#76, Build 112), adds long-press multi-selection with bulk deletion to Anime & Manga History (#77, Build 113), adds an on-demand subtitle translator for external and source-provided subtitle files in both MPV and ExoPlayer (#78, Build 114), and fixes source subtitle translation headers/cookies + saves/auto-reloads translated subtitles per episode and exports them to `Downloads/ZenYomi/Subtitles/` (#80, Build 115).

### 🎨 Player, Downloader & UI Fixes
- **Subtitle Translator Source Headers, Persistent Auto-Reload & Downloads Export (Issue #80, Build 115)**:
  - Fixed `Translate source subtitle...` failing with *"Failed to bypass Cloudflare"* on sources like `2Dhive` by forwarding the source's `OkHttpClient` (cookies), `source.headers`, `video.headers` (`Referer`, `User-Agent`), and default `User-Agent` when downloading source subtitle URLs (`SubtitleTranslator`, `PlayerViewModel`, `ExoPlayerActivity`).
  - Saved translated subtitle files persistently per episode in `filesDir/translated_subtitles/ep_<id>` so they automatically reload when returning to the episode in both **MPV** (`PlayerActivity`) and **ExoPlayer** (`ExoPlayerActivity`), and exported a copy to `Downloads/ZenYomi/Subtitles/`.
- **On-Demand Subtitle Translator (Issue #78, Build 114)**:
  - Added `SubtitleTranslator` supporting `.srt`, `.vtt`, and `.ass`/`.ssa` files (preserving timestamps, cue structure, and ASS override tags) with batched background translation, caching, and zero playback overhead when unused.
  - Added **Translate external subtitle...** and **Translate source subtitle...** options with a target language picker and progress indicator (`SubtitleTranslateDialog`) in both MPV (`SubtitlesSheet`, `PlayerViewModel`) and ExoPlayer (`ExoPlayerActivity`).
- **History Multi-Selection & Bulk Deletion (Issue #77, Build 113)**:
  - Added long-press multi-selection to **Anime History** and **Manga History** (`AnimeHistoryItem`, `MangaHistoryItem`, `AnimeHistoryScreenModel`, `MangaHistoryScreenModel`).
  - Added a contextual selection bar (`HistorySelectionBar`) with selected item count, **Select All**, **Invert Selection**, **Clear Selection** (with system Back button support), and **Delete Selected** using a single confirmation dialog (`HistoryDeleteDialog`).
- **Auto Server Switching Toggle & Freeze/Spinner Fix (Issue #76, Build 112)**:
  - Added **Auto server switching** toggle (`PlayerPreferences.autoServerSwitch()`, off by default) in *Settings → Player → Internal player* so users can choose whether failed servers auto-switch or prompt manual selection.
  - Added a 20-second load watchdog, failover hop cap, and guaranteed spinner/pause cleanup in `PlayerViewModel` and `ExoPlayerActivity` so server switching no longer freezes or spins endlessly.
- **Functional Website Domain / URL Override per Source (Issue #75, Build 111)**:
  - Added `SourceDomainOverride` and `DomainOverrideInterceptor` (`NetworkHelper`, `CloudStreamAnimeSource`) to transparently rewrite outgoing HTTP requests, `Referer`/`Origin` headers, `CloudStreamAnimeSource.mainUrl`, and WebView URLs from a source's original domain to a user-configured domain.
  - Added a **Website Domain / URL** setting to `AnimeSourcePreferencesScreen` and `MangaSourcePreferencesScreen` and enabled **Settings** in the source browse toolbar and details screens for all `AnimeHttpSource`, `HttpSource`, and CloudStream sources.
- **ExoPlayer External Subtitles & MPV Font Import Support (Issue #74, Build 110)**:
  - Fixed `Subtitle error: Unexpected runtime error` in `ExoPlayerActivity` by normalizing external subtitle files (UTF-16 / `windows-1256` Arabic / legacy encodings) to UTF-8 and attaching them via `MediaItem.SubtitleConfiguration`.
  - Added `sub-fonts-dir` configuration in `AniyomiMPVView` and an in-player **Import Font (`.ttf` / `.otf`)** file picker in `SubtitleSettingsTypographyCard` so users can load and apply custom subtitle font files in MPV.
- **Per-Repository CloudStream Plugin Isolation & Update All (Issue #73, Build 109)**:
  - Scoped `.cs3` plugin storage, version/repo/icon tracking, and `CloudStreamAnimeSource` IDs by `(repoUrl, internalName)` (`CloudStreamManager`, `CloudStreamAnimeSource`, `CloudStreamSourcesTab`), so same-named plugins from different repositories can be installed, updated, and uninstalled independently without overwriting each other.
  - Added an **Update All** banner/button in `CloudStreamExtensionsTab` sorted above the list, per-repo install spinners, and instant in-place state updates after install/update without re-fetching all repositories over the network.
- **Remove CloudStream Quick Presets (Build 108)**:
  - Removed the hardcoded **Quick Presets** third-party repository buttons and example name from the Add CloudStream Repository dialog (`CloudStreamExtensionsTab`).
- **Preferred Server + Quality Memory & Improved Failover (Issue #72, Build 107)**:
  - Extended `PreferredServerPreferences` to remember both the selected server and preferred quality (`1080p`, `720p`, etc.) per source, and prioritize matching-quality links across `AnimeDownloader`, `ExoPlayerActivity`, `PlayerViewModel`, and `EpisodeOptionsDialogScreen`.
  - Added `resolveFirstPlayableVideo()` in `ExoPlayerActivity` so initial load, manual server switches, and auto-failover (`switchToNextServer`) apply the preferred quality and try all links on the target/migrated server before falling back.
- **Episode Actual File Size Display (Issue #71, Build 106)**:
  - Removed the `~` estimate prefix when `AnimeDownloader` receives an exact HTTP `Content-Length` (`isExactTotalBytes`), and emitted initial size stats immediately upon receiving response headers.
  - Added `AnimeDownloadManager.getDownloadedEpisodeSizeBytes()` and displayed episode file sizes live during download (`downloaded / total`) and after download (`245.0 MB`) in `AnimeEpisodeListItem` (`AnimeScreenModel`, `AnimeScreen`).
- **Anime Home Toggle & Start Page Setting (Issue #69, Build 105)**:
  - Added **Show Anime Home** toggle (`SourcePreferences.showAnimeHome()`) and **Anime start page** selector (`SourcePreferences.animeStartPage()`) in *Settings → Appearance* (`SettingsAppearanceScreen`) and `AnimeLibraryTab`.
  - Disabling **Show Anime Home** hides the `Discover | Library` tab bar in the Anime section and opens directly into the Anime Library.
- **3-Tab Browse Layout with Segmented Sub-Options (Build 104)**:
  - Consolidated the 8 scrollable Browse tabs into 3 clean top-level tabs (**Anime**, **Manga**, **CloudStream**), with a Material 3 segmented pill switcher inside each tab for **Sources**, **Extensions**, and **Migrate** (`BrowseTab`, `TabbedScreen`).
- **Standard Extension Installer, In-App Updater & Play Protect Fix (Build 103)**:
  - **Restored `PackageInstaller` & `Legacy` Extension Installers (`REQUEST_INSTALL_PACKAGES`)**: Restored Android's standard permission-gated system installer for Manga & Anime extensions and removed `PRIVATE` in-app `.apk` loading (which triggered Play Protect's dropper warning), while keeping `Shizuku` / `ShizukuProvider` removed.
  - **Restored In-App Self-Updater (`NewUpdateScreen`, `AppUpdateNotifier`)**: Restored `AppUpdateDownloadJob` + `installApk` flow for direct in-app updates.
  - **Removed `WebView.EnableSafeBrowsing=false` (`AndroidManifest.xml`)**: Re-enabled WebView Safe Browsing default.
- **Per-Source Preferred Server & HTTP `Range` Resume (Issue #68, Build 102)**:
  - **Preferred Server per Source (`PreferredServerPreferences`)**: Remembers the selected server per source when picking a server for playback or download (`EpisodeOptionsDialogScreen`, `PlayerViewModel`, `ExoPlayerActivity`) and prioritizes it automatically on subsequent episodes (notifying if unavailable before falling back).
  - **HTTP `Range` Resume & Unlimited `callTimeout` (`AnimeDownloader`)**: Added `Range: bytes=...` resume across retries and disabled OkHttp `callTimeout` for large direct episode downloads so long downloads don't restart mid-way.
- **Direct OkHttp Internal Episode Downloader (Issue #67, Build 101)**:
  - Routed single-stream HTTP video downloads (`.mp4`, `.mkv`, `.webm`, direct hosters) through ZenYomi's `NetworkHelper.client` (`OkHttpClient` with Cloudflare `CookieJar`, HTTP/2, redirects, and live speed/ETA stats) instead of FFmpeg's HTTP stack, while keeping FFmpeg for `.m3u8` / `.mpd` and multi-track muxing.

### 📦 Build History for v1.0.7

| Build | Commit | Description |
|---|---|---|
| **Build 115** | `4f8a160` | Fix source subtitle translation headers/cookies (Cloudflare/2Dhive), auto-reload translated subtitles per episode, and export to `Downloads/ZenYomi/Subtitles/` (Issue #80) |
| **Build 114** | `77bb314` | Add on-demand subtitle translator for external and source-provided `.srt`/`.vtt`/`.ass` subtitles in MPV and ExoPlayer (Issue #78) |
| **Build 113** | `07728fc` | Add long-press multi-selection and bulk deletion to Anime and Manga History (Issue #77) |
| **Build 112** | `4b8ff96` | Add Auto server switching toggle (off by default) and fix server-switch freeze/infinite spinner (Issue #76) |
| **Build 111** | `57f8bac` | Add functional Website Domain / URL Override in source settings for Anime, Manga, and CloudStream sources (Issue #75) |
| **Build 110** | `980ecd8` | Fix ExoPlayer external subtitle encoding/loading and add MPV custom font file import support (Issue #74) |
| **Build 109** | `d3fe603` | Scope CloudStream plugins per repository so same-named plugins stay separate, and add Update All + instant state updates (Issue #73) |
| **Build 108** | `5842285` | Remove hardcoded Quick Presets third-party repository links from Add CloudStream Repository dialog |
| **Build 107** | `79f92e0` | Remember preferred quality alongside preferred server per source and apply to downloads, episode options, manual switch, and failover (Issue #72) |
| **Build 106** | `57d665d` | Display actual episode file size during download and after download in episode list (Issue #71) |
| **Build 105** | `c5b99ae` | Add Show Anime Home toggle and Anime start page selector (`Discover` / `Library`) in Appearance settings (Issue #69) |
| **Build 104** | `a1c9ce1` | Consolidate Browse into 3 main tabs (Anime, Manga, CloudStream) with segmented pill sub-options |
| **Build 103** | `30c0bb3` | Restore `PackageInstaller`/`Legacy` extension installers, `REQUEST_INSTALL_PACKAGES`, and in-app updater; remove `PRIVATE` APK loading & `EnableSafeBrowsing=false` |
| **Build 102** | `b4a998d` | Per-source preferred server memory (playback & downloads) + HTTP `Range` resume & unlimited `callTimeout` (Issue #68) |
| **Build 101** | `d7b9cdb` | Direct `OkHttpClient` internal episode downloader for non-manifest HTTP video streams (Issue #67) |

---

## [v1.0.6] - 2026-11-27

### 🌟 Overview of Release 1.0.6 (Builds 86 – 100)
ZenYomi v1.0.6 fixes all in-app Getting Started and Help/Troubleshooting URLs across onboarding, library empty states, settings, migration, WebView, and local sources (`kurosensei2090/ZenYomi`), stabilizes Discover scroll position on open/refresh, smooths out Manga details screen transitions, improves ExoPlayer external subtitle loading, fixes CloudStream server discovery disappearing when restarting an episode (#58), adds same-source related seasons/recommendations with cover badges (#59), fixes MPV server switching & adds in-player server refresh/deduplication (#60), fixes episode downloader Wi-Fi/VPN detection, WorkManager auto-retry, and link-resolution timeouts (#61), persists the user's selected anime season across navigation (#62), and switches Manga/Anime extension installation to private in-app loading without `REQUEST_INSTALL_PACKAGES` (Build 93).

### 🎨 UI, Player & Documentation Fixes
- **Private In-App Extension Loading & Play Protect Fix (Build 93)**:
  - **Switched Default Extension Installer to `PRIVATE` (`ExtensionInstallerPreference`)**: Manga & Anime extensions now download and load privately inside ZenYomi (`filesDir/exts`) just like CloudStream `.cs3` plugins, without needing Android's system package installer or "Install unknown apps" permission.
  - **Removed `REQUEST_INSTALL_PACKAGES` (`AndroidManifest.xml`, `NewUpdateScreen`, `Permissions.kt`)**: Removed `REQUEST_INSTALL_PACKAGES` to eliminate Google Play Protect's *"This app can install potentially harmful apps without your permission"* block, updated in-app update downloads to open in the user's browser, and guarded `canRequestPackageInstalls()` against `SecurityException` on Android 17+ (Build 94).
- **Persistent Anime Season Selection (Issue #62, Build 92)**:
  - Saved the user's selected season per anime ID (`anime_selected_seasons` preferences) in `AnimeScreen` so returning to an anime restores the chosen season instead of reverting to the first unseen season.
- **Downloader Wi-Fi/VPN Detection, Auto-Retry & Timeouts (Issue #61, Build 91)**:
  - **Wi-Fi & VPN Detection (`NetworkStateTracker`)**: Fixed `isWifi` detection to support `NET_CAPABILITY_NOT_METERED` alongside `TRANSPORT_WIFI` so downloads don't falsely report "no Wi-Fi" when using a VPN.
  - **WorkManager Constraints & Auto-Retry (`AnimeDownloadJob`, `MangaDownloadJob`)**: Added `NetworkType.UNMETERED` / `CONNECTED` constraints, returned `Result.retry()` when waiting for Wi-Fi/network, and replaced the tight busy-wait loop with `delay(250L)`.
  - **Resolver Timeouts (`AnimeDownloader`)**: Added 25s/15s timeouts to `getHosters()`, `getBestVideo()`, and `getResolvedVideo()` so hanging hosters fail over instead of getting stuck at `"Downloading"`.
- **MPV Server Switching, Refresh & Deduplication (Issue #60, Build 90)**:
  - **Clean MPV Stream Replacement (`PlayerActivity`, `PlayerViewModel`)**: Removed the racy `MPVLib.command("stop")` before `loadfile(..., "replace")`, reset MPV `start` option when `resumePosSec == 0`, unpaused MPV after `loadfile`, and added a 15s resolver timeout + cancellable `manualSwitchJob` so switching servers no longer gets stuck.
  - **In-Player Server Refresh & Deduplication (`QualitySheet`, `PlayerViewModel`)**: Added a **Refresh** button in the Qualities sheet to re-fetch servers without leaving playback, and deduplicated identical `videoUrl` entries per hoster.
- **Same-Source Related Seasons & Cover Badges (Issue #59, Build 89)**:
  - **Same-Source Season Auto-Discovery (`SyncRelatedAnimeWithSource`, `AnimeScreenModel`)**: Automatically searches the same source for previous/next seasons and parts when an extension doesn't implement `getRelatedAnimeList()`, grouping them into **Previous Seasons**, **Next Seasons**, and **Related Seasons**.
  - **CloudStream Recommendations (`CloudStreamAnimeSource`)**: Enabled `supportsRelatedAnime` and `getRelatedAnimeList()` using `LoadResponse.recommendations`.
  - **Season/Part Cover Badges (`RelatedAnimeRows`)**: Added cover overlay badges (`Season 1`, `Season 2`, `Part 2`, `Prequel`, `Sequel`, etc.) on related anime cards.
- **Session-Scoped CloudStream Server Extraction (Issue #58, Build 88)**:
  - Scoped `CloudStreamAnimeSource.cancelExtraction()` to the active player session (`beginPlayerSession()` / `cancelExtractionIfSession()`) in both `PlayerActivity` and `ExoPlayerActivity`, preventing an exiting player's `onDestroy()` from cancelling a newly restarted episode's server extraction job.
  - Added a replay buffer (`replay = 8`) to `CloudStreamAnimeSource.discoveredHostersFlow` so late-discovered servers aren't lost before the player UI attaches.
- **Discover Scroll, Manga Transition & ExoPlayer External Subtitles (Build 87)**:
  - **Discover Scroll Position (`AnimeDiscoverContent`)**: Added `rememberLazyListState()` and anchored scroll to top on source switch, initial load, and refresh completion so content no longer jumps upward when sections populate.
  - **Smoother Manga Details Transition (`MangaScreenModel`)**: Deferred background tracker observation and remote metadata/chapter syncs by 220ms so the 200ms screen slide transition completes smoothly before heavy updates run.
  - **ExoPlayer External Subtitles (`ExoPlayerActivity`)**: Fixed remote subtitle MIME detection for URLs with query parameters, stripped UTF-8 BOM from picked subtitle files, merged local sidecar subtitles via `SingleSampleMediaSource` + `MergingMediaSource`, and ensured text track selection is enabled before prepare.
- **Getting Started Guide & Help URLs (Build 86)**:
  - Updated all 14 files containing `https://github.com/zenyomiapp/zenyomi` URLs (`GuidesStep`, `Constants`, `SettingsDataScreen`, `SettingsTrackingScreen`, `PlayerSettingsCustomButtonScreen`, `WebViewScreenContent`, `AnimeLibraryUpdateJob`, `AnimeLibraryUpdateNotifier`, `MangaLibraryUpdateJob`, `MangaLibraryUpdateNotifier`, `MigrateAnimeSourceTab`, `MigrateMangaSourceTab`, `LocalAnimeSource`, `LocalMangaSource`) to point to `https://github.com/kurosensei2090/ZenYomi` with matching section anchors.
  - Added **Getting Started**, **Tracking**, **Local Manga**, **Local Anime**, **Migration**, **Bulk Updates**, **Custom Buttons**, and **Troubleshooting** sections to `README.md`.

### 📦 Build History for v1.0.6

| Build | Commit | Description |
|---|---|---|
| **Build 100** | `e517bd1` | Fix `ReleaseServiceImpl` build-number parsing (`Builds X – Y` & body scan) and route update notification download to browser |
| **Build 99** | `98480b9` | Smooth Anime details screen transition by deferring background syncs until slide animation settles |
| **Build 98** | `1d5833c` | Remove unused `PackageInstaller`, `Legacy`, and `Shizuku` installer classes/dependencies (private-only extension loading) |
| **Build 97** | `2dc6979` | Release verification build & Issue #65 resolution |
| **Build 96** | `de004ca` | Improve external downloader chooser/cleanup, add Seal/YTDLnis/ADM Pro support, and harden episode download candidate retry cleanup (Issue #64) |
| **Build 95** | `ef145be` | Release verification build & Issue #63 resolution |
| **Build 94** | `4327a7f` | Guard `canRequestPackageInstalls()` against `SecurityException` when `REQUEST_INSTALL_PACKAGES` is omitted (Issue #63) |
| **Build 93** | `2e3edf4` | Switch Manga/Anime extension loading to private in-app mode & remove `REQUEST_INSTALL_PACKAGES` |
| **Build 92** | `acc30b3` | Persist selected anime season per anime ID across navigation and app restarts (Issue #62) |
| **Build 91** | `367b519` | Fix downloader Wi-Fi/VPN detection, add WorkManager network constraints & auto-retry, and add hoster resolution timeouts (Issue #61) |
| **Build 90** | `ce64ca4` | Fix MPV server-switching stall, add 15s resolver timeout, deduplicate hoster videos, and add Refresh button in Qualities sheet (Issue #60) |
| **Build 89** | `eebf677` | Same-source related seasons/recommendations discovery, CloudStream `getRelatedAnimeList()`, and season/part cover badges (Issue #59) |
| **Build 88** | `9278ca1` | Session-scoped CloudStream server extraction & replay buffer for `discoveredHostersFlow` (Issue #58) |
| **Build 87** | `62fa705` | Fix Discover scroll jump, smooth Manga details transition, and fix ExoPlayer external subtitles |
| **Build 86** | `2a7af78` | Fix Getting Started & Help URLs (`kurosensei2090/ZenYomi`) and add full documentation sections to `README.md` |

---

## [v1.0.5] - 2026-11-26

### 🌟 Overview of Release 1.0.5 (Builds 66 – 85)
ZenYomi v1.0.5 brings extensive improvements across the media playback engines (both MPV and ExoPlayer), external player integrations, episode downloader, multi-season presentation, source browsing, manga chapter loading, and UI stability. Highlights include internal multi-resolution quality selection for MPV Player (#51), MPV startup and buffer latency optimizations (#51), fatal crash prevention and safe chooser fallback for external players (#52), official support for the mpvRx external player (#53), source search query retention across navigation (#54), 1DM-style episode download stats (size, speed, ETA) with anti-IP-block pacing & automatic download profiles (#55, Build 82), live video player loading stage & network speed indicator across MPV and ExoPlayer (#56, Build 83), multi-season selector dropdown for CloudStream anime (#57, Build 84), `memo` database persistence for manga/chapters plus automatic chapter-list refresh fallback in `HttpPageLoader` to fix "Refresh Chapter List" errors on modern manga extensions like Asura Scans, Vortex Scans, and AllManga (Build 85), upstream stability features including "Load Ahead Only on Wi-Fi" reader data saving, one-tap player playback speed preset cycling, and SQLite concurrency hardening (Build 78), CloudStream provider timeout guards, automatic ExoPlayer to MPV codec error failover, TorrServer idle auto-shutdown, and backup validation guards (Build 79), ExoPlayer preferred audio/subtitle language auto-selection, 30s backward seek cache, Coil `onTrimMemory` memory management, transient HTTP retry interceptor, and automatic extension refresh on network reconnect (Build 80), failover timestamp persistence, configurable image disk cache size, and safe legacy SoC decoder profile (Build 81), active server indicators and auto-failover in ExoPlayer (#49), real-time link discovery in episode options (#50), and external subtitle rendering fixes.

---

### 🚀 Highlights & Features by Category

#### 🎬 MPV Player Enhancements
- **Multi-Quality Stream Resolution Selection (Issue #51, Build 74)**:
  - Extracted internal video tracks from MPV's `track-list` (`type == video`).
  - Added a dedicated **Stream Quality** resolution selector inside MPV Player's `QualitySheet` (e.g. *Auto (Adaptive)*, *1080p*, *720p*, *480p*, *360p*) with live stream switching via `vid`.
- **Buffering & Startup Performance Optimization (Issue #51, Build 74)**:
  - Removed hardcoded `hls-bitrate = max`, enabling fast adaptive chunk loading and preventing buffering freezes on slow connections.
  - Tuned initial buffer readahead from 25s down to 8s and optimized stream buffer size (4MB) and cache settings for instant playback start.
- **HLS Master Playlist Variant Expansion (Issue #51, Build 74)**:
  - In `CloudStreamAnimeSource` and `M3u8Helper`, auto-expanded `#EXT-X-STREAM-INF` master playlists so sources like *Carateen* expose individual quality links (`1080p`, `720p`, `480p`, `360p`, `Auto`) across all players and downloaders.

#### 🎮 External Media Players
- **Fatal Crash Prevention (`ActivityNotFoundException`) (Issue #52, Build 75)**:
  - Wrapped `externalPlayerResult.launch(intent)` and `context.startActivity(intent)` in defensive `try-catch` blocks to prevent crashes when an external player is missing, uninstalled, or restricted.
  - Added user-friendly toast notifications (*"Could not launch external player"*) and automatic graceful fallback to the Android system app chooser (`Intent.createChooser`).
- **External Player Whitelist & Preference Sanitization (Issue #52, Build 75)**:
  - Removed unsupported `CloudStream` entries from `externalPlayers` and `getComponent()` as CloudStream does not provide a standalone third-party video player activity.
  - Added automatic preference sanitization to reset invalid/uninstalled external player choices back to "None" on launch and settings display.
- **Support for `mpvRx` Player (Issue #53, Build 76)**:
  - Added official integration for **mpvRx** (`app.gyrolet.mpvrx`, `com.gyrolet.mpvrx`, `app.gyrolet.mpvrx.debug`) in **Settings -> Player -> Preferred external player**.
  - Directly targets `app.gyrolet.mpvrx.ui.player.PlayerActivity` with complete video stream parameters, headers, subtitles, and last-seen position sync.

#### 🔍 Browse & Sources
- **Preserve Source Search Query Across Navigation (Issue #54, Build 77)**:
  - In **CloudStream Sources**, switched search query state to `rememberSaveable` so the entered query is preserved when clicking into a source's catalog and pressing Back.
  - In **Anime Sources**, hoisted `AnimeSourcesScreenModel` to the `BrowseTab` level, ensuring the screen model and filtered search state persist when returning from a source.
  - Search query is now only cleared when explicitly clicking the **Clear ("X")** button or deleting the text.
- **In-Source Search on Discover Tab (Build 71)**:
  - Added ability to search within individual sources directly from the Discover screen.

#### ⚡ ExoPlayer Engine, Subtitles & Servers
- **Active Server Visual Indicator & Auto-Failover (Issue #49, Build 68)**:
  - Added a distinct visual indicator for the actively playing server/hoster in the ExoPlayer server sheet.
  - Implemented automatic server failover: if a server link errors out or fails to load, ExoPlayer automatically attempts playback from the next available hoster server.
- **Real-Time Episode Options Discovery & Direct External Player (Issue #50, Build 69)**:
  - Enabled real-time link discovery inside the Episode Options dialog, allowing users to pick server and quality before playing.
  - Supported passing chosen servers and qualities directly to external players from the dialog.
- **Cross-Source Playback State Reset (Build 66)**:
  - Reset anime, episode, and hoster states when switching between anime from different sources, eliminating stale state carry-overs.
- **External Subtitle Rendering & Stability (Builds 70, 71, 73)**:
  - Fixed ExoPlayer external subtitle rendering (WebVTT / SRT / ASS parsing and display).
  - Resolved network timeout errors and crashes when adding external subtitles.

#### 🎨 UI & Stability Fixes
- **Manga/Chapter `memo` Persistence & Auto-Refresh Fallback (Build 85)**:
  - **SQLite `memo` Column (`33.sqm`, `mangas.sq`, `chapters.sq`)**: Added `memo BLOB AS JsonObject NOT NULL DEFAULT '{}'` to `mangas` and `chapters` tables (matching `animes` and `episodes`) and wired `memo` across `domain`, `data`, `AppModule`, `SyncChaptersWithSource`, and backup restoration (`BackupChapter` / `MangaRestorer`) so extension metadata is preserved on save.
  - **Auto-Refresh Chapter List (`HttpPageLoader`)**: Updated `HttpPageLoader` to match both `"Refresh Chapter List"` and `"Refresh the chapter list"` case-insensitively and automatically re-sync the chapter list via `SyncChaptersWithSource` before retrying `source.getPageList`, resolving chapter open failures on Asura Scans, Vortex Scans, AllManga, and similar extensions.
- **Multi-Season Anime Presentation & Season Selector (Issue #57, Build 84)**:
  - Preserved CloudStream `Episode.season` and `TvSeriesLoadResponse.seasonNames` metadata in `CloudStreamAnimeSource.toSEpisode()`.
  - Added a Material 3 Season Selector dropdown (`Season 1`, `Season 2`, ..., plus `All seasons`) right below the episode header on `AnimeScreen`, filtering episodes and episode counts cleanly by season while defaulting to the season of the next unwatched episode.
- **Video Player Loading Stage & Live Speed Indicator (Issue #56, Build 83)**:
  - Added `PlayerLoadingStatusBadge` (`TrafficStats.getUidRxBytes` sampled once per second only while buffering) across both MPV Player and ExoPlayer.
  - Displays clear progress stages underneath the loading spinner (e.g., *"Searching servers…"*, *"Connecting to [Server]…"*, *"Switching to [Server]…"*, or *"Buffering (42%)… • 2.1 MB/s"*).
- **1DM-Style Episode Download Stats & Anti-IP-Block Pacing (Issue #55, Build 82)**:
  - Added lightweight throttled (`800ms`) tracking of downloaded size, estimated total size, smoothed download speed (`KB/s` / `MB/s`), and ETA in `AnimeDownloader` and displayed them in the Download Queue UI and notifications.
  - Reduced download notification polling from `50ms` to `1000ms` to eliminate SystemUI lag.
  - Added **Settings -> Downloads -> Anime download mode** (`Auto (Recommended)`, `Safe (Anti-Ban)`, `Fast`) with automatic per-source cooldowns, per-source concurrency limits, `3x` backoff on HTTP `429`/`403` rate-limits, and `-http_persistent 1` in FFmpeg for faster HLS downloads with fewer TLS handshakes.
- **ExoPlayer ➔ MPV Failover Timestamp Persistence (Build 81)**:
  - Synchronously persists exact playback position (`saveProgress(blocking = true)`) before handing off from ExoPlayer to MPV on codec failures, ensuring zero lost seconds.
- **Configurable Image Disk Cache Size (Build 81)**:
  - Added **Settings -> Advanced -> Data -> Image disk cache size** (`100 MB` default, up to `1 GB`) for Coil 3's disk cache.
- **Safe Decoder Profile for Legacy SoCs (Build 81)**:
  - Added **Settings -> Player -> Decoder -> Safe decoder profile (Legacy SoCs)** to limit MPV hardware decoding to H.264 and cap decoder threads to `4`, preventing green screens or thermal throttling on older devices.
- **ExoPlayer Preferred Audio & Subtitle Auto-Selection (Build 80)**:
  - Wired `AudioPreferences.preferredAudioLanguages()` and `SubtitlePreferences.preferredSubLanguages()` into ExoPlayer's `TrackSelectionParameters`, ensuring multi-audio/multi-sub streams automatically start in your preferred languages.
- **ExoPlayer Backward Seek Cache (Build 80)**:
  - Configured `DefaultLoadControl` with a 30-second keyframe-retained back buffer for instant backward seeking without network re-buffering.
- **System Memory Trimming (`onTrimMemory`) (Build 80)**:
  - Implemented `Application.onTrimMemory` in `App.kt` to dynamically trim or clear Coil 3's `MemoryCache` under memory pressure, preventing OS background kills and OOMs on 4GB–6GB RAM devices.
- **Transient Network Error Auto-Retry (Build 80)**:
  - Added `TransientErrorRetryInterceptor` to `NetworkHelper` to automatically retry idempotent `GET` requests once after 800ms on transient `502`/`503`/`504` gateway errors or socket/connect timeouts.
- **Auto-Refresh Extensions on Network Reconnect (Build 80)**:
  - Wired `networkStateFlow` into both `AnimeExtensionsScreenModel` and `MangaExtensionsScreenModel` to automatically refresh repositories when transitioning from offline to online.
- **CloudStream Provider Timeout Guard (Build 79)**:
  - Enforced strict 15s timeouts for search/main page feeds and 20s for detail extraction in `CloudStreamAnimeSource`.
  - Prevents unresponsive, dead, or Cloudflare-blocked provider websites from hanging Global Search or catalog views.
- **ExoPlayer to MPV Codec/Format Failover (Build 79)**:
  - Automatically fails over to MPV Player when ExoPlayer hits fatal hardware decoder initialization failures (`ERROR_CODE_DECODER_INIT_FAILED`, unsupported containers/manifests).
  - Guarantees seamless video playback regardless of whether a device has hardware decoders for exotic codecs (10-bit HEVC, Hi10P).
- **TorrServer Idle Auto-Shutdown (Build 79)**:
  - Added cleanup handlers in `PlayerActivity` and `ExoPlayerActivity` to terminate the TorrServer daemon upon exiting the player if no background torrent downloads are active, saving CPU and battery.
- **Backup Restorer Validation & Source Map Fix (Build 79)**:
  - Fixed `animeSourceMapping` typo in `BackupRestorer` and added dry-run validation to guard against corrupted or empty backup files.
- **Manga Reader Data Saver ("Load Ahead Only on Wi-Fi", Build 78)**:
  - Added new toggle in Reader Settings to restrict pre-fetching chapters and pages ahead strictly to Wi-Fi networks.
  - Prevents unwanted cellular data consumption by loading only immediate reading view on mobile networks.
- **One-Tap Player Speed Preset Cycling (Build 78)**:
  - Short-tapping the playback speed icon now cycles through user-defined speed presets in ascending order with wraparound.
  - Leaves the saved default playback speed setting untouched (unlike previous short-clicks that accidentally overwrote it).
- **SQLite Database Concurrency & Locking Hardening (Build 78)**:
  - Configured 5-second `busy_timeout` pragma across both Manga and Anime SQLite databases.
  - Eliminates `SQLiteDatabaseLockedException` during concurrent background library updates and active reading/playback.
- **Discover Tab Feed Stability (Build 71)**:
  - Resolved UI shifting / jittering when scrolling through popular releases in Discover.
- **Discover Search Bar State (Builds 72, 73)**:
  - Fixed clickability and open state of the Discover search bar and restored Global Search execution.
- **Display Mode NPE & Grid Item Key Fixes (Builds 67, 72)**:
  - Fixed `relatedAnimeDisplayMode` NullPointerExceptions on AnimeScreen.
  - Fixed duplicate grid item keys that could crash Compose lazy grids.

---

### 📦 Build History for v1.0.5

| Build | Commit | Description |
|---|---|---|
| **Build 85** | `56f545b` | Manga/chapter `memo` DB persistence & `HttpPageLoader` auto-refresh fallback for "Refresh Chapter List" errors |
| **Build 84** | `258b382` | Multi-season CloudStream metadata preservation & Season Selector dropdown on AnimeScreen (Issue #57) |
| **Build 83** | `8f87e95` | Live video player loading stage & network speed indicator in MPV and ExoPlayer (Issue #56) |
| **Build 82** | `7d6b2b0` | 1DM-style episode download stats (size, speed, ETA), anti-IP-block pacing, and automatic download profiles (Issue #55) |
| **Build 81** | `d1ed9c0` | Failover timestamp persistence, configurable image cache size, safe decoder profile |
| **Build 80** | `5c8c637` | ExoPlayer preferred languages & 30s seek cache, onTrimMemory, HTTP 502/503/504 retry, reconnect auto-refresh |
| **Build 79** | `50f4db9` | CloudStream timeout guards, ExoPlayer-to-MPV failover, TorrServer auto-shutdown, backup validation |
| **Build 78** | `ab0c75b` | Load ahead only on Wi-Fi, one-tap player speed cycling, SQLite concurrency hardening |
| **Build 77** | `e34ab87` | Preserve source search query across navigation (Issue #54) |
| **Build 76** | `6a7e0dc` | Add mpvRx external player support (Issue #53) |
| **Build 75** | `48d8cf7` | Fix external player ActivityNotFoundException crash and sanitize preferences (Issue #52) |
| **Build 74** | `5124680` | Improve MPV Player quality selection, buffering speed, and HLS variant expansion (Issue #51) |
| **Build 73** | `7be5781` | Fix ExoPlayer external subtitles crash and Discover global search |
| **Build 72** | `1221b21` | Fix AnimeScreen relatedDisplayMode NPE and Discover search bar open state |
| **Build 71** | `a4728a8` | Fix external subtitle loading, Discover feed stability, and source search |
| **Build 70** | `d0fd4a3` | Fix ExoPlayer external subtitle rendering and optimize Discover source feed caching |
| **Build 69** | `56c68bb` | Fix episode options dialog real-time discovery and external player playback (Issue #50) |
| **Build 68** | `aeac447` | Improve ExoPlayer: active server indicator and auto-failover (Issue #49) |
| **Build 67** | `394d365` | Browse/Details: fix duplicate grid item keys and relatedAnimeDisplayMode NPE |
| **Build 66** | `27225ac` | ExoPlayer: reset anime, episode, and hoster states on cross-source playback |

---

## [v1.0.4] - 2026-11-25

### Highlights in v1.0.4 (Builds 53 – 65):
- Fixed `IndexOutOfBoundsException` when dynamically toggling Browse tab sections (Build 65).
- Real-time dynamic server extraction and live quality streaming in video player (#48, Build 64).
- High-performance source resolution, concurrent in-memory metadata caching, and navigation optimizations (#47, Build 63).
- Inline search box for CloudStream Sources and native Anime Sources (#46, Build 62).
- Live Stream Info HUD ("Stats for Nerds") and external subtitle loader in ExoPlayer (#45, Build 61).
- MPV Player stream buffer expansion (16MB buffer, 25s readahead) and anti-distortion fixes (#44, Build 60).
- ExoPlayer Picture-in-Picture (PiP) overhaul with instant audio termination on dismiss (Builds 54–55).
- Seamless episode transitions without SurfaceView detachment (Builds 58–59).
- Media3 AudioAttributes, audio focus routing, and volume stream binding (Build 57).

---

## [v1.0.3] - 2026-11-20

### Highlights in v1.0.3:
- Introduced built-in native ExoPlayer engine alongside MPV Player with full CloudStream UI overlay (#36, Build 50).
- Fast-start eager stream yielding (#38, #40, Build 49).
- Press-and-hold 2.0x playback speed boost with HUD indicator (Build 53).
- Memory downsampling optimizations for source icons preventing OOM crashes (#34, Build 48).
- Alphabetical sorting for unpinned sources with pinned sources anchored at top (#41, Build 51).

---

## [v1.0.2] - 2026-11-15

### Highlights in v1.0.2:
- CloudStream 3 plugin integration and provider loader.
- Repository management for CloudStream extensions.
- Hybrid content library support for anime streaming and manga reading.
- Bi-directional tracking integration (AniList, MAL, Kitsu, Shikimori, Bangumi).
- Material 3 dynamic color theming and AMOLED pitch-black dark mode.
