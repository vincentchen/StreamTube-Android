# StreamTube for Android

[![Android CI](https://github.com/vincentchen/StreamTube-Android/actions/workflows/android.yml/badge.svg)](https://github.com/vincentchen/StreamTube-Android/actions/workflows/android.yml)

A native Android YouTube client inspired by
[Stream Tube Desktop](https://github.com/Avaneesh-Inamdar/Stream-Tube-Desktop).

No ads, no tracking, no account required: browse, search, subscribe locally and
watch through a native player with **SponsorBlock**, **DeArrow** and
**Return YouTube Dislike** built in.

> Early alpha. Built for phones, tested through GitHub Actions.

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
- **History and Watch later** stored on device
- **Channel pages** with videos, shorts, live streams and playlists
- **Comments** with pagination
- **Material 3** UI with dark, light and system themes

## How it works

- Video metadata, streams, channels and comments come from
  [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor).
- Search, suggestions and Shorts come from YouTube's InnerTube web API.
- Playback is Media3/ExoPlayer. Separate video and audio streams are merged
  on the fly; HLS is used as a fallback.
- Subscriptions are local. The latest-uploads feed is built from YouTube's
  public RSS feeds, so no Google account is needed.

## Build

Requirements: JDK 17 and the Android SDK (platform 35, build-tools 35).

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

CI builds every push and uploads the debug APK as an artifact. See
[`.github/workflows/android.yml`](.github/workflows/android.yml).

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
