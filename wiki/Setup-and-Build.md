# Setup and Build

Use JDK 17, Android SDK Platform 35 and Build Tools 34.0.0. Set `ANDROID_HOME` to your SDK and build with the Gradle wrapper:

```sh
./gradlew --init-script .github/maven-central-mirror.init.gradle testDebugUnitTest assembleDebug lint
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`. Enable developer options and wireless ADB debugging on a Wear OS 3.0+ watch, pair/connect with the ports shown on the watch and run:

```sh
adb pair <watch-ip>:<pair-port>
adb connect <watch-ip>:<debug-port>
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The app is sideloaded, not published on Google Play.
