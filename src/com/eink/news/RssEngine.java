package com.eink.news;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.Html;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RssEngine {
    public static class Block {
        public final boolean isImage;
        public final String value;

        public Block(boolean isImage, String value) {
            this.isImage = isImage;
            this.value = value;
        }
    }

    private static final String UA = "Mozilla/5.0 (Linux; Android 8.1.0; EInkReader) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/110.0.0.0 Mobile Safari/537.36";

    public static String buildSearchUrl(String query) {
        try {
            String q = URLEncoder.encode(query.trim(), "UTF-8");
            return "https://news.google.com/rss/search?q=" + q + "&hl=zh-TW&gl=TW&ceid=TW:zh-Hant";
        } catch (Exception e) {
            return "https://news.google.com/rss?hl=zh-TW&gl=TW&ceid=TW:zh-Hant";
        }
    }

    public static String httpGet(String urlStr, int maxBytes) throws Exception {
        String current = urlStr;
        for (int hops = 0; hops < 5; hops++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(12000);
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Accept", "application/rss+xml, application/xml, text/xml, text/html, */*");
            conn.setRequestProperty("Accept-Language", "zh-TW,zh;q=0.9,en;q=0.8");
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) break;
                if (!loc.startsWith("http")) {
                    URL base = new URL(current);
                    loc = new URL(base, loc).toString();
                }
                current = loc;
                continue;
            }
            InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
            if (is == null) {
                conn.disconnect();
                throw new Exception("HTTP " + code);
            }
            String charset = "UTF-8";
            String ct = conn.getContentType();
            if (ct != null) {
                Matcher m = Pattern.compile("charset=([A-Za-z0-9_-]+)", Pattern.CASE_INSENSITIVE).matcher(ct);
                if (m.find()) charset = m.group(1);
            }
            BufferedReader br = new BufferedReader(new InputStreamReader(is, charset));
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[4096];
            int total = 0;
            int n;
            while ((n = br.read(buf)) != -1 && total < maxBytes) {
                sb.append(buf, 0, n);
                total += n;
            }
            br.close();
            conn.disconnect();
            return sb.toString();
        }
        throw new Exception("Too many redirects");
    }

    public static List<NewsItem> fetchFeed(String feedUrl, String defaultSource) throws Exception {
        String xml = httpGet(feedUrl, 800000);
        // Strip BOM or leading junk before <?xml or <rss or <feed
        int start = xml.indexOf('<');
        if (start > 0) xml = xml.substring(start);

        List<NewsItem> items = new ArrayList<>();
        XmlPullParserFactory factory = XmlPullParserFactory.newInstance();
        factory.setNamespaceAware(false);
        XmlPullParser xpp = factory.newPullParser();
        xpp.setInput(new StringReader(xml));

        NewsItem cur = null;
        boolean inItem = false;
        String tag = "";
        int eventType = xpp.getEventType();

        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                tag = xpp.getName() != null ? xpp.getName().toLowerCase() : "";
                if ("item".equals(tag) || "entry".equals(tag)) {
                    inItem = true;
                    cur = new NewsItem();
                    cur.source = defaultSource;
                } else if (inItem && cur != null) {
                    if ("link".equals(tag)) {
                        String href = xpp.getAttributeValue(null, "href");
                        if (href != null && !href.isEmpty()) {
                            cur.link = href.trim();
                        }
                    }
                }
            } else if (eventType == XmlPullParser.TEXT) {
                if (inItem && cur != null) {
                    String txt = xpp.getText();
                    if (txt != null) {
                        txt = txt.trim();
                        if (!txt.isEmpty()) {
                            if ("title".equals(tag) && cur.title.isEmpty()) {
                                cur.title = cleanPlain(txt);
                            } else if ("link".equals(tag) && cur.link.isEmpty()) {
                                cur.link = txt;
                            } else if ("source".equals(tag)) {
                                cur.source = cleanPlain(txt);
                            } else if ("pubdate".equals(tag) || "published".equals(tag) || "updated".equals(tag)) {
                                cur.pubDate = simplifyDate(txt);
                            } else if ("content:encoded".equals(tag) || "content".equals(tag)) {
                                String cleaned = cleanArticleHtml(txt);
                                if (cleaned.length() > cur.fullText.length()) {
                                    cur.fullText = cleaned;
                                }
                            } else if ("description".equals(tag) || "summary".equals(tag)) {
                                String cleaned = cleanArticleHtml(txt);
                                if (cur.summary.isEmpty()) cur.summary = cleaned;
                                if (cleaned.length() > cur.fullText.length() && cleaned.length() > 140) {
                                    cur.fullText = cleaned;
                                }
                            }
                        }
                    }
                }
            } else if (eventType == XmlPullParser.END_TAG) {
                String endTag = xpp.getName() != null ? xpp.getName().toLowerCase() : "";
                if (("item".equals(endTag) || "entry".equals(endTag)) && cur != null) {
                    if (!cur.title.isEmpty()) {
                        // Extract source from "Title - Source" format (Google News)
                        int dash = cur.title.lastIndexOf(" - ");
                        if (dash > 8 && dash < cur.title.length() - 3) {
                            String maybeSrc = cur.title.substring(dash + 3).trim();
                            if (maybeSrc.length() <= 20) {
                                cur.source = maybeSrc;
                                cur.title = cur.title.substring(0, dash).trim();
                            }
                        }
                        items.add(cur);
                    }
                    cur = null;
                    inItem = false;
                }
                tag = "";
            }
            eventType = xpp.next();
        }
        return items;
    }

    public static List<Block> fetchArticleBlocks(String urlStr) throws Exception {
        String html = httpGet(urlStr, 650000);
        List<Block> blocks = new ArrayList<>();
        Set<String> seenImgs = new LinkedHashSet<>();

        // 1. Grab og:image hero photo if present
        Matcher og = Pattern.compile("(?is)<meta[^>]+(?:property|name)=[\"']og:image[\"'][^>]+content=[\"']([^\"']+)[\"']").matcher(html);
        if (!og.find()) {
            og = Pattern.compile("(?is)<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+(?:property|name)=[\"']og:image[\"']").matcher(html);
        } else {
            og.reset();
        }
        if (og.find()) {
            String hero = resolveImgUrl(urlStr, og.group(1));
            if (isGoodPhotoUrl(hero) && seenImgs.add(hero)) {
                blocks.add(new Block(true, hero));
            }
        }

        // 2. Strip non-content blocks
        html = html.replaceAll("(?is)<script[^>]*>.*?</script>", " ");
        html = html.replaceAll("(?is)<style[^>]*>.*?</style>", " ");
        html = html.replaceAll("(?is)<noscript[^>]*>.*?</noscript>", " ");
        html = html.replaceAll("(?is)<nav[^>]*>.*?</nav>", " ");
        html = html.replaceAll("(?is)<footer[^>]*>.*?</footer>", " ");
        html = html.replaceAll("(?is)<aside[^>]*>.*?</aside>", " ");
        html = html.replaceAll("(?is)<header[^>]*>.*?</header>", " ");
        html = html.replaceAll("(?is)<!--.*?-->", " ");

        // Prefer <article> or known clean content containers if substantial
        String scope = html;
        String[] containerPatterns = new String[] {
            "(?is)<div[^>]+class=[\"'][^\"']*(?:post-article|field-name-body|article-body|indent|story-body)[^\"']*[\"'][^>]*>(.*?)</div>\\s*<(?:div|section|footer|aside)",
            "(?is)<article[^>]*>(.*?)</article>"
        };
        for (String cp : containerPatterns) {
            Matcher cm = Pattern.compile(cp).matcher(html);
            if (cm.find() && cm.group(1).length() > 300) {
                scope = cm.group(1);
                break;
            }
        }

        // Remove common junk blocks inside article scope
        scope = scope.replaceAll("(?is)<(?:div|section|ul)[^>]+(?:class|id)=[\"'][^\"']*(?:related|recommend|share|social|comment|author|copyright|banner|promo|subscribe|newsletter|ad-|ads|tag|breadcrumb|sidebar)[^\"']*[\"'][^>]*>.*?</(?:div|section|ul)>", " ");

        // 3. Extract paragraphs AND inline <img> tags in exact document order
        Matcher m = Pattern.compile("(?is)(<img[^>]+>)|<(p|h2|h3|blockquote)[^>]*>(.*?)</\\2>").matcher(scope);
        int imgCount = blocks.size();
        Set<String> seenTexts = new LinkedHashSet<>();
        while (m.find()) {
            String imgTag = m.group(1);
            if (imgTag != null) {
                if (imgCount < 8) {
                    String src = extractImgSrc(imgTag);
                    String resolved = resolveImgUrl(urlStr, src);
                    if (isGoodPhotoUrl(resolved) && seenImgs.add(resolved)) {
                        blocks.add(new Block(true, resolved));
                        imgCount++;
                    }
                }
            } else {
                String inner = m.group(3);
                // Also check if <p> wraps an <img>
                if (inner != null && inner.toLowerCase().contains("<img") && imgCount < 8) {
                    Matcher im = Pattern.compile("(?is)<img[^>]+>").matcher(inner);
                    while (im.find() && imgCount < 8) {
                        String resolved = resolveImgUrl(urlStr, extractImgSrc(im.group(0)));
                        if (isGoodPhotoUrl(resolved) && seenImgs.add(resolved)) {
                            blocks.add(new Block(true, resolved));
                            imgCount++;
                        }
                    }
                }
                String text = cleanPlain(inner);
                if (text.length() >= 18 && !isJunkParagraph(text) && seenTexts.add(text)) {
                    blocks.add(new Block(false, text));
                }
            }
        }
        return blocks;
    }

    private static boolean isJunkParagraph(String t) {
        String s = t.trim();
        if (s.length() < 18) return true;
        String[] junkKeywords = new String[] {
            "延伸閱讀", "相關新聞", "看更多", "點我", "立即訂閱", "免費訂閱",
            "加入LINE", "加入 LINE", "追蹤我們", "按讚追蹤", "下載APP", "下載 APP",
            "版權所有", "未經授權", "禁止轉載", "不得轉載", "All Rights Reserved",
            "隱私權政策", "Cookie", "COOKIE", "分享至", "複製連結", "熱門新聞",
            "不用抽", "搶先看", "一手掌握", "快點加入", "官方帳號", "粉絲團",
            "會員登入", "立即登入", "歡迎投稿", "客服信箱", "廣告合作",
            "BBC News 中文", "跳過內容", "圖像來源", "圖像加註文字", "請啟用 JavaScript"
        };
        for (String kw : junkKeywords) {
            if (s.contains(kw) && s.length() < 120) {
                return true;
            }
        }
        // Skip paragraphs that are mostly URLs or boilerplate symbols
        if (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("©")) {
            return true;
        }
        return false;
    }

    private static String extractImgSrc(String imgTag) {
        String[] attrs = new String[] { "data-original", "data-src", "data-lazy-src", "src" };
        for (String a : attrs) {
            Matcher m = Pattern.compile("(?i)\\b" + a + "\\s*=\\s*[\"']([^\"']+)[\"']").matcher(imgTag);
            if (m.find()) {
                String v = m.group(1).trim();
                if (!v.isEmpty() && !v.startsWith("data:")) return v;
            }
        }
        return "";
    }

    private static String resolveImgUrl(String baseUrl, String raw) {
        if (raw == null || raw.isEmpty()) return "";
        raw = raw.replace("&amp;", "&").trim();
        if (raw.startsWith("data:")) return "";
        try {
            if (raw.startsWith("//")) return "https:" + raw;
            if (raw.startsWith("http")) return raw;
            return new URL(new URL(baseUrl), raw).toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean isGoodPhotoUrl(String u) {
        if (u == null || !u.startsWith("http")) return false;
        String lo = u.toLowerCase();
        if (lo.contains(".svg") || lo.contains(".gif") || lo.contains("logo") || lo.contains("icon")
            || lo.contains("avatar") || lo.contains("favicon") || lo.contains("pixel")
            || lo.contains("doubleclick") || lo.contains("googlesyndication") || lo.contains("1x1")) {
            return false;
        }
        return true;
    }

    public static Bitmap downloadBitmap(String urlStr, int maxWidth) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("User-Agent", UA);
            if (conn.getResponseCode() >= 400) return null;
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n, total = 0;
            while ((n = is.read(buf)) != -1 && total < 2500000) {
                baos.write(buf, 0, n);
                total += n;
            }
            is.close();
            byte[] data = baos.toByteArray();
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, opts);
            if (opts.outWidth < 120 || opts.outHeight < 80) return null; // skip tiny UI badges
            int sample = 1;
            while (opts.outWidth / sample > maxWidth) sample *= 2;
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static String fetchFullArticle(String urlStr) throws Exception {
        List<Block> blocks = fetchArticleBlocks(urlStr);
        StringBuilder out = new StringBuilder();
        for (Block b : blocks) {
            if (!b.isImage) {
                if (out.length() > 0) out.append("\n\n");
                out.append(b.value);
            }
        }
        return out.toString().trim();
    }

    private static String cleanArticleHtml(String html) {
        if (html == null) return "";
        String s = html.replaceAll("(?is)<script[^>]*>.*?</script>", " ");
        s = s.replaceAll("(?is)<style[^>]*>.*?</style>", " ");
        s = s.replaceAll("(?is)<(br|p|/p|div|/div|li|/li|h[1-6]|/h[1-6])[^>]*>", "\n");
        s = cleanPlain(s);
        // Collapse excessive blank lines
        s = s.replaceAll("[ \\t]+", " ");
        s = s.replaceAll("\\n{3,}", "\n\n");
        return s.trim();
    }

    private static String cleanPlain(String raw) {
        if (raw == null) return "";
        String s = Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString();
        s = s.replace('\u00A0', ' ');
        return s.trim();
    }

    private static String simplifyDate(String d) {
        if (d == null) return "";
        // e.g. "Thu, 03 Dec 2026 12:30:00 GMT" -> "03 Dec 12:30"
        Matcher m = Pattern.compile("(\\d{1,2}\\s+[A-Za-z]{3})\\s+\\d{4}\\s+(\\d{2}:\\d{2})").matcher(d);
        if (m.find()) {
            return m.group(1) + " " + m.group(2);
        }
        // ISO format "2026-12-03T12:30:00" -> "12-03 12:30"
        Matcher iso = Pattern.compile("\\d{4}-(\\d{2}-\\d{2})[T ](\\d{2}:\\d{2})").matcher(d);
        if (iso.find()) {
            return iso.group(1) + " " + iso.group(2);
        }
        return d.length() > 20 ? d.substring(0, 20) : d;
    }
}
