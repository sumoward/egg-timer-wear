package com.sumoward.eggtimer.wear

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class TimerService : Service() {
    private val store by lazy { TimerStore.get(this) }
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wakeLock: PowerManager.WakeLock
    private val alerts by lazy { WearAlertController(this) }
    private val checkDeadline = Runnable { updateForeground() }
    private val alarmManager by lazy { getSystemService(AlarmManager::class.java) }
    private val deadlineIntent by lazy {
        PendingIntent.getForegroundService(
            this,
            0,
            Intent(this, TimerService::class.java).setAction(CHECK_DEADLINE),
            PendingIntent.FLAG_IMMUTABLE,
        )
    }
    private val clockChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateForeground()
        }
    }

    override fun onCreate() {
        super.onCreate()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:countdown")
        ContextCompat.registerReceiver(
            this,
            clockChanges,
            IntentFilter(Intent.ACTION_TIME_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(
                    RUNNING_CHANNEL,
                    getString(R.string.countdown_channel),
                    NotificationManager.IMPORTANCE_LOW,
                ),
                NotificationChannel(
                    DONE_CHANNEL,
                    getString(R.string.done_channel),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    enableVibration(true)
                    vibrationPattern = VibrationPatterns.COOK_DONE_TIMINGS
                },
            ),
        )
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val now = SystemClock.elapsedRealtime()
        val previous = store.timer.value?.finishIfDue(now)
        val next = when (intent?.action) {
            START_COOK -> if (previous == null) {
                val presetName = intent.getStringExtra(EXTRA_PRESET)
                val preset = presetName?.let { runCatching { Preset.valueOf(it) }.getOrNull() } ?: Preset.SOFT
                Timer.cook(preset, now)
            } else {
                previous
            }
            START_ICE_BATH -> previous?.startIceBath(now)
            PAUSE -> previous?.pause(now)
            RESUME -> previous?.resume(now)
            RESET -> null
            DISMISS_COMPLETION -> previous?.dismissCompletion()
            STOP_ALERT -> previous?.stopAlert()
            else -> previous
        }
        return updateForeground(next)
    }

    private fun updateForeground(candidate: Timer? = store.timer.value): Int {
        handler.removeCallbacks(checkDeadline)
        val now = SystemClock.elapsedRealtime()
        val timer = candidate?.finishIfDue(now)
        store.save(timer)
        updateWakeupDeadline(timer?.endAtElapsedMillis)

        if (timer == null || (!timer.isActive && !timer.alerting)) {
            alerts.stop()
            releaseCountdownLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        val notificationId = if (timer.alerting) ALERT_NOTIFICATION_ID else COUNTDOWN_NOTIFICATION_ID
        ServiceCompat.startForeground(this, notificationId, buildNotification(timer, now), serviceType)

        if (timer.alerting) {
            alerts.start(timer.phase)
            releaseCountdownLock()
        } else {
            alerts.stop()
            if (timer.endAtElapsedMillis != null) {
                if (!wakeLock.isHeld) {
                    wakeLock.acquire((Preset.HARD.seconds + 60) * 1000L)
                }
                handler.postDelayed(checkDeadline, timer.millisLeft(now))
            } else {
                releaseCountdownLock()
            }
        }
        return START_STICKY
    }

    private fun updateWakeupDeadline(deadline: Long?) {
        if (deadline == null) {
            alarmManager.cancel(deadlineIntent)
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    deadline,
                    deadlineIntent,
                )
                return
            } catch (_: SecurityException) {
                // Exact-alarm access can be revoked while scheduling.
            }
        }
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            deadline,
            deadlineIntent,
        )
    }

    private fun buildNotification(timer: Timer, now: Long): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val cooling = timer.phase == Phase.ICE_BATH
        val title = when {
            timer.alerting && cooling -> getString(R.string.ice_bath_done_title)
            timer.alerting -> getString(R.string.cook_done_title)
            cooling -> getString(R.string.phase_ice_bath)
            else -> getString(timer.preset.cookPhaseRes())
        }
        val body = when {
            timer.alerting && cooling -> getString(R.string.ice_bath_done_hint)
            timer.alerting -> getString(R.string.cook_done_hint)
            timer.pausedMillis != null -> getString(R.string.notif_paused, formatCountdown(timer.pausedMillis))
            cooling -> getString(R.string.notif_ice_running)
            else -> getString(R.string.notif_cook_running)
        }

        return NotificationCompat.Builder(this, if (timer.alerting) DONE_CHANNEL else RUNNING_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(!timer.alerting)
            .setCategory(if (timer.alerting) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_PROGRESS)
            .apply {
                if (timer.alerting) {
                    addAction(0, getString(R.string.action_stop_alert), serviceAction(STOP_ALERT, 1))
                    if (!cooling) {
                        addAction(0, getString(R.string.action_start_ice_bath), serviceAction(START_ICE_BATH, 2))
                    }
                } else {
                    addAction(
                        0,
                        getString(if (timer.isPaused) R.string.action_resume else R.string.action_pause),
                        serviceAction(if (timer.isPaused) RESUME else PAUSE, 3),
                    )
                    addAction(0, getString(R.string.action_reset), serviceAction(RESET, 4))
                }
                if (timer.endAtElapsedMillis != null) {
                    setWhen(System.currentTimeMillis() + timer.millisLeft(now))
                    setShowWhen(true)
                    setUsesChronometer(true)
                    setChronometerCountDown(true)
                }
            }
            .build()
    }

    private fun serviceAction(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, TimerService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE,
        )

    private fun releaseCountdownLock() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    override fun onDestroy() {
        handler.removeCallbacks(checkDeadline)
        unregisterReceiver(clockChanges)
        alerts.stop()
        releaseCountdownLock()
        super.onDestroy()
    }

    companion object {
        private const val COUNTDOWN_NOTIFICATION_ID = 1
        private const val ALERT_NOTIFICATION_ID = 2
        private const val RUNNING_CHANNEL = "wear_countdown"
        private const val DONE_CHANNEL = "wear_timer_finished"
        private const val EXTRA_PRESET = "preset"
        private const val START_COOK = "start_cook"
        private const val START_ICE_BATH = "start_ice_bath"
        private const val CHECK_DEADLINE = "check_deadline"
        private const val PAUSE = "pause"
        private const val RESUME = "resume"
        private const val RESET = "reset"
        private const val STOP_ALERT = "stop_alert"
        private const val DISMISS_COMPLETION = "dismiss_completion"

        fun startCook(context: Context, preset: Preset) {
            context.startService(
                Intent(context, TimerService::class.java)
                    .setAction(START_COOK)
                    .putExtra(EXTRA_PRESET, preset.name),
            )
        }

        fun startIceBath(context: Context) = send(context, START_ICE_BATH)
        fun pause(context: Context) = send(context, PAUSE)
        fun resume(context: Context) = send(context, RESUME)
        fun reset(context: Context) = send(context, RESET)
        fun stopAlert(context: Context) = send(context, STOP_ALERT)
        fun dismissCompletion(context: Context) = send(context, DISMISS_COMPLETION)

        fun restore(context: Context, fromBoot: Boolean = false) {
            val timer = TimerStore.get(context).timer.value ?: return
            if (timer.isActive || timer.alerting) {
                val intent = Intent(context, TimerService::class.java)
                if (fromBoot) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        private fun send(context: Context, action: String) {
            context.startService(Intent(context, TimerService::class.java).setAction(action))
        }
    }
}

internal fun Preset.cookPhaseRes(): Int = when (this) {
    Preset.SOFT -> R.string.phase_soft_cook
    Preset.MEDIUM -> R.string.phase_medium_cook
    Preset.HARD -> R.string.phase_hard_cook
}
