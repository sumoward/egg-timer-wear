# AI Lessons Learned — Egg, exactly — Wear OS

## Reusing Android code did not make Wear Compose identical

The agent reused Gradle conventions and the Maven Central mirror workaround from the phone app, but checked the Wear Compose API: its progress indicator takes a `Float`, unlike the Material 3 lambda variant. The original build also surfaced the `kotlinOptions` deprecation. Separating pure timer logic kept the JUnit feedback loop independent of a watch.

## A passing build cannot feel a vibration

The final [PR #1](https://github.com/sumoward/egg-timer-wear/pull/1) passed tests, debug build and lint, and Devin Review reported no findings. A follow-up commit still marked completion vibrations with `USAGE_ALARM` to address Battery Saver behavior, using `VibrationAttributes` on newer Android releases and `AudioAttributes` on older ones.

Only a phone system image was available to the build agent. Neither the CI build nor the vibration pattern tests verified haptic strength, ambient transitions, or actual delivery in Battery Saver/Do Not Disturb on a Wear OS watch.
