package com.hazemsaleh.ytbg;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.util.Locale;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;

/**
 * YouTube in a WebView that keeps playing with the screen off.
 *
 * Two things stop a plain wrapper: the player pauses itself when the page is reported hidden, and
 * Android suspends a backgrounded app unless a foreground service holds it. So:
 *   - the page is told it is always visible (see INJECT) and a watchdog restarts a paused video
 *     while the app is in the background,
 *   - PlaybackService runs in the foreground with a MediaSession, so the process stays alive and
 *     play/pause show up on the lock screen and in the notification.
 */
public class MainActivity extends Activity {

    static WebView web;
    static volatile boolean inForeground = true;
    static volatile boolean wantPlay = false;

    private FrameLayout root;
    private LinearLayout home;
    private LinearLayout homeContent;
    private boolean settingsOpen = false;
    private TextView star;
    private static int blocked = 0;
    private static final String PREFS = "ytaudio";

    // A normal Chrome-Android user agent: YouTube serves a cut-down page to the default WebView UA.
    private static final String UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) "
            + "Chrome/131.0.0.0 Mobile Safari/537.36";

    /**
     * Runs in the page. Keeps the document "visible" so YouTube never pauses for being hidden,
     * mirrors the real playback state back to the app, restarts a paused video while the app is in
     * the background, and asks the player for the smallest rendition.
     */
    private static final String INJECT =
        "(function(){"
      + "if(window.__bgOn)return;window.__bgOn=1;"
      + "var D=Document.prototype;"
      + "try{Object.defineProperty(D,'hidden',{configurable:true,get:function(){return false}})}catch(e){}"
      + "try{Object.defineProperty(D,'visibilityState',{configurable:true,get:function(){return 'visible'}})}catch(e){}"
      + "try{Object.defineProperty(D,'webkitHidden',{configurable:true,get:function(){return false}})}catch(e){}"
      + "try{Object.defineProperty(D,'webkitVisibilityState',{configurable:true,get:function(){return 'visible'}})}catch(e){}"
      + "document.hasFocus=function(){return true};"
      + "var kill=function(e){e.stopImmediatePropagation()};"
      + "['visibilitychange','webkitvisibilitychange','blur','pagehide','freeze'].forEach(function(t){"
      + "try{document.addEventListener(t,kill,true)}catch(e){}"
      + "try{window.addEventListener(t,kill,true)}catch(e){}});"
      + "var lastP=null,lastT='';"
      + "function q(){try{var pl=document.getElementById('movie_player');"
      + "if(pl&&pl.setPlaybackQualityRange){pl.setPlaybackQualityRange('tiny','tiny')}"
      + "if(pl&&pl.setPlaybackQuality){pl.setPlaybackQuality('tiny')}}catch(e){}}"
      + "setInterval(function(){"
      + "var v=document.querySelector('video');if(!v)return;"
      + "var p=!v.paused&&v.currentTime>0;"
      + "if(p!==lastP){lastP=p;try{BG.playing(p)}catch(e){}"
      + "if(p){for(var i=0;i<8;i++){setTimeout(q,i*1200)}}}"
      + "if(p){var t=(document.title||'').replace(/\\s*-\\s*YouTube\\s*$/,'').trim();"
      + "if(t&&t!==lastT){lastT=t;try{BG.title(t)}catch(e){}}}"
      + "if(window.__bgWant&&v.paused){try{v.play()}catch(e){}}"
      + "},1200);"
      + "var ADCSS='#player-ads,#masthead-ad,ytd-promoted-sparkles-web-renderer,ytd-ad-slot-renderer,"
      + "ytd-in-feed-ad-layout-renderer,.ytp-ad-overlay-container,.ytp-ad-progress-list,"
      + "ytd-companion-slot-renderer,#related ytd-compact-promoted-video-renderer{display:none !important}';"
      + "var st=document.createElement('style');st.textContent=ADCSS;(document.head||document.documentElement).appendChild(st);"
      // A pre-roll cannot be refused at the network layer without stalling the player, so it is
      // neutralised in the page: silence it, run it at 16x, click skip when it exists, then put the
      // volume and speed back exactly as they were. Never calls play()/pause(), so it cannot fight
      // the player or leave a black screen.
      + "window.__adOn=false;window.__adMuted=null;"
      + "setInterval(function(){try{"
      + "var pl=document.getElementById('movie_player');var v=document.querySelector('video');"
      + "if(!pl||!v)return;"
      + "var ad=(pl.classList&&pl.classList.contains('ad-showing'))||!!document.querySelector('.ytp-ad-player-overlay,.ytp-ad-player-overlay-layout');"
      + "if(ad){"
      + "if(!window.__adOn){window.__adOn=true;window.__adMuted=!!v.muted;}"
      + "try{if(!v.muted)v.muted=true}catch(e){}"
      + "try{if(v.playbackRate<8)v.playbackRate=16}catch(e){}"
      + "var sk=document.querySelector('.ytp-ad-skip-button,.ytp-skip-ad-button,.ytp-ad-skip-button-modern,.ytp-ad-skip-button-container button');"
      + "if(sk){try{sk.click()}catch(e){}}"
      + "var ov=document.querySelector('.ytp-ad-overlay-close-button');if(ov){try{ov.click()}catch(e){}}"
      + "}else if(window.__adOn){"
      + "window.__adOn=false;"
      + "try{v.playbackRate=1}catch(e){}"
      + "try{v.muted=!!window.__adMuted}catch(e){}"
      + "window.__adMuted=null;"
      + "}"
      + "}catch(e){}},400);"
      + "})();";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xff0f0f0f);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setUserAgentString(UA);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                String u = req.getUrl().toString();
                String c = cleanUrl(u);
                if (c != null && !c.equals(u)) {
                    v.loadUrl(c);
                    return true;
                }
                return false;
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                v.evaluateJavascript(INJECT, null);
                try {
                    if (url != null && url.contains("watch?v=")) {
                        String t = v.getTitle();
                        if (t != null && !t.isEmpty()) recordHistory(url, t);
                    }
                    refreshStar();
                } catch (Throwable ignored) {}
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest req) {
                String u = req.getUrl().toString();
                if (isAd(u)) { blocked++; return empty(); }
                return null;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest r) {
                r.grant(r.getResources());
            }
        });
        web.addJavascriptInterface(new Bridge(), "BG");

        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        star = new TextView(this);
        star.setText("\u2605");
        star.setTextSize(18);
        star.setTextColor(0xffe4b463);
        star.setGravity(Gravity.CENTER);
        GradientDrawable sg = new GradientDrawable();
        sg.setColor(0xCC1a1a1e);
        sg.setShape(GradientDrawable.OVAL);
        sg.setStroke(dp(1), 0x33ffffff);
        star.setBackground(sg);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(dp(44), dp(44));
        slp.gravity = Gravity.BOTTOM | Gravity.END;
        slp.rightMargin = dp(16);
        slp.bottomMargin = dp(20);
        star.setOnClickListener(v -> toggleBookmark());
        star.setVisibility(View.GONE);
        root.addView(star, slp);

        home = buildHome();
        root.addView(home, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        if (wantPlay) showWeb(); else showHome();

        // Keep the page clear of the status bar and the gesture bar (Android 15 draws edge to edge).
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets ins) {
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets i = ins.getInsets(WindowInsets.Type.systemBars());
                    v.setPadding(0, i.top, 0, i.bottom);
                } else {
                    v.setPadding(0, ins.getSystemWindowInsetTop(), 0, ins.getSystemWindowInsetBottom());
                }
                return ins;
            }
        });

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }

        web.loadUrl(cleanUrl("https://m.youtube.com/"));
    }

    /** Blocks ad serving outright, at the request, before anything plays. */
    private static boolean isAd(String url) {
        String u = url.toLowerCase(Locale.US);
        // ad networks and trackers
        if (u.contains("doubleclick.net")) return true;
        if (u.contains("googlesyndication.com")) return true;
        if (u.contains("googleadservices.com")) return true;
        if (u.contains("adservice.google.")) return true;
        if (u.contains("google-analytics.com")) return true;
        if (u.contains("googletagservices.com")) return true;
        if (u.contains("googletagmanager.com")) return true;
        if (u.contains("/pagead/")) return true;
        if (u.contains("/ptracking")) return true;
        if (u.contains("youtube.com/api/stats/ads")) return true;
        if (u.contains("youtube.com/api/stats/qoe") && u.contains("ad")) return true;
        if (u.contains("get_midroll_info")) return true;
        if (u.contains("ad_break")) return true;
        if (u.contains("/pcs/activeview")) return true;
        // the ad media itself comes from the same googlevideo hosts, but only ad requests carry these
        if (u.contains("googlevideo.com") && (u.contains("adformat=") || u.contains("&oad=")
                || u.contains("&ad_type=") || u.contains("/ad/"))) return true;
        return false;
    }

    /** Removes the ad-related parameters from a page URL before it is loaded. */
    static String cleanUrl(String url) {
        if (url == null) return null;
        try {
            String u = url;
            String[] drop = {"adformat", "oad", "ad_type", "ad_query", "adflags", "ad_device_context",
                    "ad_device_data", "ad_device_context_bin", "adformat_id"};
            java.util.List<String> keep = new java.util.ArrayList<>();
            int q = u.indexOf('?');
            if (q < 0) return u;
            String base = u.substring(0, q);
            String query = u.substring(q + 1);
            for (String part : query.split("&")) {
                boolean bad = false;
                for (String d : drop) {
                    if (part.toLowerCase(Locale.US).startsWith(d + "=")) { bad = true; break; }
                }
                if (!bad && !part.isEmpty()) keep.add(part);
            }
            return keep.isEmpty() ? base : base + "?" + String.join("&", keep);
        } catch (Throwable t) {
            return url;
        }
    }

    private static WebResourceResponse empty() {
        return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
    }


    // ---------------------------------------------------------------- home screen
    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView tv(String text, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private GradientDrawable card(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        g.setStroke(dp(1), 0x1Affffff);
        return g;
    }

    private LinearLayout buildHome() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(0xff0b0b0d);
        ScrollView sc = new ScrollView(this);
        sc.setFillViewport(true);
        homeContent = new LinearLayout(this);
        homeContent.setOrientation(LinearLayout.VERTICAL);
        homeContent.setPadding(dp(20), dp(28), dp(20), dp(24));
        sc.addView(homeContent);
        wrap.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        buildHomeContent();
        return wrap;
    }

    private void buildHomeContent() {
        if (homeContent == null) return;
        homeContent.removeAllViews();
        if (settingsOpen) { buildSettings(); return; }

        TextView title = tv("YouTube", 30, 0xfff2efea, true);
        homeContent.addView(title);
        homeContent.addView(tv("Video and audio, screen off", 13, 0xff8c877e, false));

        // big YouTube entry
        LinearLayout big = new LinearLayout(this);
        big.setOrientation(LinearLayout.HORIZONTAL);
        big.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff26262c, 0xff15151a});
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), 0x1Affffff);
        big.setBackground(bg);
        big.setPadding(dp(18), dp(20), dp(18), dp(20));
        TextView yt = tv("\u25B6", 26, 0xffff3b30, false);
        big.addView(yt);
        LinearLayout bigText = new LinearLayout(this);
        bigText.setOrientation(LinearLayout.VERTICAL);
        bigText.setPadding(dp(16), 0, 0, 0);
        bigText.addView(tv("Open YouTube", 18, 0xfff2efea, true));
        bigText.addView(tv("Search, watch, keep the sound on", 12.5f, 0xff8c877e, false));
        big.addView(bigText);
        big.setOnClickListener(v -> openUrl("https://m.youtube.com/"));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(22);
        homeContent.addView(big, blp);

        // search
        EditText search = new EditText(this);
        search.setHint("Search YouTube");
        search.setHintTextColor(0xff77726a);
        search.setTextColor(0xfff2efea);
        search.setTextSize(14.5f);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setBackground(card(0xff17171c, 14));
        search.setPadding(dp(16), dp(13), dp(16), dp(13));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.topMargin = dp(14);
        search.setOnEditorActionListener((v, actionId, ev) -> {
            String q = String.valueOf(search.getText()).trim();
            if (!q.isEmpty()) openUrl("https://m.youtube.com/results?search_query=" + android.net.Uri.encode(q));
            return true;
        });
        homeContent.addView(search, sl);

        // recent
        JSONArray recent = history();
        homeContent.addView(section("Recent", recent.length() > 0));
        if (recent.length() == 0) homeContent.addView(tv("Nothing yet — open YouTube and play something.", 12.5f, 0xff8c877e, false));
        for (int i = 0; i < recent.length() && i < 8; i++) {
            JSONObject o = recent.optJSONObject(i);
            if (o == null) continue;
            homeContent.addView(linkRow(o.optString("t"), o.optString("u")));
        }

        // bookmarks
        JSONArray marks = bookmarks();
        homeContent.addView(section("Bookmarks", false));
        if (marks.length() == 0) homeContent.addView(tv("Tap the star while watching to keep a page here.", 12.5f, 0xff8c877e, false));
        for (int i = 0; i < marks.length() && i < 12; i++) {
            JSONObject o = marks.optJSONObject(i);
            if (o == null) continue;
            homeContent.addView(linkRow(o.optString("t"), o.optString("u")));
        }

        // settings entry
        TextView set = tv("Settings", 14.5f, 0xffe4b463, true);
        set.setPadding(0, dp(26), 0, dp(6));
        set.setOnClickListener(v -> { settingsOpen = true; buildHomeContent(); });
        homeContent.addView(set);
    }

    private void buildSettings() {
        homeContent.addView(tv("Settings", 26, 0xfff2efea, true));
        homeContent.addView(row("Version", "1.4"));
        homeContent.addView(row("Ad blocking", "On · " + blocked + " blocked this session"));
        homeContent.addView(row("Screen-off audio", "On"));
        TextView clear = tv("Clear history", 14, 0xffe4b463, true);
        clear.setPadding(0, dp(18), 0, dp(10));
        clear.setOnClickListener(v -> { getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("hist", "[]").apply(); settingsOpen = false; buildHomeContent(); });
        homeContent.addView(clear);
        TextView copy = tv("\u00a9 Hazem Saleh", 11.5f, 0xff6e6a63, false);
        copy.setGravity(Gravity.CENTER);
        copy.setPadding(0, dp(30), 0, 0);
        homeContent.addView(copy);
        TextView back = tv("\u2039 Back", 14, 0xffe4b463, true);
        back.setPadding(0, dp(22), 0, 0);
        back.setOnClickListener(v -> { settingsOpen = false; buildHomeContent(); });
        homeContent.addView(back);
    }

    private LinearLayout row(String label, String value) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(14), 0, dp(14));
        r.addView(tv(label, 14, 0xfff2efea, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(tv(value, 13, 0xff8c877e, false));
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(r);
        View line = new View(this);
        line.setBackgroundColor(0x14ffffff);
        wrap.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return wrap;
    }

    private TextView section(String name, boolean action) {
        TextView t = tv(name, 15, 0xfff2efea, true);
        t.setPadding(0, dp(24), 0, dp(8));
        return t;
    }

    private LinearLayout linkRow(String title, String url) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(0, dp(10), 0, dp(10));
        TextView t = tv(title == null || title.isEmpty() ? url : title, 14, 0xfff2efea, false);
        t.setMaxLines(2);
        r.addView(t);
        r.setOnClickListener(v -> openUrl(url));
        return r;
    }

    private void openUrl(String url) {
        showWeb();
        if (web != null) web.loadUrl(cleanUrl(url));
    }

    private void showHome() {
        settingsOpen = false;
        buildHomeContent();
        if (home != null) home.setVisibility(View.VISIBLE);
        if (star != null) star.setVisibility(View.GONE);
        if (web != null) {
            web.setAlpha(0f);
            web.setOnTouchListener((v, e) -> true);
        }
    }

    private void showWeb() {
        if (home != null) home.setVisibility(View.GONE);
        if (web != null) {
            web.setAlpha(1f);
            web.setOnTouchListener(null);
        }
        refreshStar();
    }

    private android.content.SharedPreferences prefs() { return getSharedPreferences(PREFS, MODE_PRIVATE); }

    private JSONArray history() {
        try { return new JSONArray(prefs().getString("hist", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    private JSONArray bookmarks() {
        try { return new JSONArray(prefs().getString("marks", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    private void recordHistory(String url, String title) {
        try {
            JSONArray in = history();
            JSONArray out = new JSONArray();
            JSONObject o = new JSONObject();
            o.put("u", url);
            o.put("t", title);
            out.put(o);
            for (int i = 0; i < in.length() && out.length() < 20; i++) {
                JSONObject x = in.optJSONObject(i);
                if (x != null && !url.equals(x.optString("u"))) out.put(x);
            }
            prefs().edit().putString("hist", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    private boolean isBookmarked(String url) {
        JSONArray b = bookmarks();
        for (int i = 0; i < b.length(); i++) {
            JSONObject o = b.optJSONObject(i);
            if (o != null && url != null && url.equals(o.optString("u"))) return true;
        }
        return false;
    }

    private void toggleBookmark() {
        try {
            String url = web == null ? null : web.getUrl();
            if (url == null) return;
            JSONArray in = bookmarks();
            JSONArray out = new JSONArray();
            boolean removed = false;
            for (int i = 0; i < in.length(); i++) {
                JSONObject o = in.optJSONObject(i);
                if (o == null) continue;
                if (url.equals(o.optString("u"))) { removed = true; continue; }
                out.put(o);
            }
            if (!removed) {
                JSONObject o = new JSONObject();
                o.put("u", url);
                o.put("t", web.getTitle() == null ? url : web.getTitle());
                out.put(o);
                Toast.makeText(this, "Bookmarked", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Removed", Toast.LENGTH_SHORT).show();
            }
            prefs().edit().putString("marks", out.toString()).apply();
            refreshStar();
        } catch (Exception ignored) {}
    }

    private void refreshStar() {
        if (star == null || web == null) return;
        boolean webVisible = home == null || home.getVisibility() != View.VISIBLE;
        String url = web.getUrl();
        boolean on = url != null && url.contains("watch?v=");
        star.setVisibility(webVisible && on ? View.VISIBLE : View.GONE);
        star.setText(isBookmarked(url) ? "\u2605" : "\u2606");
        star.setTextColor(isBookmarked(url) ? 0xffe4b463 : 0xffcfc9bf);
    }

    public class Bridge {
        @JavascriptInterface
        public void playing(boolean p) {
            if (!inForeground) return;   // in the background the watchdog owns this
            wantPlay = p;
            Intent i = new Intent(MainActivity.this, PlaybackService.class);
            if (p) {
                i.setAction(PlaybackService.ACTION_START);
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
                else startService(i);
            } else {
                i.setAction(PlaybackService.ACTION_STOP);
                startService(i);
            }
        }

        @JavascriptInterface
        public void title(String t) {
            Intent i = new Intent(MainActivity.this, PlaybackService.class);
            i.setAction(PlaybackService.ACTION_TITLE).putExtra("title", t);
            startService(i);
        }
    }

    static void setPlay(boolean p) {
        wantPlay = p;
        final WebView w = web;
        if (w == null) return;
        final String js = "window.__bgWant=" + p + ";var v=document.querySelector('video');"
                + (p ? "if(v){v.play()}" : "if(v){v.pause()}");
        w.post(new Runnable() {
            @Override
            public void run() {
                w.evaluateJavascript(js, null);
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        inForeground = true;
        if (web != null) web.evaluateJavascript("window.__bgWant=false", null);
    }

    @Override
    protected void onStop() {
        super.onStop();
        inForeground = false;
        // Deliberately no web.onPause(): that is what stops the audio.
        if (web != null && wantPlay) web.evaluateJavascript("window.__bgWant=true", null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    public void onBackPressed() {
        if (settingsOpen) { settingsOpen = false; buildHomeContent(); return; }
        if (home != null && home.getVisibility() == View.VISIBLE) {
            moveTaskToBack(true);
            return;
        }
        if (web != null && web.canGoBack()) {
            web.goBack();
            return;
        }
        // Nothing to go back to: leave the app in the background with the audio still running.
        moveTaskToBack(true);
    }

    @Override
    protected void onDestroy() {
        if (isFinishing()) {
            stopService(new Intent(this, PlaybackService.class));
            if (web != null) {
                web.loadUrl("about:blank");
                web.destroy();
                web = null;
            }
        }
        super.onDestroy();
    }
}
