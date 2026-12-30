package com.jandrishti.app.feature.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jandrishti.app.BuildConfig
import com.jandrishti.app.core.common.Catalogs
import com.jandrishti.app.core.common.Formatters
import com.jandrishti.app.core.common.UrlResolver
import com.jandrishti.app.core.designsystem.ErrorState
import com.jandrishti.app.core.designsystem.JdButton
import com.jandrishti.app.core.designsystem.JdOutlinedButton
import com.jandrishti.app.core.designsystem.JdScreenHeader
import com.jandrishti.app.core.designsystem.JdSectionCard
import com.jandrishti.app.core.designsystem.JdTextField
import com.jandrishti.app.core.designsystem.JdTheme
import com.jandrishti.app.core.designsystem.LoadingState
import com.jandrishti.app.core.designsystem.RemoteImage
import com.jandrishti.app.core.designsystem.StatusBadge
import com.jandrishti.app.core.designsystem.statusIcon
import com.jandrishti.app.core.network.ReportDetail
import com.jandrishti.app.core.network.TimelineEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportDetailScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReportDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.loading && state.report != null,
            onRefresh = viewModel::load,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                item {
                    JdScreenHeader(
                        title = state.report?.tracking_code?.takeIf { it.isNotBlank() } ?: "Report details",
                        subtitle = if (state.report != null) "Report tracking" else null,
                        onBack = onBack,
                    )
                }

                val report = state.report
                when {
                    state.loading && report == null -> item { LoadingState(message = "Loading report…") }
                    state.error != null && report == null -> item {
                        ErrorState(message = state.error ?: "Couldn't load this report.", onRetry = viewModel::load)
                    }
                    report != null -> {
                        item {
                            ReportSummaryHeader(
                                report = report,
                                supportBusy = state.supportBusy,
                                onSupport = {
                                    if (state.session.isSignedIn) viewModel.toggleSupport() else onSignIn()
                                },
                            )
                        }
                        item {
                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 10.dp),
                            ) {
                                SegmentedButton(
                                    selected = !state.tabResolved,
                                    onClick = { viewModel.setTabResolved(false) },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        inactiveContainerColor = MaterialTheme.colorScheme.surface,
                                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                ) {
                                    Text("Active")
                                }
                                SegmentedButton(
                                    selected = state.tabResolved,
                                    onClick = { viewModel.setTabResolved(true) },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        inactiveContainerColor = MaterialTheme.colorScheme.surface,
                                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                ) {
                                    Text("Resolved")
                                }
                            }
                        }
                        if (!state.tabResolved) {
                            item { ActiveLocationSection(report) }
                            item { TimelineCard(report) }
                        } else {
                            item {
                                ResolutionCard(
                                    report = report,
                                    note = state.verificationNote,
                                    onNoteChange = viewModel::onVerificationNoteChange,
                                    verifying = state.verifying,
                                    verificationError = state.verificationError,
                                    onAccept = { viewModel.verify(true) },
                                    onReopen = { viewModel.verify(false) },
                                    onSignIn = onSignIn,
                                    signedIn = state.session.isSignedIn,
                                )
                            }
                            item { TimelineCard(report) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportSummaryHeader(
    report: ReportDetail,
    supportBusy: Boolean,
    onSupport: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RemoteImage(
            url = UrlResolver.resolve(BuildConfig.API_BASE_URL, report.primary_image_url),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(16.dp)),
            contentDescription = "Photo of ${report.title}",
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusBadge(status = report.status, label = report.status_label)
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = report.category_label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Text(
            report.title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (report.description.isNotBlank()) {
            Text(
                report.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = listOfNotNull(
                    report.address_text.takeIf { it.isNotBlank() },
                    report.ward?.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        JdButton(
            text = when {
                supportBusy -> "Updating…"
                report.has_supported -> "Supported (${report.support_count})"
                else -> "Support (${report.support_count})"
            },
            onClick = onSupport,
            containerColor = if (report.has_supported) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.tertiary
            },
            contentColor = if (report.has_supported) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onTertiary
            },
            icon = if (report.has_supported) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUpOffAlt,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ActiveLocationSection(report: ReportDetail) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        JdSectionCard(title = "Location details", icon = Icons.Outlined.LocationOn) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    report.address_text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!report.landmark.isNullOrBlank()) {
                    Text(
                        "Landmark: ${report.landmark}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!report.ward.isNullOrBlank()) {
                    Text(
                        report.ward,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "${String.format(java.util.Locale.US, "%.5f, %.5f", report.latitude, report.longitude)} · Reported ${Formatters.dateTime(report.created_at)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ResolutionCard(
    report: ReportDetail,
    note: String,
    onNoteChange: (String) -> Unit,
    verifying: Boolean,
    verificationError: String?,
    onAccept: () -> Unit,
    onReopen: () -> Unit,
    onSignIn: () -> Unit,
    signedIn: Boolean,
) {
    val semantic = JdTheme.semantic
    Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (report.resolution_photo == null) {
            JdSectionCard(title = "No resolution yet", icon = Icons.Outlined.History) {
                Text(
                    "The ward team hasn't uploaded an after photo yet. You'll see it here once they do.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Column
        }

        JdSectionCard(title = "Before & after", icon = Icons.Outlined.CheckCircle) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RemoteImage(
                        url = UrlResolver.resolve(BuildConfig.API_BASE_URL, report.photos.firstOrNull()?.url),
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)),
                        contentDescription = "Before photo",
                    )
                    Text("Before", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RemoteImage(
                        url = UrlResolver.resolve(BuildConfig.API_BASE_URL, report.resolution_photo.url),
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)),
                        contentDescription = "After photo",
                    )
                    Text("After", style = MaterialTheme.typography.labelMedium, color = semantic.verifiedFg)
                }
            }
            if (!report.resolution_note.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))
                Text(report.resolution_note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }

        when {
            report.can_verify -> JdSectionCard(title = "Is it fixed?", icon = Icons.Outlined.CheckCircle) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Compare the photos. Accept the fix, or reopen with a reason if the issue is still there.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    JdTextField(
                        value = note,
                        onValueChange = onNoteChange,
                        label = "Note (required to reopen)",
                        placeholder = "What is still wrong?",
                        minLines = 2,
                        maxLength = 500,
                        error = verificationError,
                        imeAction = ImeAction.Done,
                    )
                    JdButton(
                        text = if (verifying) "Sending…" else "Accept fix",
                        onClick = onAccept,
                        loading = verifying,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    JdOutlinedButton(
                        text = "Reopen issue",
                        onClick = onReopen,
                        modifier = Modifier.fillMaxWidth(),
                        contentColor = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            report.verification != null -> JdSectionCard(title = "Your verification", icon = Icons.Outlined.Replay) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (report.verification.decision == "accepted") "You accepted the fix." else "You reopened this report.",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!report.verification.note.isNullOrBlank()) {
                        Text(
                            report.verification.note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        Formatters.dateTime(report.verification.created_at),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            else -> JdSectionCard(title = "Awaiting your verification", icon = Icons.Outlined.CheckCircle) {
                Text(
                    if (signedIn) {
                        "Sign in as the citizen who reported this issue to accept or reopen the resolution."
                    } else {
                        "Sign in as the reporter to verify this resolution."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!signedIn) {
                    Spacer(Modifier.height(10.dp))
                    JdOutlinedButton(text = "Sign in", onClick = onSignIn, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun TimelineCard(report: ReportDetail) {
    val events = report.timeline.reversed()
    JdSectionCard(
        title = "Progress timeline",
        icon = Icons.Outlined.History,
        trailing = "${events.size} events",
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        if (events.isEmpty()) {
            Text("No updates yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Column {
                events.forEachIndexed { index, event ->
                    TimelineRow(event = event, isLatest = index == 0, isLast = index == events.lastIndex)
                }
            }
        }
    }
}

@Composable
private fun TimelineRow(event: TimelineEntry, isLatest: Boolean, isLast: Boolean) {
    val nodeColor = if (isLatest) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(2.dp))
            Icon(
                imageVector = statusIcon(event.to_status),
                contentDescription = null,
                tint = nodeColor,
                modifier = Modifier.size(18.dp),
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .padding(vertical = 4.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
        Column(modifier = Modifier.weight(1f).padding(bottom = if (isLast) 0.dp else 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    Catalogs.statusLabel(event.to_status, event.status_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "· ${event.actor_role.replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!event.note.isNullOrBlank()) {
                Text(event.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                Formatters.dateTime(event.created_at),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
