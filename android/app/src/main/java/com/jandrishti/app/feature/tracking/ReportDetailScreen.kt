package com.jandrishti.app.feature.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.jandrishti.app.core.designsystem.JdCard
import com.jandrishti.app.core.designsystem.JdFilterChip
import com.jandrishti.app.core.designsystem.JdGreenDark
import com.jandrishti.app.core.designsystem.JdGreenSoft
import com.jandrishti.app.core.designsystem.JdLavender
import com.jandrishti.app.core.designsystem.JdNavy
import com.jandrishti.app.core.designsystem.JdOutlinedButton
import com.jandrishti.app.core.designsystem.JdScreenHeader
import com.jandrishti.app.core.designsystem.JdSectionCard
import com.jandrishti.app.core.designsystem.JdSlate
import com.jandrishti.app.core.designsystem.JdTextField
import com.jandrishti.app.core.designsystem.LoadingState
import com.jandrishti.app.core.designsystem.RemoteImage
import com.jandrishti.app.core.designsystem.StatusBadge
import com.jandrishti.app.core.network.ReportDetail
import com.jandrishti.app.core.network.TimelineEntry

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
        containerColor = com.jandrishti.app.core.designsystem.JdBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            item { JdScreenHeader(title = "Report details", onBack = onBack) }

            val report = state.report
            when {
                state.loading && report == null -> item { LoadingState(message = "Loading report…") }
                state.error != null && report == null -> item {
                    ErrorState(message = state.error ?: "Couldn't load this report.", onRetry = viewModel::load)
                }
                report != null -> {
                    item { ReportHeader(report) }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            JdFilterChip(
                                selected = !state.tabResolved,
                                onClick = { viewModel.setTabResolved(false) },
                                label = "Active",
                            )
                            JdFilterChip(
                                selected = state.tabResolved,
                                onClick = { viewModel.setTabResolved(true) },
                                label = "Resolved",
                            )
                        }
                    }
                    if (!state.tabResolved) {
                        item { ActiveReportBody(report, state.supportBusy, onSupport = {
                            if (state.session.isSignedIn) viewModel.toggleSupport() else onSignIn()
                        }) }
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

@Composable
private fun ReportHeader(report: ReportDetail) {
    Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RemoteImage(
            url = UrlResolver.resolve(BuildConfig.API_BASE_URL, report.primary_image_url),
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(20.dp)),
            contentDescription = "Photo of ${report.title}",
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusBadge(status = report.status, label = report.status_label)
            Text(
                report.tracking_code,
                style = MaterialTheme.typography.labelMedium,
                color = JdNavy,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .then(Modifier)
                    .padding(horizontal = 4.dp),
            )
        }
        Text(report.title, style = MaterialTheme.typography.headlineSmall, color = JdNavy)
        Text(
            "${report.category_label} · ${Formatters.dateTime(report.created_at)}",
            style = MaterialTheme.typography.bodySmall,
            color = JdSlate,
        )
    }
}

