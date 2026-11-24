package com.litephone.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.litephone.app.domain.model.PermissionState
import com.litephone.app.ui.theme.PillShape

@Composable
fun PermissionsScreen(
    permissions: PermissionState,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onBack: () -> Unit,
    onSetDefaultLauncher: () -> Unit = {},
    onSetDefaultDialer: () -> Unit = {},
    onOpenNotificationListenerSettings: () -> Unit = {},
    onRequestUsageAccess: () -> Unit = {},
    onRequestActivityRecognition: () -> Unit = {},
    onRequestCoarseLocation: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var showRestrictedGuide by rememberSaveable(permissions.accessibilityEnabled) {
        mutableStateOf(!permissions.accessibilityEnabled)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Setup & permissions",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = "Lite Phone works locally on your device. Grant Focus Guard to keep non-allowed apps paused while a timer runs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    ) {
                        PermissionCardHeader(
                            icon = Icons.Rounded.Shield,
                            title = "App Blocker (Focus Guard)",
                            granted = permissions.accessibilityEnabled,
                            badgeText = if (permissions.accessibilityEnabled) "Active" else "Needed",
                            isRequired = true,
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Detects foreground app launches during an active session so distracting apps pause and Settings stays guarded until time is up.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = onOpenAccessibilitySettings,
                            shape = PillShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (permissions.accessibilityEnabled) {
                                    "Accessibility Settings"
                                } else {
                                    "Open Accessibility Settings"
                                },
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showRestrictedGuide = !showRestrictedGuide },
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Greyed out on Android 13+?",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Icon(
                                        imageVector = if (showRestrictedGuide) {
                                            Icons.Rounded.ExpandLess
                                        } else {
                                            Icons.Rounded.ExpandMore
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                AnimatedVisibility(visible = showRestrictedGuide) {
                                    Column(modifier = Modifier.padding(top = 10.dp)) {
                                        Text(
                                            text = "1. Tap Open App Info below.\n2. Tap the ⋮ menu in the top-right corner.\n3. Choose Allow restricted settings, then return to Accessibility and turn on Lite Phone Focus Guard.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        FilledTonalButton(
                                            onClick = onOpenAppInfoSettings,
                                            shape = PillShape,
                                        ) {
                                            Text("Open App Info")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SimplePermissionCard(
                    icon = Icons.Rounded.Home,
                    title = "Default Home Launcher",
                    description = "Makes Lite Phone your everyday calm home screen and keeps your Home gesture inside Focus Hub during sessions.",
                    granted = permissions.isDefaultLauncher,
                    badgeText = if (permissions.isDefaultLauncher) "Active" else "Recommended",
                    actionLabel = if (permissions.isDefaultLauncher) {
                        "Home App Settings"
                    } else {
                        "Set as Default Home"
                    },
                    onAction = onSetDefaultLauncher,
                )
            }

            item {
                val dialerReady = permissions.isDefaultDialer && permissions.phonePermissionsGranted
                SimplePermissionCard(
                    icon = Icons.Rounded.Phone,
                    title = "Default Phone & Voicemail",
                    description = "Enables Lite Phone's bundled expressive dialer, in-call screen, and configurable on-device voicemail answering machine.",
                    granted = dialerReady,
                    badgeText = if (dialerReady) "Active" else "Recommended",
                    actionLabel = when {
                        !permissions.isDefaultDialer -> "Set as Default Phone"
                        !permissions.phonePermissionsGranted -> "Grant Phone & Mic Permissions"
                        else -> "Open Phone & Voicemail"
                    },
                    onAction = onSetDefaultDialer,
                )
            }

            item {
                SimplePermissionCard(
                    icon = Icons.Rounded.DoNotDisturbOn,
                    title = "Do Not Disturb Access",
                    description = "Lets Lite Phone silence alerts automatically when a focus session starts and restore your previous state afterward.",
                    granted = permissions.dndAccessGranted,
                    badgeText = if (permissions.dndAccessGranted) "Granted" else "Recommended",
                    actionLabel = if (permissions.dndAccessGranted) {
                        "Review DND Settings"
                    } else {
                        "Open DND Access"
                    },
                    onAction = onOpenDndSettings,
                )
            }

            item {
                SimplePermissionCard(
                    icon = Icons.Rounded.Notifications,
                    title = "Notifications",
                    description = "Keeps an unobtrusive timer visible while focusing and notifies you once a session finishes.",
                    granted = permissions.notificationsGranted,
                    badgeText = if (permissions.notificationsGranted) "Allowed" else "Needed",
                    actionLabel = if (permissions.notificationsGranted) {
                        "Notification Settings"
                    } else {
                        "Allow Notifications"
                    },
                    onAction = onRequestNotifications,
                )
            }

            item {
                SimplePermissionCard(
                    icon = Icons.Rounded.Alarm,
                    title = "Exact Alarms",
                    description = "Ensures timed focus sessions and DND restoration complete right on schedule even while the screen is off.",
                    granted = permissions.exactAlarmsGranted,
                    badgeText = if (permissions.exactAlarmsGranted) "Granted" else "Recommended",
                    actionLabel = if (permissions.exactAlarmsGranted) {
                        "Review Alarm Settings"
                    } else {
                        "Allow Exact Alarms"
                    },
                    onAction = onOpenExactAlarmSettings,
                )
            }

            item {
                Text(
                    text = "Optional Home Glance",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }

            item {
                SimplePermissionCard(
                    icon = Icons.Rounded.Notifications,
                    title = "Notification Digest & Previews",
                    description = "Shows inline notification previews beneath your pinned apps and batches non-essential notifications into a calm digest.",
                    granted = permissions.notificationListenerGranted,
                    badgeText = if (permissions.notificationListenerGranted) "Active" else "Recommended",
                    actionLabel = if (permissions.notificationListenerGranted) {
                        "Notification Access Settings"
                    } else {
                        "Enable Notification Access"
                    },
                    onAction = onOpenNotificationListenerSettings,
                )
            }

            item {
                SimplePermissionCard(
                    icon = Icons.Rounded.QueryStats,
                    title = "Usage Access (Screen Time)",
                    description = "Lets the minimal clock strip display today's app usage and highlight distracting apps.",
                    granted = permissions.usageStatsGranted,
                    badgeText = if (permissions.usageStatsGranted) "Granted" else "Optional",
                    actionLabel = if (permissions.usageStatsGranted) {
                        "Usage Access Settings"
                    } else {
                        "Allow Usage Access"
                    },
                    onAction = onRequestUsageAccess,
                )
            }

            item {
                SimplePermissionCard(
                    icon = Icons.Rounded.DirectionsWalk,
                    title = "Physical Activity (Steps)",
                    description = "Reads the device's low-power step counter to show your daily steps beneath the clock.",
                    granted = permissions.activityRecognitionGranted,
                    badgeText = if (permissions.activityRecognitionGranted) "Granted" else "Optional",
                    actionLabel = if (permissions.activityRecognitionGranted) {
                        "Activity Permission Active"
                    } else {
                        "Allow Activity Recognition"
                    },
                    onAction = onRequestActivityRecognition,
                )
            }

            item {
                SimplePermissionCard(
                    icon = Icons.Rounded.LocationOn,
                    title = "Approximate Location (Weather)",
                    description = "Shows local temperature and conditions under the clock. You can also search a city manually without location access.",
                    granted = permissions.coarseLocationGranted,
                    badgeText = if (permissions.coarseLocationGranted) "Granted" else "Optional",
                    actionLabel = if (permissions.coarseLocationGranted) {
                        "Location Permission Active"
                    } else {
                        "Allow Approximate Location"
                    },
                    onAction = onRequestCoarseLocation,
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SimplePermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    badgeText: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
        ) {
            PermissionCardHeader(
                icon = icon,
                title = title,
                granted = granted,
                badgeText = badgeText,
                isRequired = false,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (granted) {
                OutlinedButton(
                    onClick = onAction,
                    shape = PillShape,
                ) {
                    Text(actionLabel)
                }
            } else {
                FilledTonalButton(
                    onClick = onAction,
                    shape = PillShape,
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun PermissionCardHeader(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    badgeText: String,
    isRequired: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (granted) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (granted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(9.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        val containerColor = when {
            granted -> MaterialTheme.colorScheme.primaryContainer
            isRequired -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.secondaryContainer
        }
        val contentColor = when {
            granted -> MaterialTheme.colorScheme.onPrimaryContainer
            isRequired -> MaterialTheme.colorScheme.onTertiaryContainer
            else -> MaterialTheme.colorScheme.onSecondaryContainer
        }

        Surface(
            shape = PillShape,
            color = containerColor,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (granted) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor,
                )
            }
        }
    }
}
