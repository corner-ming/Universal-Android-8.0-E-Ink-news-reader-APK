# 墨水新聞 (EinkNews)

[繁體中文](#繁體中文) | [English](#english)

---

## 繁體中文

專為 Android 墨水屏電子書閱讀器打造的超輕量（約 **40 KB**、無廣告、免 Root）新聞閱讀器。

### 主要特色
- **純黑白零動畫、無捲動殘影**：純白底黑字排版，列表與內文皆支援一鍵翻頁與音量鍵翻頁。
- **零滑動分類切換**：上方一次顯示 3 顆頻道按鈕（搭配 `◀` / `▶` 翻頁與 `▾` 2 欄方格總覽），完全不需橫向拖曳。
- **10 個內建直連新聞頻道**：`公視焦點`、`台灣生活`、`台灣政治`、`國際新聞`、`BBC中文`、`財經商業`、`科技新報`、`iThome`、`體育賽事`、`娛樂影視`。
- **乾淨圖文正文擷取**：自動濾除延伸閱讀、社群追蹤、版權與廣告雜文，保留封面大圖與內文配圖；遇反爬蟲網頁自動以內建 WebView 開啟。
- **自訂字體切換（2 欄方格）**：內建系統黑體／粗黑體／明體，並自動掃描 `/sdcard/Fonts/` 中的 `.ttf` / `.otf` / `.ttc` 字體檔。
- **關鍵字搜尋 ＋ 自訂 RSS 訂閱 ＋ 離線收藏**：支援即時搜尋新聞、自訂任何 RSS 網址，以及離線收藏文章。

### 安裝方式
1. 從 GitHub **Releases** 或 [`releases/eink-news-v1.0.apk`](releases/eink-news-v1.0.apk) 下載 APK。
2. 直接安裝到 Android 8.0+ 墨水屏閱讀器（**不需 Root**）。
3. 若需讀取 `/sdcard/Fonts/` 自訂字體，請允許儲存空間讀取權限。

### 自行編譯（免 Gradle）
需安裝 **JDK 17+**（設定 `JAVA_HOME`）與 **Android SDK**（安裝 `platforms;android-27` 與 `build-tools`，設定 `ANDROID_HOME`）：

```powershell
.\build.ps1
```

編譯完成後的 APK 會輸出在 `build/eink-news.apk`。

### 聲明
本程式由 **AI 協助撰寫與編譯**，以開源方式分享。新聞內容來自各媒體公開 RSS 與網頁，版權歸原媒體所有；請自行評估使用風險。
本專案僅為個人端 RSS 閱讀工具，不儲存或轉載任何新聞內容；如媒體權利人希望將預設 RSS 來源移除，請透過 GitHub Issue 聯繫，將立即配合處理。
---

## English

An ultra-lightweight (~**40 KB**), ad-free, **no-root** Android news reader designed specifically for E-Ink e-readers (Android 8.0+).

### Features
- **E-Ink Native UI**: Pure black-and-white high-contrast layout with zero animations and button/volume-key pagination to minimize ghosting.
- **Zero-Scroll Navigation**: 3-button paginated channel bar (`◀` / `▶`) plus a 2-column full channel grid (`▾`)—no horizontal swiping required.
- **10 Built-in Direct RSS Channels**: PTS News, Taiwan Life & Politics, World News, BBC Chinese, Business, TechNews, iThome, Sports, and Entertainment.
- **Clean Article & Photo Extraction**: Automatically strips ads, related-link clutter, and footers while preserving hero & inline news photos (with automatic in-app WebView fallback).
- **Custom Font Support (2-Column Grid)**: Built-in Sans / Bold / Serif fonts plus automatic scanning of `.ttf` / `.otf` / `.ttc` fonts placed in `/sdcard/Fonts/`.
- **Search, Custom RSS & Offline Bookmarks**: Instant keyword news search, custom RSS feed management, and offline article bookmarking.

### Installation
1. Download the APK from GitHub **Releases** or [`releases/eink-news-v1.0.apk`](releases/eink-news-v1.0.apk).
2. Install directly on any Android 8.0+ E-Ink reader (**no root required**).
3. Grant storage permission if you want to load custom fonts from `/sdcard/Fonts/`.

### Build from Source (No Gradle)
Requires **JDK 17+** (`JAVA_HOME`) and **Android SDK** (`platforms;android-27` and `build-tools`, with `ANDROID_HOME` set):

```powershell
.\build.ps1
```

The signed APK will be generated at `build/eink-news.apk`.

### Disclaimer
This app was **developed and compiled with AI assistance** and shared as open source. All news content belongs to its respective publishers. Use at your own discretion.
This project is a free, open-source, client-side RSS reader for personal use only. It does not host, redistribute, or monetize any news content—all articles are fetched directly by the user's device from publicly available RSS feeds and web pages, with original attribution and source links preserved. If you are a publisher or rights holder and would like your feed removed from the default preset list, please open a GitHub Issue and it will be removed promptly.

---

## License

[MIT License](LICENSE)
