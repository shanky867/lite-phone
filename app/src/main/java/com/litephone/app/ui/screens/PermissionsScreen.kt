package com.litephone.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.litephone.app.domain.model.PermissionState
import com.litephone.app.ui.components.ExpressiveAdaptiveContainer
import com.litephone.app.ui.components.ExpressiveAppTopBar
import com.litephone.app.ui.components.ExpressiveHeroCard
import com.litephone.app.ui.components.ExpressiveTopBarIconButton
import com.litephone.app.ui.theme.MdSpacing
import com.litephone.app.ui.theme.PillShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsScreen(
    permissions: PermissionState,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestUsageAccess: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var showRestrictedGuide by rememberSaveable(permissions.accessibilityEnabled) {
        mutableStateOf(false)
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val motionScheme = MaterialTheme.motionScheme

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ExpressiveAppTopBar(
                title = "Setup & permissions",
                navigationIcon = {
                    ExpressiveTopBarIconButton(
                        onClick = onBack,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                    )
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        ExpressiveAdaptiveContainer(
            maxWidth = 840.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = MdSpacing.md, vertical = MdSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Text(
                        text = "Lite Phone works locally on your device. Focus Guard (Accessibility) monitors foreground app switches without reading screen content.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = MdSpacing.xxs, vertical = MdSpacing.xxs),
                    )
                }

                item {
                    ExpressiveHeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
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
                                badgeText = if (permissions.accessibilityEnabled) "Active" else "Required",
                                isRequired = !permissions.accessibilityEnabled,
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Detects when a blocked app opens during focus sessions, or when a limited/paused app launches, and steps in cleanly without reading screen content.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Spacer(modifier = Modifier.height(MdSpacing.md))

                            Button(
                                onClick = onOpenAccessibilitySettings,
                                shape = PillShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = if (permissions.accessibilityEnabled) {
                                        "Accessibility Settings"
                                    } else {
                                        "Open Accessibility Settings"
                                    },
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                )
                            }

                            Spacer(modifier = Modifier.height(MdSpacing.sm))

                            Surface(
                                onClick = { showRestrictedGuide = !showRestrictedGuide },
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Greyed out on Android 13+?",
                                            style = MaterialTheme.typography.titleSmallEmphasized,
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

                                    AnimatedVisibility(
                                        visible = showRestrictedGuide,
                                        enter = fadeIn(motionScheme.defaultEffectsSpec()) +
                                            expandVertically(motionScheme.defaultSpatialSpec()),
                                        exit = fadeOut(motionScheme.fastEffectsSpec()) +
                                            shrinkVertically(motionScheme.fastSpatialSpec()),
                                    ) {
                                        Column(modifier = Modifier.padding(top = 10.dp)) {
                                            Text(
                                                text = "1. Tap Open App Info below.\n2. Tap the ⋮ menu in the top-right corner.\n3. Choose Allow restricted settings, then return to Accessibility and turn on Lite Phone Focus Guard.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(modifier = Modifier.height(MdSpacing.sm))
                                            FilledTonalButton(
                                                onClick = onOpenAppInfoSettings,
                                                shape = PillShape,
                                            ) {
                                                Text("Open App Info", style = MaterialTheme.typography.labelLargeEmphasized)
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
                        icon = Icons.Rounded.QueryStats,
                        title = "Usage Access (Daily App Limits)",
                        description = "Reads today's per-app foreground time so per-app daily limits can pause or block apps after your budget runs out.",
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
                    Spacer(modifier = Modifier.height(MdSpacing.md))
                }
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
    ExpressiveHeroCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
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
                    Text(actionLabel, style = MaterialTheme.typography.labelLargeEmphasized)
                }
            } else {
                FilledTonalButton(
                    onClick = onAction,
                    shape = PillShape,
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLargeEmphasized)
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
                shape = MaterialTheme.shapes.large,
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
            Spacer(modifier = Modifier.width(MdSpacing.sm))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMediumEmphasized,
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
