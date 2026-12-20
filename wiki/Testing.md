# Testing

Run `testDebugUnitTest`, `assembleDebug` and `lint` with the mirror init script. The JUnit tests cover presets, deadline math, pause/resume, ice-bath gating, clock changes, reboot restoration, formatting and vibration patterns. The same command passed the Ubuntu Wear OS workflow in [PR #1](https://github.com/sumoward/egg-timer-wear/pull/1).

The original build did not run on a Wear OS emulator or physical watch. A device check still needs round and square layouts, rotary input, ambient transitions, and actual vibration/notifications under Battery Saver and Do Not Disturb.
