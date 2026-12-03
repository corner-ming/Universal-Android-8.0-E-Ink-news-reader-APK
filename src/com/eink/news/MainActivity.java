package com.eink.news;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int PAGE_SIZE = 6;

    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private float density = 1.5f;
    private LinearLayout channelSlotRow;
    private LinearLayout listContainer;
    private TextView pageInfo;
    private TextView statusBanner;

    private List<NewsStorage.Channel> channels = new ArrayList<>();
    private int currentChannelIdx = 0;
    private int channelPage = 0;
    private String activeSearchQuery = null;

    private List<NewsItem> items = new ArrayList<>();
    private int currentPage = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        channels = NewsStorage.getChannels(this);
        buildUi();
        loadCurrentChannel();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (currentChannelIdx < channels.size() && "__BOOKMARKS__".equals(channels.get(currentChannelIdx).url)) {
            loadCurrentChannel();
        }
    }

    private int dp(int v) { return Math.round(v * density); }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        // Top Header Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(12), dp(10), dp(12), dp(8));

        TextView title = new TextView(this);
        title.setText("墨水新聞");
        title.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.BLACK);
        topBar.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        topBar.addView(makeSmallBtn("搜尋", new View.OnClickListener() {
            @Override public void onClick(View v) { showSearchDialog(); }
        }));
        topBar.addView(makeSmallBtn("+RSS", new View.OnClickListener() {
            @Override public void onClick(View v) { showAddRssDialog(); }
        }));
        topBar.addView(makeSmallBtn("重整", new View.OnClickListener() {
            @Override public void onClick(View v) { loadCurrentChannel(); }
        }));
        root.addView(topBar);

        // Zero-scroll 3-channel bar: [◀] [Ch1] [Ch2] [Ch3] [▶] [▾]
        LinearLayout chBar = new LinearLayout(this);
        chBar.setOrientation(LinearLayout.HORIZONTAL);
        chBar.setGravity(Gravity.CENTER_VERTICAL);
        chBar.setPadding(dp(8), dp(2), dp(8), dp(8));

        TextView prevCh = makeBtn("◀", false);
        prevCh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int totalChPages = (channels.size() + 2) / 3;
                channelPage = (channelPage - 1 + totalChPages) % totalChPages;
                renderChannelTabs();
            }
        });

        channelSlotRow = new LinearLayout(this);
        channelSlotRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView nextCh = makeBtn("▶", false);
        nextCh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int totalChPages = (channels.size() + 2) / 3;
                channelPage = (channelPage + 1) % totalChPages;
                renderChannelTabs();
            }
        });

        TextView allCh = makeBtn("▾", false);
        allCh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showChannelPickerDialog(); }
        });

        chBar.addView(prevCh, new LinearLayout.LayoutParams(dp(34), dp(36)));
        LinearLayout.LayoutParams slotsLp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        slotsLp.leftMargin = dp(3);
        slotsLp.rightMargin = dp(3);
        chBar.addView(channelSlotRow, slotsLp);
        chBar.addView(nextCh, new LinearLayout.LayoutParams(dp(34), dp(36)));
        LinearLayout.LayoutParams allLp = new LinearLayout.LayoutParams(dp(34), dp(36));
        allLp.leftMargin = dp(3);
        chBar.addView(allCh, allLp);
        root.addView(chBar);

        // Divider
        View div1 = new View(this);
        div1.setBackgroundColor(Color.BLACK);
        root.addView(div1, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2)));

        // Status banner
        statusBanner = new TextView(this);
        statusBanner.setTextColor(Color.DKGRAY);
        statusBanner.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        statusBanner.setPadding(dp(14), dp(6), dp(14), dp(4));
        statusBanner.setVisibility(View.GONE);
        root.addView(statusBanner);

        // News List Area (fills middle)
        ScrollView sv = new ScrollView(this);
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding(dp(12), dp(4), dp(12), dp(4));
        sv.addView(listContainer);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom Divider
        View div2 = new View(this);
        div2.setBackgroundColor(Color.BLACK);
        root.addView(div2, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));

        // Bottom Pagination Bar
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(dp(10), dp(8), dp(10), dp(8));

        TextView prevBtn = makeBtn("◀ 上一頁", false);
        prevBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { prevPage(); }
        });
        pageInfo = new TextView(this);
        pageInfo.setGravity(Gravity.CENTER);
        pageInfo.setTextColor(Color.BLACK);
        pageInfo.setTypeface(Typeface.DEFAULT_BOLD);
        pageInfo.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);

        TextView nextBtn = makeBtn("下一頁 ▶", false);
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { nextPage(); }
        });

        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, dp(40), 1.2f);
        p1.setMargins(dp(3), 0, dp(3), 0);
        LinearLayout.LayoutParams pMid = new LinearLayout.LayoutParams(0, dp(40), 1.0f);

        bottom.addView(prevBtn, p1);
        bottom.addView(pageInfo, pMid);
        bottom.addView(nextBtn, p1);
        root.addView(bottom);

        setContentView(root);
        renderChannelTabs();
    }

    private void renderChannelTabs() {
        if (channelSlotRow == null) return;
        channelSlotRow.removeAllViews();
        int totalChPages = Math.max(1, (channels.size() + 2) / 3);
        if (channelPage >= totalChPages) channelPage = totalChPages - 1;
        if (channelPage < 0) channelPage = 0;

        int start = channelPage * 3;
        for (int i = 0; i < 3; i++) {
            int idx = start + i;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            if (idx < channels.size()) {
                final int chosen = idx;
                NewsStorage.Channel ch = channels.get(idx);
                boolean active = (activeSearchQuery == null && idx == currentChannelIdx);
                TextView btn = makeBtn(ch.name, active);
                btn.setSingleLine(true);
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        activeSearchQuery = null;
                        currentChannelIdx = chosen;
                        renderChannelTabs();
                        loadCurrentChannel();
                    }
                });
                channelSlotRow.addView(btn, lp);
            } else {
                channelSlotRow.addView(new View(this), lp);
            }
        }
    }

    private void showChannelPickerDialog() {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(12), dp(8), dp(12), dp(8));

        final AlertDialog[] dlgRef = new AlertDialog[1];

        for (int i = 0; i < channels.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < 2; j++) {
                int idx = i + j;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                if (idx < channels.size()) {
                    final int chosen = idx;
                    NewsStorage.Channel ch = channels.get(idx);
                    boolean active = (activeSearchQuery == null && idx == currentChannelIdx);
                    TextView btn = makeBtn(ch.name, active);
                    btn.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (dlgRef[0] != null) dlgRef[0].dismiss();
                            activeSearchQuery = null;
                            currentChannelIdx = chosen;
                            channelPage = chosen / 3;
                            renderChannelTabs();
                            loadCurrentChannel();
                        }
                    });
                    row.addView(btn, lp);
                } else {
                    row.addView(new View(this), lp);
                }
            }
            grid.addView(row);
        }

        AlertDialog.Builder b = new AlertDialog.Builder(this)
            .setTitle("選擇新聞分類")
            .setView(grid);

        boolean hasCustom = false;
        for (NewsStorage.Channel ch : channels) {
            if (ch.custom) { hasCustom = true; break; }
        }
        if (hasCustom) {
            b.setNeutralButton("管理自訂 RSS", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) { showDeleteRssDialog(); }
            });
        }
        b.setNegativeButton("取消", null);
        dlgRef[0] = b.create();
        dlgRef[0].show();
    }

    private void showDeleteRssDialog() {
        final List<NewsStorage.Channel> customs = new ArrayList<>();
        for (NewsStorage.Channel ch : channels) {
            if (ch.custom) customs.add(ch);
        }
        if (customs.isEmpty()) return;
        String[] names = new String[customs.size()];
        for (int i = 0; i < customs.size(); i++) names[i] = "刪除：" + customs.get(i).name;
        new AlertDialog.Builder(this)
            .setTitle("點選要刪除的自訂 RSS")
            .setItems(names, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int which) {
                    NewsStorage.removeCustomChannel(MainActivity.this, customs.get(which).url);
                    channels = NewsStorage.getChannels(MainActivity.this);
                    currentChannelIdx = 0;
                    renderChannelTabs();
                    loadCurrentChannel();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void loadCurrentChannel() {
        currentPage = 0;
        if (activeSearchQuery != null) {
            final String q = activeSearchQuery;
            showLoading("正在搜尋「" + q + "」相關新聞...");
            fetchUrlAsync(RssEngine.buildSearchUrl(q), "搜尋：" + q);
            return;
        }
        NewsStorage.Channel ch = channels.get(currentChannelIdx);
        if ("__BOOKMARKS__".equals(ch.url)) {
            items = NewsStorage.getBookmarks(this);
            statusBanner.setVisibility(View.VISIBLE);
            statusBanner.setText("離線收藏共 " + items.size() + " 篇（無網路也可閱讀）");
            renderPage();
            return;
        }
        showLoading("正在載入「" + ch.name + "」...");
        fetchUrlAsync(ch.url, ch.name);
    }

    private void fetchUrlAsync(final String url, final String sourceName) {
        exec.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<NewsItem> fetched = RssEngine.fetchFeed(url, sourceName);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            items = fetched;
                            currentPage = 0;
                            if (activeSearchQuery != null) {
                                statusBanner.setVisibility(View.VISIBLE);
                                statusBanner.setText("搜尋「" + activeSearchQuery + "」：共 " + items.size() + " 則新聞");
                            } else {
                                statusBanner.setVisibility(View.GONE);
                            }
                            renderPage();
                        }
                    });
                } catch (final Exception e) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            items = new ArrayList<>();
                            statusBanner.setVisibility(View.VISIBLE);
                            statusBanner.setText("載入失敗（請檢查 Wi-Fi 連線）：" + e.getMessage());
                            renderPage();
                        }
                    });
                }
            }
        });
    }

    private void showLoading(String msg) {
        statusBanner.setVisibility(View.VISIBLE);
        statusBanner.setText(msg);
        listContainer.removeAllViews();
        pageInfo.setText("載入中");
    }

    private void renderPage() {
        listContainer.removeAllViews();
        int total = items.size();
        if (total == 0) {
            TextView empty = new TextView(this);
            empty.setText("目前沒有新聞資料");
            empty.setTextColor(Color.DKGRAY);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(48), 0, dp(48));
            listContainer.addView(empty);
            pageInfo.setText("0 / 0");
            return;
        }

        int totalPages = (total + PAGE_SIZE - 1) / PAGE_SIZE;
        if (currentPage >= totalPages) currentPage = totalPages - 1;
        if (currentPage < 0) currentPage = 0;

        int start = currentPage * PAGE_SIZE;
        int end = Math.min(total, start + PAGE_SIZE);

        for (int i = start; i < end; i++) {
            final NewsItem it = items.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(4), dp(10), dp(4), dp(10));

            TextView tvTitle = new TextView(this);
            tvTitle.setText(it.title);
            tvTitle.setTextColor(Color.BLACK);
            tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
            tvTitle.setLineSpacing(dp(3), 1.0f);
            row.addView(tvTitle);

            String meta = it.source;
            if (!it.pubDate.isEmpty()) meta += "　·　" + it.pubDate;
            TextView tvMeta = new TextView(this);
            tvMeta.setText(meta);
            tvMeta.setTextColor(Color.DKGRAY);
            tvMeta.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12);
            tvMeta.setPadding(0, dp(4), 0, 0);
            row.addView(tvMeta);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(MainActivity.this, ArticleActivity.class);
                    intent.putExtra("title", it.title);
                    intent.putExtra("link", it.link);
                    intent.putExtra("source", it.source);
                    intent.putExtra("pubDate", it.pubDate);
                    intent.putExtra("summary", it.summary);
                    intent.putExtra("fullText", it.fullText);
                    startActivity(intent);
                }
            });

            listContainer.addView(row);

            if (i < end - 1) {
                View sep = new View(this);
                sep.setBackgroundColor(Color.BLACK);
                listContainer.addView(sep, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1));
            }
        }

        pageInfo.setText((currentPage + 1) + " / " + totalPages);
    }

    private void prevPage() {
        if (currentPage > 0) {
            currentPage--;
            renderPage();
        }
    }

    private void nextPage() {
        int totalPages = (items.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        if (currentPage < totalPages - 1) {
            currentPage++;
            renderPage();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            prevPage();
            return true;
        } else if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            nextPage();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void showSearchDialog() {
        final EditText et = new EditText(this);
        et.setHint("輸入關鍵字（例：台積電、AI、棒球）");
        et.setSingleLine(true);
        if (activeSearchQuery != null) et.setText(activeSearchQuery);

        new AlertDialog.Builder(this)
            .setTitle("搜尋即時新聞")
            .setView(et)
            .setPositiveButton("搜尋", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    String q = et.getText().toString().trim();
                    if (!q.isEmpty()) {
                        activeSearchQuery = q;
                        renderChannelTabs();
                        loadCurrentChannel();
                    }
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private void showAddRssDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(10), dp(18), dp(6));

        final EditText etName = new EditText(this);
        etName.setHint("頻道名稱（例：中央社）");
        etName.setSingleLine(true);
        box.addView(etName);

        final EditText etUrl = new EditText(this);
        etUrl.setHint("RSS 網址（https://...）");
        etUrl.setSingleLine(true);
        box.addView(etUrl);

        new AlertDialog.Builder(this)
            .setTitle("新增自訂 RSS 頻道")
            .setView(box)
            .setPositiveButton("新增", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    String name = etName.getText().toString().trim();
                    String url = etUrl.getText().toString().trim();
                    if (name.isEmpty() || !url.startsWith("http")) {
                        Toast.makeText(MainActivity.this, "請輸入名稱與正確的 http(s) RSS 網址", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    NewsStorage.addCustomChannel(MainActivity.this, name, url);
                    channels = NewsStorage.getChannels(MainActivity.this);
                    activeSearchQuery = null;
                    currentChannelIdx = channels.size() - 2;
                    renderChannelTabs();
                    loadCurrentChannel();
                }
            })
            .setNegativeButton("取消", null)
            .show();
    }

    private TextView makeSmallBtn(String text, View.OnClickListener l) {
        TextView tv = makeBtn(text, false);
        tv.setPadding(dp(10), dp(4), dp(10), dp(4));
        tv.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, dp(32));
        lp.leftMargin = dp(6);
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
