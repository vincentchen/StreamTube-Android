# StreamTube for Android

[![Android CI](https://github.com/vincentchen/StreamTube-Android/actions/workflows/android.yml/badge.svg)](https://github.com/vincentchen/StreamTube-Android/actions/workflows/android.yml)

A native Android YouTube client inspired by
[Stream Tube Desktop](https://github.com/Avaneesh-Inamdar/Stream-Tube-Desktop).

No ads, no tracking, no account required: browse, search, subscribe locally and
watch through a native player with **SponsorBlock**, **DeArrow** and
**Return YouTube Dislike** built in.

> Early alpha. One APK for phones, tablets and Android TV.

## Features

- **Home feed** with category chips (For you, Music, Gaming, Technology, Live,
  Podcasts, Movies)
- **Search** with live suggestions, channel results and infinite scrolling
- **Native playback** with Media3/ExoPlayer: quality picker (up to 4K when the
  device supports it), speed control, captions, picture-in-picture and
  fullscreen playback
- **Shorts** in a vertical, swipeable player
- **SponsorBlock**: automatic skipping with per-category settings
- **DeArrow**: community titles and thumbnails
- **Return YouTube Dislike**: real dislike counts
- **Local subscriptions** with a latest-uploads feed (YouTube RSS, no account)
- **Optional Google sign-in** to read the subscriptions of your YouTube account
  (read-only, Data API v3) and import them locally
- **History and Watch later** stored on device
- **Channel pages** with videos, shorts, live streams and playlists
- **Comments** with pagination
- **Material 3** UI with dark, light and system themes
- **Android TV**: leanback launcher entry, D-pad focus rings, navigation rail,
  remote-friendly Shorts controls and picture-in-picture

## How it works

- Video metadata, streams, channels and comments come from
  [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor).
- Search, suggestions and Shorts come from YouTube's InnerTube web API.
- Playback is Media3/ExoPlayer. Separate video and audio streams are merged
  on the fly; HLS is used as a fallback.
- Subscriptions are local. The latest-uploads feed is built from YouTube's
  public RSS feeds, so no Google account is needed.
- Google sign-in is optional. It requests only the read-only YouTube scope and
  loads the account's subscriptions through the YouTube Data API v3. The access
  token stays in memory and is never written to disk.

## Google sign-in setup

Sign-in uses an OAuth client that you create yourself; the repository ships no
credentials. Until it is configured, everything except Google sign-in works.

1. In [Google Cloud Console](https://console.cloud.google.com/) create (or pick)
   a project and enable **YouTube Data API v3**.
2. Configure the OAuth consent screen. Add the scope
   `https://www.googleapis.com/auth/youtube.readonly` and add yourself as a test
   user while the app is unverified.
3. Create an **OAuth client ID** of type **Android** with:
   - package name `app.streamtube.android`
   - the SHA-1 of the signing certificate that installs the app.
4. Add this SHA-1 (the repository's public debug key, used by both local and
   CI debug builds):

   ```
   F7:CD:34:B5:99:F7:1B:6C:91:56:8E:E8:82:CB:E9:52:24:F1:22:EF
   ```

   Verify it yourself with:

   ```bash
   keytool -list -v -keystore keystore/streamtube-debug.jks \
     -alias androiddebugkey -storepass android | grep SHA1
   ```

   For a release build, create your own keystore and add a second Android OAuth
   client with its SHA-1. The committed debug key is public and must not be used
   to sign releases.

No client ID needs to be pasted into the source: Android OAuth clients are
matched by package name and signing certificate. Google may require app
verification before the read-only YouTube scope is granted to non-test users.

## Build

Requirements: JDK 17 and the Android SDK (platform 35, build-tools 35).

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

CI builds every push and uploads the debug APK as an artifact. See
[`.github/workflows/android.yml`](.github/workflows/android.yml).

The same APK installs on phones, tablets and Android TV. On TV it appears in the
leanback launcher and is navigated with the remote's D-pad.

## Troubleshooting

### "Sign in to confirm you're not a bot" / `LOGIN_REQUIRED`

YouTube ties this check to the network address, not to the app. It commonly
appears on VPNs, proxies, datacenter IPs and after a burst of requests, and it
is usually temporary.

- Sign in to YouTube in Settings → **YouTube playback login**. Playback then
  carries your account instead of guest traffic, which is what gets around most
  of these checks. You can sign in inside the app, or paste the cookies of a
  browser where you are signed in.
- Turn off any VPN or proxy and retry.
- Switch between Wi-Fi and mobile data.
- Stop retrying for a while; repeated attempts can keep the block active.
- The app sends Web `poToken`s minted by NewPipeExtractor's BotGuard
  implementation, which helps but cannot fix an address YouTube has blocked.

No client can bypass an IP-level block anonymously — SmartTube has the same
limit and its users also switch VPN endpoints. Signing in and changing the
exit IP are the two levers that actually work.

## Status

This is an independent hobby project, not affiliated with YouTube or Google.
YouTube changes its internals often; extraction can break until the upstream
extractor is updated.

## Credits

- [Stream Tube Desktop](https://github.com/Avaneesh-Inamdar/Stream-Tube-Desktop)
  by Avaneesh Inamdar (MIT) for the product and UX inspiration
- [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0)
- [Media3](https://github.com/androidx/media)
- [SponsorBlock](https://sponsor.ajay.app), [DeArrow](https://dearrow.ajay.app),
  [Return YouTube Dislike](https://returnyoutubedislike.com)

## License

GPL-3.0-or-later. NewPipeExtractor is GPL-3.0, so the combined application is
GPL-3.0 too.
