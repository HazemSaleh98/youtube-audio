package com.hazemsaleh.ytbg;

import org.json.JSONException;
import org.json.JSONObject;

public class Track {
    public String url = "";
    public String title = "";
    public String author = "";
    public String thumb = "";
    public long duration = 0;

    public Track() {}

    public Track(String url, String title, String author, String thumb, long duration) {
        this.url = url; this.title = title; this.author = author; this.thumb = thumb; this.duration = duration;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("u", url); o.put("t", title); o.put("a", author); o.put("th", thumb); o.put("d", duration);
        } catch (JSONException ignored) {}
        return o;
    }

    public static Track from(JSONObject o) {
        Track t = new Track();
        t.url = o.optString("u"); t.title = o.optString("t"); t.author = o.optString("a");
        t.thumb = o.optString("th"); t.duration = o.optLong("d");
        return t;
    }
}
