package com.jandrishti.app.feature.reports

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ThumbUpOffAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jandrishti.app.BuildConfig
import com.jandrishti.app.core.common.Catalogs
import com.jandrishti.app.core.common.DraftField
import com.jandrishti.app.core.common.Formatters
import com.jandrishti.app.core.common.OutboxState
import com.jandrishti.app.core.common.UrlResolver
import com.jandrishti.app.core.designsystem.JdButton
import com.jandrishti.app.core.designsystem.JdCard
import com.jandrishti.app.core.designsystem.JdFilterChip
import com.jandrishti.app.core.designsystem.JdLavender
import com.jandrishti.app.core.designsystem.JdNavy
import com.jandrishti.app.core.designsystem.JdOrange
import com.jandrishti.app.core.designsystem.JdOutlinedButton
import com.jandrishti.app.core.designsystem.JdPhotoPicker
import com.jandrishti.app.core.designsystem.JdScreenHeader
import com.jandrishti.app.core.designsystem.JdSectionCard
import com.jandrishti.app.core.designsystem.JdSlate
import com.jandrishti.app.core.designsystem.JdTextField
import com.jandrishti.app.core.designsystem.JdWhite
import com.jandrishti.app.core.designsystem.OutboxStateBadge
import com.jandrishti.app.core.designsystem.RemoteImage
import com.jandrishti.app.core.designsystem.StatusBadge
import com.jandrishti.app.core.network.DuplicateCandidate

