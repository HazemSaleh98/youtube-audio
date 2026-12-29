package com.hazemsaleh.ytbg;

import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.Image;
import org.schabi.newpipe.extractor.localization.ContentCountry;
import org.schabi.newpipe.extractor.localization.Localization;
import org.schabi.newpipe.extractor.search.SearchExtractor;
import org.schabi.newpipe.extractor.stream.AudioStream;
import org.schabi.newpipe.extractor.stream.StreamExtractor;
import org.schabi.newpipe.extractor.stream.StreamInfoItem;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Yt {

    public static class Audio {
        public String url = "";
        public String mime = "audio/mp4";
        public String suffix = "m4a";
        public int bitrate = 0;
        public String title = "";
        public String author = "";
        public String thumb = "";
        public long duration = 0;
    }

    public static class Result {
        public List<Track> items = new ArrayList<>();
        public String error = null;     // null when the request itself succeeded
        public int http = 0;            // last HTTP status we saw, 0 if unknown
        public boolean fallback = false;
    }

    private static boolean inited = false;
    public static String lastError = "";

    public static synchronized void init() {
        if (inited) return;
        NewPipe.init(new NpDownloader(), Localization.DEFAULT, ContentCountry.DEFAULT);
        inited = true;
    }

    public static Result search(String q) {
        Result r = new Result();
        try {
            r.items = searchExtractor(q);
            if (!r.items.isEmpty()) return r;
            r.error = "no results from the search service";
        } catch (Throwable t) {
            r.error = describe(t);
            r.http = httpOf(t);
        }
        // second path: plain results page, parsed here
        try {
            List<Track> alt = searchHtml(q);
            if (!alt.isEmpty()) {
                r.items = alt;
                r.error = null;
                r.fallback = true;
                return r;
            }
            if (r.error == null) r.error = "no results";
        } catch (Throwable t2) {
            if (r.error == null) r.error = describe(t2);
        }
        lastError = r.error == null ? "" : r.error;
        return r;
    }

    private static String describe(Throwable t) {
        String m = t.getMessage();
        String n = t.getClass().getSimpleName();
        if (t instanceof NoClassDefFoundError) return "missing class " + m;
        return n + (m == null ? "" : ": " + m);
    }

    private static int httpOf(Throwable t) {
        String m = String.valueOf(t.getMessage());
        java.util.regex.Matcher mm = java.util.regex.Pattern.compile("\\b(4\\d\\d|5\\d\\d)\\b").matcher(m);
        return mm.find() ? Integer.parseInt(mm.group(1)) : 0;
    }

    private static List<Track> searchExtractor(String q) throws Exception {
        init();
        List<Track> out = new ArrayList<>();
        SearchExtractor se = ServiceList.YouTube.getSearchExtractor(q);
        se.fetchPage();
        List<InfoItem> items = se.getInitialPage().getItems();
        for (InfoItem it : items) {
            if (!(it instanceof StreamInfoItem)) continue;
            StreamInfoItem s = (StreamInfoItem) it;
            Track t = new Track();
            t.url = s.getUrl();
            t.title = s.getName();
            t.author = s.getUploaderName();
            t.duration = s.getDuration();
            t.thumb = thumbOf(s.getThumbnails());
            if (t.url != null && !t.url.isEmpty()) out.add(t);
            if (out.size() >= 25) break;
        }
        return out;
    }

    private static final Pattern VID = Pattern.compile("\"videoId\":\"([A-Za-z0-9_-]{11})\"");
    private static final Pattern TITLE = Pattern.compile("\"text\":\"((?:[^\"\\\\]|\\\\.){1,120})\"");

    /** Fallback: the public results page, read with the same UA the player uses. */
    private static List<Track> searchHtml(String q) throws Exception {
        String url = "https://m.youtube.com/results?search_query=" + java.net.URLEncoder.encode(q, "UTF-8") + "&hl=en";
        org.jsoup.nodes.Document doc = Jsoup.connect(url)
                .userAgent(PlayerService.UA)
                .header("Accept-Language", "en-US,en;q=0.9")
                .timeout(20000)
                .get();
        String html = doc.html();
        List<Track> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        Matcher v = VID.matcher(html);
        while (v.find() && out.size() < 25) {
            String id = v.group(1);
            if (!seen.add(id)) continue;
            Track t = new Track();
            t.url = "https://www.youtube.com/watch?v=" + id;
            int from = Math.max(0, v.start() - 400);
            Matcher tm = TITLE.matcher(html.substring(from, Math.min(html.length(), v.start() + 400)));
            t.title = tm.find() ? unescape(tm.group(1)) : "(video " + id + ")";
            out.add(t);
        }
        return out;
    }

    private static String unescape(String s) {
        return s.replace("\\u0026", "&").replace("\\\"", "\"").replace("\\\\", "\\");
    }

    public static Audio resolve(String url, int targetKbps) throws Exception {
        init();
        StreamExtractor ex = ServiceList.YouTube.getStreamExtractor(url);
        ex.fetchPage();
        List<AudioStream> streams = ex.getAudioStreams();
        if (streams == null || streams.isEmpty()) throw new Exception("no audio stream");
        AudioStream pick = null;
        int bestDiff = Integer.MAX_VALUE;
        for (AudioStream a : streams) {
            String u = a.getUrl();
            if (u == null || u.isEmpty()) continue;
            int br = a.getAverageBitrate() > 0 ? a.getAverageBitrate() : a.getBitrate();
            boolean m4a = a.getFormat() != null && a.getFormat().getName() != null
                    && a.getFormat().getName().toLowerCase().contains("m4a");
            int score = Math.abs(br - (targetKbps > 0 ? targetKbps : 9999));
            if (!m4a) score += 4000;              // prefer m4a: plays everywhere
            if (score < bestDiff) { bestDiff = score; pick = a; }
        }
        if (pick == null) throw new Exception("no playable audio stream");
        Audio a = new Audio();
        a.url = pick.getUrl();
        if (pick.getFormat() != null) {
            String n = pick.getFormat().getName();
            if (n != null) {
                String ln = n.toLowerCase();
                if (ln.contains("m4a")) { a.mime = "audio/mp4"; a.suffix = "m4a"; }
                else if (ln.contains("webm")) { a.mime = "audio/webm"; a.suffix = "webm"; }
                else if (ln.contains("ogg") || ln.contains("opus")) { a.mime = "audio/ogg"; a.suffix = "ogg"; }
            }
        }
        a.bitrate = pick.getAverageBitrate() > 0 ? pick.getAverageBitrate() : pick.getBitrate();
        a.title = ex.getName();
        a.author = ex.getUploaderName();
        a.duration = ex.getLength();
        a.thumb = thumbOf(ex.getThumbnails());
        return a;
    }

    private static String thumbOf(List<Image> imgs) {
        if (imgs == null || imgs.isEmpty()) return "";
        String best = "";
        int bestH = -1;
        for (Image i : imgs) {
            if (i.getUrl() == null) continue;
            if (i.getHeight() > bestH) { bestH = i.getHeight(); best = i.getUrl(); }
        }
        return best;
    }
}
