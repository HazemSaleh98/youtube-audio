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

    public static File musicDir(Context c) {
        File dir = c.getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        if (dir == null) dir = new File(c.getFilesDir(), "music");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static void download(Context c, Track t, int kbps, Cb cb) {
        new Thread(() -> {
            File tmp = null;
            try {
                Yt.Audio a = Yt.resolve(t.url, kbps);
                String name = safe(t.title) + " [" + (a.bitrate > 0 ? a.bitrate + "k" : "audio") + "]." + a.suffix;
                File out = new File(musicDir(c), name);
                tmp = new File(musicDir(c), name + ".part");
                HttpURLConnection conn = (HttpURLConnection) new URL(a.url).openConnection();
                conn.setRequestProperty("User-Agent", PlayerService.UA);
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(30000);
                conn.connect();
                int total = conn.getContentLength();
                InputStream in = conn.getInputStream();
                FileOutputStream fos = new FileOutputStream(tmp);
                byte[] buf = new byte[64 * 1024];
                long got = 0;
                int n;
                int last = -1;
                while ((n = in.read(buf)) > 0) {
                    fos.write(buf, 0, n);
                    got += n;
                    if (total > 0) {
                        int pct = (int) (got * 100 / total);
                        if (pct != last) { last = pct; cb.progress(pct); }
                    }
                }
                fos.getFD().sync();
                fos.close();
                in.close();
                if (out.exists()) out.delete();
                if (!tmp.renameTo(out)) throw new Exception("could not finish the file");
                cb.done(out);
            } catch (Exception e) {
                if (tmp != null && tmp.exists()) tmp.delete();
                cb.fail(e.getMessage() == null ? "download failed" : e.getMessage());
            }
        }).start();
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
