package com.jandrishti.app.feature.activity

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.jandrishti.app.core.common.Formatters
import com.jandrishti.app.core.common.OutboxState
import com.jandrishti.app.core.database.OutboxWithPhotos
import com.jandrishti.app.core.designsystem.EmptyState
import com.jandrishti.app.core.designsystem.JdButton
import com.jandrishti.app.core.designsystem.JdCard
import com.jandrishti.app.core.designsystem.JdNavy
import com.jandrishti.app.core.designsystem.JdOrange
import com.jandrishti.app.core.designsystem.JdOutlinedButton
import com.jandrishti.app.core.designsystem.JdScreenHeader
import com.jandrishti.app.core.designsystem.JdSlate
import com.jandrishti.app.core.designsystem.JdWhite
import com.jandrishti.app.core.designsystem.OutboxStateBadge
import com.jandrishti.app.core.designsystem.SectionTitle
import com.jandrishti.app.core.designsystem.StatusBadge
import com.jandrishti.app.core.network.ReportSummary

@Composable
fun ActivityScreen(
    onOpenReport: (String) -> Unit,
    onNewReport: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ActivityViewModel = hiltViewModel(),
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
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                JdScreenHeader(
                    title = "Activity",
                    subtitle = "Uploads on this device and your reports",
                    actions = {
                        TextButton(onClick = onNewReport) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = JdOrange)
                            Text("New", color = JdOrange)
                        }
                    },
                )
            }

            val unsubmitted = state.items.filter { it.item.outboxState != OutboxState.SUBMITTED }
            val submitted = state.items.filter { it.item.outboxState == OutboxState.SUBMITTED }

            item {
                SectionTitle(
                    text = "Uploads on this device",
                    trailing = "${unsubmitted.size} pending",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            if (unsubmitted.isEmpty()) {
                item {
                    JdCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Outlined.CloudQueue, contentDescription = null, tint = JdNavy)
                            Text(
                                "Nothing waiting to upload. Drafts and queued reports appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = JdSlate,
                            )
                        }
                    }
                }
            } else {
                items(unsubmitted, key = { it.item.id }) { item ->
                    OutboxCard(
                        item = item,
                        onRetry = { viewModel.retry(item.item.id) },
                        onDiscard = { viewModel.discard(item.item.id) },
                        onOpen = item.item.serverReportId?.let { id -> { onOpenReport(id) } },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
            }

            if (submitted.isNotEmpty()) {
                item {
                    SectionTitle(
                        text = "Submitted from this device",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
                items(submitted, key = { it.item.id }) { item ->
                    OutboxCard(
                        item = item,
                        onRetry = null,
                        onDiscard = null,
                        onOpen = item.item.serverReportId?.let { id -> { onOpenReport(id) } },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
            }

            item {
                Spacer(Modifier.height(8.dp))
                SectionTitle(
                    text = "Your reports",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            if (!state.session.isSignedIn) {
                item {
                    JdCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Text("Sign in to see reports you submitted from any device.", style = MaterialTheme.typography.bodyMedium, color = JdSlate)
                        Spacer(Modifier.height(8.dp))
                        JdOutlinedButton(
                            text = "Sign in",
                            onClick = onSignIn,
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.Outlined.Login,
                        )
                    }
                }
            } else if (state.loadingReports && state.myReports.isEmpty()) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) }
            } else if (state.reportsError != null) {
                item {
                    JdCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Text(state.reportsError ?: "Couldn't load reports.", style = MaterialTheme.typography.bodyMedium, color = JdSlate)
                        Spacer(Modifier.height(8.dp))
                        JdOutlinedButton(text = "Try again", onClick = viewModel::loadMyReports, modifier = Modifier.fillMaxWidth())
                    }
                }
            } else if (state.myReports.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.Inbox,
                        title = "No reports yet",
                        subtitle = "Your submitted reports will appear here with their status.",
                        actionLabel = "Report an issue",
                        onAction = onNewReport,
                    )
                }
            } else {
                items(state.myReports, key = { it.id }) { report ->
                    ServerReportRow(
                        report = report,
                        onClick = { onOpenReport(report.id) },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun OutboxCard(
    item: OutboxWithPhotos,
    onRetry: (() -> Unit)?,
    onDiscard: (() -> Unit)?,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val entity = item.item
    val state = entity.outboxState
    JdCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutboxStateBadge(state = state)
            if (state.isPending) {
                LinearProgressIndicator(modifier = Modifier.weight(1f).height(3.dp))
            } else {
                Spacer(Modifier.weight(1f))
            }
            Text(Formatters.relative(java.time.Instant.ofEpochMilli(entity.updatedAt).toString()), style = MaterialTheme.typography.labelSmall, color = JdSlate)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = entity.title.takeIf { it.isNotBlank() } ?: "Untitled report draft",
            style = MaterialTheme.typography.titleSmall,
            color = JdNavy,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = listOfNotNull(
                entity.category?.let { com.jandrishti.app.core.common.Catalogs.categoryLabel(it) },
                entity.ward,
            ).joinToString(" · ").ifBlank { "Draft on this device" },
            style = MaterialTheme.typography.bodySmall,
            color = JdSlate,
        )
        if (!entity.trackingCode.isNullOrBlank()) {
            Text("Reference ${entity.trackingCode}", style = MaterialTheme.typography.labelMedium, color = JdNavy)
        }
        if (!entity.errorMessage.isNullOrBlank()) {
            Text(entity.errorMessage, style = MaterialTheme.typography.bodySmall, color = com.jandrishti.app.core.designsystem.JdRed)
        }
        if (onRetry != null || onDiscard != null || onOpen != null) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onRetry != null && state == OutboxState.FAILED) {
                    JdButton(text = "Retry", onClick = onRetry, modifier = Modifier.weight(1f))
                }
                if (onOpen != null) {
                    JdOutlinedButton(text = "View report", onClick = onOpen, modifier = Modifier.weight(1f))
                }
                if (onDiscard != null) {
                    TextButton(onClick = onDiscard) { Text("Discard", color = com.jandrishti.app.core.designsystem.JdRed) }
                }
            }
        }
    }
}

@Composable
private fun ServerReportRow(
    report: ReportSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    JdCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    report.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = JdNavy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${report.tracking_code} · ${report.category_label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = JdSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusBadge(status = report.status, label = report.status_label)
        }
    }
}
