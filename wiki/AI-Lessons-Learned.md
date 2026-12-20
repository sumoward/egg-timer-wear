# AI Lessons Learned — egg-timer-wear

## What helped

- **Reusing proven conventions from `egg-timer-android`**: Inspecting my existing Android phone app first saved a lot of guesswork around Gradle Kotlin DSL setup, version catalogs (`gradle/libs.versions.toml`), Android SDK installation in GitHub Actions, and the `.github/maven-central-mirror.init.gradle` workaround for Maven Central rate limits.
- **Keeping the timer engine pure Kotlin**: Separating `Timer`, `Preset`, `Phase`, `formatCountdown`, `restoreElapsedDeadline`, and `VibrationPatterns` from Android `Service` and `Vibrator` APIs meant I could verify every state transition (360/480/660 s presets, explicit user-started 120 s ice bath, pause/resume without drift, same-boot clock-change immunity, and reboot restoration) with fast JVM JUnit tests without needing an emulator.
- **Checking Wear Compose API signatures directly**: `androidx.wear.compose.material.CircularProgressIndicator` takes a `Float` `progress` parameter rather than Material 3's `() -> Float` lambda. Catching that upfront avoided a compile-fix loop.

## What did not / limitations

- **No Wear OS emulator image on the build VM**: Only a phone `google_apis` Android 35 system image was pre-installed, so I could not capture a genuine Wear OS watch screenshot or test haptic vibration on a watch device. Rather than faking a screenshot or claiming hardware verification, I documented this honestly in the README.
- **Gradle deprecation warnings**: The first build flagged `kotlinOptions` as deprecated in favour of `kotlin { compilerOptions { ... } }`. Running `assembleDebug` and `lint` locally made it easy to spot and clean up before opening the PR.

## What I would do differently next time

- Add a Wear OS Compose UI preview screenshot test (for example via Roborazzi or Paparazzi) so CI can render round and square watch face snapshots on headless Linux without requiring a full Wear OS emulator.
- Test on a physical Wear OS watch to verify haptic vibration intensity, rotary crown scrolling on `ScalingLazyColumn`, and Always-On Display / ambient transitions in real kitchen conditions.
