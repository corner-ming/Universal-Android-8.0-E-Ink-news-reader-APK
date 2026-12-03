package com.eink.news;

public class NewsItem {
    public String title = "";
    public String link = "";
    public String source = "";
    public String pubDate = "";
    public String summary = "";
    public String fullText = "";

    public NewsItem() {}

    public NewsItem(String title, String link, String source, String pubDate, String summary, String fullText) {
        this.title = title != null ? title : "";
        this.link = link != null ? link : "";
        this.source = source != null ? source : "";
        this.pubDate = pubDate != null ? pubDate : "";
        this.summary = summary != null ? summary : "";
        this.fullText = fullText != null ? fullText : "";
    }
}
