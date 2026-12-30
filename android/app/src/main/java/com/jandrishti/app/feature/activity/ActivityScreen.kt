package com.jandrishti.app.feature.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jandrishti.app.core.common.Catalogs
import com.jandrishti.app.core.common.Formatters
import com.jandrishti.app.core.common.OutboxState
import com.jandrishti.app.core.database.OutboxWithPhotos
import com.jandrishti.app.core.designsystem.EmptyState
import com.jandrishti.app.core.designsystem.JdButton
import com.jandrishti.app.core.designsystem.JdCard
import com.jandrishti.app.core.designsystem.JdOutlinedButton
import com.jandrishti.app.core.designsystem.JdScreenHeader
import com.jandrishti.app.core.designsystem.OutboxStateBadge
import com.jandrishti.app.core.designsystem.ReportListSkeleton
import com.jandrishti.app.core.designsystem.SectionTitle
import com.jandrishti.app.core.designsystem.StatusBadge
import com.jandrishti.app.core.network.ReportSummary

@OptIn(ExperimentalMaterial3Api::class)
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
    var pendingDiscardId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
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
            isRefreshing = state.loadingReports && state.myReports.isNotEmpty(),
            onRefresh = viewModel::loadMyReports,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                item {
                    JdScreenHeader(
                        title = "Activity",
                        subtitle = "Uploads on this device and your reports",
                        actions = {
                            TextButton(
                                onClick = onNewReport,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                )
                                Text("New report", color = MaterialTheme.colorScheme.tertiary)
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
                                Icon(
                                    Icons.Outlined.CloudQueue,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    "Nothing waiting to upload. Drafts and queued reports appear here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(unsubmitted, key = { it.item.id }) { item ->
                        OutboxCard(
                            item = item,
                            onRetry = { viewModel.retry(item.item.id) },
                            onDiscard = { pendingDiscardId = item.item.id },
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
                            Text(
                                "Sign in to see reports you submitted from any device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            JdOutlinedButton(
                                text = "Sign in",
                                onClick = onSignIn,
                                modifier = Modifier.fillMaxWidth(),
                                icon = Icons.AutoMirrored.Outlined.Login,
                            )
                        }
                    }
                } else if (state.loadingReports && state.myReports.isEmpty()) {
                    item { ReportListSkeleton(count = 2) }
                } else if (state.reportsError != null) {
                    item {
                        JdCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                            Text(
                                state.reportsError ?: "Couldn't load reports.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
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

    pendingDiscardId?.let { discardId ->
        AlertDialog(
            onDismissRequest = { pendingDiscardId = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Discard this draft?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "This draft and its attached photos will be removed from this device.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.discard(discardId)
                        pendingDiscardId = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Discard", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDiscardId = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Keep", color = MaterialTheme.colorScheme.primary)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
                LinearProgressIndicator(
                    modifier = Modifier.weight(1f).height(3.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Text(
                Formatters.relative(java.time.Instant.ofEpochMilli(entity.updatedAt).toString()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = entity.title.takeIf { it.isNotBlank() } ?: "Untitled report draft",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = listOfNotNull(
                entity.category?.let { Catalogs.categoryLabel(it) },
                entity.ward,
            ).joinToString(" · ").ifBlank { "Draft on this device" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!entity.trackingCode.isNullOrBlank()) {
            Text(
                "Reference ${entity.trackingCode}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (!entity.errorMessage.isNullOrBlank()) {
            Text(
                entity.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (onRetry != null || onDiscard != null || onOpen != null) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onRetry != null && state == OutboxState.FAILED) {
                    JdButton(text = "Retry", onClick = onRetry, modifier = Modifier.weight(1f))
                }
                if (onOpen != null) {
                    JdOutlinedButton(text = "View report", onClick = onOpen, modifier = Modifier.weight(1f))
                }
                if (onDiscard != null) {
                    TextButton(
                        onClick = onDiscard,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Discard", color = MaterialTheme.colorScheme.error)
                    }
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
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${report.tracking_code} · ${report.category_label}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusBadge(status = report.status, label = report.status_label)
        }
    }
}
