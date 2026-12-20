# Play release preparation

`metadata/android/en-US` holds the English listing draft for the standalone Wear OS application. For a signing-independent check:

```sh
./gradlew bundleRelease
```

The resulting unsigned bundle is `app/build/outputs/bundle/release/app-release.aab`. Configure the owner's Play upload key before building a signed release bundle. Use the Wear OS distribution track and capture screenshots of the running app on a compatible watch or emulator.

The in-app Privacy button opens https://sumoward.github.io/egg-timer-site/privacy.html on watches with a browser. Verify the page is live before supplying it in Play Console. Review the foreground service and exact alarm declarations against the timer behavior and current Play policy; do not assume either permission will be approved.
