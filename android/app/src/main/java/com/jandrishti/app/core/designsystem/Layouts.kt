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
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.Image
import coil.compose.rememberAsyncImagePainter
import java.io.File

@Composable
fun JdScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = JdNavy)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.headlineSmall, color = JdNavy)
            if (!subtitle.isNullOrBlank()) {
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = JdSlate)
            }
        }
        actions()
    }
}

@Composable
fun JdTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    minLines: Int = 1,
    maxLength: Int? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> onValueChange(if (maxLength != null) raw.take(maxLength) else raw) },
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        isError = error != null,
        minLines = minLines,
        maxLines = if (minLines > 1) 6 else 1,
        enabled = enabled,
        singleLine = minLines == 1,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        leadingIcon = leadingIcon?.let {
            { Icon(it, contentDescription = null, tint = JdNavy) }
        },
        supportingText = {
            when {
                error != null -> Text(error, color = JdRed)
                maxLength != null -> Text("${value.length}/$maxLength", color = JdSlate)
            }
        },
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = JdNavy,
            unfocusedBorderColor = JdOutline,
            focusedLabelColor = JdNavy,
            cursorColor = JdNavy,
            focusedContainerColor = JdWhite,
            unfocusedContainerColor = JdWhite,
        ),
    )
}

@Composable
fun JdSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailing: String? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = JdWhite,
        border = BorderStroke(1.dp, JdOutlineSoft),
    ) {
        Column(modifier = Modifier.padding(contentPadding)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (icon != null) Icon(icon, contentDescription = null, tint = JdNavy, modifier = Modifier.size(18.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = JdNavy,
                    modifier = Modifier.weight(1f),
                )
                if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelMedium, color = JdSlate)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun JdKeyValueRow(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier.size(32.dp).clip(CircleShape).background(JdLavender),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = JdNavy, modifier = Modifier.size(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = JdSlate)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = JdInk)
        }
    }
}

@Composable
fun JdBanner(
    title: String,
    body: String? = null,
    modifier: Modifier = Modifier,
    container: Color = JdOrangeSoft,
    contentColor: Color = JdOrangeDark,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
) {
    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = container) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = contentColor)
                if (!body.isNullOrBlank()) {
                    Text(body, style = MaterialTheme.typography.bodySmall, color = contentColor.copy(alpha = 0.85f))
                }
            }
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel, color = contentColor, fontWeight = FontWeight.Bold)
                }
            }
            if (onDismiss != null) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = contentColor, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun JdLocalPhoto(
    path: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val painter = rememberAsyncImagePainter(model = File(path))
    Box(modifier = modifier.background(JdLavender), contentAlignment = Alignment.Center) {
        val state = painter.state
        if (state is coil.compose.AsyncImagePainter.State.Error) {
            Icon(Icons.Outlined.Image, contentDescription = contentDescription, tint = JdNavy, modifier = Modifier.size(28.dp))
        } else {
            Image(
                painter = painter,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
fun JdPhotoPicker(
    paths: List<String>,
    onRemove: (String) -> Unit,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    modifier: Modifier = Modifier,
    maxPhotos: Int = 3,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (paths.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                paths.forEach { path ->
                    Box {
                        JdLocalPhoto(
                            path = path,
                            modifier = Modifier.size(92.dp).clip(RoundedCornerShape(14.dp)),
                            contentDescription = "Attached photo",
                        )
                        Surface(
                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                            shape = CircleShape,
                            color = JdNavy,
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Remove photo",
                                tint = JdWhite,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clickable { onRemove(path) }
                                    .padding(4.dp),
                            )
                        }
                    }
                }
            }
        }
        if (paths.size < maxPhotos) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedPhotoAction(
                    label = "Take photo",
                    icon = Icons.Outlined.PhotoCamera,
                    onClick = onCamera,
                    modifier = Modifier.weight(1f),
                )
                OutlinedPhotoAction(
                    label = "Choose",
                    icon = Icons.Outlined.PhotoLibrary,
                    onClick = onGallery,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Text(
                "Maximum $maxPhotos photos per report.",
                style = MaterialTheme.typography.bodySmall,
                color = JdSlate,
            )
        }
    }
}

@Composable
private fun OutlinedPhotoAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        color = JdWhite,
        border = BorderStroke(1.dp, JdOutline),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = JdNavy, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = JdNavy, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun JdAvatar(name: String?, size: androidx.compose.ui.unit.Dp = 44.dp) {
    val initials = (name ?: "Guest")
        .split(" ", "+", "·", "-")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "G" }
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(JdNavy),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, color = JdWhite, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun JdAddPhotoPlaceholder(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.size(92.dp),
        shape = RoundedCornerShape(14.dp),
        color = JdLavender,
        border = BorderStroke(1.dp, JdOutline),
        onClick = onClick,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Filled.AddAPhoto, contentDescription = "Add photo", tint = JdNavy)
            Spacer(Modifier.height(4.dp))
            Text("Add", style = MaterialTheme.typography.labelSmall, color = JdNavy)
        }
    }
}
