# Walnut

[![Unit tests](https://github.com/johnchque/walnut/actions/workflows/unit-tests.yml/badge.svg)](https://github.com/johnchque/walnut/actions/workflows/unit-tests.yml)

A fast, offline music player for Android, inspired by BlackPlayer EX. It plays the music already on your phone, with no account, no streaming and no tracking. Above all it's built so that switching songs feels instant.

Written in Kotlin with Jetpack Compose and Media3, for Android 12 and newer.

## Features

- **Library:** your music, sorted by artist or by song. Swipe between the two lists or tap their tabs; the app opens on Artists.
- **Artist pages:** the artist's albums as cards, then every song grouped by album, in disc and track order.
- **Album pages:** the cover, year, song count and length, then the tracks, with "Disc 1" and "Disc 2" headings on multi-disc albums and each song's artist on compilations.
- **Fast scrolling:** a draggable handle on the Artists list jumps through long libraries.
- **Player:** a mini-player at the bottom that slides up into a full Now Playing screen with the album cover, a seek bar, shuffle and repeat. Its background is made from the cover's colors.
- **Queue:** slide up from the bottom of Now Playing to see what's playing next. Drag songs by their handle to reorder them, or tap one to play it. Shuffle reorders the queue itself, so the queue always shows exactly what plays next.
- **Background playback:** controls in the notification and on the lock screen, and support for headphone and Bluetooth buttons. Playback pauses when headphones are unplugged.
- **Picks up where you left off:** the queue and position are saved, so after a restart, or after Android closes the app, play continues from the same spot. Media buttons and Bluetooth can resume it too.
- **Home-screen widget:** the current song with previous, play/pause and next buttons, on a transparent background that adapts its text color to your wallpaper.
- **Library sync:** new or removed music is picked up automatically and cheaply (only when Android reports audio changes). Pull down on the Songs list to rescan.
- **Adaptive icon:** a record on walnut that takes your launcher's shape (Pixel, Samsung and others), with a separate version for themed icons.

## Requirements

- A device or emulator running Android 12 or newer (minimum SDK 31).
- Music files on the device (MP3, FLAC, AAC, Ogg and other formats Android's media scanner indexes).
- The app asks for one permission to read your library: **Music and audio** (`READ_MEDIA_AUDIO`) on Android 13 and newer, or storage access (`READ_EXTERNAL_STORAGE`) on Android 12.

> [!NOTE]
> The app has only been tested on Android 16. It should work on Android 12 to 15, since lint finds no newer APIs used without a version check, but the Android 12 storage permission and other behavior on those versions haven't been tried on a device yet.

## Building

1. Install a recent [Android Studio](https://developer.android.com/studio) with the API 37 SDK platform, which the app compiles against.
2. Clone the repository and open it in Android Studio, or build from a terminal:

   ```sh
   ./gradlew :app:assembleDebug    # build
   ./gradlew :app:installDebug     # build and install on a connected device
   ```

   Gradle runs on JDK 25 (set in `gradle/gradle-daemon-jvm.properties`). Android Studio's bundled JDK is 25, and from a terminal Gradle downloads it on the first build if your JDK is a different version. To use Studio's JDK from a terminal on macOS:

   ```sh
   export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
   ```

### Tests

```sh
./gradlew :app:testDebugUnitTest              # unit tests
./gradlew :app:connectedDebugAndroidTest      # instrumented tests (needs a device or emulator)
```

The instrumented tests uninstall the app when they finish, which also removes a placed home-screen widget. To keep the app installed:

```sh
./gradlew :app:connectedDebugAndroidTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
```

GitHub Actions runs the unit tests on every push to `main` and on every pull request.

## How it's built

| Area | Technology |
|---|---|
| UI | Jetpack Compose with Material 3; Navigation 3 for screens |
| Playback | Media3 ExoPlayer in a `MediaSessionService`; the UI talks to it through a `MediaController` |
| Library | Read from Android's MediaStore and cached in Room, so the app opens straight to your music |
| Album art | Android's own MediaStore thumbnails, cached in memory (no image library) |
| Widget | A classic `AppWidgetProvider` with RemoteViews, updated by the playback service only when something changes |
| Dependency injection | A small hand-written container (no Hilt) |

The project is one `:app` module organized by feature (`library`, `playback`, `widget`) and by layer (`data`, `domain`, `ui`), with dependencies in a version catalog (`gradle/libs.versions.toml`).

A few principles run through the code:

- **Fast song switching:** taps on the same list reuse the loaded queue and seek; a new list starts the tapped song first and loads the rest once it's playing.
- **Stable APIs only:** no experimental or unstable AndroidX/Media3 APIs, with two documented exceptions (Material 3's `BottomSheetScaffold` and Media3's playback resumption callback).
- **Small and light:** no third-party libraries beyond AndroidX, Media3 and Kotlin's own.

## Project docs

- [`docs/PLAN.md`](docs/PLAN.md): the plan and build log, with each milestone, the decisions behind it and the measurements taken along the way.
- [`docs/REVIEW.md`](docs/REVIEW.md): a review of the codebase against Google's Android and Media3 guidelines, with what was fixed and what was left, and why.

## Developer scripts

These are in `scripts/` and need `adb`; `test-library.sh` also needs `ffmpeg`.

| Script | What it does |
|---|---|
| `test-library.sh push [count]` | Adds a large synthetic library (default 5,000 songs) to a device, for performance testing |
| `test-library.sh artists [count]` | Adds tagged songs by many artists (default 300), for testing the Artists list |
| `test-library.sh remove` | Removes both test libraries |
| `measure-switching.sh` | Measures how long song switches take |
| `measure-tab-swipes.sh` | Measures frame times while swiping between the library tabs |
| `measure-artist-transitions.sh` | Measures frame times while opening and closing artist pages |

## Roadmap

Planned next, roughly in order:

- Album art in the lists, and images for artists
- Albums and Folders tabs
- Search
- Screen readers announcing which song is playing
- A Now Playing layout that fits landscape
- A Baseline Profile, and speed measurements on real devices

See the [status table in `docs/PLAN.md`](docs/PLAN.md#status) for details.

## License

Copyright (C) 2026 John Gustavo Choque Condori

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [`LICENSE`](LICENSE) for the full text.
