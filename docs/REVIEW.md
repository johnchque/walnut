# Code Review Against Google's Guidelines

Reviewed 2026-11-28; statuses updated 2026-12-23. This is a review of the whole codebase against Google's Android and Media3 guidance. Each guideline claim was checked against the current docs, which are linked. Items under "From reading the code" have no doc rule behind them.

Each item keeps its original finding. Items that were worked on also record what was done and how it was checked. Within each group, items run roughly from easiest to hardest. For the build history, see [`PLAN.md`](PLAN.md).

## Summary

| # | Item | Status |
|---|---|---|
| 1 | [R8 off for release builds](#1-r8-is-off-for-release-builds) | ✅ Done |
| 2 | [Backup rules back up the whole database](#2-backup-rules-are-still-the-template-so-the-whole-database-is-backed-up) | ✅ Done |
| 3 | [Light-only XML theme](#3-the-xml-theme-is-light-only) | ✅ Done |
| 4 | [Custom `onTaskRemoved`](#4-the-custom-ontaskremoved-repeats-media3s-default) | ✅ Done |
| 5 | [Library sync on the main thread](#5-library-sync-compares-10k-songs-on-the-main-thread) | ✅ Done |
| 6 | [Library state rebuilds on player events](#6-the-library-ui-state-rebuilds-on-every-player-event) | ❌ Not doing |
| 7 | [Template leftovers](#7-template-leftovers) | ✅ Done |
| 8 | [Side system bars and cutouts](#8-content-isnt-kept-clear-of-side-system-bars-and-cutouts) | ✅ Done |
| 9 | [Fixed heights at large font sizes](#9-fixed-heights-may-clip-text-at-large-font-sizes) | ✅ Done |
| 10 | [Screen readers and the playing song](#10-screen-readers-dont-hear-which-song-is-playing) | Open |
| 11 | [Predictive back on the sheets](#11-closing-the-player-or-queue-with-back-has-no-predictive-animation) | ✅ Done |
| 12 | [SharedPreferences for sync state](#12-sync-state-uses-sharedpreferences) | ❌ Not doing |
| 13 | [Baseline and Startup Profiles](#13-no-baseline-profile-or-startup-profile) | ⏸ Later |
| 14 | [System UI resume card](#14-no-system-ui-resume-card) | ⏸ Later |
| 15 | [Audio offload](#15-audio-offload) | Open (needs a decision) |

## Checked and dropped

- **WAKE_LOCK:** `setWakeMode` needs this permission, but Media3 already adds it to the merged manifest. Not an issue.

## Low-hanging fruit (minutes to an hour)

### 1. R8 is off for release builds

**Status:** ✅ Done 2026-11-28.

`app/build.gradle.kts:27-29` set `optimization { enable = false }`. It's now `true`; no extra keep rules were needed. The release APK is 4.0 MB. Checked on the API 36.1 emulator: launch, library, artist page, playback with the foreground notification, rotation, restoring the screen after process death, and restoring the saved queue after a force-stop. No crashes.

- **Docs:** ["You should always enable optimization for your app's release build"](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization). AGP 9.3+ uses exactly this `optimization { enable = true }` block.
- **Impact:** Google lists faster startup, less memory, better rendering and runtime performance, and fewer ANRs. This is probably the biggest single win for how fast the app feels.
- **Work:** flip the flag, then test a release build. The libraries ship their own keep rules, and `keepRules/rules.keep` already exists.

### 2. Backup rules are still the template, so the whole database is backed up

**Status:** ✅ Done 2026-11-28.

`data_extraction_rules.xml` now excludes `music.db` (plus its `-wal`, `-shm` and `-journal` files, since paths take no wildcards) and `library_sync.xml`, from both `<cloud-backup>` and `<device-transfer>`. `allowBackup` stays `true`, so any files added later (such as settings) are still backed up. Checked on the emulator using the steps in Google's [testing guide](https://developer.android.com/identity/data/testingbackup):
- **Before:** a reinstall restored all four files.
- **After:** cloud backup and device-to-device transfer carry only profileinstaller's `profileInstalled` marker. A reinstall starts empty and syncs the library from MediaStore.

Still open: `backup_rules.xml` and `android:fullBackupContent` only apply to Android 11 and lower, so they're never used.

Original finding: `allowBackup="true"`, and `data_extraction_rules.xml` had an empty `<cloud-backup>`.

- **Docs:** [Auto Backup](https://developer.android.com/identity/data/autobackup) includes databases and shared prefs by default. Google says to exclude "files that have device-specific identifiers."
- **Impact:** `music.db` stores MediaStore IDs, which are specific to one device. After a restore or a move to a new phone, the saved queue in `queue_items` points at IDs that can match different songs there. Resume could then play the wrong tracks, or the library could show songs that don't exist until the first sync.
- **Work:** add `<exclude domain="database" .../>` for `music.db`, and do the same for the `library_sync` prefs, or back up nothing at all.
- **Also:** `backup_rules.xml` and `fullBackupContent` only apply to Android 11 and lower. With `minSdk 36` (31 since then) they are never used.

### 3. The XML theme is light-only

**Status:** ✅ Done 2026-11-28.

`values-night/themes.xml` now uses `android:Theme.Material.NoActionBar`. Both themes set `windowBackground` to `@color/window_background`, which follows Compose's dynamic background:
- **Android 14+:** the same system colors Compose's `dynamicLight/DarkColorScheme` use (`system_background_light/dark`, read from the Material 3 1.4.0 source).
- **Android 12–13:** Compose computes tones 98 and 6, which have no system resource, so the nearest system tones 99 and 10 are used instead.

The splash screen uses `windowBackground`, so it matches too. Per the docs, force dark isn't applied to dark themes.

Measured on the Android 16 emulator by recording a cold start and sampling a blank area of the screen:
- **Old build, dark mode:** about 750 ms of white (`#f9f9f9`) before the app appeared.
- **New build:** goes straight from the wallpaper to the app's background (`#0c0e10` dark, `#f8f8fc` light). The splash and the app are the same color, so nothing jumps.

Original finding: `themes.xml` used `android:Theme.Material.Light.NoActionBar` and had no night variant.

- **Docs:** [the splash screen uses the theme's `windowBackground`](https://developer.android.com/develop/ui/views/launch/splash-screen) by default, and [dark theme](https://developer.android.com/develop/ui/views/theming/darktheme) says to inherit from a DayNight theme.
- **Impact:** in dark mode, the splash screen and the first frames before Compose draws are white.
- **Work:** use a DayNight parent theme or a `values-night/themes.xml`, and optionally `windowSplashScreenBackground`.

### 4. The custom `onTaskRemoved` repeats Media3's default

**Status:** ✅ Done 2026-11-28 (the finding was corrected).

**Correction:** it didn't quite repeat the default. Media3 1.11.1's own `onTaskRemoved` (read in the library source) keeps the service only while it's in the foreground and the player `isPlaying()`; otherwise it pauses and stops. The override kept playing whenever `playWhenReady` was set. That differs in three cases:
- **Buffering** (start of a song, right after a seek): the override kept playing; the default pauses and stops.
- **Brief interruption** (e.g. a phone call taking audio focus): the override kept playing; the default pauses and stops.
- **Playback error:** the override kept the service running. Media3's source says it then "will be crashed and restarted by the system".

**Decision:** use Media3's default. The override is removed, and a comment in `PlaybackService.kt` describes the default. Swiping the app away while a song buffers, or during a call, now stops playback.

**Checked on the emulator:** I removed the app's task with `am stack remove`, the same system path as swiping it out of recents.
- **While playing:** it kept playing, and the service stayed in the foreground.
- **While paused:** the service stopped within 3 s.

The buffering and call cases weren't reproduced; they come from reading the source.

Original finding: `PlaybackService.kt:92-101`.

- **Docs:** [background playback](https://developer.android.com/media/media3/session/background-playback): "By default, the service is left running if playback is ongoing and is stopped otherwise."
- **Impact:** less code to maintain. Behavior doesn't change.
- **Work:** delete the override, after checking that the default matches what we want.

### 5. Library sync compares 10k songs on the main thread

**Status:** ✅ Done 2026-11-28.

`LibraryRepository.sync()` now runs its whole body in `withContext(defaultDispatcher)`. The dispatcher is a constructor parameter that defaults to `Dispatchers.Default`, as the coroutines guide recommends ("Don't hardcode Dispatchers"). So the diff, the entity mapping and the first SharedPreferences read no longer run on the main thread.

A new unit test, `sync runs on the injected dispatcher, not the caller's thread`, passes. Run against the old code, it fails: `scan()` ran on the caller's thread.

On the emulator, the first sync after a fresh install and pull-to-refresh both work. Total sync time is unchanged: about 730 ms before and 715 ms after for 312 songs, three runs each, alternating.

Original finding: `LibraryRepository.sync()` ran from `viewModelScope` (Main), so `libraryChanges(...)` and `.map { toEntity() }` ran on the UI thread.

- **Docs:** [coroutines best practices](https://developer.android.com/kotlin/coroutines/coroutines-best-practices): "Suspend functions should be main-safe."
- **Impact:** possible jank on resume, but only when the library actually changed.
- **Work:** wrap the diff in `withContext(Dispatchers.Default)`, ideally with the dispatcher injected.

### 6. The library UI state rebuilds on every player event

**Status:** ❌ Not doing (2026-11-28).

**Why not:** the problem described here doesn't really exist. When you play, pause or seek, the app does build a new library state, but it reuses the exact same song list. Checking whether a list is the same as itself is instant (about 0.0002 ms for 10,000 songs, measured on the desktop JVM, not on a device). Because nothing really changed, `StateFlow` doesn't pass the new state on, and the library screen doesn't redraw. The suggested fix would make no noticeable difference.

**Details:**
- `StateFlow` drops a new value when it `equals` the old one. Its source says values are "conflated using `Any.equals`".
- `combine` hands over the same `songs` and `artists` list objects until Room emits new ones, which only happens when the table changes.

Original finding: `LibraryViewModel.uiState` (`LibraryViewModel.kt:50-61`) combines the whole `nowPlaying` flow, so it was thought that every player event made `StateFlow` compare the full 10k-song list on the main thread. The suggested fix was to feed it only `nowPlaying.map { it.songId }.distinctUntilChanged()`.

### 7. Template leftovers

**Status:** ✅ Done 2026-11-28.

- **`Theme.kt`:** now always uses the device's dynamic colors and Material's default type scale. Dynamic color is always available from Android 12, so the `dynamicColor` parameter, the `SDK_INT` check and the purple fallback schemes are gone.
- **Deleted, with approval:** `Color.kt`, `Type.kt`, `values/colors.xml`, `ExampleUnitTest.kt` and `ExampleInstrumentedTest.kt`.
- **`bodyLarge`:** the template's version lacked Material's `lineHeightStyle`, so switching to the default could have moved list titles. Screenshots of the Songs list on the old and new builds are pixel-identical in the list area (4 differing bytes in the whole screen below the status bar), so in practice nothing moved.
- **Lint:** down from 25 to 17 issues. The unused colors and `ObsoleteSdkInt` are gone. (First recorded as "26 to 17": `grep -c '<issue'` also counted the report's `<issues>` root element.)

Original finding:

- `Theme.kt:44` has an `SDK_INT >= S` check that is always true with `minSdk 36`.
- `Color.kt` and `colors.xml` still have the template purple and teal colors.
- `Type.kt` still has the commented-out template styles.
- `ExampleUnitTest` and `ExampleInstrumentedTest` are template files.
- **Impact:** cleanliness only.
- **Work:** remove them. Ask before deleting any files.

## Medium effort

### 8. Content isn't kept clear of side system bars and cutouts

**Status:** ✅ Done 2026-11-28.

Text and buttons now use `WindowInsets.safeDrawing.only(Horizontal)`, while art and backgrounds still run edge to edge:
- **Library and screen headers:** `LibraryTabs` and `ScreenHeader`. `LibraryTabs` also clips at the inset edge, so titles that slide off to the side aren't drawn into the cutout gap.
- **Mini-player.**
- **Queue:** the header, and the list's content padding, which is now horizontal + bottom `safeDrawing` instead of `navigationBars`.
- **Artist and album pages:** the hero's back button and title, the album cards, the section headings and the track rows. They share a `SideInsets` value in `DetailComponents.kt`.

`Scaffold` already handled the library lists: its default content insets are `systemBars.union(displayCutout)`, read from the Material 3 source.

Checked on the emulator in landscape with 3-button navigation and the "tall" cutout, comparing screenshots before and after:
- **Before:**
  - the header titles, the mini-player art, the artist and album back button and title, and the queue header and rows were all in the cutout area;
  - the mini-player's **Next button** and the queue's "2 of 312" were under the navigation bar.
- **After:** all of that is clear.

In portrait with gesture navigation, screenshots of the old and new builds are pixel-identical.

**New finding while testing:** in landscape, Now Playing's album art collapses to a thin line, because the controls take all the height. That's a layout problem, not an inset one, and it isn't fixed here.

Original finding:

The artist page, album page, library tabs, mini-player and queue only pad for the status bar at the top and the navigation bar at the bottom.

- **Docs:** [insets](https://developer.android.com/develop/ui/compose/system/insets) and [cutouts](https://developer.android.com/develop/ui/compose/system/cutouts) recommend `safeDrawing` or `displayCutout`, and describe navigation bars as being "on the left, right, or bottom."
- **Impact:** in landscape with 3-button navigation or a cutout, buttons and text go under the bar.
- **Work:** use `safeDrawing` horizontal padding in about five places.

### 9. Fixed heights may clip text at large font sizes

**Status:** ✅ Done 2026-11-28.

Measured first, at `font_scale` 2.0 (the maximum) on the emulator:
- **Queue header:** clipped. Its second line ("Next: …") lost its descenders.
- **Mini-player:** fit, but with no room to spare.
- **Library header and `ScreenHeader`:** single lines with room to spare, so left as they are.

**Fix:** a new `twoLineBarHeight(first, second)` in `BarHeight.kt` works out the height as the two text styles' line heights converted to dp, plus 8 dp above and below, with a minimum of 64 dp. The mini-player (`miniPlayerHeight()`, which replaces the `MiniPlayerHeight` constant) and the queue header both use it. The bottom sheets also use these heights as their peek heights, which is why they're calculated rather than measured. On Android, `TextUnit.toDp()` uses the same nonlinear `FontScaleConverter` as text rendering (checked in the Compose ui-unit 1.12.1 source), so the bars grow exactly as much as the text.

**Checked on the emulator:**
- **200%:** both bars are taller, and the queue header's second line is no longer cut off.
- **100%:** the formula gives 52 dp, so the 64 dp minimum applies. The mini-player sits in exactly the same place as before.

Original finding:

`MiniPlayerHeight`, the queue header, `ScreenHeader` and `LibraryTabs` are each fixed at 64dp and hold one or two lines of text.

- **Docs:** [scalable content](https://developer.android.com/develop/ui/compose/accessibility/scalable-content): "Check that your app's layouts adapt correctly without breaking, overlapping, or hiding content." The doc doesn't name fixed heights; that part is reasoning from the code.
- **Work:** test at 200% font size, and switch to `heightIn(min = …)` where text clips.

### 10. Screen readers don't hear which song is playing

**Status:** Open.

The current song is shown only by color and bold in `SongRow`, `TrackRow` and `QueueRow`. The drag handle's "Drag to reorder" label also offers no action, because the actual actions are Move up/down on the row.

- **Docs:** the [Compose accessibility steps](https://developer.android.com/develop/ui/compose/accessibility/key-steps) say to use semantics to describe states.
- **Work:** add `stateDescription` or `selected` to those rows, and remove the handle's label.

### 11. Closing the player or queue with back has no predictive animation

**Status:** ✅ Done 2026-11-28.

**What was built:** in `PlayerSheet.kt`, both sheets (Now Playing and the queue inside it) now use `PredictiveBackHandler`. It's stable and not deprecated in activity-compose 1.13.0, and it uses the same NavigationEvent dispatcher and last-composed-wins order as `BackHandler`, so the queue still closes before the player.

**The motion** copies Material 3's `ModalBottomSheet` (read in the 1.4.0 source):
- the gesture progress goes through Material's easing, `CubicBezierEasing(0.1, 0.1, 0, 1)`;
- the sheet shrinks by up to 48 dp in width and 24 dp in height about its bottom centre, with the content counter-scaled to keep its proportions;
- release closes the sheet, cancel springs it back, and a plain back press just closes it.

**Background change:** the scaffold's sheet container is now transparent, with the same color (`BottomSheetDefaults.ContainerColor` / `surfaceContainerHigh`) and 1 dp shadow drawn inside the shrinking layer. That way the screen behind shows around the shrinking sheet, as in Material, rather than a frame of the sheet's own color.

**Checked on the emulator** with gesture navigation, holding a back swipe partway:
- The player shrinks with the library visible around it; the queue shrinks with Now Playing around it.
- Releasing closes the player, or only the queue when it's open. A cancelled swipe closes nothing, and the back key still closes the player.
- **At rest:** pixel-identical to the same code without this change, apart from the sheet's top-edge shadow row (at most 5/255 in one channel).

Original finding:

`PlayerSheet.kt:146` and `:217` use a plain `BackHandler`.

- **Docs:** [predictive back](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture) recommends `PredictiveBackHandler` for custom animations. Only `ModalBottomSheet` animates automatically, and `BottomSheetScaffold` isn't listed.
- **Impact:** the back swipe doesn't preview the sheet closing, while screen navigation does.
- **Work:** switch to `PredictiveBackHandler` and drive the sheet offset from its progress.

### 12. Sync state uses SharedPreferences

**Status:** ❌ Not doing (2026-11-28).

**Why not:** moving to DataStore would add a new library just to store one piece of text, and the problem it solves isn't present here.
- **Reads and writes:** the fingerprint is only used inside the library sync, which has run entirely off the main thread since item 5.
- **Saving:** it's written with `edit { }`, which saves in the background.
- **Opening the file at app start:** doesn't block either.

So the app never waits on this file, and DataStore would bring no noticeable gain.

Original finding:

`PrefsLibrarySyncState`.

- **Docs:** [DataStore](https://developer.android.com/topic/libraries/architecture/datastore): "consider migrating to DataStore."
- **Impact:** small. It's a single key.

## Larger items

### 13. No Baseline Profile or Startup Profile

**Status:** ⏸ Not now (2026-11-28).

**Why later:**
- **Generating the profile** needs a device to run the app through its main screens. That means either wiping the app's data on the emulator, or a one-time ~1–1.5 GB download for a Gradle Managed Device (AOSP image; the docs say generation there needs root).
- **Measuring the gain** needs a physical phone. Google's docs say Macrobenchmark on an emulator doesn't give performance numbers.

**Already there:** the release APK already contains a baseline profile for its libraries (Compose and others, `assets/dexopt/baseline.prof`), with `profileinstaller` 1.4.0 coming in through Compose. This item would add a profile for the app's own code, plus a Startup Profile.

**When we do it:** benchmark 1.5.0 (stable, Sep 2026; its release notes say it no longer needs workarounds on AGP 9). The changes:
- a new `:baselineprofile` test module, with a ~60–80-line UI Automator journey (launch, library scroll, artist, album, play, Now Playing, queue), the startup steps marked `includeInStartupProfile`;
- a few lines in the settings, the version catalog and `app/build.gradle.kts`;
- the generated `baseline-prof.txt` and `startup-prof.txt` committed.

Nothing new ships inside the APK.

Original finding:

- **Docs:** [Baseline Profiles](https://developer.android.com/topic/performance/baselineprofiles/overview) make code "about 30%" faster from the first launch. Startup Profiles add "~15%", and the R8 page recommends them whenever R8 is on.
- **Impact:** startup, scrolling and screen transitions, which fits the focus on speed.
- **Work:** add a `:baselineprofile` module with Macrobenchmark, plus profileinstaller. Do this after item 1.

### 14. No System UI resume card

**Status:** ⏸ Not now (2026-11-28).

**Why later:** it's a good change, but not urgent.
- **Pros:**
  - It completes "picks up where you left off" from the phone's own media controls.
  - It's Google's recommended setup for a music library, and the base for Android Auto, Wear and Assistant.
  - It's small: about 50–70 lines in `PlaybackService.kt` plus 2 manifest lines, with no new dependency, and its library APIs are stable.
- **Cons:**
  - It changes the service everything plays through, so regression risk is high, and Auto and Wear can't be tested.
  - The visible gain is modest: the card mainly appears after a reboot, Bluetooth already resumes, and users can turn the card off.
  - The card may show no cover, because we don't set `artworkUri`, which would need extra work.
- **When to do it:** together with Android Auto support, or with a full test pass on a real phone. Keep it minimal: only answer System UI's "recent" request (`LibraryParams.isRecent`) with the last saved song, and give other apps an empty library.

Original finding:

- **Docs:** [background playback](https://developer.android.com/media/media3/session/background-playback): the System UI resumption notification "only works if you use a `MediaLibraryService`."
- **Impact:** the current setup already resumes from Bluetooth and media buttons. It doesn't give the "resume" card in quick settings after a reboot.
- **Work:** move `PlaybackService` to `MediaLibraryService`. That also opens the door to Android Auto and Wear.

## Needs a decision (unstable API)

### 15. Audio offload

**Status:** Open, waiting for a decision on the unstable API.

- **Docs:** [battery consumption](https://developer.android.com/media/media3/exoplayer/battery-consumption) recommends it for long screen-off playback. Device support varies, and it blocks effects such as speed changes.
- **Impact:** probably the largest battery saving available for a music player.
- **Catch:** `AudioOffloadPreferences` and `setAudioOffloadPreferences` are `@UnstableApi`, so this needs explicit approval under the stable-APIs-only rule.

## From reading the code (no doc rule behind these)

- **Seek bar** ✅ Done 2026-11-28: it redrew every frame while Now Playing was open, even though the thumb moves less than a pixel per frame on long songs. It now wakes only when the bar moves a whole pixel or the time label changes.
- **Text built in code:** `"$artist · $duration"`, `"-${…}"` and `"Unknown"` in `SongMapper` are assembled in code. That's a problem only if the app is translated or supports right-to-left languages.
- **Permission screen after rotation:** `AudioPermissionState.wasDenied` uses `remember`, not saved state. After a rotation, the "Open settings" button disappears until the user taps "Grant access" again.

## Checked and fine

The widget (48dp touch targets, wallpaper-aware contrast), PendingIntent flags, the exported service and media button receiver, the Room schema export and migrations, and the edge-to-edge setup.
