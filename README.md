# egg, exactly. — Wear OS

[![Wear OS CI](https://github.com/sumoward/egg-timer-wear/actions/workflows/wear.yml/badge.svg)](https://github.com/sumoward/egg-timer-wear/actions/workflows/wear.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-Compose_for_Wear_OS-7F52FF.svg)](app/build.gradle.kts)

A standalone Kotlin and Jetpack Compose for Wear OS watch app from my "egg, exactly." timer series. Built for large, fridge-cold eggs lowered into already-boiling water and kept at a gentle boil.

| Doneness | Cook time | Yolk |
| --- | --- | --- |
| Soft | 6 minutes (360 s) | Runny & golden |
| Medium | 8 minutes (480 s) | Jammy centre |
| Hard | 11 minutes (660 s) | Firm all the way |

## How it works

1. Tap **Soft**, **Medium**, or **Hard** on the watch as you lower the eggs into boiling water.
2. The countdown tracks an absolute monotonic deadline (`SystemClock.elapsedRealtime()`) so pauses, screen dimming, or wall-clock changes do not introduce drift.
3. Use **Pause** / **Resume** or **Reset** on the watch face or from the ongoing notification.
4. When cooking finishes, the watch vibrates in a repeating pattern and posts a high-priority notification.
5. Transfer the eggs to ice water, then explicitly tap **2-min ice bath** (120 s). I never auto-start the ice bath so you always have time to move the eggs first.

## Watch UI & platform details

- **Round and square watch faces**: uses `ScalingLazyColumn`, `TimeText`, `PositionIndicator`, `Vignette`, and a full-bleed `CircularProgressIndicator` ring that adapts padding for round and square displays.
- **OLED / ambient-friendly palette**: pure black background with warm yolk gold for cooking and cool ice blue for the ice bath.
- **Standalone Wear OS app**: targets Wear OS 3.0+ (`minSdk = 30`, `compileSdk = 35`) with `com.google.android.wearable.standalone = true` — no companion phone app is required.
- **Background reliability**: runs a foreground `TimerService` with `AlarmManager` exact-alarm wakeup, a partial wake lock while counting down, and `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` restoration.

## Build and sideload

This app is not published on Google Play. To install it, build the debug APK from source and sideload it over `adb`.

Requires JDK 17, Android SDK Platform 35, and SDK Build Tools 34.0.0 (`ANDROID_HOME` set).

```sh
./gradlew --init-script .github/maven-central-mirror.init.gradle testDebugUnitTest assembleDebug lint
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

To sideload onto a Wear OS watch over Wi-Fi:

1. On the watch, enable **Developer options** (Settings → System → About → tap Build number 7 times).
2. Enable **ADB debugging** and **Wireless debugging** in Developer options.
3. Pair and connect from your computer, then install:

```sh
adb pair <watch-ip>:<pair-port>
adb connect <watch-ip>:<debug-port>
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Honest limitations

- I have verified the Gradle debug build, Android lint, and all JUnit unit tests locally and in GitHub Actions CI, but I have not yet run or visually verified the APK on a physical Wear OS watch or a Wear OS emulator image.
- Haptic vibration strength and notification wake behaviour can vary across Wear OS watch manufacturers and Do Not Disturb settings.
- The app is not distributed on Google Play and requires building from source and sideloading via `adb`.

## Documentation

- [Wiki](https://github.com/sumoward/egg-timer-wear/wiki) — project notes and AI lessons learned
- [AI Lessons Learned](wiki/AI-Lessons-Learned.md)
- [Accessibility](ACCESSIBILITY.md)
- [Contributing](CONTRIBUTING.md)
- [Security](SECURITY.md)
- [Code of Conduct](CODE_OF_CONDUCT.md)

## Licence

MIT — see [LICENSE](LICENSE).
