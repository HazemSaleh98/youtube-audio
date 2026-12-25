# youtube-audio (Android)

Plays YouTube in a WebView and keeps the **audio going with the screen off**, with play/pause on the
lock screen and in the notification. Built for Hazem's own phone; no Play Store, no accounts.

APK: https://github.com/HazemSaleh98/youtube-audio/releases/download/android-v1.0.0/YouTubeAudio.apk

## How it does the two hard parts

**The player pauses itself when the page is hidden.** A script injected into every page (see `INJECT`
in `MainActivity.java`) makes the document always report itself as visible: it redefines
`Document.prototype.hidden` / `visibilityState` (and the `webkit` pair) to always answer
false/"visible", overrides `document.hasFocus()`, and stops `visibilitychange`, `blur`, `pagehide`
and `freeze` in the capture phase so the page's own listeners never run. While the app is in the
background a watchdog re-starts the video if it finds it paused.

**Android suspends a backgrounded app.** `PlaybackService` runs in the foreground
(`foregroundServiceType="mediaPlayback"`) with a `MediaSession` and a MediaStyle notification, and
holds a partial wake lock while playing. Its play/pause buttons drive the page through
`MainActivity.setPlay()`. The activity deliberately never calls `WebView.onPause()` and uses
`configChanges` so it is not recreated.

## Other behaviour

- **Ads**: `shouldInterceptRequest` blocks ad requests outright - doubleclick, googlesyndication,
  googleadservices, adservice.google, `/pagead/`, `youtube.com/ptracking`,
  `youtube.com/api/stats/ads`, `get_midroll_info`, `youtubei/v1/player/ad_break`, and ad media on
  googlevideo marked `adformat=` / `&oad=` / `/ad/`. Normal playback, API and image requests are not
  touched.
- **Lowest quality**: on every play the player is asked for the smallest rendition
  (`setPlaybackQualityRange('tiny','tiny')`), retried over the first ~10 seconds.
- Back button goes back inside YouTube; at the first page it leaves the app in the background so the
  audio keeps running.
- Chrome-Android user agent: YouTube serves a reduced page to the default WebView UA.

## Build

```sh
export JAVA_HOME=<jdk17> ANDROID_HOME=<sdk with platforms;android-34+>
./gradlew assembleRelease
zipalign -p -f 4 app/build/outputs/apk/release/app-release-unsigned.apk app-aligned.apk
apksigner sign --ks android.keystore --ks-key-alias android --out YouTubeAudio.apk app-aligned.apk
```

Signed with the same key as the Adhkar app; keystore and passwords live in the private
`HazemSaleh98/project-backups` repo under `adhkar-android/`. Keep using it so an update installs over
the old build.

## Known limits

- Untested on a real Android device at the time of writing: the WebView background-audio path and
  the foreground service could only be verified statically and in a desktop Chrome harness.
- YouTube can change its player at any time; the visibility trick and the quality call are the parts
  most likely to break.
- Ad blocking is request-level and best effort: a blocked pre-roll request may make the player wait
  a moment before the video starts.
