# Walnut: Plan and Build Log

Started 2026-10-23. Last updated 2026-12-23.

**Goal:** a fast, minimal offline music player. It scans the device's music through MediaStore, lists it, and plays it in the background with notification controls. How quickly songs switch is the top priority.

This file is both the plan and a record of how each part was built and checked. Each milestone keeps the notes from when it was done. Where something changed later, a dated note says so in place. For the follow-up review against Google's guidelines, see [`REVIEW.md`](REVIEW.md).

## Status

| Area | State |
|---|---|
| M0–M4: build setup, library scan, Room cache, background playback, mini-player | ✅ Done |
| M5: switching speed | ✅ Done (emulator numbers; real-device numbers still to record) |
| M6: Now Playing | ✅ Done (landscape layout still open) |
| M7: remember the queue, resume playback | ✅ Done |
| Home-screen widget, play queue, app icon | ✅ Done |
| M8: browse | Artists tab, artist and album pages done; Albums and Folders tabs open |
| M9: artwork and search | Art in the player done; art in lists and search open |
| M10: release build and performance | R8 on; Baseline Profile and real-device checks open |

## Starting point (2026-10-23)

The project started as a fresh Android Studio Compose template:

- **Build:** AGP 9.4.1 with built-in Kotlin, which is why there's no `kotlin-android` plugin. Gradle 9.6, `minSdk 36`, `compileSdk`/`targetSdk 37` (Android 17), Java 11 target.
- **Dependencies:** a version catalog with old template defaults (`core-ktx 1.10.1`, `lifecycle 2.6.1`, `activity-compose 1.8.0`), and no Media3, Room or KSP.
- **Code:** one `MainActivity` showing "Hello Android", and an empty manifest.

