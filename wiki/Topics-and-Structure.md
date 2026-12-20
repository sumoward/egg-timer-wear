# Topics and Structure

`app/src/main/java/com/sumoward/eggtimer/wear/` contains the application. `Timer.kt` holds Kotlin timing rules, formatting and vibration patterns. `MainActivity.kt` draws the Compose UI and adapts spacing for round and square displays.

`TimerService.kt` runs the foreground notification and schedules alarms against elapsed realtime, which is not moved by clock changes. `TimerStore.kt` saves the state; `TimerBootReceiver.kt` restores after reboot or package replacement. `WearAlertController.kt` handles the repeating completion vibration with the appropriate Android alarm attributes.
