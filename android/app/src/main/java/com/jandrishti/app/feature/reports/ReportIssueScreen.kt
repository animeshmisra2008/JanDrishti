package com.jandrishti.app.feature.reports

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jandrishti.app.BuildConfig
import com.jandrishti.app.core.common.Catalogs
import com.jandrishti.app.core.common.DraftField
import com.jandrishti.app.core.common.OutboxState
import com.jandrishti.app.core.common.UrlResolver
import com.jandrishti.app.core.designsystem.JdButton
import com.jandrishti.app.core.designsystem.JdCard
import com.jandrishti.app.core.designsystem.JdFilterChip
import com.jandrishti.app.core.designsystem.JdOutlinedButton
import com.jandrishti.app.core.designsystem.JdPhotoPicker
import com.jandrishti.app.core.designsystem.JdScreenHeader
import com.jandrishti.app.core.designsystem.JdSectionCard
import com.jandrishti.app.core.designsystem.JdTextField
import com.jandrishti.app.core.designsystem.JdTheme
import com.jandrishti.app.core.designsystem.OutboxStateBadge
import com.jandrishti.app.core.designsystem.RemoteImage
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
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showCamera by rememberSaveable { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.addPhotoFromUri(uri)
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.useCurrentLocation()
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
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(bottom = 28.dp),
        ) {
            item {
                JdScreenHeader(
                    title = "Report an issue",
                    subtitle = "Photo, category, and location",
                    onBack = onBack,
                )
            }

            if (state.queuedState != null && state.queuedState != OutboxState.DRAFT) {
                item {
                    OutboxStatusPanel(
                        queuedState = state.queuedState,
                        queuedError = state.queuedError,
                        busy = state.busy,
                        onOpenActivity = onOpenActivity,
                        onRetry = viewModel::retryFailed,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )
                }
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
                        Spacer(Modifier.height(6.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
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
                    title = "Category",
                    icon = Icons.Outlined.Category,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                        Spacer(Modifier.height(4.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            item {
                JdSectionCard(
                    title = "Short description",
                    icon = Icons.Outlined.EditNote,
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
                            imeAction = ImeAction.Next,
                        )
                        JdTextField(
                            value = state.description,
                            onValueChange = viewModel::onDescriptionChange,
                            label = "Description",
                            placeholder = "What do you see? Any details the field team should know.",
                            error = state.fieldErrors[DraftField.DESCRIPTION],
                            minLines = 3,
                            maxLength = 1000,
                            imeAction = ImeAction.Default,
                        )
                    }
                }
            }

            item {
                JdSectionCard(
                    title = "Location & landmark",
                    icon = Icons.Outlined.LocationOn,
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
                            imeAction = ImeAction.Next,
                        )
                        JdTextField(
                            value = state.landmark,
                            onValueChange = viewModel::onLandmarkChange,
                            label = "Landmark (optional)",
                            placeholder = "e.g. Opposite the school gate",
                            maxLength = 160,
                            imeAction = ImeAction.Done,
                        )
                        JdOutlinedButton(
                            text = "Use current location",
                            onClick = {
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
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                }
                            },
                            icon = Icons.Outlined.MyLocation,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val lat = state.latitude
                        val lng = state.longitude
                        if (lat != null && lng != null) {
                            Text(
                                text = "Pinned at ${String.format(java.util.Locale.US, "%.5f", lat)}, ${String.format(java.util.Locale.US, "%.5f", lng)}" +
                                    (state.ward?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                "No location pinned yet. Use current location or search a locality.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        JdTextField(
                            value = state.locationQuery,
                            onValueChange = viewModel::onLocationQueryChange,
                            label = "Search locality",
                            placeholder = "e.g. Indiranagar",
                            leadingIcon = Icons.Outlined.Search,
                            imeAction = ImeAction.Search,
                        )
                        state.locationResults.forEach { result ->
                            Surface(
                                onClick = { viewModel.onLocationSelected(result) },
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    Text(
                                        result.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        "Tap to pin this area",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                            }
                        }
                        state.fieldErrors[DraftField.LOCATION]?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (state.queuedState == null || state.queuedState == OutboxState.DRAFT) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                        JdButton(
                            text = when {
                                state.busy -> "Submitting…"
                                state.importingPhoto -> "Processing photo…"
                                else -> "Submit report"
                            },
                            onClick = viewModel::submit,
                            loading = state.busy,
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = if (state.session.isSignedIn) {
                                "Submitting creates a real report and returns a tracking code."
                            } else {
                                "Draft saved locally. Sign-in is asked only when submitting."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        }
    }

    if (showCamera) {
        Dialog(
            onDismissRequest = { showCamera = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            CameraCapture(
                onCaptured = { path ->
                    showCamera = false
                    viewModel.addPhotoFromFile(path)
                },
                onClose = { showCamera = false },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    if (state.showSignInPrompt) {
        AlertDialog(
            onDismissRequest = viewModel::dismissSignInPrompt,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Sign in to submit", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    "Your draft is saved on this device. Sign in with your mobile number and come back to submit it.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissSignInPrompt()
                        onSignIn()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Sign in", color = MaterialTheme.colorScheme.primary) }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissSignInPrompt,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Not now", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            },
        )
    }
}

@Composable
private fun OutboxStatusPanel(
    queuedState: OutboxState?,
    queuedError: String?,
    busy: Boolean,
    onOpenActivity: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    JdCard(modifier = modifier) {
        when (queuedState) {
            OutboxState.QUEUED, OutboxState.UPLOADING -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutboxStateBadge(state = queuedState)
                    Text(
                        "Saved on this device. Uploading when online…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                JdOutlinedButton(
                    text = "View upload activity",
                    onClick = onOpenActivity,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutboxState.FAILED -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        queuedError ?: "Upload failed. Check your connection and retry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                JdButton(
                    text = if (busy) "Retrying…" else "Retry upload",
                    onClick = onRetry,
                    loading = busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutboxState.SUBMITTED -> {
                Text(
                    "Submitted. Opening your confirmation…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JdTheme.semantic.verifiedFg,
                )
            }
            else -> Unit
        }
    }
}

@Composable
private fun SimilarReportsCard(
    candidates: List<DuplicateCandidate>,
    onOpen: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Outlined.NearMe,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Similar open reports nearby",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                "Support an existing report instead, or continue with yours. Nothing is merged automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
            candidates.take(3).forEachIndexed { index, candidate ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RemoteImage(
                        url = UrlResolver.resolve(BuildConfig.API_BASE_URL, candidate.primary_image_url),
                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
                        contentDescription = "Photo of ${candidate.title}",
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            candidate.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            candidate.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                    TextButton(
                        onClick = { onOpen(candidate.report_id) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            "View",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(
                    "Not the same issue, continue",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