M0 raised the Java target to 17, and `minSdk` was later lowered to 31, Android 12 ([decision 6](#decisions)).

## What the docs say

| Topic | Finding |
| --- | --- |
| [Media3](https://developer.android.com/jetpack/androidx/releases/media3) | Latest stable is **1.11.1** (Sep 10, 2026). 1.12.0-alpha01 came out Oct 21, so stay on stable. In 1.11, `MediaSession` methods post to the app's main thread, and getters throw if called from another thread. Fixes for `ForegroundServiceStartNotAllowedException` in the notification code landed in 1.10–1.11. |
| [Room](https://developer.android.com/jetpack/androidx/releases/room) | **2.8.5** stable. Use KSP 2.3.x, the first line that supports AGP 9 with built-in Kotlin; kapt doesn't work with built-in Kotlin ([AGP 9 guide](https://developer.android.com/agents/skills/build-system/agp/agp-9-upgrade/references/ksp-kapt)). The `androidx.room` Gradle plugin needs a `schemaDirectory`. |
| Audio permission | `READ_MEDIA_AUDIO`, requested at runtime. |
| [Foreground service](https://developer.android.com/media/media3/session/background-playback) | Needs `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK`. The service needs `foregroundServiceType="mediaPlayback"`, `exported="true"` and the `androidx.media3.session.MediaSessionService` intent filter. |
| Notifications | Media-session notifications are exempt from `POST_NOTIFICATIONS` (from prior knowledge, not the pages linked here), so v1 doesn't need to ask for it. Media3's default notification provider builds the notification. |
| [Android 16 changes](https://developer.android.com/about/versions/16/behavior-changes-16) | Edge-to-edge can't be turned off, and `onBackPressed` isn't called (use `BackHandler`). `MediaStore.getVersion()` now differs per app, so only compare it for equality, never parse it. |
| [Preloading](https://developer.android.com/media/media3/exoplayer/preloading-media) | `ExoPlayer.Builder.setPreloadConfiguration(...)` preloads the next items in the player's own playlist, which is what v1 would need, but it's `@UnstableApi`, so it isn't used (see M5). `DefaultPreloadManager` is built for feeds and carousels with several players. |

## How track switching stays fast

> Status (2026-10-24): one player, light `MediaItem`s and the `seekTo` shortcut are built, and a new queue starts its first song before the rest is added (M5). Preloading isn't used because its APIs are `@UnstableApi`.

- **One player for the whole session.** A single `ExoPlayer` lives inside `PlaybackService`. We never create, release or re-prepare a player per track.
- **The song list is the queue.** Tapping a song when the queue already matches the list just calls `seekTo(index, 0)`, a jump inside an already-prepared playlist. We only call `setMediaItems(list, index, 0)` when the list itself changes, which costs more because the whole list crosses process boundaries.
- **Light `MediaItem`s.** Each item carries only an ID, the `content://` URI, title, artist and an artwork URI. No embedded artwork bytes, so queue updates stay cheap with 10k+ songs.
- **Gapless playlists.** ExoPlayer plays playlist items back to back with no gap by default. Preloading the next track with `setPreloadConfiguration` was planned too, but dropped because it's `@UnstableApi`.
- **Measure before tuning.** Log the time from tap to `isPlaying = true` in milliseconds. Changes to `LoadControl` buffering or experimental options like `enablePerStreamMediaProgression()` wait until there are real numbers.

## Package layout (single `:app` module)

As of 2026-12-23. The package is still `com.johnchque.musicplayer` from before the app was named Walnut.

```
com.johnchque.musicplayer
├── MusicPlayerApp.kt, MainActivity.kt, AppRoot.kt
├── core/
│   ├── database/     AppDatabase (Room, schema in app/schemas/)
│   ├── di/           AppContainer (hand-written dependency container)
│   ├── media/        MediaStore URIs
│   ├── permissions/  AudioPermission
│   └── ui/           AlbumArt, FastScrollbar, ScreenHeader, ScreenTransitions, theme/
└── feature/
    ├── library/
    │   ├── data/     MediaStoreScanner, SongDao, LibraryRepository, sync state
    │   ├── domain/   Song, Artist, ArtistDetail, AlbumDetail
    │   └── ui/       LibraryScreen, SongListScreen, ArtistScreen, AlbumScreen, LibraryViewModel
    ├── playback/
    │   ├── service/  PlaybackService (MediaSessionService + ExoPlayer), PlaybackStateSaver
    │   ├── data/     PlayerConnection (MediaController → StateFlow), queue and timing helpers
    │   └── ui/       PlayerSheet, MiniPlayer, NowPlayingScreen, QueueList, SeekBar
    └── widget/       PlayerWidgetProvider, PlayerWidget, PlayerWidgetUpdater
```

A small hand-written dependency container replaces Hilt: one less KSP processor and faster builds.

## Milestones

Each milestone ends with a check you can run.

### M0 – Build setup
- [x] Update the stale libraries in the version catalog.
- [x] Add Media3 (`exoplayer`, `session`), Room (`runtime`, `ktx`, `compiler`), the KSP and Room plugins, `kotlinx-coroutines-guava` (to `await()` the `MediaController` future) and `lifecycle-viewmodel-compose`.
- [x] Raise the Java target to 17.
- **Check:** `./gradlew assembleDebug testDebugUnitTest` passes. ✅ 2026-10-23

Versions used: Media3 1.11.1, Room 2.8.5, KSP 2.3.12, Compose BOM 2026.09.00, core-ktx 1.19.1, lifecycle 2.11.0, activity-compose 1.13.0, coroutines 1.10.2. The build uses Kotlin Gradle plugin 2.2.10, bundled with AGP 9.4.1. Coroutines stays on 1.10.2 to match it: 1.11.0 is the latest, but it may not work with Kotlin 2.2. To build from a terminal, see the README's [Building](../README.md#building) section.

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

#### M2 follow-up – cheap automatic sync, plus pull-to-refresh (2026-10-24)
The old fingerprint used MediaStore's volume-wide generation, which moves on **any** media change. On the emulator, adding one photo moved it (73707 → 73722) while the music files' highest generation stayed at 73671, so every photo or screenshot triggered a full rescan and rewrote every row.
- **Audio-only fingerprint** (`MediaStoreScanner.fingerprint`, now `suspend` and off the main thread): per external volume, the highest `generation_modified` among music files plus their count (deletions don't move the generation), with MediaStore's version and the schema tag.
- **Write only what changed:** `libraryChanges` compares the cache with the scan, and `SongDao.applyChanges` writes only the rows that differ, in one transaction. With no changes nothing is written, so Room doesn't re-query and the lists don't rebuild.
- **Pull-to-refresh on the Songs page** (Material 3 `PullToRefreshBox`, stable) forces a rescan regardless of the fingerprint. The empty library is scrollable so the pull still works there.
- **Logging:** debug builds log each outcome under the `LibrarySync` tag, for example `Sync: Skipped in 20 ms`.
- **Checks:** ✅
    - `LibraryChangesTest` (2) and `LibraryRepositoryTest` (+3: a rescan with no changes writes nothing, a forced sync rescans, the counts are right).
    - `SongDaoTest.applyChanges…` (2, including 2,500 deletes in chunks).
    - `LibraryScreenTest` (pulling down refreshes).
    - On the emulator:

    | Case | Result |
    |---|---|
    | Resume, nothing changed | skipped (20 ms) |
    | Photo added | skipped (31 ms) |
    | Song added | added 1 (52 ms) |
    | Song deleted | removed 1 (7 ms) |
    | Pull-to-refresh | scanned, nothing written (4 ms) |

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
- `onTaskRemoved` used the stable check from the Media3 docs (`playWhenReady`, item count, `STATE_ENDED`). `isPlaybackOngoing()` and `pauseAllPlayersAndStopSelf()` are `@UnstableApi`, and lint fails on them. **Changed 2026-11-28:** the override was removed in favor of Media3's default ([review item 4](REVIEW.md#4-the-custom-ontaskremoved-repeats-media3s-default)).
- `onAddMediaItems` rebuilds the `content://` URI from the media ID whenever an item arrives without one. This also covers external controllers.
- `PlayerConnection` connects in `MainActivity.onStart` and releases in `onStop`.

### M4 – Mini-player
Scope changed on 2026-10-23: v1 uses Media3's default playback settings, with no latency tuning. The tuning items moved to M5.

- [x] Add a mini-player with play/pause, next and previous.
- **Check:** ✅ 2026-10-23:
    - `MiniPlayerTest` (4 Compose UI tests) passes. It covers: hidden when nothing is loaded, showing the song with a pause button while playing, each button calling its action, and Next disabled on the last song.
    - On the emulator, pause, play, next and previous all changed the session state as expected. The list highlight followed the current song, and Next was disabled on the last song.

Implementation notes:
- `PlayerConnection` now publishes the title, artist and whether there's a next song, and has `togglePlayPause`, `skipToNext` and `skipToPrevious`. All of them use stable `Player` methods.
- The play/pause icon follows `playWhenReady` (excluding the idle and ended states), not `isPlaying`, so it doesn't flicker while buffering.
- The icons are four small vector drawables, so the large material-icons-extended library isn't needed.

**M5 onward** was proposed on 2026-10-23. Switching speed comes first because it's the app's most important quality: a baseline measured now protects every later milestone from slowing it down. Each milestone still ends with a check you can run. Use stable APIs only; check for `@UnstableApi` before adopting anything new.

### M5 – Switching speed: measure, then optimize
Done 2026-10-24 on the API 36 emulator (debug build). Real-device numbers are still to be recorded with the same scripts.

- [x] Log the time from a tap (or next/previous) to `isPlaying = true`, in debug builds only. `SwitchTimer` logs under the `SwitchTiming` tag and adds `Switch:<kind>` async slices for Perfetto.
- [x] Add a script that generates a large test library: `scripts/test-library.sh push [count]` / `remove`.
- [x] Measure tapping a song, next and previous, with a 5,000-song queue: `scripts/measure-switching.sh [rounds]`.
- [x] Optimize only what the baseline shows is slow:
    - Tapping a song in an unchanged queue uses `seekTo(index, 0)` instead of `setMediaItems` (`isSameQueue`).
    - A new queue starts the tapped song alone and adds the other songs only once it's playing, with the `MediaItem`s built off the main thread.
    - Preloading was **not** done: `ExoPlayer.setPreloadConfiguration` and `PreloadConfiguration` are `@UnstableApi`, and so is `setLoadControl`.
- **Check:** ✅ numbers and budget below. `QueueMatchTest` (6) covers when the queue is reused instead of resent, and `SwitchTimerTest` (7) covers the timer. On the emulator, the queue is complete and in order after a new-queue tap (5,003 items; next and previous go to the neighbors). Two quick taps on a new queue end on the second song with the full queue.

Results (ms, average of the runs; the first tap after launch builds a new queue):

| Action | Baseline, 5,003 songs | After, 5,003 songs | After, 13 songs |
|---|---|---|---|
| First tap (new queue) | 1,179 | 214 | 226 |
| Tap, unchanged queue | 455 (313–526) | 104 (62–178) | 81 (62–111) |
| Next | 67 | 69 | 74 |
| Previous | 89 | 51 | 49 |

Why the old taps were slow: every tap rebuilt and sent the whole queue. The `MediaController` and `MediaSession` share the app's main thread, so even a reordered "play first" still waited behind building and sending the 5,003 items. Switch times no longer depend on queue size.

**Budget** (emulator, debug build; check again on the release build in M10): first tap ≤ 300 ms, tap ≤ 150 ms average, next/previous ≤ 100 ms average. Rerun `scripts/measure-switching.sh` after any change to playback or queue code.

Options to go further (not done):
- Preloading the next item would cut next/previous further, but needs an `@UnstableApi` opt-in, which would be a new exception to [decision 3](#decisions).
- A Perfetto trace of the `Switch:*` slices would show how the remaining ~70–100 ms splits between the session round trip, `prepare` and audio output start.

### M6 – Now Playing screen
Done 2026-10-24, before M5.

- [x] Tapping the mini-player opens a full-screen player: title, artist, album, seek bar, elapsed and remaining time.
- [x] Shuffle and repeat (off / all / one) using the stable `Player` methods.
- [x] Close with back or a swipe down. This uses `PredictiveBackHandler`, which also covers the back button and back gestures without previews.
- **Check:** ✅ 2026-10-24:
    - Tests pass:
        - `NowPlayingScreenTest` (5): details, times, every control, and the shuffle and repeat states for accessibility.
        - `PlayerSheetTest` (4): starts collapsed, tap opens, swipe down closes, swipe up opens, back closes.
        - `MiniPlayerTest` (4), now including "tap opens".
        - `RepeatModeTest` (3 unit tests).
    - On the emulator: tap and drag-up open the panel, and drag-down, the back key and the edge back gesture close it. A held back gesture shows the shrink preview, and cancelling restores the panel. Tapping mid-way on the seek bar seeks to 47.5 s of a 95 s song. Shuffle and repeat-one show as active.

How it's built (`feature/playback/ui/PlayerSheet.kt`, `AppRoot.kt`):
- **The panel:** one full-height panel moved with `AnchoredDraggableState` between two positions, collapsed (only the mini-player strip shows) and expanded. These APIs are stable in Compose Foundation 1.12. Material 3's `BottomSheetScaffold` and `SheetState` are `@ExperimentalMaterial3Api`, so they weren't used.
- **The fade:** the mini-player fades out over the first quarter of the drag, then the full player fades in. The drag position is read only during layout and drawing (`offset {}` and `graphicsLayer {}`), so dragging doesn't recompose. Two `derivedStateOf` flags decide which layer exists. They're keyed on the collapsed offset, which changes when the window insets arrive; an unkeyed version kept a stale offset and left the full player composed while collapsed, and a test caught it.
- **Less work while collapsed:** the full player, including its 200 ms position polling, only exists while the panel is at least partly open, and polling stops in the background (`collectAsStateWithLifecycle`).
- **Back gesture:** `PredictiveBackHandler` scales the panel down to 90% with rounded corners while the gesture is held, then animates it closed.
- **Accessibility:** the song list behind is hidden from accessibility services while the panel is open (`clearAndSetSemantics`). There's a "Close Now Playing" button, and the mini-player has a "tap to open" label. Shuffle is a toggle that reports on/off, and repeat reports its mode.
- **Saved state:** whether the panel is open survives rotation and process death (`rememberSaveable` with `AnchoredDraggableState.Saver()`).
- **Shared code:** `formatDuration` moved to `core/ui` so the song list and Now Playing both use it.
- **Media3 behavior:** with repeat set to "one", Next is disabled on the last song of the play order, including the shuffled order. That's Media3's documented behavior for `hasNextMediaItem()`.

#### M6 follow-up – Material bottom sheet (2026-10-24)
The custom panel was replaced with Material 3's `BottomSheetScaffold` (decision 4).
- `PlayerSheetScaffold` wraps it. Collapsed, it shows only the mini-player above the navigation bar. There's no drag handle (`sheetDragHandle = null`): the mini-player is the part you drag or tap. Open, it stops just below the status bar. Its corners are square (`sheetShape = RectangleShape`), so the mini-player sits flush like a bottom bar. It spans the full width (`sheetMaxWidth = Dp.Unspecified`; the default caps sheets at 640 dp) and can't be dragged before anything plays.
- **Kept from M6:**
    - The mini-player/Now Playing fade, read while drawing.
    - Now Playing only exists while the sheet is at least partly open.
    - The library is hidden from accessibility while the sheet is open.
    - The sheet resets to collapsed when playback goes away.
- **Back:** closes the sheet through `BackHandler`. Material's standard sheet has no predictive back preview, so the shrink effect from the custom panel was gone. **Changed 2026-11-28:** both sheets have a predictive back animation again ([review item 11](REVIEW.md#11-closing-the-player-or-queue-with-back-has-no-predictive-animation)).
- **Accessibility:** opening is the mini-player's "Open Now Playing" click action and closing is Now Playing's "Close Now Playing" button, since there's no drag handle and so none of its built-in actions.
- **Checks:** `PlayerSheetTest` (6): starts collapsed, out of view before playback, tap opens, swipe down closes, swipe up opens, back closes, library hidden while open. On the emulator, drag up, drag down, the back key and the edge back gesture all work, and back when collapsed leaves the app.
- **Still open:** in landscape the Now Playing content (square artwork up to 360 dp) is taller than the screen and cuts off the title and controls. This is a layout fix in `NowPlayingScreen`, separate from the sheet.

#### M6 follow-up – smooth progress bar (2026-10-24)
The bar looked jumpy for three reasons: it moved in 200 ms polling steps, a song change sent the new title and duration before the next poll brought the new position, and the bar sprang back after a seek.
- **Position from events:** `PlayerConnection` no longer polls. Each player event records a `PositionSnapshot` (position, time taken, speed) together with the rest of `NowPlaying`, so a song change updates title, duration and position at once. The bar jumps straight to the start, with deliberately no animation.
- **Smooth drawing:** `SeekBar` (`feature/playback/ui/SeekBar.kt`) is a custom bar drawn with stable foundation APIs. It reads the position only while drawing, so a frame loop (`withFrameMillis`) advances it at 60 fps without recomposing. **Changed 2026-11-28:** the frame loop was replaced by one that wakes only when the bar moves a whole pixel or the time ticks over to the next second: a few redraws a second for a typical song instead of 60–120. The time labels recompose once a second through `derivedStateOf`. Material 3's `Slider` takes its value during composition, so it would recompose every frame.
- **Seeking:** after a seek, the bar holds the chosen position until the player reports again.
- **Touch and accessibility:** tap and horizontal drag to seek, while vertical drags still move the player panel. Right-to-left layouts are supported. Accessibility gets progress information, the elapsed time as the state description, and set-progress.
- **Checks:**
    - `PositionSnapshotTest` (6 unit tests).
    - `NowPlayingScreenTest`, now 8 tests including tap-to-seek, accessibility progress and set-progress.
    - Emulator: 300 frames in 5 s while playing (60 fps, 1 janky frame), 0 frames while paused. After Next, title, 0:00 and the bar reset appear together.
- **Tests:** they now use the `junit4.v2` compose rules (the v1 ones are deprecated). One instrumented run had a one-off "activity destroyed" failure; three reruns passed.

#### M6 follow-up – Now Playing redesign (2026-11-28 to 2026-12-23)
- **Background:** the cover's four strongest colors as large, soft blobs over the theme's surface (`CoverBlobBackdrop.kt`, colors in `BackdropColors.kt`). It replaces the earlier blurred-cover and gradient backgrounds. The colors are toned for the theme so text stays readable without an overlay. They're picked once per cover off the main thread, and painted once into a tiny image that each frame stretches across the screen, which costs about as much as a gradient fill.
- **Controls:** shuffle and repeat moved into the title row. All player icons are rounded.
- **Removed:** the audio file format details.

### M7 – Remember the queue, resume playback
**Done 2026-10-24.**
- [x] Save the queue (song IDs), the current index, the position, shuffle and repeat in Room (schema v3: `queue_items` and a single-row `playback_state`, added by `AutoMigration(2, 3)`). `PlaybackStateSaver`, a player listener in the service, saves:
    - **The queue:** 1 s after it settles, since a new queue arrives in steps since M5.
    - **Position and state:** on song change, pause, seek, and shuffle or repeat changes.
    - **While playing:** every 15 s, plus once when the service stops.
    - **Where:** writes run in `AppContainer.applicationScope`, so the last save isn't cut off. An empty player never overwrites a saved queue.
- [x] Restore when the service starts. The saved queue is loaded **without preparing**: the mini-player shows the last song and position, nothing plays and no notification is posted until you press play. It's skipped if something was loaded meanwhile.
- [x] Playback resumption: the manifest declares `MediaButtonReceiver`, and `onPlaybackResumption` returns the saved queue (and restores shuffle and repeat). Media buttons and Bluetooth can resume after the app was killed. The system's post-reboot resume card would need a `MediaLibraryService`, which we don't have.
- [x] Remove songs from the restored queue if they no longer exist. The restore joins the saved IDs with the song cache. If the current song was deleted, it resumes the next remaining one from the start.
- **Check:** ✅
    - `RestoredQueueTest` (5 unit tests).
    - `SavedPlaybackDaoTest` (3: order kept, deleted songs dropped, re-saving replaces, nothing saved).
    - `MigrationTest` 2 → 3.
    - On the emulator:
        - After a force-stop, the relaunch shows "Beta Tone" paused at 7,743 ms with no notification; play resumes there and next continues the restored queue.
        - With the service stopped (swiped away while paused) and the process killed, `cmd media_session dispatch play` started the app through `MediaButtonReceiver` and resumed "Blue Song" at its saved position.
        - If the process is killed while the service is still started, Android restarts it, and the restore-on-start path covers that.

### Home screen widget
**Done 2026-10-24.** A simple player widget, like the mini-player: 44 dp art, title, artist, previous, play/pause, next. Tapping the rest opens the app.
- [x] Classic `AppWidgetProvider` with RemoteViews (no Glance, which would add Compose runtime work and a larger APK for one small layout).
    - **No schedule:** `updatePeriodMillis = 0`. `PlayerWidgetUpdater`, a player listener in `PlaybackService`, pushes song changes and play/pause only, never the position. The widget shows paused when the service stops.
    - **Full updates only:** `updateAppWidget`, never a partial update, so the art bitmap is replaced instead of piling up. The art is decoded at 44 dp with `loadThumbnail`, and the last one is kept so play/pause doesn't decode again.
    - **Placed or redrawn by the launcher:** `onUpdate` draws the current song, or the last saved one.
    - **After an app update:** the provider also handles `MY_PACKAGE_REPLACED`. The launcher drops the app's views on update, and the system's own update broadcast was seen being skipped during a reinstall, which left a widget whose buttons did nothing.
    - **Look:** no background since 2026-10-25, so the wallpaper shows through. Text and buttons are dark on light wallpapers and white on dark ones, the same choice the launcher makes for its labels (`WallpaperColors.HINT_SUPPORTS_DARK_TEXT`, checked on each update). The album art tile, horizontal resizing and the real layout as the picker preview stay.
- [x] Buttons broadcast to the provider, which sends them to the service through a short-lived `MediaController` (on the application context: a receiver's own context can't bind to services, and using it crashed the app). If nothing is loaded, play is sent as a media button to the app, so `MediaButtonReceiver` and `onPlaybackResumption` resume the saved queue. No unstable API is used: `MediaButtonReceiver` is `@UnstableApi`, so it's reached through its manifest intent filter, not by class.
- **Checks:** ✅ On the emulator: play, next, previous and pause from the home screen, with the app in the background, after the process was killed, and after a reinstall; no crashes, and Android allowed the foreground start from the widget tap. Dark mode and album art checked. The widget code is mostly framework calls and has no automated tests.

### Play queue
**Done 2026-10-26.** Like BlackPlayer EX: a sheet that peeks at the bottom of Now Playing ("Queue · Next: … · 4 of 312") and slides up over it.
- [x] The whole queue in play order, opened at the playing song (highlighted, with the song before it in view). Tapping a song plays it. Each row has a drag handle: drag a song up or down and what plays next follows the new order (`Player.moveMediaItem`). TalkBack gets "Move up" / "Move down" actions.
- [x] Dragging is our own, on stable Compose APIs (a drag gesture on the handle, `animateItem` for the other rows, auto-scroll near the edges); no library. The list keeps its own copy while dragging and sends one move on drop. It's only composed while the sheet is open.
- [x] **Shuffle reorders the queue itself:** turning it on keeps the playing song and puts the rest in random order after it, so the queue shows exactly what will play and can be rearranged; Next plays the next song in the list. Turning it off restores the order from before shuffling (moves made while shuffled are undone). Only the other songs are removed and re-added, so playback never stops. Tapping a song in a list with shuffle on plays it first and shuffles the rest.
    - The pre-shuffle order is saved in Room (schema v4, `shuffle_origin`, `AutoMigration(3, 4)`), so shuffle and its original order survive the app being killed.
    - Media3's own shuffle (a hidden order the stable API can't edit) is no longer used; a listener in `PlaybackService` turns it back off if any controller switches it on. (Removing the command per controller would need `ControllerInfo.isTrusted`, which is `@UnstableApi`; without it, every other app would get full control instead of the default read-only access.)
- [x] Back closes the queue first, then Now Playing.
- **Uses the approved `BottomSheetScaffold` exception a second time,** in the same file (`PlayerSheet.kt`, `QueueSheetScaffold`).
- **Checks:** ✅ `QueueShuffleTest` (5), `QueueListTest` (3: tap plays, accessibility move, a real drag on the handle), `MigrationTest` 3 → 4; all 112 unit and instrumented tests pass. On the emulator: dragging "Red Song" under the playing song made it next (header and Next agreed); shuffle on kept the song playing and Next followed the shown order; shuffle off restored the alphabetical order around the playing song; both survived a force-stop and restart; back closed the queue, then Now Playing.

### App icon
**Done 2026-10-25.** A record seen from above on walnut: the background fades at 45° from the top-left, with faint grain; the record has grooves, a diagonal shine and a brass label; the tonearm is a cut through the record (the background shows through), with the needle resting mid-way across the grooves.
- [x] Adaptive icon from vector drawables only (`drawable/ic_launcher_background.xml`, `ic_launcher_foreground.xml`), about 16 KB of XML (smaller once compiled), sharp at every size. Launchers apply their own shape (Pixel circle, Samsung rounded square) and move the two layers for depth. The record (r = 30 on the 108 grid) stays inside the 66 dp safe zone.
- [x] Themed icons: a separate `ic_launcher_monochrome.xml` (the record's silhouette with the label ring, spindle hole and tonearm cut out), instead of relying on Android 16 QPR2's automatic theming.
- [x] Made from one geometry with gradients and opacity only, so the design previews and the drawables match. Concepts compared on a design canvas (glass notes, then vinyl in sage, walnut and light oak).
- **Check:** ✅ on the emulator's app drawer; lint clean. Not yet seen: the themed version on a device with themed icons on.
- [x] Removed the old per-density `mipmap-*/ic_launcher*.webp` (10 files, 33 KB) on 2026-12-23. They were never used, because every supported Android version (12 and up) takes the adaptive icon in `mipmap-anydpi`.

### M8 – Browse by album, artist and folder
**Partly done 2026-10-24: Artists tab.**
- [x] Tabs in the header. **Changed 2026-11-29:** the sliding titles described below were replaced by a fixed "Library" title over pill-shaped text tabs ("Artists", "Songs"); the pill follows the swipe, read only while drawing (`LibraryPillTabs.kt`). The original version: ("Artists  Songs"; the app opens on Artists since 2026-10-25, Songs is one swipe left). Swiping horizontally anywhere on the lists switches pages (`HorizontalPager`, stable); tapping a title does too.
    - The current title always sits at the left edge. On Artists, the title row has slid left so "Artists" is where "Songs" was and "Songs" is off-screen. The slide and the opacity (current title opaque, others dimmed) follow the swipe, and both are read only while drawing (`LibraryTabs`).
    - An off-screen title can't be tapped; swiping is the way back. TalkBack can still activate it, since it stays in the accessibility tree.
    - The titles have tab semantics for accessibility.
    - Each list keeps its scroll position across switches: the list states are hoisted out of the pager.
    - The neighboring page stays built (`beyondViewportPageCount = 1`), so a swipe doesn't have to build a whole list as it starts. See the swipe measurements below.
- [x] Artists list: plain rows with the name and "N songs · M albums".
    - It comes from a Room `GROUP BY artist COLLATE NOCASE` on the existing cache (`SongDao.observeArtists`), so there's no schema change or migration.
    - Songs without an artist are grouped as "Unknown artist" at the end.
- [x] The mini-player isn't part of the pager, so swiping on it never switches tabs. It also claims horizontal drags so a sideways swipe isn't taken as a tap that opens Now Playing; that bug was found on the emulator, and `MiniPlayerTest` now covers it (the test fails without the fix).
- **Checks:** ✅ `SongDaoTest.observeArtists…` (grouping ignoring case, counts, unknown last), `LibraryRepositoryTest` (artists mapping), `LibraryScreenTest` (5: starts on Songs, swipe left/right, current title at the left edge, tap the visible tab, accessibility on the off-screen tab), `MiniPlayerTest` (sideways swipe). On the emulator: swiping on the list switches tabs, sideways swipes on the mini-player do nothing, and tapping it opens Now Playing.
- **Swipe performance** (2026-10-24, emulator, 5,000-song library, 10 swipes per run with `scripts/measure-tab-swipes.sh`, two runs each):

    | Build | Janky frames | 99th percentile | Frames slow on the UI thread |
    |---|---|---|---|
    | Debug, as first built | 4.6–5.5% | 34–53 ms | 8–10 |
    | Release (R8), as first built | 3.0% | 18–24 ms | 5–6 |
    | Debug + `beyondViewportPageCount = 1` | 2.9–3.6% | 18–22 ms | 0–3 |
    | Release (R8) + `beyondViewportPageCount = 1` | 2.6–2.8% | 18 ms | 0 |

    The slowness noticed earlier was partly the debug build (Compose isn't optimized without R8) and partly the Artists page being rebuilt at the start of every swipe. About one missed frame per swipe remains, with no slow UI-thread frames, which points at the emulator's software rendering rather than the app. Confirm on a real device. Splitting the library state into separate flows was planned but skipped, since the UI thread is no longer the bottleneck.
- [x] **Artist page** (2026-10-24). Tapping an artist only opens its page and never starts playback.
    - **Top image:** the newest album's cover (MediaStore has no artist photos), with the name and "N songs · M albums" on a dark gradient and a back button. It starts below the status bar, so the system's status-bar icons stay readable.
    - **Albums:** a horizontal row of cards (cover, title, "year · N songs"), newest first. They do nothing when tapped yet.
    - **Songs:** grouped under album headers, in disc and track order (untagged tracks last). Tapping a song plays the artist's songs in page order.
    - **Navigation:** Navigation 3 (`navigation3-runtime`/`-ui` 1.2.0, stable). The back stack holds `@Serializable` keys (`LibraryKey`, `ArtistKey`), via the Kotlin serialization plugin 2.2.10 and kotlinx-serialization 1.9.0, the newest built with Kotlin 2.2. `lifecycle-viewmodel-navigation3` was left out because it's alpha. The page collects a Room flow from `LibraryViewModel.artistDetail` instead of having its own ViewModel.
    - **Data:** schema v2 adds `trackNumber` (MediaStore `TRACK` = disc × 1000 + track) and `year`, through a Room `AutoMigration(1, 2)`. The scan fingerprint has a schema tag (`s2`), so existing installs rescan once and fill the new columns.
    - **Back with Now Playing open:** back first closes Now Playing, then the artist page, then leaves the app. `NavDisplay` also handles back, so `PlayerSheetScaffold` gives its content a child back dispatcher (`rememberNavigationEventDispatcherOwner`, navigationevent-compose 1.1.1, stable) that's disabled while the sheet is open. Registering the sheet's handler last wasn't enough, because `NavDisplay` re-registers its own.
    - **Shared code:** `AlbumArt` moved to `core/ui`, and `songUri`/`albumArtUri` to `core/media`.
    - **Screen transitions** (`core/ui/ScreenTransitions.kt`, applied to all of `NavDisplay`), modeled on Android's activity transitions. They replace Navigation 3's defaults: a 700 ms cross-fade, and a predictive back that shrank the page to 70%.
        - **Opening:** the new screen slides in from the right over the current one, which shifts a quarter of the way left. 400 ms, Material emphasized easing.
        - **Going back:** the reverse, with the leaving screen on top.
        - **Back swipe:** the screen follows the finger toward the swiped edge and shrinks to 90%, with the previous screen coming back underneath. Cancelling springs it back.
        - The artist page now has an opaque background, so the library doesn't show through while sliding.
        - Checked on the emulator with screen recordings (opening and the back button) and a held back swipe.
    - **Transition smoothness and cover loading** (2026-10-24, `scripts/measure-artist-transitions.sh`, 6 opens and 6 closes per run):
        - **About one missed frame per transition remains, and it's the emulator.** It's the same with an artist that has no covers, it isn't on the UI thread in a release build, and it doesn't involve bitmap uploads. Stock Settings on the same emulator drops far more frames (15.3% janky, 99th percentile 65 ms, against our 3.7% and 17–18 ms). Check on a real device with a release build.
        - **The page is complete on its first frame.** `LibraryViewModel.artistDetailNow` builds it from the songs the library already holds, so it doesn't start with a loading spinner; the Room flow takes over afterwards.
        - **Covers aren't too big or slow.** MediaStore caps album thumbnails at 600 × 600 (about 1.4 MB decoded), even for a 3000 × 3000 embedded cover, and loads took 0–40 ms. There's nothing to shrink.
        - **Cover cache:** one entry per album that remembers the largest size requested (a 600 px answer to a 1080 px request is the best MediaStore has). Loads are shared and run once per album. Cached art shows on a page's very first frame. First visit: 2 decodes for 2 albums (6 before the fix); repeat visits: 0.
        - **Preloading:** tapping an artist starts loading the top image and the first album cards at their exact sizes (`rememberArtistArtPreloader`), without delaying navigation. On a first-ever visit the covers are there 50 ms into the 400 ms slide.
        - **GPU upload:** `Bitmap.prepareToDraw()` after each decode starts the upload off the main thread.
    - **Checks:** ✅
        - `ArtistDetailTest` (4 unit tests): album order, track and disc order, queue order, disc number dropped from the shown track number.
        - `SongDaoTest.observeArtistSongs…`.
        - `MigrationTest` (v1 → v2 with real v1 data, validated against the exported schema).
        - `ArtistScreenTest` (3).
        - `LibraryScreenTest` (opening an artist doesn't play).
        - `PlayerSheetTest` (back closes the sheet before the content's own back handler; fails without the fix).
        - On the emulator, with a test artist of 2 albums (one with a second disc): the page layout, track order, playing from a song (queue continues into the next album), and the back order with both the back key and the edge gesture.
- [x] **Album page** (2026-10-24), opened by tapping an album card on the artist page. Built like the artist page: the cover as the top image (with the back button), the title, then "artist · year · N songs · length", then the songs in disc and track order.
    - **Discs:** albums with more than one disc get "Disc 1", "Disc 2" headings; untagged tracks on such albums go last under "Other tracks". Single-disc albums show no headings.
    - **Compilations:** if the songs have several artists, the top line says "Various artists" and each row shows its song's artist.
    - **Playback:** tapping a song plays the album in track order as the queue, starting there.
    - **Speed:** like the artist page, it draws complete on its first frame from the in-memory library, then follows Room (`SongDao.observeAlbumSongs`). Tapping a card starts loading the cover at the top image's size, so it's sharp when the slide ends.
    - **Shared pieces:** the top image (`DetailHero`) and the song row (`TrackRow`) moved to `DetailComponents.kt`, used by both pages. `TrackOrder` (disc, track, untagged last, title) is shared by both pages' grouping.
    - **Checks:** ✅ `AlbumDetailTest` (7), `SongDaoTest.observeAlbumSongs…`, `AlbumScreenTest` (2: facts line, track order, tap and back; disc headings and per-song artists on a compilation). On the emulator: card → album page with Disc 1 and Disc 2, tapping "Tailwind" played it, Next went to the disc 2 track and then stopped at the album's end, and back returned to the artist page.
- [x] **Fast scroller on the Artists list** (2026-10-25): a thin handle on the right edge that appears while the list scrolls and fades 1.5 s after it stops. Dragging it jumps through the list in proportion; the bottom of the track always lands on the true end, since the list's height is an estimate. No letter bubble (decided against).
    - Built on Compose Foundation's stable `LazyListState.scrollIndicatorState` (added in 1.10) and `requestScrollToItem`; no library and no opt-in. Positions are read only while laying out and drawing, so scrolling doesn't recompose.
    - The handle's 48 × 64 dp touch area claims itself from the system back gesture (`systemGestureExclusion`), which shares the right edge, and only while it's shown. Hidden, touches there scroll the list as usual. Lists shorter than three screens get no handle.
    - Reusable: `core/ui/FastScrollbar.kt`; the Songs list can take it next.
    - **Checks:** ✅ on the emulator with 300 tagged artists (`scripts/test-library.sh artists`): the handle appears on scroll and hides after; dragging halfway lands mid-alphabet; dragging to the bottom shows the last artist. All 46 instrumented tests pass (the `LibraryScreenTest` cases were flipped for Artists first). Not checked: a real swipe-back from the edge next to the handle (adb-injected touches skip system gestures).
- [ ] The artist page still lists a second disc's tracks with no "Disc 2" label (the album page has them).
- [ ] Albums and Folders tabs; album artist and folder in the cache (another schema change, v4 → v5). Track number and year are already in the cache since v2.
- **Check (remaining):** DAO tests for folder grouping and a migration test for the next schema change (the album query above needed none).

### M9 – Artwork and search
**Partly done 2026-10-24: album art in the mini-player and Now Playing only** (no list art and no search yet).
- [x] `AlbumArt` (now `core/ui/AlbumArt.kt`) loads the album's art with the platform's `ContentResolver.loadThumbnail(albumUri, size, signal)` at the size it's laid out at. MediaStore generates and caches the thumbnail from the art embedded in the files.
    - No image library was added. Coil 3.5+ needs Kotlin 2.4, but the project compiles with 2.2.10 (bundled with AGP 9.4.1), and two images don't need one.
    - The load runs on `Dispatchers.IO` and is cancelled through a `CancellationSignal` when the song changes.
    - Bitmaps go in a 24 MB in-memory LRU cache. New art appears immediately, with no fade.
    - Albums without art fall back to the music-note placeholder.
- [x] Mini-player: 44 dp art at the start. Now Playing: the art replaces the placeholder square.
- [x] Notification and lock screen: these use the cover embedded in the file, which Media3 reads during playback.
    - The album ID travels in the `MediaMetadata` extras, and `artworkUri` is deliberately left unset. When it was set to the MediaStore album URI, System UI tried to open that URI as an image file, failed ("no such column: _data"), and the media card lost its art. This was found and checked on the emulator.
    - **Limit:** files without embedded art (for example a separate cover.jpg) show no art there.
- **Checks:** ✅ `MediaItemsTest` (2: album art URI from the album ID, and `artworkUri` stays unset). On the emulator, with two test songs with embedded covers: art in the mini-player and Now Playing, the placeholder for a song without art, and the notification card showing the cover colors.
- [ ] Album art in the song list (needs a scrolling performance check with 5,000 songs; consider Coil once the project is on Kotlin 2.4).
- [ ] Search across songs, albums and artists from the cached library (Material 3's `SearchBar` is experimental; the stable `TextField` can be used instead).

### M10 – Release build and performance
> 2026-10-24: a release build with R8 was built temporarily, signed with the debug key, installed and run on the emulator for the swipe measurements in M8. It started, synced 5,000 songs and played with no crashes, and the APK was 3.5 MB.
- [x] Turn on R8 for release builds. Done 2026-11-28 ([review item 1](REVIEW.md#1-r8-is-off-for-release-builds)); the release APK is 4.0 MB.
- [ ] Measure cold-start time and the M5 switching times on the release build, against the M5 budget.
- [ ] Baseline Profile for startup and list scrolling. This needs a separate `:baselineprofile` test module, which breaks the single-module layout, so decide before starting. The plan is in [review item 13](REVIEW.md#13-no-baseline-profile-or-startup-profile).
- [ ] Real-device checklist: lock screen controls, headphone unplug, Bluetooth controls, a library of 10,000+ songs, and process death during playback.
- **Check:** release APK builds and installs, the numbers are recorded here and meet the budgets, and every item on the device checklist passes.

### Not planned yet
Playlists, equalizer, tag editing, sleep timer, lyrics, Android Auto, `DefaultPreloadManager`.

## Decisions
1. Keep `targetSdk 37`: **yes** (decided 2026-10-23).
2. Hand-written dependency container instead of Hilt for v1: **yes** (decided 2026-10-23).
3. Stable APIs only, with no `@OptIn` for experimental or unstable markers (decided 2026-10-24). The library's Material 3 `TopAppBar` (`@ExperimentalMaterial3Api`) was replaced by `core/ui/ScreenHeader`. The only opt-ins are the two approved exceptions below.
4. **First exception:** the player sheet uses Material 3's `BottomSheetScaffold` (`@ExperimentalMaterial3Api`), for a native Material feel (decided 2026-10-24). The opt-in is a file-level `@OptIn` in `feature/playback/ui/PlayerSheet.kt` only, so a Material update needs fixing in one place. It replaced the custom `AnchoredDraggable` panel from M6.
5. **Second exception:** playback resumption uses Media3's `MediaSession.Callback.onPlaybackResumption` and `MediaItemsWithStartPosition` (`@UnstableApi`), approved 2026-10-24 under the "commonly used" rule: Google's Media3 session demo and Gramophone implement it, and the Media3 guide offers no other way. The opt-in is on that one method in `PlaybackService.kt`.
6. Lower `minSdk` from 36 to 31, Android 12 (done 2026-11-28). Android 12 is also the first version with dynamic color, which the theme always uses. Behavior on Android 12–15 hasn't been tried on a device yet.

## Sources
- [Media3 release notes](https://developer.android.com/jetpack/androidx/releases/media3)
- [Media3 background playback](https://developer.android.com/media/media3/session/background-playback)
- [Media3 preloading](https://developer.android.com/media/media3/exoplayer/preloading-media)
- [App widgets: overview and best practices](https://developer.android.com/develop/ui/views/appwidgets/overview)
- [Room release notes](https://developer.android.com/jetpack/androidx/releases/room)
- [Android 16 behavior changes (targeting 16)](https://developer.android.com/about/versions/16/behavior-changes-16)
- [Android 16 behavior changes (all apps)](https://developer.android.com/about/versions/16/behavior-changes-all)
- [AGP 9: KSP and kapt](https://developer.android.com/agents/skills/build-system/agp/agp-9-upgrade/references/ksp-kapt)
- [KSP 2.3.1 release note (Kotlin Slack)](https://slack-chats.kotlinlang.org/t/32685364/hi-all-https-github-com-google-ksp-releases-tag-2-3-1-ksp-ve)