@Composable
fun ReportIssueScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenReport: (String) -> Unit,
    onSubmitted: (trackingCode: String, reportId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReportIssueViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCamera by rememberSaveable { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.addPhotoFromUri(uri)
    }

    LaunchedEffect(state.submitted) {
        state.submitted?.let { onSubmitted(it.trackingCode, it.reportId) }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }
    BackHandler(enabled = showCamera) { showCamera = false }

    Scaffold(
        modifier = modifier,
        containerColor = com.jandrishti.app.core.designsystem.JdBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Surface(color = JdWhite, shadowElevation = 10.dp) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    when (state.queuedState) {
                        OutboxState.QUEUED, OutboxState.UPLOADING -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutboxStateBadge(state = state.queuedState ?: OutboxState.QUEUED)
                                Text(
                                    "Saved on this device. Uploading when online…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = JdSlate,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            JdOutlinedButton(
                                text = "View upload activity",
                                onClick = onOpenActivity,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        OutboxState.FAILED -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = com.jandrishti.app.core.designsystem.JdRed)
                                Text(
                                    state.queuedError ?: "Upload failed.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = com.jandrishti.app.core.designsystem.JdRed,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            JdButton(
                                text = if (state.busy) "Retrying…" else "Retry upload",
                                onClick = viewModel::retryFailed,
                                loading = state.busy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        OutboxState.SUBMITTED -> {
                            Text(
                                "Submitted. Opening your confirmation…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = com.jandrishti.app.core.designsystem.JdGreenDark,
                            )
                        }
                        else -> {
                            JdButton(
                                text = when {
                                    state.busy -> "Submitting…"
                                    state.importingPhoto -> "Processing photo…"
                                    else -> "Submit report"
                                },
                                onClick = viewModel::submit,
                                loading = state.busy,
                                containerColor = JdOrange,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = if (state.session.isSignedIn) {
                                    "Submitting creates a real report and returns a tracking code."
                                } else {
                                    "You can fill everything now. Sign-in is required only to submit."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = JdSlate,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                JdScreenHeader(
                    title = "Report an issue",
                    subtitle = "A photo, a category and where it is",
                    onBack = onBack,
                )
            }
            item {
                JdSectionCard(
                    title = "Photo of the issue",
                    icon = Icons.Outlined.CameraAlt,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    JdPhotoPicker(
                        paths = state.photos.map { it.path },
                        onRemove = { path -> state.photos.firstOrNull { it.path == path }?.let { viewModel.removePhoto(it.id) } },
                        onCamera = { showCamera = true },
                        onGallery = {
                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    )
                    state.fieldErrors[DraftField.PHOTOS]?.let {
                        Text(it, color = com.jandrishti.app.core.designsystem.JdRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (state.duplicates.isNotEmpty() && !state.duplicatesDismissed) {
                item {
                    SimilarReportsCard(
                        candidates = state.duplicates,
                        onOpen = onOpenReport,
                        onDismiss = viewModel::dismissDuplicates,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
            }
            item {
                JdSectionCard(
                    title = "What is it?",
                    icon = Icons.Outlined.ThumbUpOffAlt,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Catalogs.categories.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                row.forEach { category ->
                                    JdFilterChip(
                                        selected = state.category == category.id,
                                        onClick = { viewModel.onCategoryChange(category.id) },
                                        label = category.shortLabel,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    state.fieldErrors[DraftField.CATEGORY]?.let {
                        Text(it, color = com.jandrishti.app.core.designsystem.JdRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                JdSectionCard(
                    title = "Describe it",
                    icon = Icons.Outlined.EditLocationAlt,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        JdTextField(
                            value = state.title,
                            onValueChange = viewModel::onTitleChange,
                            label = "Title",
                            placeholder = "e.g. Overflowing bin near Metro Gate 2",
                            error = state.fieldErrors[DraftField.TITLE],
                            maxLength = 120,
                        )
                        JdTextField(
                            value = state.description,
                            onValueChange = viewModel::onDescriptionChange,
                            label = "Description",
                            placeholder = "What do you see? Any details the field team should know.",
                            error = state.fieldErrors[DraftField.DESCRIPTION],
                            minLines = 3,
                            maxLength = 1000,
                        )
                    }
                }
            }
            item {
                JdSectionCard(
                    title = "Where is it?",
                    icon = Icons.Outlined.Search,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        JdTextField(
                            value = state.addressText,
                            onValueChange = viewModel::onAddressChange,
                            label = "Address / area",
                            placeholder = "Street, locality",
                            error = state.fieldErrors[DraftField.ADDRESS],
                            maxLength = 255,
                        )
                        JdTextField(
                            value = state.landmark,
                            onValueChange = viewModel::onLandmarkChange,
                            label = "Landmark (optional)",
                            placeholder = "e.g. Opposite the school gate",
                            maxLength = 160,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            JdOutlinedButton(
                                text = "Use current location",
                                onClick = viewModel::useCurrentLocation,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        val lat = state.latitude
                        val lng = state.longitude
                        if (lat != null && lng != null) {
                            Text(
                                text = "Pinned at ${String.format(java.util.Locale.US, "%.5f", lat)}, ${String.format(java.util.Locale.US, "%.5f", lng)}" +
                                    (state.ward?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = JdSlate,
                            )
                        } else {
                            Text(
                                "No location pinned yet. Use current location or search a locality.",
                                style = MaterialTheme.typography.bodySmall,
                                color = com.jandrishti.app.core.designsystem.JdRed,
                            )
                        }
                        JdTextField(
                            value = state.locationQuery,
                            onValueChange = viewModel::onLocationQueryChange,
                            label = "Search locality",
                            placeholder = "e.g. Indiranagar",
                            leadingIcon = Icons.Outlined.Search,
                        )
                        state.locationResults.forEach { result ->
                            Surface(
                                onClick = { viewModel.onLocationSelected(result) },
                                color = JdLavender,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(result.label, style = MaterialTheme.typography.titleSmall, color = JdNavy)
                                    Text(
                                        "Tap to pin this area",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = JdSlate,
                                    )
                                }
                            }
                        }
                        state.fieldErrors[DraftField.LOCATION]?.let {
                            Text(it, color = com.jandrishti.app.core.designsystem.JdRed, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    if (showCamera) {
        CameraCapture(
            onCaptured = { path ->
                showCamera = false
                viewModel.addPhotoFromFile(path)
            },
            onClose = { showCamera = false },
            modifier = Modifier.fillMaxSize(),
        )
    }

    if (state.showSignInPrompt) {
        AlertDialog(
            onDismissRequest = viewModel::dismissSignInPrompt,
            title = { Text("Sign in to submit") },
            text = {
                Text(
                    "Your draft is saved on this device. Sign in with your mobile number and come back to submit it.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissSignInPrompt()
                    onSignIn()
                }) { Text("Sign in") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissSignInPrompt) { Text("Not now") }
            },
        )
    }
}

@Composable
private fun SimilarReportsCard(
    candidates: List<DuplicateCandidate>,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    JdSectionCard(
        title = "Possibly the same issue",
        icon = Icons.Filled.CheckCircle,
        trailing = "Check before posting",
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "These nearby open reports look related. Nothing is merged automatically — you decide.",
                style = MaterialTheme.typography.bodySmall,
                color = JdSlate,
            )
            candidates.take(3).forEach { candidate ->
                JdCard(containerColor = JdLavender, borderColor = JdLavender) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        RemoteImage(
                            url = UrlResolver.resolve(BuildConfig.API_BASE_URL, candidate.primary_image_url),
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                candidate.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = JdNavy,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(candidate.reason, style = MaterialTheme.typography.bodySmall, color = JdSlate)
                        }
                        TextButton(onClick = { onOpen(candidate.report_id) }) { Text("View") }
                    }
                }
            }
            HorizontalDivider()
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Not the same issue, continue", color = JdNavy)
            }
        }
    }
}
