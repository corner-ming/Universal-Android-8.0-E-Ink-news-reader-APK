package com.eink.news;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ArticleActivity extends Activity {
    private final ExecutorService exec = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());

    private float density = 1.5f;
    private FrameLayout readerSlot;
    private ScrollView scrollView;
    private LinearLayout articleBodyContainer;
    private WebView webView;
    private TextView titleView;
    private TextView bookmarkBtn;
    private Typeface currentTypeface;
    private final List<TextView> paragraphViews = new ArrayList<>();
    private NewsItem item;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        currentTypeface = NewsStorage.loadTypeface(this);

        Intent it = getIntent();
        item = new NewsItem(
            it.getStringExtra("title"),
            it.getStringExtra("link"),
            it.getStringExtra("source"),
            it.getStringExtra("pubDate"),
            it.getStringExtra("summary"),
            it.getStringExtra("fullText")
        );

        buildUi();
        loadArticle();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        exec.shutdownNow();
    }

    private int dp(int v) { return Math.round(v * density); }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        // Top Bar
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(10), dp(8), dp(10), dp(8));

        top.addView(makeBarBtn("◀ 返回", new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        }));

        View spacer = new View(this);
        top.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        top.addView(makeBarBtn("A-", new View.OnClickListener() {
            @Override public void onClick(View v) { changeFont(-2); }
        }));
        top.addView(makeBarBtn("A+", new View.OnClickListener() {
            @Override public void onClick(View v) { changeFont(2); }
        }));
        top.addView(makeBarBtn("字體", new View.OnClickListener() {
            @Override public void onClick(View v) { showFontPicker(); }
        }));

        bookmarkBtn = makeBarBtn("", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean saved = NewsStorage.toggleBookmark(ArticleActivity.this, item);
                updateBookmarkBtn();
                Toast.makeText(ArticleActivity.this, saved ? "已離線收藏" : "已取消收藏", Toast.LENGTH_SHORT).show();
            }
        });
        updateBookmarkBtn();
        top.addView(bookmarkBtn);

        top.addView(makeBarBtn("原網頁", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (item.link != null && item.link.startsWith("http")) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(item.link)));
                    } catch (Exception e) {
                        Toast.makeText(ArticleActivity.this, "無法開啟瀏覽器", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        }));
        root.addView(top);

        View div1 = new View(this);
        div1.setBackgroundColor(Color.BLACK);
        root.addView(div1, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2)));

        // Reading Content (Blocks + automatic WebView fallback)
        readerSlot = new FrameLayout(this);
        scrollView = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(16), dp(18), dp(28));

        titleView = new TextView(this);
        titleView.setText(item.title);
        titleView.setTextColor(Color.BLACK);
        titleView.setTypeface(currentTypeface, Typeface.BOLD);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);
        titleView.setLineSpacing(dp(4), 1.0f);
        content.addView(titleView);

        String meta = item.source;
        if (!item.pubDate.isEmpty()) meta += "　·　" + item.pubDate;
        TextView tvMeta = new TextView(this);
        tvMeta.setText(meta);
        tvMeta.setTextColor(Color.DKGRAY);
        tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        tvMeta.setPadding(0, dp(6), 0, dp(12));
        content.addView(tvMeta);

        View line = new View(this);
        line.setBackgroundColor(Color.BLACK);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1);
        llp.bottomMargin = dp(14);
        content.addView(line, llp);

        articleBodyContainer = new LinearLayout(this);
        articleBodyContainer.setOrientation(LinearLayout.VERTICAL);
        addParagraphView("正在載入圖文內容...");
        content.addView(articleBodyContainer);

        scrollView.addView(content);
        readerSlot.addView(scrollView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(readerSlot, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        View div2 = new View(this);
        div2.setBackgroundColor(Color.BLACK);
        root.addView(div2, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));

        // Bottom Page-Turn Bar
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(dp(10), dp(8), dp(10), dp(8));

        TextView prevBtn = makeBtn("◀ 上一頁", false);
        prevBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pageScroll(-1); }
        });
        TextView nextBtn = makeBtn("下一頁 ▶", false);
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pageScroll(1); }
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        bp.setMargins(dp(4), 0, dp(4), 0);

        bottom.addView(prevBtn, bp);
        bottom.addView(nextBtn, bp);
        root.addView(bottom);

        setContentView(root);
    }

    private void loadArticle() {
        if (item.link == null || !item.link.startsWith("http")) {
            renderPlainFallback();
            return;
        }
        if (item.link.contains("news.google.com")) {
            openInEmbeddedWebView();
            return;
        }
        exec.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<RssEngine.Block> blocks = RssEngine.fetchArticleBlocks(item.link);
                    int textChars = 0;
                    StringBuilder plain = new StringBuilder();
                    for (RssEngine.Block b : blocks) {
                        if (!b.isImage) {
                            textChars += b.value.length();
                            if (plain.length() > 0) plain.append("\n\n");
                            plain.append(b.value);
                        }
                    }
                    if (textChars > 80) {
                        item.fullText = plain.toString();
                        main.post(new Runnable() {
                            @Override public void run() { renderBlocks(blocks); }
                        });
                    } else {
                        main.post(new Runnable() {
                            @Override public void run() { renderPlainFallback(); }
                        });
                    }
                } catch (Exception e) {
                    main.post(new Runnable() {
                        @Override public void run() { renderPlainFallback(); }
                    });
                }
            }
        });
    }

    private void renderPlainFallback() {
        String txt = !item.fullText.isEmpty() ? item.fullText : item.summary;
        if (!txt.isEmpty()) {
            articleBodyContainer.removeAllViews();
            paragraphViews.clear();
            addParagraphView(txt);
        } else {
            openInEmbeddedWebView();
        }
    }

    private void renderBlocks(List<RssEngine.Block> blocks) {
        articleBodyContainer.removeAllViews();
        paragraphViews.clear();

        for (final RssEngine.Block b : blocks) {
            if (b.isImage) {
                final ImageView iv = new ImageView(this);
                iv.setAdjustViewBounds(true);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iv.setVisibility(View.GONE);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                ilp.topMargin = dp(6);
                ilp.bottomMargin = dp(14);
                articleBodyContainer.addView(iv, ilp);

                exec.execute(new Runnable() {
                    @Override
                    public void run() {
                        final Bitmap bmp = RssEngine.downloadBitmap(b.value, 720);
                        if (bmp != null) {
                            main.post(new Runnable() {
                                @Override
                                public void run() {
                                    iv.setImageBitmap(bmp);
                                    iv.setVisibility(View.VISIBLE);
                                }
                            });
                        }
                    }
                });
            } else {
                addParagraphView(b.value);
            }
        }
    }

    private void addParagraphView(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.BLACK);
        tv.setTypeface(currentTypeface);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, NewsStorage.getFontSizeSp(this));
        tv.setLineSpacing(dp(6), 1.15f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        articleBodyContainer.addView(tv, lp);
        paragraphViews.add(tv);
    }

    private void showFontPicker() {
        final List<NewsStorage.FontOption> options = NewsStorage.listFonts();
        final String curKey = NewsStorage.getFontKey(this);

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(12), dp(8), dp(12), dp(8));

        final AlertDialog[] dlgRef = new AlertDialog[1];

        for (int i = 0; i < options.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < 2; j++) {
                int idx = i + j;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1f);
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                if (idx < options.size()) {
                    final NewsStorage.FontOption opt = options.get(idx);
                    boolean active = opt.key.equals(curKey);
                    TextView btn = makeBtn(opt.label, active);
                    btn.setSingleLine(true);
                    btn.setPadding(dp(6), 0, dp(6), 0);
                    btn.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (dlgRef[0] != null) dlgRef[0].dismiss();
                            NewsStorage.setFontKey(ArticleActivity.this, opt.key);
                            currentTypeface = NewsStorage.loadTypeface(ArticleActivity.this);
                            if (titleView != null) {
                                titleView.setTypeface(currentTypeface, Typeface.BOLD);
                            }
                            for (TextView tv : paragraphViews) {
                                tv.setTypeface(currentTypeface);
                            }
                            Toast.makeText(ArticleActivity.this, "已切換字體：" + opt.label, Toast.LENGTH_SHORT).show();
                        }
                    });
                    row.addView(btn, lp);
                } else {
                    row.addView(new View(this), lp);
                }
            }
            grid.addView(row);
        }

        dlgRef[0] = new AlertDialog.Builder(this)
            .setTitle("選擇閱讀字體")
            .setView(grid)
            .setNegativeButton("取消", null)
            .create();
        dlgRef[0].show();
    }

    private void openInEmbeddedWebView() {
        if (webView == null) {
            webView = new WebView(this);
            WebSettings ws = webView.getSettings();
            ws.setJavaScriptEnabled(true);
            ws.setDomStorageEnabled(true);
            ws.setTextZoom(110);
            webView.setWebViewClient(new WebViewClient());
            readerSlot.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
        scrollView.setVisibility(View.GONE);
        webView.setVisibility(View.VISIBLE);
        webView.loadUrl(item.link);
    }

    private void changeFont(int delta) {
        int cur = NewsStorage.getFontSizeSp(this) + delta;
        NewsStorage.setFontSizeSp(this, cur);
        int updated = NewsStorage.getFontSizeSp(this);
        for (TextView tv : paragraphViews) {
            tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, updated);
        }
    }

    private void updateBookmarkBtn() {
        boolean saved = NewsStorage.isBookmarked(this, item.link);
        bookmarkBtn.setText(saved ? "★已存" : "☆收藏");
    }

    private void pageScroll(int dir) {
        if (webView != null && webView.getVisibility() == View.VISIBLE) {
            int h = webView.getHeight();
            if (h > 0) webView.scrollBy(0, (int) (h * 0.85f) * dir);
            return;
        }
        int h = scrollView.getHeight();
        if (h <= 0) return;
        int delta = (int) (h * 0.88f) * dir;
        scrollView.scrollBy(0, delta);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            pageScroll(-1);
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            pageScroll(1);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private TextView makeBarBtn(String text, View.OnClickListener l) {
        TextView tv = makeBtn(text, false);
        tv.setPadding(dp(9), dp(4), dp(9), dp(4));
        tv.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, dp(34));
        lp.leftMargin = dp(4);
        tv.setLayoutParams(lp);
        return tv;
    }

    private TextView makeBtn(String text, boolean inverted) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        GradientDrawable d = new GradientDrawable();
        d.setColor(inverted ? Color.BLACK : Color.WHITE);
        d.setStroke(dp(1) + 1, Color.BLACK);
        d.setCornerRadius(dp(6));
        tv.setBackground(d);
        tv.setTextColor(inverted ? Color.WHITE : Color.BLACK);
        return tv;
    }
}
