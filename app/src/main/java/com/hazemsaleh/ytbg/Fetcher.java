package com.hazemsaleh.ytbg;

import android.content.Context;
import android.os.Environment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class Fetcher {

    public interface Cb {
        void progress(int pct);
        void done(File f);
        void fail(String message);
    }

    public interface Pct { void set(int pct); }

    public static File musicDir(Context c) {
        File dir = c.getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        if (dir == null) dir = new File(c.getFilesDir(), "music");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    /** Downloads the audio, converts it to a real MP3, and only then puts the final file in place. */
    public static void download(Context c, Track t, int kbps, Cb cb) {
        new Thread(() -> {
            File raw = null;
            File tmp = null;
            try {
                Yt.Audio a = Yt.resolve(t.url, kbps);
                File dir = musicDir(c);
                raw = new File(dir, ".fetch-" + System.currentTimeMillis() + "." + a.suffix);
                downloadTo(a.url, raw, p -> cb.progress(p * 60 / 100));

                String name = safe(t.title) + " [" + Mp3.nearest(kbps) + "k].mp3";
                File out = new File(dir, name);
                tmp = new File(dir, "." + name + ".part");
                boolean ok = Mp3.encode(raw, tmp, kbps, p -> cb.progress(60 + p * 40 / 100));
                if (!ok) throw new Exception("could not convert to MP3");
                if (out.exists() && !out.delete()) throw new Exception("could not replace the old file");
                if (!tmp.renameTo(out)) throw new Exception("could not finish the file");
                tmp = null;
                cb.done(out);
            } catch (Exception e) {
                if (tmp != null && tmp.exists()) tmp.delete();
                cb.fail(e.getMessage() == null ? "download failed" : e.getMessage());
            } finally {
                if (raw != null && raw.exists()) raw.delete();
            }
        }).start();
    }

    private static void downloadTo(String url, File dest, Pct pct) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestProperty("User-Agent", PlayerService.UA);
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(30000);
        conn.connect();
        if (conn.getResponseCode() >= 400) throw new Exception("server said " + conn.getResponseCode());
        long total = conn.getContentLengthLong();
        InputStream in = conn.getInputStream();
        FileOutputStream fos = new FileOutputStream(dest);
        byte[] buf = new byte[64 * 1024];
        long got = 0;
        int n, last = -1;
        while ((n = in.read(buf)) > 0) {
            fos.write(buf, 0, n);
            got += n;
            if (total > 0) {
                int p = (int) (got * 100 / total);
                if (p != last) { last = p; pct.set(p); }
            }
        }
        fos.getFD().sync();
        fos.close();
        in.close();
        if (dest.length() < 1024) throw new Exception("empty download");
    }

    public static byte[] fetchBytes(String url, int maxBytes) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestProperty("User-Agent", PlayerService.UA);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);
            InputStream in = conn.getInputStream();
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0 && bos.size() < maxBytes) bos.write(buf, 0, n);
            in.close();
            return bos.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private static String safe(String s) {
        if (s == null) return "audio";
        String r = s.replaceAll("[\\\\/:*?\"<>|]", " ").trim();
        if (r.length() > 60) r = r.substring(0, 60).trim();
        return r.isEmpty() ? "audio" : r;
    }
}
