package com.jandrishti.app.feature.nearby

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material.icons.outlined.Wc
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jandrishti.app.BuildConfig
import com.jandrishti.app.core.common.Catalogs
import com.jandrishti.app.core.common.Formatters
import com.jandrishti.app.core.common.UrlResolver
import com.jandrishti.app.core.designsystem.DemoLocationChip
import com.jandrishti.app.core.designsystem.EmptyState
import com.jandrishti.app.core.designsystem.ErrorState
import com.jandrishti.app.core.designsystem.JdAvatar
import com.jandrishti.app.core.designsystem.JdBanner
import com.jandrishti.app.core.designsystem.JdBrandMark
import com.jandrishti.app.core.designsystem.JdCard
import com.jandrishti.app.core.designsystem.JdFilterChip
import com.jandrishti.app.core.designsystem.JdOutlinedButton
import com.jandrishti.app.core.designsystem.JdTextField
import com.jandrishti.app.core.designsystem.RemoteImage
import com.jandrishti.app.core.designsystem.ReportListSkeleton
import com.jandrishti.app.core.designsystem.SectionTitle
import com.jandrishti.app.core.designsystem.StatusBadge
import com.jandrishti.app.core.network.LocationResult
import com.jandrishti.app.core.network.ReportSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyScreen(
    onOpenReport: (String) -> Unit,
    onOpenToilets: () -> Unit,
    onNewReport: () -> Unit,
    onOpenProfile: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NearbyViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showLocationSheet by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.useCurrentLocation()
    }

    LaunchedEffect(state.message) {
        state.message?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.loading && state.reports.isNotEmpty(),
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                item {
                    NearbyHeader(
                        isSignedIn = state.session.isSignedIn,
                        displayName = state.session.user?.display_name ?: state.session.user?.phone_masked,
                        onSignIn = onSignIn,
                        onOpenProfile = onOpenProfile,
                    )
                }

                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                onClick = { showLocationSheet = true },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = state.location.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Within ${state.radiusM / 1000} km · Tap to change",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        Icons.Filled.ArrowDropDown,
                                        contentDescription = "Change location",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }

                            ViewModeToggle(
                                mapView = state.mapView,
                                onSelectList = { if (state.mapView) viewModel.toggleMap() },
                                onSelectMap = { if (!state.mapView) viewModel.toggleMap() },
                            )
                        }

                        if (state.location.isDemo) {
                            Spacer(Modifier.height(8.dp))
                            DemoLocationChip(location = state.location)
                        }
                    }
                }

                item {
                    LazyRow(
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(listOf(1000 to "1 km", 2000 to "2 km", 5000 to "5 km")) { (radius, label) ->
                            JdFilterChip(
                                selected = state.radiusM == radius,
                                onClick = { viewModel.setRadius(radius) },
                                label = label,
                            )
                        }
                    }
                }

                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            JdFilterChip(
                                selected = state.category == null,
                                onClick = { viewModel.setCategory(null) },
                                label = "All",
                            )
                        }
                        items(Catalogs.categories) { category ->
                            JdFilterChip(
                                selected = state.category == category.id,
                                onClick = { viewModel.setCategory(category.id) },
                                label = category.shortLabel,
                            )
                        }
                    }
                }

                item {
                    JdBanner(
                        title = "Find public toilets nearby",
                        body = "Free, accessible and women's facilities within ${state.radiusM / 1000} km.",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        container = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        icon = Icons.Outlined.Wc,
                        actionLabel = "View",
                        onAction = onOpenToilets,
                    )
                }

                item {
                    SectionTitle(
                        text = "Nearby open reports",
                        trailing = if (state.loading) "Refreshing…" else "${state.total} within ${state.radiusM / 1000} km",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }

                if (state.loading && state.reports.isNotEmpty()) {
                    item {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                when {
                    state.loading && state.reports.isEmpty() -> item { ReportListSkeleton() }
                    state.error != null && state.reports.isEmpty() -> item {
                        ErrorState(
                            message = state.error ?: "Couldn't load nearby reports.",
                            onRetry = viewModel::refresh,
                        )
                    }
                    state.mapView -> item {
                        SchematicMap(
                            reports = state.reports,
                            center = state.location,
                            radiusM = state.radiusM,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    state.reports.isEmpty() -> item {
                        EmptyState(
                            icon = Icons.Outlined.Inbox,
                            title = "No reports nearby",
                            subtitle = "Nothing has been reported in this area yet. Be the first to flag an issue.",
                            actionLabel = "Report an issue",
                            onAction = onNewReport,
                        )
                    }
                    else -> items(state.reports, key = { it.id }) { report ->
                        NearbyReportCard(
                            report = report,
                            supporting = state.supportBusyId == report.id,
                            onOpen = { onOpenReport(report.id) },
                            onSupport = {
                                if (state.session.isSignedIn) viewModel.toggleSupport(report) else onSignIn()
                            },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }

    if (showLocationSheet) {
        LocationSheet(
            state = state,
            onDismiss = { showLocationSheet = false },
            onQueryChange = viewModel::onLocationQueryChange,
            onSelect = { result ->
                viewModel.selectLocality(result)
                showLocationSheet = false
            },
            onUseCurrent = {
                showLocationSheet = false
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    viewModel.useCurrentLocation()
                } else {
                    permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            },
            onUseDemo = {
                viewModel.useDemoLocation()
                showLocationSheet = false
            },
        )
    }
}

@Composable
private fun NearbyHeader(
    isSignedIn: Boolean,
    displayName: String?,
    onSignIn: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        JdBrandMark(size = 38.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "JanDrishti",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = if (isSignedIn) {
                    displayName?.takeIf { it.isNotBlank() } ?: "Signed in"
                } else {
                    "Guest mode · No sign-in needed"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isSignedIn) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenProfile)
                    .semantics { contentDescription = "Open profile" },
                contentAlignment = Alignment.Center,
            ) {
                JdAvatar(name = displayName, size = 40.dp)
            }
        } else {
            Surface(
                onClick = onSignIn,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.tertiaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Login,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Sign in",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun ViewModeToggle(
    mapView: Boolean,
    onSelectList: () -> Unit,
    onSelectMap: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ToggleSegment(
                label = "List",
                icon = Icons.AutoMirrored.Outlined.ViewList,
                selected = !mapView,
                onClick = onSelectList,
            )
            ToggleSegment(
                label = "Map",
                icon = Icons.Outlined.Map,
                selected = mapView,
                onClick = onSelectMap,
            )
        }
    }
}

@Composable
private fun ToggleSegment(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 40.dp)
            .semantics {
                this.selected = selected
                role = Role.Tab
            },
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NearbyReportCard(
    report: ReportSummary,
    supporting: Boolean,
    onOpen: () -> Unit,
    onSupport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val distanceText = if (report.distance_meters != null && !report.distance_meters.isNaN()) {
        Formatters.distance(report.distance_meters)
    } else {
        ""
    }
    val metaParts = buildList {
        if (report.address_text.isNotBlank()) add(report.address_text)
        val rel = Formatters.relative(report.created_at)
        if (rel.isNotBlank()) add(rel)
    }.joinToString(" · ")

    JdCard(modifier = modifier, onClick = onOpen, contentPadding = PaddingValues(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            RemoteImage(
                url = UrlResolver.resolve(BuildConfig.API_BASE_URL, report.primary_image_url),
                modifier = Modifier.size(92.dp).clip(RoundedCornerShape(12.dp)),
                contentDescription = "Photo of ${report.title}",
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatusBadge(
                        status = report.status,
                        label = report.status_label,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (distanceText.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = distanceText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = report.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (metaParts.isNotBlank()) {
                    Text(
                        text = metaParts,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = report.category_label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = onSupport,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics {
                                contentDescription = if (report.has_supported) {
                                    "Remove support (${report.support_count} supporters)"
                                } else {
                                    "Support this report (${report.support_count} supporters)"
                                }
                            },
                        shape = RoundedCornerShape(50),
                        color = if (report.has_supported) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (report.has_supported) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUpOffAlt,
                                contentDescription = null,
                                tint = if (report.has_supported) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (supporting) "…" else "${report.support_count}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (report.has_supported) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocationSheet(
    state: NearbyUiState,
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelect: (LocationResult) -> Unit,
    onUseCurrent: () -> Unit,
    onUseDemo: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "Choose your location",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Reports and public toilets are shown around this point.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                JdTextField(
                    value = state.locationQuery,
                    onValueChange = onQueryChange,
                    label = "Search locality",
                    placeholder = "e.g. Indiranagar, Koramangala",
                    leadingIcon = Icons.Outlined.Search,
                    imeAction = ImeAction.Search,
                )
            }
            if (state.searchingLocations) {
                item {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            items(state.locationResults, key = { "${it.label}_${it.latitude}_${it.longitude}" }) { result ->
                Surface(
                    onClick = { onSelect(result) },
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Column {
                            Text(
                                result.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            if (result.ward != null) {
                                Text(
                                    result.ward,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                }
            }
            item { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }
            item {
                JdOutlinedButton(
                    text = "Use current location",
                    onClick = onUseCurrent,
                    icon = Icons.Outlined.MyLocation,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                TextButton(
                    onClick = onUseDemo,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Use Indiranagar demo location", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
