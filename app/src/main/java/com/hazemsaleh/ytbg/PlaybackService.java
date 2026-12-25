package com.hazemsaleh.ytbg;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * Keeps the process alive while audio plays from the WebView, and gives the lock screen and the
 * notification a play/pause button that drives the page.
 */
public class PlaybackService extends Service {

    static final String ACTION_START = "com.hazemsaleh.ytbg.START";
    static final String ACTION_STOP = "com.hazemsaleh.ytbg.STOP";
    static final String ACTION_TITLE = "com.hazemsaleh.ytbg.TITLE";
    static final String ACTION_PLAY = "com.hazemsaleh.ytbg.PLAY";
    static final String ACTION_PAUSE = "com.hazemsaleh.ytbg.PAUSE";

    private static final String CHANNEL = "playback";
    private static final int NOTIF_ID = 7;

    private MediaSession session;
    private PowerManager.WakeLock lock;
    private boolean playing = true;
    private String title = "يوتيوب";

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "تشغيل يوتيوب", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        session = new MediaSession(this, "ytbg");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS
                | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSession.Callback() {
            @Override
            public void onPlay() {
                playing = true;
                MainActivity.setPlay(true);
                refresh();
            }

            @Override
            public void onPause() {
                playing = false;
                MainActivity.setPlay(false);
                refresh();
            }

            @Override
            public void onStop() {
                playing = false;
                MainActivity.setPlay(false);
                stopSelf();
            }
        });
        session.setSessionActivity(openApp());
        session.setActive(true);

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ytbg:play");
        lock.setReferenceCounted(false);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String a = intent == null ? null : intent.getAction();
        if (ACTION_TITLE.equals(a)) {
            String t = intent.getStringExtra("title");
            if (t != null && t.length() > 0) {
                title = t;
                session.setMetadata(new MediaMetadata.Builder()
                        .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                        .putString(MediaMetadata.METADATA_KEY_ARTIST, "يوتيوب")
                        .build());
                refresh();
            }
            return START_STICKY;
        }
        if (ACTION_PLAY.equals(a)) {
            playing = true;
            MainActivity.setPlay(true);
        } else if (ACTION_PAUSE.equals(a)) {
            playing = false;
            MainActivity.setPlay(false);
        } else if (ACTION_STOP.equals(a)) {
            playing = false;
            stopSelf();
            return START_NOT_STICKY;
        } else {
            playing = true;
        }
        startForeground(NOTIF_ID, build());
        refresh();
        if (playing) {
            if (!lock.isHeld()) lock.acquire();
        } else if (lock.isHeld()) {
            lock.release();
        }
        return START_STICKY;
    }

    private void refresh() {
        PlaybackState.Builder sb = new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                        | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_STOP)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        PlaybackState.PLAYBACK_POSITION_UNKNOWN, playing ? 1f : 0f);
        session.setPlaybackState(sb.build());
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        nm.notify(NOTIF_ID, build());
    }

    private PendingIntent openApp() {
        Intent i = new Intent(this, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(this, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private PendingIntent action(String a) {
        Intent i = new Intent(this, PlaybackService.class).setAction(a);
        return PendingIntent.getService(this, a.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification build() {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_stat_play)
                .setContentTitle(title)
                .setContentText("يوتيوب — الصوت شغال في الخلفية")
                .setContentIntent(openApp())
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setStyle(new Notification.MediaStyle()
                        .setMediaSession(session.getSessionToken())
                        .setShowActionsInCompactView(0))
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, playing
                                ? android.R.drawable.ic_media_pause
                                : android.R.drawable.ic_media_play),
                        playing ? "إيقاف مؤقت" : "تشغيل",
                        action(playing ? ACTION_PAUSE : ACTION_PLAY)).build());
        return b.build();
    }

    @Override
    public void onDestroy() {
        if (lock != null && lock.isHeld()) lock.release();
        if (session != null) {
            session.setActive(false);
            session.release();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }
}
