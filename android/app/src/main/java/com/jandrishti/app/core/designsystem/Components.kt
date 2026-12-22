package com.jandrishti.app.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Wc
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import androidx.compose.foundation.Image
import com.jandrishti.app.core.common.AppLocation
import com.jandrishti.app.core.common.Catalogs
import com.jandrishti.app.core.common.OutboxState

val JdGreenDark = Color(0xFF166534)

fun statusColors(status: String): Pair<Color, Color> = when (status) {
    "submitted" -> JdBlueSoft to JdNavy
    "in_review" -> JdLavenderStrong to JdNavy
    "assigned" -> JdPurpleSoft to JdPurple
    "in_progress" -> JdOrangeSoft to JdOrangeDark
    "resolved" -> JdAmberSoft to JdAmber
    "verified" -> JdGreenSoft to JdGreenDark
    "reopened" -> JdRedSoft to JdRed
    "rejected" -> JdSlateSoft to JdSlate
    else -> JdLavender to JdNavy
}

fun outboxStateColors(state: OutboxState): Pair<Color, Color> = when (state) {
    OutboxState.DRAFT -> JdSlateSoft to JdSlate
    OutboxState.QUEUED -> JdAmberSoft to JdAmber
    OutboxState.UPLOADING -> JdBlueSoft to JdNavy
    OutboxState.SUBMITTED -> JdGreenSoft to JdGreenDark
    OutboxState.FAILED -> JdRedSoft to JdRed
}

fun categoryIcon(category: String?): ImageVector = when (category) {
    "overflowing_bin" -> Icons.Outlined.DeleteSweep
    "blocked_drain" -> Icons.Outlined.WaterDrop
    "illegal_dumping" -> Icons.Outlined.DeleteForever
    "road_damage" -> Icons.Outlined.Construction
    "public_toilet" -> Icons.Outlined.Wc
    "other" -> Icons.Outlined.ReportProblem
    else -> Icons.Outlined.Inbox
}

@Composable
fun StatusBadge(
    status: String,
    label: String? = null,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = statusColors(status)
    val text = Catalogs.statusLabel(status, label)
    Surface(modifier = modifier, shape = RoundedCornerShape(50), color = bg) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(fg))
            Text(text = text, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun OutboxStateBadge(state: OutboxState, modifier: Modifier = Modifier) {
    val (bg, fg) = outboxStateColors(state)
    Surface(modifier = modifier, shape = RoundedCornerShape(50), color = bg) {
        Text(
            text = state.label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun CategoryIconBubble(
    category: String?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    tint: Color = JdNavy,
    background: Color = JdLavender,
) {
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = Catalogs.categoryLabel(category),
            tint = tint,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

@Composable
fun RemoteImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = null,
    fallbackIcon: ImageVector = Icons.Outlined.Image,
) {
    val painter = rememberAsyncImagePainter(model = url)
    val state = painter.state
    Box(
        modifier = modifier.background(JdLavender),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNullOrBlank() || state is AsyncImagePainter.State.Error) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = contentDescription,
                tint = JdNavy.copy(alpha = 0.4f),
                modifier = Modifier.size(34.dp),
            )
        } else {
            Image(
                painter = painter,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
fun JdCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = JdWhite,
    borderColor: Color = JdOutlineSoft,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val clickable = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Surface(
        modifier = modifier.then(clickable),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun JdButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    containerColor: Color = JdNavy,
    contentColor: Color = JdWhite,
    icon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        enabled = enabled && !loading,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.35f),
            disabledContentColor = contentColor.copy(alpha = 0.85f),
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = contentColor)
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun JdOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = JdNavy,
    borderColor: Color = JdOutline,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.25.dp, if (enabled) borderColor else borderColor.copy(alpha = 0.5f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun JdFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        label = { Text(text = label, style = MaterialTheme.typography.labelMedium) },
        leadingIcon = if (leadingIcon != null) {
            { Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(16.dp)) }
        } else {
            null
        },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = JdWhite,
            labelColor = JdSlate,
            iconColor = JdSlate,
            selectedContainerColor = JdNavy,
            selectedLabelColor = JdWhite,
            selectedLeadingIconColor = JdWhite,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = JdOutline,
            selectedBorderColor = JdNavy,
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp,
        ),
    )
}

@Composable
fun DemoLocationChip(location: AppLocation, modifier: Modifier = Modifier) {
    if (!location.isDemo) return
    Surface(modifier = modifier, shape = RoundedCornerShape(50), color = JdAmberSoft) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Outlined.Info, contentDescription = null, tint = JdAmber, modifier = Modifier.size(13.dp))
            Text(
                text = "Using demo location",
                style = MaterialTheme.typography.labelSmall,
                color = JdAmber,
            )
        }
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier, message: String = "Loading…") {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator(color = JdNavy, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
        Text(text = message, style = MaterialTheme.typography.bodyMedium, color = JdSlate)
    }
}

@Composable
fun ErrorState(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    retryLabel: String = "Try again",
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier.size(56.dp).clip(CircleShape).background(JdRedSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = JdRed, modifier = Modifier.size(28.dp))
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = JdSlate,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            JdOutlinedButton(text = retryLabel, onClick = onRetry, icon = Icons.Filled.Refresh, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.size(64.dp).clip(CircleShape).background(JdLavender),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = JdNavy, modifier = Modifier.size(30.dp))
        }
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = JdNavy, textAlign = TextAlign.Center)
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = JdSlate, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            JdButton(text = actionLabel, onClick = onAction, icon = Icons.Filled.Add, modifier = Modifier.fillMaxWidth())
        }
        if (secondaryLabel != null && onSecondary != null) {
            JdOutlinedButton(text = secondaryLabel, onClick = onSecondary, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = text, style = MaterialTheme.typography.titleLarge, color = JdNavy)
        if (trailing != null) {
            Text(text = trailing, style = MaterialTheme.typography.labelMedium, color = JdSlate)
        }
    }
}

@Composable
fun OutboxStateIcon(state: OutboxState, modifier: Modifier = Modifier) {
    val (_, fg) = outboxStateColors(state)
    val icon = when (state) {
        OutboxState.DRAFT -> Icons.Outlined.Schedule
        OutboxState.QUEUED -> Icons.Outlined.CloudOff
        OutboxState.UPLOADING -> Icons.Outlined.CloudUpload
        OutboxState.SUBMITTED -> Icons.Filled.Check
        OutboxState.FAILED -> Icons.Outlined.ErrorOutline
    }
    Icon(icon, contentDescription = state.label, tint = fg, modifier = modifier.size(20.dp))
}
