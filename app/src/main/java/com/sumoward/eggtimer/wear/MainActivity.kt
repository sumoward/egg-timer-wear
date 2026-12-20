package com.sumoward.eggtimer.wear

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import androidx.wear.compose.material.scrollAway
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val store by lazy { TimerStore.get(this) }
    private val requestNotifications = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Notification warning is non-blocking; vibration still works. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && savedInstanceState == null) {
            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val timer by store.timer.collectAsStateWithLifecycle()
            WearEggTheme {
                WearEggTimerApp(
                    timer = timer,
                    onStartCook = { TimerService.startCook(this, it) },
                    onStartIceBath = { TimerService.startIceBath(this) },
                    onPause = { TimerService.pause(this) },
                    onResume = { TimerService.resume(this) },
                    onReset = { TimerService.reset(this) },
                    onStopAlert = { TimerService.stopAlert(this) },
                    onDismissCompletion = { TimerService.dismissCompletion(this) },
                    onOpenPrivacy = ::openPrivacyPolicy,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        TimerService.restore(this)
    }

    private fun openPrivacyPolicy() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://sumoward.github.io/egg-timer-site/privacy.html")))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.privacy_browser_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
}

private val YolkGold = Color(0xFFFFCB77)
private val YolkAmber = Color(0xFFEEAE40)
private val IceBlue = Color(0xFF7DD3FC)
private val SurfaceCharcoal = Color(0xFF1F1A14)
private val TrackDark = Color(0xFF33291E)

private val WearEggColors = Colors(
    primary = YolkGold,
    primaryVariant = YolkAmber,
    secondary = IceBlue,
    secondaryVariant = Color(0xFF38BDF8),
    background = Color.Black,
    surface = SurfaceCharcoal,
    error = Color(0xFFFF6B6B),
    onPrimary = Color(0xFF2B1900),
    onSecondary = Color(0xFF002436),
    onBackground = Color(0xFFFFF8ED),
    onSurface = Color(0xFFFFF8ED),
    onSurfaceVariant = Color(0xFFD6C4AF),
    onError = Color.Black,
)

@Composable
private fun WearEggTheme(content: @Composable () -> Unit) {
    MaterialTheme(colors = WearEggColors, content = content)
}

@Composable
private fun WearEggTimerApp(
    timer: Timer?,
    onStartCook: (Preset) -> Unit,
    onStartIceBath: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReset: () -> Unit,
    onStopAlert: () -> Unit,
    onDismissCompletion: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when {
            timer == null -> PresetPickerScreen(onSelect = onStartCook, onOpenPrivacy = onOpenPrivacy)
            timer.isActive -> ActiveCountdownScreen(
                timer = timer,
                onPause = onPause,
                onResume = onResume,
                onReset = onReset,
            )
            else -> CompletionScreen(
                timer = timer,
                onStopAlert = onStopAlert,
                onStartIceBath = onStartIceBath,
                onDismissCompletion = onDismissCompletion,
            )
        }
    }
}

