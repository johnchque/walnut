# Music Player v1 Plan

As of 2026-10-23.

Goal: a minimal first version that scans device music through MediaStore, lists the songs, and plays them in the background with notification controls. Track switching speed is the top priority.

## Current project state

The project is a fresh Android Studio Compose template.

- **Build:** AGP 9.4.1 with built-in Kotlin, which is why there's no `kotlin-android` plugin. Gradle 9.6, `minSdk 36`, `compileSdk`/`targetSdk 37`, Java 11 target.
- **Dependencies:** the version catalog exists, but `core-ktx 1.10.1`, `lifecycle 2.6.1` and `activity-compose 1.8.0` are old template defaults. There's no Media3, Room or KSP yet.
- **Code:** one `MainActivity` showing "Hello Android" and an empty manifest.
- **Version control:** the project isn't a git repository yet.

The project targets SDK 37 (Android 17), not 36. `minSdk 36` still makes Android 16 the lowest supported version.

## What the docs say

| Topic | Finding |
| --- | --- |
| [Media3](https://developer.android.com/jetpack/androidx/releases/media3) | Latest stable is **1.11.1** (Sep 10, 2026). 1.12.0-alpha01 came out Oct 21, so stay on stable. In 1.11, `MediaSession` methods post to the app's main thread, and getters throw if called from another thread. Fixes for `ForegroundServiceStartNotAllowedException` in the notification code landed in 1.10–1.11. |
| [Room](https://developer.android.com/jetpack/androidx/releases/room) | **2.8.5** stable. Use KSP 2.3.x, the first line that supports AGP 9 with built-in Kotlin; kapt doesn't work with built-in Kotlin ([AGP 9 guide](https://developer.android.com/agents/skills/build-system/agp/agp-9-upgrade/references/ksp-kapt)). The `androidx.room` Gradle plugin needs a `schemaDirectory`. |
| Audio permission | `READ_MEDIA_AUDIO`, requested at runtime. |
| [Foreground service](https://developer.android.com/media/media3/session/background-playback) | Needs `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK`. The service needs `foregroundServiceType="mediaPlayback"`, `exported="true"` and the `androidx.media3.session.MediaSessionService` intent filter. |
| Notifications | Media-session notifications are exempt from `POST_NOTIFICATIONS` (from prior knowledge, not the pages linked here), so v1 doesn't need to ask for it. Media3's default notification provider builds the notification. |
| [Android 16 changes](https://developer.android.com/about/versions/16/behavior-changes-16) | Edge-to-edge can't be turned off, and `onBackPressed` isn't called (use `BackHandler`). `MediaStore.getVersion()` now differs per app, so only compare it for equality, never parse it. |
| [Preloading](https://developer.android.com/media/media3/exoplayer/preloading-media) | `ExoPlayer.Builder.setPreloadConfiguration(...)` preloads the next items in the player's own playlist, which is what v1 needs. `DefaultPreloadManager` is built for feeds and carousels with several players. |

## How track switching stays fast

> v1 status (2026-10-23): only the first and third points are built (one player for the whole session, and light `MediaItem`s). Preloading, the `seekTo` shortcut and the timing log were deferred; see **Later: switching speed**.

- **One player for the whole session.** A single `ExoPlayer` lives inside `PlaybackService`. We never create, release or re-prepare a player per track.
- **The song list is the queue.** Tapping a song when the queue already matches the list just calls `seekTo(index, 0)`, a jump inside an already-prepared playlist. We only call `setMediaItems(list, index, 0)` when the list itself changes, which costs more because the whole list crosses process boundaries.
- **Light `MediaItem`s.** Each item carries only an ID, the `content://` URI, title, artist and an artwork URI. No embedded artwork bytes, so queue updates stay cheap with 10k+ songs.
- **Preload the next track.** `setPreloadConfiguration` keeps the next track decoded and ready, so next/previous and track-to-track transitions are near-instant. ExoPlayer playlists are gapless by default.
- **Measure before tuning.** Log the time from tap to `isPlaying = true` in milliseconds. Changes to `LoadControl` buffering or experimental options like `enablePerStreamMediaProgression()` wait until there are real numbers.

## Package layout (single `:app` module)

```
com.johnchque.musicplayer
├── MusicPlayerApp.kt            // Application + simple AppContainer (manual DI)
├── core/
│   ├── database/AppDatabase.kt
│   ├── permissions/
│   └── ui/theme/                // existing theme moves here
└── feature/
    ├── library/
    │   ├── data/   LibraryScanner, MediaStoreScanner, SongMapper, SongEntity, SongDao,
    │   │           PrefsLibrarySyncState, LibraryRepository
    │   ├── domain/ Song
    │   └── ui/     LibraryViewModel, SongListScreen
    └── playback/
        ├── service/ PlaybackService (MediaSessionService + ExoPlayer)
        ├── data/    PlayerConnection (MediaController → StateFlow), MediaItems
        └── ui/      MiniPlayer
```

v1 uses a small hand-written dependency container instead of Hilt: one less KSP processor and faster builds. Hilt can come later.

## Milestones

Each milestone ends with a check you can run.

### M0 – Build setup
- [x] Run `git init` (the repo already existed with an initial commit).
- [x] Update the stale libraries in the version catalog.
- [x] Add Media3 (`exoplayer`, `session`), Room (`runtime`, `ktx`, `compiler`), the KSP and Room plugins, `kotlinx-coroutines-guava` (to `await()` the `MediaController` future) and `lifecycle-viewmodel-compose`.
- [x] Raise the Java target to 17.
- **Check:** `./gradlew assembleDebug testDebugUnitTest` passes. ✅ 2026-10-23

Versions used: Media3 1.11.1, Room 2.8.5, KSP 2.3.12, Compose BOM 2026.09.00, core-ktx 1.19.1, lifecycle 2.11.0, activity-compose 1.13.0, coroutines 1.10.2. The build uses Kotlin Gradle plugin 2.2.10, bundled with AGP 9.4.1. Coroutines stays on 1.10.2 to match it: 1.11.0 is the latest, but it may not work with Kotlin 2.2.

No Java is on PATH. To build from a terminal, set `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`.

### M1 – Permission and MediaStore scan, shown straight from memory
- [x] Request `READ_MEDIA_AUDIO`, with a "grant access" screen if it's denied.
- [x] Query `MediaStore.Audio.Media` with `IS_MUSIC != 0` on a background thread and map rows to `Song`.
- [x] Show the songs in a `LazyColumn` with stable keys.
- **Check:** a unit test for the row-to-`Song` mapper. On a device, the song count matches `adb shell content query --uri content://media/external/audio/media --projection _id`. ✅ 2026-10-23: `SongMapperTest` and `DurationFormatTest` pass. On an API 36 emulator with 3 test tracks, the app lists the same 3 rows as MediaStore. Allow, deny and grant-from-Settings all behave correctly.

### M2 – Room library cache
- [x] `SongEntity` uses the MediaStore ID as its primary key.
- [x] Syncing runs in one transaction: insert or update what's present, delete what's missing. Skip it when `MediaStore.getVersion()` and `getGeneration()` haven't changed.
- [x] The UI reads from a Room `Flow`, so the list appears instantly on later launches.
- **Check:** an instrumented DAO test on an in-memory database, and a unit test of the sync logic with a fake scanner. ✅ 2026-10-23: `SongDaoTest` (3 tests, including deleting 2,500 rows in chunks) and `LibraryRepositoryTest` (4 tests) pass. On the emulator, a cold relaunch shows the cached list, and adding or deleting a file shows up after the app resumes.

How it works: the fingerprint is `getVersion()` plus `getGeneration()` for each external volume, saved in SharedPreferences after each successful sync. The app syncs on every resume; when the fingerprint is unchanged, it skips the scan. Deletions run in chunks of 900 IDs to stay under SQLite's limit on bound variables.

### M3 – Background playback and notification
- [x] `PlaybackService` holds the `ExoPlayer` and `MediaSession`, with audio focus handling on (`setAudioAttributes(..., true)`) and `setHandleAudioBecomingNoisy(true)` (pause when headphones are unplugged).
- [x] Add the manifest permissions and the `<service>` entry.
- [x] `PlayerConnection` wraps the `MediaController`. Tapping a song plays it.
- [x] Decide what happens when the app is swiped away: stop if paused, keep playing if playing.
- **Check:** playback continues after leaving the app. The notification and lock screen controls work. `adb shell dumpsys media_session` shows the session. Unplugging headphones pauses playback. ✅ 2026-10-23, with two gaps:
    - Verified on the API 36 emulator:
        - The service runs in the foreground with the `mediaPlayback` type, and the session reports `PLAYING` with the right metadata.
        - The app holds audio focus as `USAGE_MEDIA`/`CONTENT_TYPE_MUSIC`.
        - The shade's play, pause, previous and next buttons all work, without the `POST_NOTIFICATIONS` permission.
        - Swiping away while playing keeps the music going. Swiping away while paused stops the service and removes the notification.
    - **Not verified:** lock screen controls (the emulator has no screen lock) and pausing on headphone unplug (no headset on the emulator). Check both on a real device.

Implementation notes:
- `onTaskRemoved` uses the stable check from the Media3 docs (`playWhenReady`, item count, `STATE_ENDED`). `isPlaybackOngoing()` and `pauseAllPlayersAndStopSelf()` are `@UnstableApi`, and lint fails on them.
- `onAddMediaItems` rebuilds the `content://` URI from the media ID whenever an item arrives without one. This also covers external controllers.
- `PlayerConnection` connects in `MainActivity.onStart` and releases in `onStop`.

### M4 – Mini-player
Scope changed on 2026-10-23: v1 uses Media3's default playback settings, with no latency tuning. The tuning items moved to **Later: switching speed** below.

- [x] Add a mini-player with play/pause, next and previous.
- **Check:** ✅ 2026-10-23:
    - `MiniPlayerTest` (4 Compose UI tests) passes. It covers: hidden when nothing is loaded, showing the song with a pause button while playing, each button calling its action, and Next disabled on the last song.
    - On the emulator, pause, play, next and previous all changed the session state as expected. The list highlight followed the current song, and Next was disabled on the last song.

Implementation notes:
- `PlayerConnection` now publishes the title, artist and whether there's a next song, and has `togglePlayPause`, `skipToNext` and `skipToPrevious`. All of them use stable `Player` methods.
- The play/pause icon follows `playWhenReady` (excluding the idle and ended states), not `isPlaying`, so it doesn't flicker while buffering.
- The icons are four small vector drawables, so the large material-icons-extended library isn't needed.

### Later: switching speed
Not in v1; revisit when switching speed needs work.
- Preloading upcoming items (`ExoPlayer.Builder.setPreloadConfiguration`). Check whether it's `@UnstableApi` first, since the project uses stable APIs only.
- Tapping a song in an unchanged queue calls `seekTo(index, 0)` instead of `setMediaItems`.
- Log the time from tap to playing, then set a time budget from the measured baseline.

### Not in v1
Album, artist and folder screens; artwork loading; playback resumption (`MediaButtonReceiver`); search; equalizer; tag editing; `DefaultPreloadManager`.

## Decisions
1. Keep `targetSdk 37`: **yes** (decided 2026-10-23).
2. Hand-written dependency container instead of Hilt for v1: **yes** (decided 2026-10-23).

## Sources
- [Media3 release notes](https://developer.android.com/jetpack/androidx/releases/media3)
- [Media3 background playback](https://developer.android.com/media/media3/session/background-playback)
- [Media3 preloading](https://developer.android.com/media/media3/exoplayer/preloading-media)
- [Room release notes](https://developer.android.com/jetpack/androidx/releases/room)
- [Android 16 behavior changes (targeting 16)](https://developer.android.com/about/versions/16/behavior-changes-16)
- [Android 16 behavior changes (all apps)](https://developer.android.com/about/versions/16/behavior-changes-all)
- [AGP 9: KSP and kapt](https://developer.android.com/agents/skills/build-system/agp/agp-9-upgrade/references/ksp-kapt)
- [KSP 2.3.1 release note (Kotlin Slack)](https://slack-chats.kotlinlang.org/t/32685364/hi-all-https-github-com-google-ksp-releases-tag-2-3-1-ksp-ve)
