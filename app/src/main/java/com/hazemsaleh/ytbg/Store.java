package com.hazemsaleh.ytbg;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

public class Store {
    public static final int[] QUALITIES = {48, 144, 256, 0}; // 0 = best available
    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("aurio", Context.MODE_PRIVATE);
    }

    public static int quality(Context c) { return sp(c).getInt("q", 144); }
    public static void setQuality(Context c, int q) { sp(c).edit().putInt("q", q).apply(); }

    public static String qualityLabel(int q) {
        if (q == 0) return "Best";
        return q + " kbps";
    }

    private static JSONArray arr(SharedPreferences p, String key) {
        try { return new JSONArray(p.getString(key, "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    private static void push(Context c, String key, Track t, int cap) {
        SharedPreferences p = sp(c);
        JSONArray in = arr(p, key);
        JSONArray out = new JSONArray();
        out.put(t.toJson());
        for (int i = 0; i < in.length() && out.length() < cap; i++) {
            JSONObject o = in.optJSONObject(i);
            if (o == null) continue;
            if (t.url.equals(o.optString("u"))) continue;
            out.put(o);
        }
        p.edit().putString(key, out.toString()).apply();
    }

    public static void addHistory(Context c, Track t) { if (t.url != null && !t.url.isEmpty()) push(c, "hist", t, 40); }
    public static void addSaved(Context c, Track t) { if (t.url != null && !t.url.isEmpty()) push(c, "saved", t, 200); }

    public static void removeSaved(Context c, String url) {
        SharedPreferences p = sp(c);
        JSONArray in = arr(p, "saved");
        JSONArray out = new JSONArray();
        for (int i = 0; i < in.length(); i++) {
            JSONObject o = in.optJSONObject(i);
            if (o != null && !url.equals(o.optString("u"))) out.put(o);
        }
        p.edit().putString("saved", out.toString()).apply();
    }

    public static boolean isSaved(Context c, String url) {
        JSONArray in = arr(sp(c), "saved");
        for (int i = 0; i < in.length(); i++) {
            JSONObject o = in.optJSONObject(i);
            if (o != null && url.equals(o.optString("u"))) return true;
        }
        return false;
    }

    public static JSONArray history(Context c) { return arr(sp(c), "hist"); }
    public static JSONArray saved(Context c) { return arr(sp(c), "saved"); }
    public static void clearHistory(Context c) { sp(c).edit().putString("hist", "[]").apply(); }

    public static Track lastPlayed(Context c) {
        JSONArray h = history(c);
        JSONObject o = h.optJSONObject(0);
        return o == null ? null : Track.from(o);
    }
}
