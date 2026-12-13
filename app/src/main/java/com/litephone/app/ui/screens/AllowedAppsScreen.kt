package com.litephone.app.ui.screens

import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.litephone.app.domain.model.InstalledAppInfo
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.components.MonochromeAppIcon
import com.litephone.app.ui.components.ExpressiveAdaptiveContainer
import com.litephone.app.ui.components.ExpressiveAppTopBar
import com.litephone.app.ui.components.ExpressiveEmptyState
import com.litephone.app.ui.components.ExpressiveSearchBar
import com.litephone.app.ui.components.ExpressiveSegmentedSelector
import com.litephone.app.ui.components.ExpressiveTopBarIconButton
import com.litephone.app.ui.components.expressiveGroupItemShape
import com.litephone.app.ui.theme.MdSpacing
import com.litephone.app.ui.theme.springPressScale
import com.litephone.app.ui.theme.tabular

private enum class AllowedFilter {
    ALL,
    ALLOWED,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllowedAppsScreen(
    uiState: LitePhoneUiState,
    onToggleAllowedPackage: (String) -> Unit,
    loadAppIcon: suspend (String) -> Drawable?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(AllowedFilter.ALL) }

    val allowedPackages = uiState.persisted.allowedPackages
    val allowedCount = remember(uiState.installedApps, allowedPackages) {
        uiState.installedApps.count { it.packageName in allowedPackages }
    }

    val filteredApps = remember(uiState.installedApps, allowedPackages, searchQuery, filter) {
        val trimmedQuery = searchQuery.trim()
        uiState.installedApps.filter { app ->
            val matchesFilter = when (filter) {
                AllowedFilter.ALL -> true
                AllowedFilter.ALLOWED -> app.packageName in allowedPackages
            }
            val matchesQuery = trimmedQuery.isEmpty() ||
                app.label.contains(trimmedQuery, ignoreCase = true) ||
                app.packageName.contains(trimmedQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ExpressiveAppTopBar(
                title = "Allowed apps",
                subtitle = if (allowedPackages.isEmpty()) {
                    "None selected · calls only"
                } else {
                    "${allowedPackages.size} selected"
                },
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
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MdSpacing.md),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Phone calls, emergency dialer, and ringing alarms always work. System Settings and app installers stay locked during focus and cannot be allowlisted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(MdSpacing.sm))

                ExpressiveSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search installed apps",
                    modifier = Modifier.padding(horizontal = MdSpacing.md),
                )

                Spacer(modifier = Modifier.height(MdSpacing.xs))

                ExpressiveSegmentedSelector(
                    options = AllowedFilter.entries,
                    selected = filter,
                    onSelect = { filter = it },
                    label = { item ->
                        when (item) {
                            AllowedFilter.ALL -> "All (${uiState.installedApps.size})"
                            AllowedFilter.ALLOWED -> "Allowed ($allowedCount)"
                        }
                    },
                    modifier = Modifier.padding(horizontal = MdSpacing.md),
                )

                Spacer(modifier = Modifier.height(MdSpacing.xs))

                when {
                    uiState.isLoadingApps && uiState.installedApps.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(MdSpacing.xl),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            LinearWavyProgressIndicator(
                                modifier = Modifier.fillMaxWidth(0.65f),
                            )
                            Spacer(modifier = Modifier.height(MdSpacing.md))
                            Text(
                                text = "Loading installed apps...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    filteredApps.isEmpty() -> {
                        ExpressiveEmptyState(
                            icon = if (filter == AllowedFilter.ALLOWED && allowedCount == 0) {
                                Icons.Rounded.Apps
                            } else {
                                Icons.Rounded.SearchOff
                            },
                            title = if (filter == AllowedFilter.ALLOWED && allowedCount == 0) {
                                "No apps allowed yet"
                            } else {
                                "No matching apps"
                            },
                            subtitle = if (filter == AllowedFilter.ALLOWED && allowedCount == 0) {
                                "Switch to All to pick essential apps available during Lite Mode."
                            } else {
                                "Try a different app name or clear your search filter."
                            },
                            actionLabel = if (filter == AllowedFilter.ALLOWED && allowedCount == 0) {
                                "Browse all apps"
                            } else if (searchQuery.isNotBlank()) {
                                "Clear search"
                            } else {
                                null
                            },
                            onAction = {
                                if (filter == AllowedFilter.ALLOWED && allowedCount == 0) {
                                    filter = AllowedFilter.ALL
                                } else {
                                    searchQuery = ""
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = MdSpacing.md, vertical = MdSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.xxs),
                        ) {
                            itemsIndexed(
                                items = filteredApps,
                                key = { _, it -> it.packageName },
                            ) { index, app ->
                                val isAllowed = app.packageName in allowedPackages
                                AllowedAppRow(
                                    index = index,
                                    count = filteredApps.size,
                                    app = app,
                                    isAllowed = isAllowed,
                                    loadAppIcon = loadAppIcon,
                                    onToggle = { onToggleAllowedPackage(app.packageName) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AllowedAppRow(
    index: Int,
    count: Int,
    app: InstalledAppInfo,
    isAllowed: Boolean,
    loadAppIcon: suspend (String) -> Drawable?,
    onToggle: () -> Unit,
) {
    val shape = expressiveGroupItemShape(index, count)
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor = if (isAllowed) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (isAllowed) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = if (isAllowed) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .springPressScale(interactionSource, pressedScale = 0.985f)
            .clip(shape)
            .toggleable(
                value = isAllowed,
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Switch,
                onValueChange = { onToggle() },
            ),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = MdSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonochromeAppIcon(
                packageName = app.packageName,
                label = app.label,
                loadAppIcon = loadAppIcon,
                size = 42.dp,
                highlighted = isAllowed,
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(MdSpacing.sm))

            Switch(
                checked = isAllowed,
                onCheckedChange = null,
                thumbContent = if (isAllowed) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}
