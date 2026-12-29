package com.hazemsaleh.ytbg;

import android.app.PendingIntent;
import android.content.Intent;

import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

public class PlayerService extends MediaSessionService {

    public static final String UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36";

    private static PlayerService inst;
    private static Yt.Audio pending;
    private static String pendingArt;

    public static void requestPlay(android.content.Context c, Yt.Audio a, String artworkUrl) {
        pending = a; pendingArt = artworkUrl;
        c.startService(new Intent(c, PlayerService.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (pending != null) { playAudio(pending, pendingArt); pending = null; pendingArt = null; }
        return START_STICKY;
    }
    private ExoPlayer player;
    private MediaSession session;

    public static PlayerService get() { return inst; }
    public static ExoPlayer player() { return inst == null ? null : inst.player; }

    @Override
    public void onCreate() {
        super.onCreate();
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(UA)
                .setAllowCrossProtocolRedirects(true);
        player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new ProgressiveMediaSource.Factory(http))
                .build();
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA).build(), true);
        player.setHandleAudioBecomingNoisy(true);
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        session = new MediaSession.Builder(this, player).setSessionActivity(open).build();
        inst = this;
    }

    public void playAudio(Yt.Audio a, String artworkUrl) {
        MediaMetadata.Builder md = new MediaMetadata.Builder()
                .setTitle(a.title)
                .setArtist(a.author)
                .setArtworkUri(artworkUrl == null || artworkUrl.isEmpty() ? null : android.net.Uri.parse(artworkUrl));
        MediaItem item = new MediaItem.Builder()
                .setUri(a.url)
                .setMimeType(a.mime)
                .setMediaMetadata(md.build())
                .build();
        player.setMediaItem(item);
        player.prepare();
        player.play();
    }

    public void setArtwork(byte[] jpeg) {
        if (jpeg == null || player == null || player.getCurrentMediaItem() == null) return;
        MediaItem cur = player.getCurrentMediaItem();
        MediaMetadata md = cur.mediaMetadata.buildUpon().setArtworkData(jpeg, MediaMetadata.PICTURE_TYPE_FRONT_COVER).build();
        MediaItem next = cur.buildUpon().setMediaMetadata(md).build();
        player.replaceMediaItem(player.getCurrentMediaItemIndex(), next);
    }

    @Override
    public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo) {
        return session;
    }

    @Override
    public void onDestroy() {
        inst = null;
        if (session != null) { session.release(); session = null; }
        if (player != null) { player.release(); player = null; }
        super.onDestroy();
    }
}
