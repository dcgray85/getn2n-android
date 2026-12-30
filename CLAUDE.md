# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

**GetN2n for Android**, the guitar tuner. The iOS app is `../Tuner`.
- **UI:** Kotlin and Jetpack Compose.
- **Microphone:** Android's `AudioRecord`.
- **Everything else** comes from the Swift package **TunerKit** ([github.com/dcgray85/TunerKit](https://github.com/dcgray85/TunerKit)): pitch detection (the DSP), the tuner logic (smoothing, fading, per-string checks, celebrations) and the tunings. The app calls it through TunerKit's Kotlin bridge, `AndroidBridge` in that repo (`AndroidTuner`).

**Don't reimplement tuner logic in Kotlin:** change it in TunerKit, so iOS and Android stay the same.

The plan and its status are in `../Tuner/docs/plans/tunerkit-and-android.md` (step 6).

## Build and test

Gradle 9.8, AGP 9.5 (built-in Kotlin 2.4), Compose BOM 2026.05. The Android settings:
- `applicationId` and `namespace` are `com.dcgray.getn2n`, the same as the iOS bundle ID;
- minSdk 28 and target/compile SDK 37;
- arm64-v8a only;
- portrait only.

```sh
./gradlew assembleDebug                # checks out TunerKit and builds the Swift bridge too
./gradlew installDebug
./gradlew testDebugUnitTest            # JVM tests (state mapping)
./gradlew connectedDebugAndroidTest    # on a running emulator or device: the bridge and the engine
./gradlew assembleRelease              # R8 on; signed only if there's a key
```

**Signing:** `getn2n.signing.storeFile` and `getn2n.signing.password` in `~/.gradle/gradle.properties` name the release key (alias `getn2n`); README.md, "Test builds", says how to make it. Without them, release builds are unsigned (`app-release-unsigned.apk`). This repo is public: never put the key, its password or its path here.

**Where TunerKit comes from:** GitHub, at the commit pinned in `gradle.properties` (`tunerkit.repository` and `tunerkit.revision`, a full hash). The `checkoutTunerKit` task clones it into `.tunerkit/TunerKit` (ignored by git) and checks out that commit. It needs the network only for the first build and when the revision changes. The folder survives `./gradlew clean`, so Swift's build cache does too. Treat it as the build's own copy: a checkout discards edits made in it.
- **To change TunerKit and the app together,** add `tunerkit.dir=../TunerKit` to `local.properties` (or pass `-Ptunerkit.dir=../TunerKit`). The build then uses your checkout as it is, and skips `checkoutTunerKit`.
- **After pushing a TunerKit change,** set `tunerkit.revision` to its full commit hash, and keep it in step with the iOS app's `Package.resolved`.

**The Swift side** is built by `buildSwiftBridge` in `app/build.gradle.kts`. It runs `swift build` in TunerKit's `AndroidBridge` with the Swift SDK for Android, through `swiftly`. Gradle reruns it only when TunerKit's or the bridge's Swift sources change. It produces two things under `app/build/generated/swift/`:
- **`jniLibs/arm64-v8a/`** (15 files): `libTunerAndroid.so`, `libSwiftJava.so`, twelve Swift runtime libraries, and the NDK's `libc++_shared.so`;
- **`java/`:** the generated wrapper `com.dcgray.tunerkit.AndroidTuner`, plus swift-java's Java runtime (`org.swift.swiftkit.core`, SwiftKitCore), copied from its sources because it isn't on Maven. The copy drops two `jdk.jfr` annotations Android doesn't have.

**Toolchain requirements,** with defaults in `gradle.properties`; override them with `-P` or in `~/.gradle/gradle.properties`:
- **swiftly** with Swift 6.4.4, and the `swift-6.4.4-RELEASE_android` SDK set up against NDK r30 (`30.0.16248370`). See TunerKit's `CLAUDE.md`, "Android".
- **JDK 25** for swift-java's code generator, found with `/usr/libexec/java_home -v 25`, or set `tunerkit.javaHome`. The app itself compiles to Java 17.
- `tunerkit.swiftly`, `tunerkit.swiftSdkDir` and `tunerkit.ndkDir`, for a toolchain in another place.

**Every Swift library is aligned for 16 KB pages** (Android 15+ and Google Play require it), and AGP strips them through the NDK (`ndkVersion`). R8 keep rules for the bridge and SwiftKitCore are in `app/proguard-rules.pro`; JNI looks these classes up by name.

## Architecture

- **`audio/`**
  - `AudioInput` is the interface: a sample rate and a blocking `read`.
  - `Microphone` opens `AudioRecord` at 48 kHz, mono, `ENCODING_PCM_FLOAT`. It uses the UNPROCESSED source if the device supports it, otherwise VOICE_RECOGNITION; both avoid automatic gain. Failures throw `AudioInputException` with a message for the user.
  - `ChimeCue` makes the sounds for a string's check: the chime (`res/raw/chime.wav`, made by the iOS repo's `scripts/make-chime.py`), then an announcement if TalkBack is on. TalkBack doesn't say when it has finished, so `pauseMillis` estimates it.
- **`tuner/TunerEngine`:** owns the Swift `AndroidTuner` and runs on **one dedicated thread** ("TunerAudio"). The tuner isn't thread-safe, and its `SwiftArena.ofConfined()` is tied to that thread.
  - `run()` opens the input and reads 0.1 s chunks until cancelled. For each chunk it applies queued commands, calls `process`, and publishes a `TunerUiState` to a `StateFlow`.
  - `setTuning` and `startOver` queue commands through a `Channel`.
  - When a string earns its check, it calls `onCheck` (the view model's `ChimeCue`), which returns how long the sound lasts. The tuner is paused until then, because the microphone hears it.
  - The tuner lives as long as the engine, so a pause keeps the checks. `close()` frees it on its thread.
- **`tuner/TunerUiState`:** a snapshot of the tuner's getters, with the mapping helpers (`stateKind`, `tunedMask`).
- **`tuner/TunerViewModel`** (`AndroidViewModel`): holds the engine, starts and stops its audio job, and saves the tuning in SharedPreferences (`tuningName`; names are ids, as on iOS) whether it's a 12-string (`twelveString`), and whether the chime is on (`chime`).
- **`tuner/Song`:** a song from TunerKit's `Song.all`, read through the bridge one value at a time (`Song.all()`), with its details text and search (`matches`). `songSections` groups them, the current tuning first. The search, sections and details follow the iOS app's `SongSection.swift`: change both together. The view model holds the picked song: it's never saved, clears when another tuning is picked, and never changes the 12-string setting.
- **`ui/`**
  - **`MicrophonePermissionGate`:** asks for `RECORD_AUDIO`, and offers Settings once Android stops prompting.
  - **`TunerRoute`:** runs the microphone only while the app is visible, using `LifecycleStartEffect`, as on iOS. Back from the background, the checks clear; a configuration change keeps them.
  - **`TunerScreen`:** the iOS app's `TunerView` in Compose, laid out and coloured to match: the tuning picker (a "glass" pill with a menu, whose last items turn 12-string and the chime on and off), the "All strings in tune" banner, the note readout with the dial, and the string row (a 12-string's pairs stacked, thinner string on top; `heardStrings` lights every string with the heard note, since unison strings can't be told apart). The note's space is kept when there's no note, so the dial never moves. The string row always gets its full height; on a short screen `NoteReadout` closes its gaps, then shrinks the note and the dial (`readoutFit`), always keeping room for the song label. Celebrations pop the chips up low to high, glow, and buzz.
  - **`SongList`:** `SongsButton` (top left), `SongListSheet` (search and sections) and `SongLabel`, which hangs below the picker without taking up height, because reserving space for it would move the dial.
    - The sheet is kept below the status bar from outside: Material 3 1.4.0 pads a sheet by how much of the bar it's under, and a flick to the end of the list set it bouncing without end.
    - On an open foldable, upright or flat and sideways, the sheet covers only the left half (`leftHalfOfFoldable()` in `Hinge.kt`, from Jetpack WindowManager). Everywhere else, including the cover screen and half open sideways, it's the usual sheet.
  - **`Dial`:** the iOS `NeedleView` on a Canvas: ±50 cents over ±60°, ticks every 5, the ±2-cent green band, labels, and a needle that rests faint when nothing is heard.
  - **`Sunburst`:** the background and celebration glow. The cherry-burst gradient and the wood grain use the iOS app's colours, stops and seeded random draws, so both apps show the same grain. It's painted once per size into a bitmap, so animations don't redraw it. `MainActivity` puts it behind every screen.
  - **`Marks`:** a check badge, a check, up/down chevrons and the songs button's note, drawn so the app needs no icon library.
  - **`Theme`:** the iOS colours (`InTune`, `OutOfTune`, secondary text). `Glass` is a warm peach matched by sampling iOS's Liquid Glass over the sunburst.
- **Screenshot mode** (debug builds only, `ScreenshotMode`): launch with a script of pitches in place of the microphone, for screenshots and for trying the screen on an emulator, whose microphone hears nothing. `audio/ScriptedInput` plays it in real time. The script format is the iOS app's, plus `-` for silence; see `ScreenshotMode.kt`.
  ```sh
  adb shell "am start -S -n com.dcgray.getn2n/.MainActivity --es screenshot '40:0,45:0,50:-18' --es tuningName 'Drop D'"
  ```

## App icon

The iOS app's icon (a headstock under a tuner's arc, no wordmark), as an adaptive icon (`res/mipmap-anydpi/ic_launcher.xml`). It has no older bitmap versions, because every Android version the app supports has adaptive icons.
- **Background layer:** the iOS icon's colour, `#0F1012`.
- **Foreground layer:** `res/drawable/ic_launcher_foreground.xml`, a vector.
- **Monochrome layer** for themed icons (Android 13+): `res/drawable/ic_launcher_monochrome.xml`, the same vector in one colour. Only its shape matters; the launcher tints it. Pixel shows themed icons on the home screen only, not in the app drawer.
- **Play Store icon:** `store/play-icon-512.png`, upload it in the Play Console.

The artwork came as a finished package with files for both platforms. If the design changes, replace the iOS and Android files together.

## Testing approach

- **Instrumented tests** (`app/src/androidTest`) run through the real Swift libraries on a device:
  - `AndroidTunerBridgeTest` calls `AndroidTuner` directly;
  - `TunerEngineTest` drives the engine with `SyntheticInput`, plucked strings in place of the microphone.
- **JVM tests** (`app/src/test`) cover pure Kotlin only (state mapping, screenshot scripts, the cents text, how long a cue pauses the tuner, how the readout fits a short screen, the song list's search and grouping); they can't load the Swift libraries.
- **The DSP and tuner-logic tests** live in TunerKit (`swift test`, and `scripts/android-test.sh --run` on Android).