@Composable
private fun ActiveReportBody(
    report: ReportDetail,
    supportBusy: Boolean,
    onSupport: () -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        JdSectionCard(title = "Description", icon = Icons.Outlined.PhotoCamera) {
            Text(report.description, style = MaterialTheme.typography.bodyMedium, color = com.jandrishti.app.core.designsystem.JdInk)
        }
        JdSectionCard(title = "Location", icon = Icons.Outlined.LocationOn) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(report.address_text, style = MaterialTheme.typography.bodyMedium, color = JdNavy)
                if (!report.landmark.isNullOrBlank()) {
                    Text("Landmark: ${report.landmark}", style = MaterialTheme.typography.bodySmall, color = JdSlate)
                }
                if (!report.ward.isNullOrBlank()) {
                    Text(report.ward, style = MaterialTheme.typography.bodySmall, color = JdSlate)
                }
                Text(
                    String.format(java.util.Locale.US, "%.5f, %.5f", report.latitude, report.longitude),
                    style = MaterialTheme.typography.bodySmall,
                    color = JdSlate,
                )
            }
        }
        JdCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Outlined.ThumbUpOffAlt, contentDescription = null, tint = JdNavy)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${report.support_count} neighbours supported this",
                        style = MaterialTheme.typography.titleSmall,
                        color = JdNavy,
                    )
                    Text("Support helps the ward prioritise the issue.", style = MaterialTheme.typography.bodySmall, color = JdSlate)
                }
                JdOutlinedButton(
                    text = when {
                        supportBusy -> "…"
                        report.has_supported -> "Supported"
                        else -> "Support"
                    },
                    onClick = onSupport,
                    icon = if (report.has_supported) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUpOffAlt,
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
    Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (report.resolution_photo == null) {
            JdSectionCard(title = "No resolution yet", icon = Icons.Outlined.History) {
                Text(
                    "The ward team hasn't uploaded an after photo yet. You'll see it here once they do.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JdSlate,
                )
            }
            return@Column
        }

        JdSectionCard(title = "Before & after", icon = Icons.Outlined.CheckCircle) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    RemoteImage(
                        url = UrlResolver.resolve(BuildConfig.API_BASE_URL, report.photos.firstOrNull()?.url),
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)),
                        contentDescription = "Before photo",
                    )
                    Text("Before", style = MaterialTheme.typography.labelMedium, color = JdSlate)
                }
                Column(modifier = Modifier.weight(1f)) {
                    RemoteImage(
                        url = UrlResolver.resolve(BuildConfig.API_BASE_URL, report.resolution_photo.url),
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)),
                        contentDescription = "After photo",
                    )
                    Text("After", style = MaterialTheme.typography.labelMedium, color = JdGreenDark)
                }
            }
            if (!report.resolution_note.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(report.resolution_note, style = MaterialTheme.typography.bodyMedium, color = com.jandrishti.app.core.designsystem.JdInk)
            }
        }

        when {
            report.can_verify -> JdSectionCard(title = "Is it fixed?", icon = Icons.Outlined.CheckCircle) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Compare the photos. Accept the fix, or reopen with a reason if the issue is still there.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JdSlate,
                    )
                    JdTextField(
                        value = note,
                        onValueChange = onNoteChange,
                        label = "Note (required to reopen)",
                        placeholder = "What is still wrong?",
                        minLines = 2,
                        maxLength = 500,
                        error = verificationError,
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
                    )
                }
            }
            report.verification != null -> JdSectionCard(title = "Your verification", icon = Icons.Outlined.Replay) {
                Column {
                    Text(
                        if (report.verification.decision == "accepted") "You accepted the fix." else "You reopened this report.",
                        style = MaterialTheme.typography.titleSmall,
                        color = JdNavy,
                    )
                    if (!report.verification.note.isNullOrBlank()) {
                        Text(report.verification.note, style = MaterialTheme.typography.bodyMedium, color = JdSlate)
                    }
                    Text(
                        Formatters.dateTime(report.verification.created_at),
                        style = MaterialTheme.typography.bodySmall,
                        color = JdSlate,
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
                    color = JdSlate,
                )
                if (!signedIn) {
                    Spacer(Modifier.height(8.dp))
                    JdOutlinedButton(text = "Sign in", onClick = onSignIn, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun TimelineCard(report: ReportDetail) {
    JdSectionCard(
        title = "Timeline",
        icon = Icons.Outlined.History,
        trailing = "${report.timeline.size} events",
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            report.timeline.reversed().forEach { event ->
                TimelineRow(event)
            }
            if (report.timeline.isEmpty()) {
                Text("No updates yet.", style = MaterialTheme.typography.bodyMedium, color = JdSlate)
            }
        }
    }
}

@Composable
private fun TimelineRow(event: TimelineEntry) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.CalendarMonth,
                contentDescription = null,
                tint = JdNavy,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    Catalogs.statusLabel(event.to_status, event.status_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = JdNavy,
                )
                Text(
                    "· ${event.actor_role.replaceFirstChar { it.uppercase() }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = JdSlate,
                )
            }
            if (!event.note.isNullOrBlank()) {
                Text(event.note, style = MaterialTheme.typography.bodySmall, color = com.jandrishti.app.core.designsystem.JdInk)
            }
            Text(
                Formatters.dateTime(event.created_at),
                style = MaterialTheme.typography.labelSmall,
                color = JdSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
