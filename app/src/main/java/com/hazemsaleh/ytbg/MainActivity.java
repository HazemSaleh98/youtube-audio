package com.hazemsaleh.ytbg;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    static final int BG = 0xFF08080A, CARD = 0xFF15151A, CARD2 = 0xFF1E1E24,
            TXT = 0xFFF2EFEA, MUT = 0xFF8C877E, GOLD = 0xFFE4B463, LINE = 0x14FFFFFF;

    private FrameLayout root;
    private FrameLayout content;
    private LinearLayout mini, nav;
    private String tab = "home";
    private View nowView;
    private final ExecutorService io = Executors.newFixedThreadPool(3);
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Track current;
    private boolean loading = false;
    private SeekBar nowSeek;
    private TextView nowPos, nowDur, nowTitle, nowAuthor, nowQuality, miniTitle, miniAuthor;
    private Icons miniBtn, nowBtn;
    private String searchQuery = "";
    private int actualKbps = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
        Crash.install(getApplicationContext());
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        content = new FrameLayout(this);
        col.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        mini = new LinearLayout(this);
        mini.setVisibility(View.GONE);
        col.addView(mini);
        nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(0xFF0A0A0D);
        nav.setPadding(0, dp(6), 0, dp(8));
        col.addView(nav);
        root.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        buildNav();
        buildMini();
        show(tab);
        ui.postDelayed(tick, 500);
        ui.postDelayed(this::showLastCrash, 900);
    }

    private void showLastCrash() {
        try {
            String trace = Crash.read(this);
            if (trace == null) return;
            android.widget.ScrollView sc = new android.widget.ScrollView(this);
            TextView tvv = tv(trace, 10.5f, TXT, false);
            tvv.setTextIsSelectable(true);
            tvv.setPadding(dp(14), dp(14), dp(14), dp(14));
            sc.addView(tvv);
            new AlertDialog.Builder(this)
                    .setTitle("Last crash (send this)")
                    .setView(sc)
                    .setPositiveButton("Close", (d, w) -> Crash.clear(this))
                    .setNegativeButton("Keep", null)
                    .show();
        } catch (Throwable ignored) {}
    }

    // ---------- helpers ----------
    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    TextView tv(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    GradientDrawable bg(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    GradientDrawable card(float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColors(new int[]{0xFF17171C, 0xFF121216});
        g.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        g.setCornerRadius(dp(radius));
        g.setStroke(dp(1), LINE);
        return g;
    }

    View spacer(int h) { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(h))); return v; }

    LinearLayout page() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(20), dp(14), dp(20), dp(18));
        return l;
    }

    ScrollView scroll(View inner) {
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.addView(inner, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return s;
    }

    View art(String thumb, int sizeDp) {
        FrameLayout f = new FrameLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        f.setLayoutParams(lp);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF3B2A4D, 0xFF7A4B6B, 0xFF1C1626});
        g.setCornerRadius(dp(sizeDp * 0.18f));
        f.setBackground(g);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        f.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Icons wave = new Icons(this, Icons.WAVE, sizeDp * 0.34f, 0xE6FFFFFF);
        FrameLayout.LayoutParams wp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wp.gravity = Gravity.CENTER;
        f.addView(wave, wp);
        if (thumb != null && !thumb.isEmpty()) {
            io.execute(() -> {
                byte[] b = Fetcher.fetchBytes(thumb, 400000);
                if (b == null) return;
                final android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.length);
                if (bm == null) return;
                ui.post(() -> { iv.setImageBitmap(bm); wave.setVisibility(View.GONE); });
            });
        }
        return f;
    }

    // ---------- chrome ----------
    private void buildNav() {
        nav.removeAllViews();
        String[] names = {"Home", "Search", "Library", "Settings"};
        int[] types = {Icons.HOME, Icons.SEARCH, Icons.LIB, Icons.SET};
        String[] keys = {"home", "search", "library", "settings"};
        for (int i = 0; i < 4; i++) {
            final String key = keys[i];
            boolean on = key.equals(tab);
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, dp(6), 0, 0);
            Icons ic = new Icons(this, types[i], 22, on ? GOLD : 0xFF6E6A63);
            item.addView(ic);
            TextView label = tv(names[i], 10.5f, on ? GOLD : 0xFF6E6A63, false);
            label.setPadding(0, dp(3), 0, 0);
            item.addView(label);
            item.setOnClickListener(v -> { tab = key; buildNav(); show(key); });
            nav.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    private void buildMini() {
        mini.removeAllViews();
        mini.setOrientation(LinearLayout.HORIZONTAL);
        mini.setGravity(Gravity.CENTER_VERTICAL);
        mini.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable g = card(18);
        mini.setBackground(g);
        mini.setVisibility(current == null ? View.GONE : View.VISIBLE);
        if (current == null) return;
        mini.addView(art(current.thumb, 40));
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(11), 0, 0, 0);
        miniTitle = tv(current.title, 12.5f, TXT, true);
        miniTitle.setMaxLines(1);
        miniAuthor = tv(current.author, 11f, MUT, false);
        miniAuthor.setMaxLines(1);
        mid.addView(miniTitle);
        mid.addView(miniAuthor);
        mini.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        miniBtn = new Icons(this, isPlaying() ? Icons.PAUSE : Icons.PLAY, 22, TXT);
        miniBtn.setOnClickListener(v -> toggle());
        mini.addView(miniBtn);
        Icons next = new Icons(this, Icons.NEXT, 20, TXT);
        next.setOnClickListener(v -> nextUp());
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.leftMargin = dp(14);
        mini.addView(next, np);
        mini.setOnClickListener(v -> openNow());
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mp.setMargins(dp(12), 0, dp(12), dp(6));
        mini.setLayoutParams(mp);
    }

    private void show(String key) {
        content.removeAllViews();
        View v;
        if (key.equals("search")) v = scroll(searchPage());
        else if (key.equals("library")) v = scroll(libraryPage());
        else if (key.equals("settings")) v = scroll(settingsPage());
        else v = scroll(homePage());
        content.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    // ---------- home ----------
    private View homePage() {
        LinearLayout p = page();
        p.addView(tv("Good evening", 26, TXT, true));
        TextView sub = tv("Ready when you are", 13, MUT, false);
        sub.setPadding(0, dp(3), 0, 0);
        p.addView(sub);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(card(14));
        box.setPadding(dp(15), dp(13), dp(15), dp(13));
        box.addView(new Icons(this, Icons.SEARCH, 17, MUT));
        TextView hint = tv("Search songs, videos, channels", 14, 0xFF77726A, false);
        hint.setPadding(dp(11), 0, 0, 0);
        box.addView(hint);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = dp(16);
        box.setLayoutParams(bp);
        box.setOnClickListener(v -> { tab = "search"; buildNav(); show("search"); });
        p.addView(box);

        Track last = Store.lastPlayed(this);
        if (last != null) {
            p.addView(sectionTitle("Continue listening", null));
            p.addView(trackCard(last));
        }

        JSONArray hist = Store.history(this);
        List<Track> recent = new ArrayList<>();
        for (int i = 0; i < hist.length() && recent.size() < 4; i++) {
            JSONObject o = hist.optJSONObject(i);
            if (o == null) continue;
            Track t = Track.from(o);
            if (last != null && t.url.equals(last.url)) continue;
            recent.add(t);
        }
        if (!recent.isEmpty()) {
            p.addView(sectionTitle("Recently played", null));
            for (Track t : recent) p.addView(trackRow(t, false));
        }

        p.addView(sectionTitle("Quick picks", null));
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        String[] picks = {"Quran", "Lo-fi", "Oud", "Podcasts"};
        for (String s : picks) {
            TextView c = tv(s, 12.5f, 0xFFCFC9BF, false);
            GradientDrawable cg = new GradientDrawable();
            cg.setColor(0xFF1B1B21);
            cg.setCornerRadius(dp(20));
            cg.setStroke(dp(1), LINE);
            c.setBackground(cg);
            c.setPadding(dp(13), dp(8), dp(13), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(9);
            c.setLayoutParams(lp);
            c.setOnClickListener(v -> { searchQuery = s; tab = "search"; buildNav(); show("search"); runSearch(s); });
            chips.addView(c);
        }
        p.addView(chips);
        return p;
    }

    private View sectionTitle(String s, String action) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = tv(s, 15, TXT, true);
        l.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (action != null) l.addView(tv(action, 12, MUT, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(20);
        lp.bottomMargin = dp(9);
        l.setLayoutParams(lp);
        return l;
    }

    private View trackCard(Track t) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setBackground(card(18));
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        c.addView(art(t.thumb, 66));
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(14), 0, 0, 0);
        mid.addView(tv(t.title, 14.5f, TXT, true));
        TextView a = tv(t.author, 12, MUT, false);
        a.setPadding(0, dp(3), 0, 0);
        mid.addView(a);
        c.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout play = new FrameLayout(this);
        GradientDrawable pg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFF3D6A4, 0xFFDFA94F});
        pg.setShape(GradientDrawable.OVAL);
        play.setBackground(pg);
        Icons ic = new Icons(this, Icons.PLAY, 20, 0xFF0B0B0D);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ip.gravity = Gravity.CENTER;
        play.addView(ic, ip);
        play.setOnClickListener(v -> playTrack(t));
        c.addView(play, new LinearLayout.LayoutParams(dp(46), dp(46)));
        return c;
    }

    private View trackRow(Track t, boolean saved) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(9), 0, dp(9));
        r.addView(art(t.thumb, 50));
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(14), 0, 0, 0);
        TextView ti = tv(t.title, 14.5f, TXT, true);
        ti.setMaxLines(1);
        mid.addView(ti);
        TextView a = tv(t.author, 12, MUT, false);
        a.setPadding(0, dp(3), 0, 0);
        a.setMaxLines(1);
        mid.addView(a);
        r.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (t.duration > 0) r.addView(tv(clock(t.duration), 11.5f, MUT, false));
        r.setOnClickListener(v -> playTrack(t));
        return r;
    }

    static String clock(long sec) {
        long h = sec / 3600, m = (sec % 3600) / 60, s = sec % 60;
        if (h > 0) return h + ":" + String.format("%02d:%02d", m, s);
        return m + ":" + String.format("%02d", s);
    }

    // ---------- search ----------
    private EditText searchField;
    private LinearLayout resultsBox;
    private String lastSearchError = "";
    private final Runnable debounce = new Runnable() {
        @Override public void run() { submitSearch(); }
    };

    private LinearLayout searchPage() {
        LinearLayout p = page();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        searchField = new EditText(this);
        searchField.setHint("Search songs, videos, channels");
        searchField.setText(searchQuery);
        searchField.setTextColor(TXT);
        searchField.setHintTextColor(0xFF77726A);
        searchField.setTextSize(14);
        searchField.setSingleLine(true);
        searchField.setInputType(InputType.TYPE_CLASS_TEXT);
        searchField.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchField.setBackground(card(14));
        searchField.setPadding(dp(15), dp(12), dp(15), dp(12));
        row.addView(searchField, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView go = tv("Search", 13, 0xFF0B0B0D, true);
        GradientDrawable gg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFF3D6A4, 0xFFDFA94F});
        gg.setCornerRadius(dp(13));
        go.setBackground(gg);
        go.setPadding(dp(15), dp(12), dp(15), dp(12));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.leftMargin = dp(9);
        go.setOnClickListener(v -> submitSearch());
        row.addView(go, gp);
        p.addView(row);

        resultsBox = new LinearLayout(this);
        resultsBox.setOrientation(LinearLayout.VERTICAL);
        p.addView(resultsBox);

        try {
            searchField.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b, int c) {}
                public void afterTextChanged(android.text.Editable e) {
                    try {
                        ui.removeCallbacks(debounce);
                        String q = e == null ? "" : e.toString().trim();
                        if (q.length() >= 2) ui.postDelayed(debounce, 700);
                    } catch (Throwable ignored) {}
                }
            });
            searchField.setOnEditorActionListener((v, actionId, ev) -> { submitSearch(); return true; });
        } catch (Throwable t) {
            lastSearchError = "input setup: " + t;
        }

        if (!searchQuery.isEmpty()) runSearch(searchQuery);
        return p;
    }

    private void submitSearch() {
        try {
            String q = searchField == null ? searchQuery : String.valueOf(searchField.getText()).trim();
            if (q.isEmpty()) return;
            searchQuery = q;
            runSearch(q);
        } catch (Throwable t) {
            lastSearchError = "input: " + t;
        }
    }

    private void runSearch(String q) {
        final LinearLayout out = resultsBox;
        if (out == null) return;
        out.removeAllViews();
        out.addView(stateLine("Searching…", MUT, false));
        final String query = q;
        io.execute(() -> {
            Yt.Result r;
            try {
                r = Yt.search(query);
            } catch (Throwable t) {
                r = new Yt.Result();
                r.error = String.valueOf(t);
            }
            final Yt.Result res = r;
            ui.post(() -> {
                try {
                    renderSearch(query, res);
                } catch (Throwable t) {
                    lastSearchError = "render: " + t;
                    if (resultsBox != null) {
                        resultsBox.removeAllViews();
                        resultsBox.addView(stateLine("Search failed: " + t, 0xFFD08A6A, true));
                    }
                }
            });
        });
    }

    private TextView stateLine(String text, int color, boolean retry) {
        TextView t = tv(text, 12.5f, color, false);
        t.setPadding(0, dp(16), 0, 0);
        return t;
    }

    private void renderSearch(String q, Yt.Result r) {
        if (resultsBox == null) return;
        resultsBox.removeAllViews();
        if (r == null) { resultsBox.addView(stateLine("Search failed", 0xFFD08A6A, true)); return; }
        if (r.items != null && !r.items.isEmpty()) {
            TextView head = stateLine(r.fallback ? "Audio only · backup source" : "Audio only · no video, no ads", MUT, false);
            head.setPadding(0, dp(14), 0, dp(6));
            resultsBox.addView(head);
            for (Track t : r.items) resultsBox.addView(trackRow(t, false));
            return;
        }
        lastSearchError = r.error == null ? "no results" : r.error;
        TextView err = stateLine(r.error == null
                ? "No results for \u201c" + q + "\u201d"
                : "Search failed" + (r.http > 0 ? " (HTTP " + r.http + ")" : "") + ": " + r.error, 0xFFD08A6A, true);
        resultsBox.addView(err);
        TextView retry = tv("Try again", 12.5f, GOLD, true);
        retry.setPadding(0, dp(12), 0, 0);
        retry.setOnClickListener(v -> runSearch(q));
        resultsBox.addView(retry);
        TextView diag = tv("diagnostics: " + lastSearchError, 10.5f, 0xFF5F5B55, false);
        diag.setPadding(0, dp(10), 0, 0);
        resultsBox.addView(diag);
    }

    // ---------- library ----------
    private View libraryPage() {
        LinearLayout p = page();
        p.addView(tv("Library", 26, TXT, true));
        p.addView(sectionTitle("Saved", null));
        JSONArray saved = Store.saved(this);
        if (saved.length() == 0) {
            TextView e = tv("Nothing saved yet. Tap the heart on a track to keep it here.", 12.5f, MUT, false);
            p.addView(e);
        }
        for (int i = 0; i < saved.length(); i++) {
            JSONObject o = saved.optJSONObject(i);
            if (o == null) continue;
            p.addView(trackRow(Track.from(o), true));
        }
        p.addView(sectionTitle("History", "Clear"));
        JSONArray hist = Store.history(this);
        if (hist.length() == 0) p.addView(tv("Nothing played yet.", 12.5f, MUT, false));
        for (int i = 0; i < hist.length() && i < 20; i++) {
            JSONObject o = hist.optJSONObject(i);
            if (o == null) continue;
            p.addView(trackRow(Track.from(o), false));
        }
        return p;
    }

    // ---------- settings ----------
    private View settingsPage() {
        LinearLayout p = page();
        p.addView(tv("Settings", 26, TXT, true));
        p.addView(sectionTitle("Playback", null));
        p.addView(settingRow("Audio quality", Store.qualityLabel(Store.quality(this)), v -> pickQuality(null)));
        p.addView(settingRow("Autoplay", "Off", null));
        p.addView(sectionTitle("Data", null));
        p.addView(settingRow("Clear history", "", v -> {
            Store.clearHistory(this);
            show("settings");
            Toast.makeText(this, "History cleared", Toast.LENGTH_SHORT).show();
        }));
        p.addView(sectionTitle("About", null));
        p.addView(settingRow("Version", "2.2", null));
        if (!lastSearchError.isEmpty()) {
            TextView d = tv("Last search problem: " + lastSearchError, 10.5f, 0xFF6E6A63, false);
            d.setPadding(0, dp(12), 0, 0);
            p.addView(d);
        }
        TextView copy = tv("© Hazem Saleh", 11.5f, 0xFF6E6A63, false);
        copy.setGravity(Gravity.CENTER);
        copy.setPadding(0, dp(26), 0, dp(4));
        p.addView(copy);
        return p;
    }

    private View settingRow(String title, String value, View.OnClickListener click) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(15), 0, dp(15));
        r.addView(tv(title, 14, TXT, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (value != null && !value.isEmpty()) r.addView(tv(value, 13, MUT, false));
        if (click != null) r.setOnClickListener(click);
        View line = new View(this);
        line.setBackgroundColor(LINE);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(r);
        wrap.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return wrap;
    }

    private void pickQuality(Track retryFor) {
        final int[] qs = Store.QUALITIES;
        String[] labels = {"48 kbps (smallest)", "144 kbps (default)", "256 kbps", "Best available"};
        int sel = 1;
        for (int i = 0; i < qs.length; i++) if (qs[i] == Store.quality(this)) sel = i;
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Audio quality")
                .setSingleChoiceItems(labels, sel, (d, which) -> {
                    Store.setQuality(this, qs[which]);
                    d.dismiss();
                    if (current != null) playTrack(current);
                    else show(tab);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------- playback ----------
    private boolean isPlaying() {
        try {
            androidx.media3.common.Player p = PlayerService.player();
            return p != null && p.isPlaying();
        } catch (Throwable t) { return false; }
    }

    private void toggle() {
        androidx.media3.common.Player p = PlayerService.player();
        if (p == null) { if (current != null) playTrack(current); return; }
        if (p.isPlaying()) p.pause(); else p.play();
        refreshButtons();
    }

    private void nextUp() {
        if (current == null) return;
        JSONArray h = Store.history(this);
        for (int i = 1; i < h.length(); i++) {
            JSONObject o = h.optJSONObject(i);
            if (o == null) continue;
            Track t = Track.from(o);
            if (!t.url.equals(current.url)) { playTrack(t); return; }
        }
        Toast.makeText(this, "Nothing next", Toast.LENGTH_SHORT).show();
    }

    private void playTrack(Track t) {
        if (t == null || t.url == null || t.url.isEmpty()) return;
        current = t;
        loading = true;
        buildMini();
        if (miniTitle != null) miniTitle.setText(t.title);
        if (miniAuthor != null) miniAuthor.setText("Loading…");
        Store.addHistory(this, t);
        final int kbps = Store.quality(this);
        io.execute(() -> {
            try {
                Yt.Audio a = Yt.resolve(t.url, kbps);
                actualKbps = a.bitrate;
                PlayerService.requestPlay(this, a, t.thumb);
                ui.post(() -> {
                    loading = false;
                    buildMini();
                    if (nowView != null) refreshNow();
                    if (nowTitle != null) nowTitle.setText(a.title);
                });
            } catch (Exception e) {
                ui.post(() -> {
                    loading = false;
                    buildMini();
                    String msg = String.valueOf(e.getMessage());
                    if (msg.contains("LOGIN_REQUIRED") || msg.toLowerCase().contains("sign in")) {
                        msg = "This video needs a YouTube sign-in, so it can't play here. Try another one.";
                    } else {
                        msg = "Could not play: " + shortMsg(e);
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private static String shortMsg(Exception e) {
        String m = e.getMessage();
        if (m == null) m = e.getClass().getSimpleName();
        return m.length() > 90 ? m.substring(0, 90) : m;
    }

    // ---------- now playing ----------
    private void openNow() {
        if (current == null) return;
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackgroundColor(BG);
        p.setPadding(dp(20), dp(14), dp(20), dp(18));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        Icons back = new Icons(this, Icons.BACK, 22, TXT);
        back.setOnClickListener(v -> closeNow());
        top.addView(back, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.2f));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setGravity(Gravity.CENTER);
        TextView from = tv("PLAYING FROM", 10, MUT, false);
        from.setLetterSpacing(0.16f);
        from.setGravity(Gravity.CENTER);
        titles.addView(from);
        TextView src = tv("Your library", 12.5f, TXT, false);
        src.setGravity(Gravity.CENTER);
        titles.addView(src);
        top.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.6f));
        View right = new View(this);
        top.addView(right, new LinearLayout.LayoutParams(0, dp(22), 0.2f));
        p.addView(top);

        p.addView(spacer(26));
        FrameLayout artWrap = new FrameLayout(this);
        artWrap.setBackground(artBackground());
        View big = art(current.thumb, 300);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(dp(300), dp(300));
        bl.gravity = Gravity.CENTER;
        artWrap.addView(big, bl);
        LinearLayout.LayoutParams aw = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300));
        artWrap.setLayoutParams(aw);
        p.addView(artWrap);
        p.addView(spacer(24));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout tt = new LinearLayout(this);
        tt.setOrientation(LinearLayout.VERTICAL);
        nowTitle = tv(current.title, 22, TXT, true);
        nowTitle.setMaxLines(2);
        nowAuthor = tv(current.author, 13.5f, MUT, false);
        nowAuthor.setPadding(0, dp(4), 0, 0);
        tt.addView(nowTitle);
        tt.addView(nowAuthor);
        titleRow.addView(tt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Icons heart = new Icons(this, Store.isSaved(this, current.url) ? Icons.HEART_FILL : Icons.HEART, 24, GOLD);
        heart.setOnClickListener(v -> {
            if (Store.isSaved(this, current.url)) {
                Store.removeSaved(this, current.url);
                heart.setType(Icons.HEART, GOLD);
                Toast.makeText(this, "Removed from saved", Toast.LENGTH_SHORT).show();
            } else {
                Store.addSaved(this, current);
                heart.setType(Icons.HEART_FILL, GOLD);
                Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
            }
        });
        titleRow.addView(heart);
        p.addView(titleRow);

        p.addView(spacer(18));
        nowSeek = new SeekBar(this);
        nowSeek.setMax(1000);
        nowSeek.setPadding(0, 0, 0, 0);
        nowSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {}
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {
                androidx.media3.common.Player pl = PlayerService.player();
                if (pl != null && pl.getDuration() > 0) pl.seekTo(pl.getDuration() * sb.getProgress() / 1000);
            }
        });
        p.addView(nowSeek);
        LinearLayout times = new LinearLayout(this);
        times.setGravity(Gravity.CENTER_VERTICAL);
        nowPos = tv("0:00", 11, MUT, false);
        nowDur = tv(current.duration > 0 ? clock(current.duration) : "--:--", 11, MUT, false);
        times.addView(nowPos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        times.addView(nowDur);
        p.addView(times);

        p.addView(spacer(18));
        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        Icons prev = new Icons(this, Icons.PREV, 26, TXT);
        prev.setOnClickListener(v -> {
            androidx.media3.common.Player pl = PlayerService.player();
            if (pl != null) pl.seekTo(0);
        });
        controls.addView(prev, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout playWrap = new FrameLayout(this);
        GradientDrawable pg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFF3D6A4, 0xFFDFA94F});
        pg.setShape(GradientDrawable.OVAL);
        playWrap.setBackground(pg);
        nowBtn = new Icons(this, isPlaying() ? Icons.PAUSE : Icons.PLAY, 26, 0xFF0B0B0D);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ip.gravity = Gravity.CENTER;
        playWrap.addView(nowBtn, ip);
        playWrap.setOnClickListener(v -> toggle());
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(dp(64), dp(64));
        pl.leftMargin = dp(18); pl.rightMargin = dp(18);
        controls.addView(playWrap, pl);
        Icons next = new Icons(this, Icons.NEXT, 26, TXT);
        next.setOnClickListener(v -> nextUp());
        controls.addView(next, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        p.addView(controls);

        p.addView(spacer(20));
        LinearLayout pills = new LinearLayout(this);
        pills.setGravity(Gravity.CENTER);
        nowQuality = pill(actualKbps > 0 ? actualKbps + " kbps" : Store.qualityLabel(Store.quality(this)));
        nowQuality.setOnClickListener(v -> pickQuality(current));
        pills.addView(nowQuality);
        TextView dl = pill("Download");
        dl.setOnClickListener(v -> startDownload());
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.leftMargin = dp(9);
        pills.addView(dl, dlp);
        p.addView(pills);

        p.addView(spacer(14));
        TextView copy = tv("© Hazem Saleh", 11, 0xFF5F5B55, false);
        copy.setGravity(Gravity.CENTER);
        p.addView(copy);

        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.addView(p);
        nowView = s;
        root.addView(nowView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private GradientDrawable artBackground() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF101014, 0xFF08080A});
        return g;
    }

    private TextView pill(String text) {
        TextView t = tv(text, 12, 0xFFCFC9BF, false);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x14FFFFFF);
        g.setCornerRadius(dp(20));
        g.setStroke(dp(1), 0x22FFFFFF);
        t.setBackground(g);
        t.setPadding(dp(13), dp(8), dp(13), dp(8));
        return t;
    }

    private void closeNow() {
        if (nowView != null) {
            root.removeView(nowView);
            nowView = null;
            nowSeek = null; nowBtn = null; nowTitle = null; nowAuthor = null; nowQuality = null;
            nowPos = null; nowDur = null;
        }
    }

    private void refreshNow() {
        if (nowTitle != null && current != null) nowTitle.setText(current.title);
        if (nowAuthor != null && current != null) nowAuthor.setText(current.author);
        if (nowQuality != null) nowQuality.setText(actualKbps > 0 ? actualKbps + " kbps" : Store.qualityLabel(Store.quality(this)));
    }

    private void refreshButtons() {
        boolean playing = isPlaying();
        if (miniBtn != null) miniBtn.setType(playing ? Icons.PAUSE : Icons.PLAY, TXT);
        if (nowBtn != null) nowBtn.setType(playing ? Icons.PAUSE : Icons.PLAY, 0xFF0B0B0D);
    }

    private void startDownload() {
        if (current == null) return;
        final android.app.ProgressDialog pd = new android.app.ProgressDialog(this);
        pd.setMessage("Downloading and converting to MP3…");
        pd.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
        pd.setMax(100);
        pd.setCancelable(true);
        pd.show();
        Fetcher.download(this, current, Store.quality(this), new Fetcher.Cb() {
            public void progress(int pct) { ui.post(() -> pd.setProgress(pct)); }
            public void done(java.io.File f) {
                ui.post(() -> {
                    pd.dismiss();
                    Toast.makeText(MainActivity.this, "Saved to Music: " + f.getName(), Toast.LENGTH_LONG).show();
                });
            }
            public void fail(String message) {
                ui.post(() -> {
                    pd.dismiss();
                    Toast.makeText(MainActivity.this, "Download failed: " + message, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    // ---------- ticker ----------
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            try {
                androidx.media3.common.Player p = PlayerService.player();
                if (p != null && current != null) {
                    refreshButtons();
                    long dur = p.getDuration();
                    long pos = p.getCurrentPosition();
                    if (nowSeek != null && dur > 0) {
                        nowSeek.setProgress((int) (pos * 1000 / dur));
                        if (nowPos != null) nowPos.setText(clock(pos / 1000));
                        if (nowDur != null) nowDur.setText(clock(dur / 1000));
                    }
                }
            } catch (Throwable ignored) {}
            ui.postDelayed(this, 700);
        }
    };

    @Override
    public void onBackPressed() {
        if (nowView != null) { closeNow(); return; }
        super.onBackPressed();
    }
}
