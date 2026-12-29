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
import android.widget.FrameLayout;

import java.io.ByteArrayInputStream;
import java.util.Locale;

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
      + "ytd-in-feed-ad-layout-renderer,.ytp-ad-overlay-container,.ytp-ad-progress-list,.ytp-ad-module,"
      + "ytd-companion-slot-renderer,#related ytd-compact-promoted-video-renderer{display:none !important}';"
      + "var st=document.createElement('style');st.textContent=ADCSS;(document.head||document.documentElement).appendChild(st);"
      + "setInterval(function(){"
      + "var pl=document.getElementById('movie_player');if(!pl)return;"
      + "try{if(pl.classList&&pl.classList.contains('ad-showing')){"
      + "var v=document.querySelector('video');"
      + "if(v){v.currentTime=Math.max(v.currentTime,v.duration||0);v.playbackRate=16;}"
      + "var sk=document.querySelector('.ytp-ad-skip-button,.ytp-skip-ad-button,.ytp-ad-skip-button-modern');"
      + "if(sk)sk.click();"
      + "var ov=document.querySelector('.ytp-ad-overlay-close-button');if(ov)ov.click();"
      + "}}catch(e){}"
      + "},700);"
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
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest req) {
                String u = req.getUrl().toString();
                if (isAd(u)) return empty();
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
        setContentView(root);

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
        if (web != null && web.canGoBack()) {
            web.goBack();
            return;
        }
        // Leave the app in the background with the audio still running.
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
