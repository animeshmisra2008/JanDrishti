package com.jandrishti.app.feature.nearby

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.Wc
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jandrishti.app.BuildConfig
import com.jandrishti.app.core.common.Catalogs
import com.jandrishti.app.core.common.Formatters
import com.jandrishti.app.core.common.UrlResolver
import com.jandrishti.app.core.designsystem.CategoryIconBubble
import com.jandrishti.app.core.designsystem.DemoLocationChip
import com.jandrishti.app.core.designsystem.EmptyState
import com.jandrishti.app.core.designsystem.ErrorState
import com.jandrishti.app.core.designsystem.JdAvatar
import com.jandrishti.app.core.designsystem.JdBanner
import com.jandrishti.app.core.designsystem.JdCard
import com.jandrishti.app.core.designsystem.JdFilterChip
import com.jandrishti.app.core.designsystem.JdNavy
import com.jandrishti.app.core.designsystem.JdOutlinedButton
import com.jandrishti.app.core.designsystem.JdTextField
import com.jandrishti.app.core.designsystem.JdWhite
import com.jandrishti.app.core.designsystem.LoadingState
import com.jandrishti.app.core.designsystem.RemoteImage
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
        containerColor = com.jandrishti.app.core.designsystem.JdBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewReport,
                containerColor = com.jandrishti.app.core.designsystem.JdOrange,
                contentColor = JdWhite,
                shape = RoundedCornerShape(18.dp),
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Report an issue", style = MaterialTheme.typography.labelLarge) },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "JanDrishti",
                            style = MaterialTheme.typography.headlineLarge,
                            color = JdNavy,
                        )
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            onClick = { showLocationSheet = true },
                            shape = RoundedCornerShape(50),
                            color = JdWhite,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                com.jandrishti.app.core.designsystem.JdOutline,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = JdNavy,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = state.location.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = JdNavy,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    Icons.Filled.ArrowDropDown,
                                    contentDescription = "Change location",
                                    tint = JdNavy,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (state.location.isDemo) {
                            Spacer(Modifier.height(6.dp))
                            DemoLocationChip(location = state.location)
                        }
                    }
                    Box(modifier = Modifier.padding(start = 8.dp)) {
                        JdAvatar(
                            name = state.session.user?.display_name ?: state.session.user?.phone_masked,
                            size = 44.dp,
                        )
                    }
                    TextButton(onClick = onOpenProfile, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Profile", style = MaterialTheme.typography.labelMedium, color = JdNavy)
                    }
                }
            }

            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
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
                    title = "Find a public toilet nearby",
                    body = "Free, accessible and women's facilities around you.",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    container = com.jandrishti.app.core.designsystem.JdLavender,
                    contentColor = JdNavy,
                    icon = Icons.Outlined.Wc,
                    actionLabel = "View",
                    onAction = onOpenToilets,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    JdFilterChip(
                        selected = !state.mapView,
                        onClick = { if (state.mapView) viewModel.toggleMap() },
                        label = "List",
                        leadingIcon = Icons.Outlined.ViewList,
                    )
                    Spacer(Modifier.width(8.dp))
                    JdFilterChip(
                        selected = state.mapView,
                        onClick = { if (!state.mapView) viewModel.toggleMap() },
                        label = "Map",
                        leadingIcon = Icons.Outlined.Map,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (state.loading) "Refreshing…" else "${state.total} nearby",
                        style = MaterialTheme.typography.labelMedium,
                        color = com.jandrishti.app.core.designsystem.JdSlate,
                    )
                }
            }

            if (state.loading && state.reports.isNotEmpty()) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) }
            }

            when {
                state.loading && state.reports.isEmpty() -> item { LoadingState(message = "Finding reports near you…") }
                state.error != null && state.reports.isEmpty() -> item {
                    ErrorState(message = state.error ?: "Couldn't load reports.", onRetry = viewModel::refresh)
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
                        onSupport = { viewModel.toggleSupport(report) },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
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
private fun NearbyReportCard(
    report: ReportSummary,
    supporting: Boolean,
    onOpen: () -> Unit,
    onSupport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    JdCard(modifier = modifier, onClick = onOpen) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RemoteImage(
                url = UrlResolver.resolve(BuildConfig.API_BASE_URL, report.primary_image_url),
                modifier = Modifier.size(88.dp).clip(RoundedCornerShape(14.dp)),
                contentDescription = "Photo of ${report.title}",
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = report.category_label,
                    style = MaterialTheme.typography.labelSmall,
                    color = com.jandrishti.app.core.designsystem.JdOrangeDark,
                )
                Text(
                    text = report.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = JdNavy,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusBadge(status = report.status, label = report.status_label)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (report.distance_meters != null && !report.distance_meters.isNaN()) {
                        Text(
                            text = Formatters.distanceAway(report.distance_meters),
                            style = MaterialTheme.typography.bodySmall,
                            color = com.jandrishti.app.core.designsystem.JdSlate,
                        )
                        Text("·", color = com.jandrishti.app.core.designsystem.JdSlate)
                    }
                    Text(
                        text = report.address_text,
                        style = MaterialTheme.typography.bodySmall,
                        color = com.jandrishti.app.core.designsystem.JdSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CategoryIconBubble(category = report.category, size = 30.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = Formatters.relative(report.created_at),
                style = MaterialTheme.typography.bodySmall,
                color = com.jandrishti.app.core.designsystem.JdSlate,
            )
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = onSupport,
                shape = RoundedCornerShape(50),
                color = if (report.has_supported) JdNavy else com.jandrishti.app.core.designsystem.JdLavender,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (report.has_supported) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUpOffAlt,
                        contentDescription = if (report.has_supported) "Remove support" else "Support this report",
                        tint = if (report.has_supported) JdWhite else JdNavy,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (supporting) "…" else "${report.support_count}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (report.has_supported) JdWhite else JdNavy,
                    )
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
        containerColor = JdWhite,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Choose your location", style = MaterialTheme.typography.titleLarge, color = JdNavy)
            Text(
                "Reports and toilets are shown around this point.",
                style = MaterialTheme.typography.bodySmall,
                color = com.jandrishti.app.core.designsystem.JdSlate,
            )
            JdTextField(
                value = state.locationQuery,
                onValueChange = onQueryChange,
                label = "Search locality",
                placeholder = "e.g. Indiranagar, Koramangala",
                leadingIcon = Icons.Outlined.Search,
            )
            if (state.searchingLocations) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            state.locationResults.forEach { result ->
                Surface(
                    onClick = { onSelect(result) },
                    color = com.jandrishti.app.core.designsystem.JdLavender,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = JdNavy)
                        Column {
                            Text(result.label, style = MaterialTheme.typography.titleSmall, color = JdNavy)
                            if (result.ward != null) {
                                Text(
                                    result.ward,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = com.jandrishti.app.core.designsystem.JdSlate,
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            JdOutlinedButton(
                text = "Use current location",
                onClick = onUseCurrent,
                icon = Icons.Outlined.MyLocation,
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = onUseDemo, modifier = Modifier.fillMaxWidth()) {
                Text("Use Indiranagar demo location", color = JdNavy)
            }
        }
    }
}
