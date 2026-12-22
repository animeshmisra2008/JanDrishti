package com.jandrishti.app.feature.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jandrishti.app.core.common.Catalogs
import com.jandrishti.app.core.common.OutboxState
import com.jandrishti.app.core.designsystem.DemoLocationChip
import com.jandrishti.app.core.designsystem.EmptyState
import com.jandrishti.app.core.designsystem.JdAvatar
import com.jandrishti.app.core.designsystem.JdBanner
import com.jandrishti.app.core.designsystem.JdButton
import com.jandrishti.app.core.designsystem.JdCard
import com.jandrishti.app.core.designsystem.JdLavender
import com.jandrishti.app.core.designsystem.JdNavy
import com.jandrishti.app.core.designsystem.JdOrange
import com.jandrishti.app.core.designsystem.JdOutlinedButton
import com.jandrishti.app.core.designsystem.JdScreenHeader
import com.jandrishti.app.core.designsystem.JdSectionCard
import com.jandrishti.app.core.designsystem.JdSlate
import com.jandrishti.app.core.designsystem.SectionTitle
import com.jandrishti.app.core.designsystem.StatusBadge
import com.jandrishti.app.core.network.ReportSummary

@Composable
fun ProfileScreen(
    onSignIn: () -> Unit,
    onNewReport: () -> Unit,
    onOpenReport: (String) -> Unit,
    onOpenActivity: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val session = state.session
    val pendingUploads = state.outbox.count { it.item.outboxState != OutboxState.SUBMITTED }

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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            JdScreenHeader(title = "Profile", subtitle = "Account, language and your reports")

            if (session.isSignedIn) {
                JdCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        JdAvatar(name = session.user?.display_name ?: session.user?.phone_masked, size = 56.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                session.user?.display_name?.takeIf { it.isNotBlank() } ?: "Neighbour",
                                style = MaterialTheme.typography.titleMedium,
                                color = JdNavy,
                            )
                            Text(session.user?.phone_masked ?: "", style = MaterialTheme.typography.bodySmall, color = JdSlate)
                            Text(
                                session.user?.role?.replaceFirstChar { it.uppercase() } ?: "Citizen",
                                style = MaterialTheme.typography.labelSmall,
                                color = JdNavy,
                            )
                        }
                    }
                }
            } else {
                JdCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        JdAvatar(name = null, size = 56.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("You're browsing as a guest", style = MaterialTheme.typography.titleMedium, color = JdNavy)
                            Text("Sign in to report, support and track issues.", style = MaterialTheme.typography.bodySmall, color = JdSlate)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    JdButton(
                        text = "Sign in",
                        onClick = onSignIn,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Outlined.Login,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (!session.languageBannerDismissed) {
                JdBanner(
                    title = "Choose your language",
                    body = "JanDrishti supports 10 Indian languages. You can change this anytime.",
                    modifier = Modifier.padding(horizontal = 20.dp),
                    container = JdLavender,
                    contentColor = JdNavy,
                    icon = Icons.Outlined.Translate,
                    actionLabel = "Choose",
                    onAction = viewModel::toggleLanguages,
                    onDismiss = viewModel::dismissLanguageBanner,
                )
                Spacer(Modifier.height(12.dp))
            }

            JdSectionCard(
                title = "Language",
                icon = Icons.Outlined.Language,
                modifier = Modifier.padding(horizontal = 20.dp),
                trailing = Catalogs.languages.firstOrNull { it.code == session.preferredLanguage }?.nativeLabel ?: "English",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Preferred language for your account and this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JdSlate,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::toggleLanguages) { Text("Change", color = JdNavy) }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                JdButton(
                    text = "New report",
                    onClick = onNewReport,
                    containerColor = JdOrange,
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Add,
                )
                JdOutlinedButton(
                    text = "Activity ($pendingUploads)",
                    onClick = onOpenActivity,
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.History,
                )
            }

            Spacer(Modifier.height(16.dp))
            SectionTitle(
                text = "Your reports",
                trailing = if (state.loadingReports) "Refreshing…" else "${state.myReports.size}",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )

            when {
                !session.isSignedIn -> JdCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text("Sign in to see your report history.", style = MaterialTheme.typography.bodyMedium, color = JdSlate)
                }
                state.reportsError != null -> JdCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(state.reportsError ?: "Couldn't load reports.", style = MaterialTheme.typography.bodyMedium, color = JdSlate)
                    Spacer(Modifier.height(8.dp))
                    JdOutlinedButton(text = "Try again", onClick = viewModel::loadReports, modifier = Modifier.fillMaxWidth())
                }
                state.myReports.isEmpty() && !state.loadingReports -> EmptyState(
                    icon = Icons.Outlined.Inbox,
                    title = "No reports yet",
                    subtitle = "Reports you submit appear here with their latest status.",
                    actionLabel = "Report an issue",
                    onAction = onNewReport,
                )
                else -> Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.myReports.forEach { report ->
                        MyReportRow(report = report, onClick = { onOpenReport(report.id) })
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            JdSectionCard(
                title = "Drafts & uploads",
                icon = Icons.Outlined.History,
                modifier = Modifier.padding(horizontal = 20.dp),
            ) {
                Text(
                    if (pendingUploads == 0) "No drafts or pending uploads on this device."
                    else "$pendingUploads item(s) saved on this device. They stay here even after sign-out.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JdSlate,
                )
                Spacer(Modifier.height(8.dp))
                JdOutlinedButton(text = "Open activity", onClick = onOpenActivity, modifier = Modifier.fillMaxWidth())
            }

            Spacer(Modifier.height(16.dp))
            JdCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = JdNavy)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Default location", style = MaterialTheme.typography.titleSmall, color = JdNavy)
                        Text("Change it from the Nearby screen.", style = MaterialTheme.typography.bodySmall, color = JdSlate)
                    }
                    DemoLocationChip(location = com.jandrishti.app.core.common.AppLocation.DEMO)
                }
            }

            if (session.isSignedIn) {
                Spacer(Modifier.height(16.dp))
                JdOutlinedButton(
                    text = "Sign out",
                    onClick = viewModel::logout,
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                    icon = Icons.Outlined.Logout,
                    contentColor = com.jandrishti.app.core.designsystem.JdRed,
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "JanDrishti 0.1.0 · Demo build",
                style = MaterialTheme.typography.bodySmall,
                color = JdSlate,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            )
        }
    }

    if (state.showLanguages) {
        AlertDialog(
            onDismissRequest = viewModel::toggleLanguages,
            title = { Text("Choose a language") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Catalogs.languages.forEach { language ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.setLanguage(language.code) }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(language.nativeLabel, style = MaterialTheme.typography.titleSmall, color = JdNavy)
                                Text(language.label, style = MaterialTheme.typography.bodySmall, color = JdSlate)
                            }
                            if (state.session.preferredLanguage == language.code) {
                                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = JdNavy)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = viewModel::toggleLanguages) { Text("Close") }
            },
        )
    }
}

@Composable
private fun MyReportRow(report: ReportSummary, onClick: () -> Unit) {
    JdCard(onClick = onClick) {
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
