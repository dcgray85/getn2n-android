<img src="store/play-icon-512.png" alt="GetN2n app icon" width="96" align="right">

# GetN2n for Android

Get in tune. GetN2n is a guitar tuner: pick a tuning, play a string, and turn the peg until the needle sits in the green.

- **Eight tunings:** Standard, Drop D, Half Step Down, Whole Step Down, DADGAD, Open D, Open G and Open E. Your choice is remembered.
- **Songs:** search a list of 41 well-known songs, pick one, and GetN2n switches to its tuning and shows its capo.
- **A dial that shows how far off you are,** in cents, with the note and octave above it.
- **A check on each string** once it has held in tune. Tune them all and GetN2n celebrates.
- **A chime when a string comes into tune,** which you can turn off in the tuning menu. With TalkBack on, GetN2n also says which string: "E on the sixth string is now in tune."
- **12-string guitars:** turn on 12-String in the tuning menu, and every tuning gets its 12-string version, with the four low pairs in octaves and the B and E pairs in unison. The string row shows each pair stacked. The tuner can't tell apart strings tuned to the same note, so each pluck held in tune checks off one of them: pluck each string of a unison pair in turn.
- **Private:** the audio is analyzed on the phone and never recorded, saved or sent anywhere. The app doesn't even have permission to use the internet. See the [privacy policy](https://dcgrayllc.com/privacy/).

It's the Android version of [GetN2n for iPhone and iPad](https://github.com/dcgray85/getn2n), with the same design. The UI is Kotlin and Jetpack Compose, and the microphone is Android's `AudioRecord`. Everything else, the pitch detection and the tuner logic, is the same Swift code as on iOS: [TunerKit](https://github.com/dcgray85/TunerKit), built with the Swift SDK for Android and called from Kotlin.

## Building

The build compiles TunerKit's Swift code for Android, so it needs a Swift toolchain as well as Android's tools. The defaults assume a Mac; on another machine, set the paths listed in `gradle.properties`.

**What to install:**

1. **Android Studio,** with the Android SDK (API 37) and NDK r30 (`30.0.16248370`), from its SDK Manager.
2. **[swiftly](https://www.swift.org/install/),** then Swift 6.4.4 and its Swift SDK for Android:
   ```sh
   swiftly install 6.4.4
   swiftly run swift sdk install https://download.swift.org/swift-6.4.4-release/android-sdk/swift-6.4.4-RELEASE/swift-6.4.4-RELEASE_android.artifactbundle.tar.gz \
       --checksum 02cbb6152920de71709c135d21e4b6797ee136825f834ed68396246f4a20f770 +6.4.4
   ```
3. **Link the Swift SDK to the NDK:**
   ```sh
   ANDROID_NDK_HOME=~/Library/Android/sdk/ndk/30.0.16248370 \
       ~/Library/org.swift.swiftpm/swift-sdks/swift-6.4.4-RELEASE_android.artifactbundle/swift-android/scripts/setup-android-sdk.sh
   ```
4. **JDK 25,** which swift-java's code generator needs. The build finds it with `/usr/libexec/java_home -v 25`, or set `tunerkit.javaHome`.

**Then:**

```sh
./gradlew assembleDebug              # the app, with the Swift side
./gradlew installDebug               # onto a connected phone or emulator
./gradlew testDebugUnitTest          # Kotlin unit tests
./gradlew connectedDebugAndroidTest  # tests through the Swift libraries, on a device
```

The first build clones TunerKit from GitHub into `.tunerkit/`, at the commit pinned in `gradle.properties`, and compiles it. That takes a few minutes; later builds reuse it. To build against your own TunerKit checkout instead, add `tunerkit.dir=../TunerKit` to `local.properties`.

The app runs on Android 9 (API 28) and later, on 64-bit ARM phones, in portrait. The Swift libraries add about 20 MB.

## Screenshot mode

Debug builds can replace the microphone with a script of pitches. That's handy on the emulator, whose microphone hears nothing:

```sh
# E and A tuned, D 18 cents flat
adb shell "am start -S -n com.dcgray.getn2n/.MainActivity --es screenshot '40:0,45:0,50:-18'"
```

Each step is `<MIDI note>:<cents>`, or `-` for silence, played for 1.5 seconds; the last one holds. `--es tuningName 'Drop D'` starts in another tuning, and `--es twelveString true` on a 12-string. Release builds leave this out.

## Test builds

Release builds are signed with your own key, which stays outside this repo. Without one they still build, but come out unsigned, and Android won't install them.

**Once:** make the key. It asks for a password.

```sh
keytool -genkeypair -keystore ~/getn2n-release.jks -storetype PKCS12 -alias getn2n -keyalg RSA -keysize 4096 -validity 10000 -dname 'CN=GetN2n'
```

Then add these lines to `~/.gradle/gradle.properties`, outside this repo (create the file if there isn't one):

```properties
getn2n.signing.storeFile=/Users/you/getn2n-release.jks
getn2n.signing.password=the password
```

Back up the key and its password. Android only installs an update signed with the same key.

**For each build:** raise `versionCode` in `app/build.gradle.kts`, then:

```sh
./gradlew assembleRelease    # app/build/outputs/apk/release/app-release.apk, to send to testers
./gradlew bundleRelease      # app/build/outputs/bundle/release/app-release.aab, for Google Play
```

A phone with a debug build needs it uninstalled first, since that has a different key.

## The repo

| Path | What |
|---|---|
| `app/src/main/java/com/dcgray/getn2n/audio/` | The microphone, and the scripted input for screenshot mode. |
| `app/src/main/java/com/dcgray/getn2n/tuner/` | Runs TunerKit's tuner on a dedicated audio thread and publishes what to show. |
| `app/src/main/java/com/dcgray/getn2n/ui/` | The Compose screens: the tuner, the dial, the sunburst, and the microphone permission. |
| `app/build.gradle.kts` | The Gradle tasks that check out TunerKit and build its Swift code for Android. |
| `store/` | The Play Store icon. |

[CLAUDE.md](CLAUDE.md) explains the architecture, the Swift build and the tests.
