package com.litephone.app

import android.app.KeyguardManager
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.litephone.app.domain.WeatherFormatter
import com.litephone.app.domain.model.ThemeMode
import com.litephone.app.ui.theme.LitePhoneTheme
import com.litephone.app.ui.theme.PillShape
import com.litephone.app.ui.theme.tabular
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

/**
 * Minimalist Calm Lock Screen displayed over the keyguard when enabled in Lite Phone settings,
 * handing off cleanly to biometric/PIN unlock when the user swipes up or taps Unlock.
 */
class LockScreenActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        enableEdgeToEdge()

        val container = (application as LitePhoneApplication).container

        setContent {
            val persisted by container.focusRepository.state.collectAsStateWithLifecycle()
            val media by container.mediaPlaybackController.mediaState.collectAsStateWithLifecycle()
            val digestItems by container.notificationDigestRepository.digestItems.collectAsStateWithLifecycle()
            var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

            LaunchedEffect(Unit) {
                container.mediaPlaybackController.refresh()
                while (true) {
                    nowMs = System.currentTimeMillis()
                    delay(15_000L)
                }
            }

            val clockText = remember(nowMs) {
                DateFormat.getTimeFormat(this@LockScreenActivity).format(Date(nowMs))
            }
            val dateText = remember(nowMs) {
                Instant.ofEpochMilli(nowMs)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
            }

            fun requestUnlock() {
                val km = getSystemService(KeyguardManager::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && km != null && km.isKeyguardLocked) {
                    km.requestDismissKeyguard(
                        this@LockScreenActivity,
                        object : KeyguardManager.KeyguardDismissCallback() {
                            override fun onDismissSucceeded() {
                                finish()
                            }

                            override fun onDismissCancelled() = Unit
                        },
                    )
                } else {
                    finish()
                }
            }

            LitePhoneTheme(
                themeMode = if (persisted.bedtimeModeEnabled) ThemeMode.AMOLED else persisted.themeMode,
                useDynamicColor = persisted.useDynamicColor,
                fontStyle = persisted.fontStyle,
                fontScale = persisted.fontScale,
                fontWeightOffset = persisted.fontWeightOffset,
            ) {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            var dragTotal = 0f
                            detectVerticalDragGestures(
                                onDragEnd = { dragTotal = 0f },
                                onVerticalDrag = { _, dragAmount ->
                                    dragTotal += dragAmount
                                    if (dragTotal < -120f) {
                                        dragTotal = 0f
                                        requestUnlock()
                                    }
                                },
                            )
                        },
                    containerColor = MaterialTheme.colorScheme.background,
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 28.dp, vertical = 32.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = clockText,
                                style = MaterialTheme.typography.displayLarge.tabular(),
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            persisted.weatherCache?.let { cache ->
                                val temp = WeatherFormatter.formatTemperature(
                                    cache.temperatureCelsius,
                                    persisted.useFahrenheit,
                                )
                                Text(
                                    text = "$temp ${WeatherFormatter.conditionLabel(cache.weatherCode)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (digestItems.isNotEmpty()) {
                                Surface(
                                    shape = PillShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.NotificationsNone,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "${digestItems.size} batched in Digest",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                            }
                        }

                        media?.let { playback ->
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = playback.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (playback.artist.isNotBlank()) {
                                            Text(
                                                text = playback.artist,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { container.mediaPlaybackController.skipPrevious() }) {
                                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous")
                                    }
                                    IconButton(onClick = { container.mediaPlaybackController.togglePlayPause() }) {
                                        Icon(
                                            if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = "Play or pause",
                                        )
                                    }
                                    IconButton(onClick = { container.mediaPlaybackController.skipNext() }) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next")
                                    }
                                }
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Swipe up or tap to unlock",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { requestUnlock() },
                                shape = PillShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                            ) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = null)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Unlock", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