@Composable
private fun PresetPickerScreen(onSelect: (Preset) -> Unit, onOpenPrivacy: () -> Unit) {
    val listState = rememberScalingLazyListState()
    Scaffold(
        timeText = { TimeText(modifier = Modifier.scrollAway(listState)) },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
    ) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            autoCentering = AutoCenteringParams(itemIndex = 1),
        ) {
            item {
                ListHeader {
                    Text(
                        text = stringResource(R.string.preset_header),
                        color = YolkGold,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            items(Preset.entries) { preset ->
                Chip(
                    onClick = { onSelect(preset) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ChipDefaults.secondaryChipColors(
                        backgroundColor = SurfaceCharcoal,
                        contentColor = MaterialTheme.colors.onSurface,
                        secondaryContentColor = MaterialTheme.colors.onSurfaceVariant,
                    ),
                    label = {
                        Text(
                            text = stringResource(preset.chipTitleRes()),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = stringResource(preset.chipDescriptionRes()),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
            item {
                Text(
                    text = stringResource(R.string.preset_hint),
                    style = MaterialTheme.typography.caption3,
                    color = MaterialTheme.colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            item {
                CompactChip(
                    onClick = onOpenPrivacy,
                    label = { Text(stringResource(R.string.privacy)) },
                )
            }
        }
    }
}

@Composable
private fun ActiveCountdownScreen(
    timer: Timer,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReset: () -> Unit,
) {
    var now by remember(timer.endAtElapsedMillis) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(timer.endAtElapsedMillis) {
        now = SystemClock.elapsedRealtime()
        while (timer.endAtElapsedMillis != null && timer.millisLeft(now) > 0L) {
            val left = timer.millisLeft(now)
            delay((left % 1000L).takeIf { it > 0L } ?: 1000L)
            now = SystemClock.elapsedRealtime()
        }
    }

    val isRound = LocalConfiguration.current.isScreenRound
    val millisLeft = timer.millisLeft(now)
    val displaySeconds = timer.displaySeconds(now)
    val formattedTime = formatCountdown(millisLeft)
    val spokenTime = stringResource(R.string.countdown_accessible, displaySeconds / 60, displaySeconds % 60)
    val accent = if (timer.phase == Phase.ICE_BATH) IceBlue else YolkGold
    val phaseLabel = when {
        timer.isPaused -> stringResource(R.string.status_paused)
        timer.phase == Phase.ICE_BATH -> stringResource(R.string.phase_ice_bath)
        else -> stringResource(timer.preset.cookPhaseRes())
    }

    Scaffold(timeText = { TimeText() }) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                progress = timer.progress(now),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isRound) 4.dp else 8.dp),
                startAngle = 270f,
                endAngle = 270f,
                indicatorColor = accent,
                trackColor = TrackDark,
                strokeWidth = 6.dp,
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isRound) 20.dp else 14.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = phaseLabel,
                    style = MaterialTheme.typography.caption1,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = formattedTime,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .clearAndSetSemantics { contentDescription = spokenTime },
                    fontSize = 34.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colors.onBackground,
                    maxLines = 1,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactChip(
                        onClick = if (timer.isPaused) onResume else onPause,
                        colors = ChipDefaults.primaryChipColors(
                            backgroundColor = accent,
                            contentColor = if (timer.phase == Phase.ICE_BATH) {
                                MaterialTheme.colors.onSecondary
                            } else {
                                MaterialTheme.colors.onPrimary
                            },
                        ),
                        label = {
                            Text(
                                text = stringResource(
                                    if (timer.isPaused) R.string.action_resume else R.string.action_pause,
                                ),
                                maxLines = 1,
                            )
                        },
                    )
                    CompactChip(
                        onClick = onReset,
                        colors = ChipDefaults.secondaryChipColors(
                            backgroundColor = SurfaceCharcoal,
                            contentColor = MaterialTheme.colors.onSurface,
                        ),
                        label = {
                            Text(
                                text = stringResource(R.string.action_reset),
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletionScreen(
    timer: Timer,
    onStopAlert: () -> Unit,
    onStartIceBath: () -> Unit,
    onDismissCompletion: () -> Unit,
) {
    val listState = rememberScalingLazyListState()
    val cooling = timer.phase == Phase.ICE_BATH
    val titleRes = if (cooling) R.string.ice_bath_done_title else R.string.cook_done_title
    val hintRes = if (cooling) R.string.ice_bath_done_hint else R.string.cook_done_hint

    Scaffold(
        timeText = { TimeText(modifier = Modifier.scrollAway(listState)) },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
    ) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            autoCentering = AutoCenteringParams(itemIndex = 0),
        ) {
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.title3,
                        color = if (cooling) IceBlue else YolkGold,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(hintRes),
                        style = MaterialTheme.typography.caption2,
                        color = MaterialTheme.colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            if (timer.alerting) {
                item {
                    Chip(
                        onClick = onStopAlert,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ChipDefaults.primaryChipColors(
                            backgroundColor = YolkGold,
                            contentColor = MaterialTheme.colors.onPrimary,
                        ),
                        label = {
                            Text(
                                text = stringResource(R.string.action_stop_alert),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
            if (!cooling) {
                item {
                    Chip(
                        onClick = onStartIceBath,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ChipDefaults.primaryChipColors(
                            backgroundColor = IceBlue,
                            contentColor = MaterialTheme.colors.onSecondary,
                        ),
                        label = {
                            Text(
                                text = stringResource(R.string.action_start_ice_bath),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
                if (!timer.alerting) {
                    item {
                        Chip(
                            onClick = onDismissCompletion,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ChipDefaults.secondaryChipColors(
                                backgroundColor = SurfaceCharcoal,
                                contentColor = MaterialTheme.colors.onSurface,
                            ),
                            label = {
                                Text(
                                    text = stringResource(R.string.action_skip_ice_bath),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            } else if (!timer.alerting) {
                item {
                    Chip(
                        onClick = onDismissCompletion,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ChipDefaults.primaryChipColors(
                            backgroundColor = YolkGold,
                            contentColor = MaterialTheme.colors.onPrimary,
                        ),
                        label = {
                            Text(
                                text = stringResource(R.string.action_cook_another),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }
    }
}

private fun Preset.chipTitleRes(): Int = when (this) {
    Preset.SOFT -> R.string.preset_soft
    Preset.MEDIUM -> R.string.preset_medium
    Preset.HARD -> R.string.preset_hard
}

private fun Preset.chipDescriptionRes(): Int = when (this) {
    Preset.SOFT -> R.string.preset_soft_desc
    Preset.MEDIUM -> R.string.preset_medium_desc
    Preset.HARD -> R.string.preset_hard_desc
}
