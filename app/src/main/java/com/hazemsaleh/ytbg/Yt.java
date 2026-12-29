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

import java.util.ArrayList;
import java.util.List;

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

    private static boolean inited = false;

    public static synchronized void init() {
        if (inited) return;
        NewPipe.init(new NpDownloader(), Localization.DEFAULT, ContentCountry.DEFAULT);
        inited = true;
    }

    public static List<Track> search(String q) throws Exception {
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
