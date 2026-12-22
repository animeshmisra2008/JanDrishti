package com.jandrishti.app.feature.toilets

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Accessible
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Wc
import androidx.compose.material.icons.outlined.Woman
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jandrishti.app.BuildConfig
import com.jandrishti.app.core.common.Formatters
import com.jandrishti.app.core.common.UrlResolver
import com.jandrishti.app.core.designsystem.EmptyState
import com.jandrishti.app.core.designsystem.ErrorState
import com.jandrishti.app.core.designsystem.JdCard
import com.jandrishti.app.core.designsystem.JdFilterChip
import com.jandrishti.app.core.designsystem.JdGreenDark
import com.jandrishti.app.core.designsystem.JdNavy
import com.jandrishti.app.core.designsystem.JdOutlinedButton
import com.jandrishti.app.core.designsystem.JdScreenHeader
import com.jandrishti.app.core.designsystem.JdSlate
import com.jandrishti.app.core.designsystem.JdSlateSoft
import com.jandrishti.app.core.designsystem.LoadingState
import com.jandrishti.app.core.designsystem.RemoteImage
import com.jandrishti.app.core.network.ToiletOut

@Composable
fun ToiletsScreen(
    modifier: Modifier = Modifier,
    viewModel: ToiletsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            JdScreenHeader(
                title = "Public toilets",
                subtitle = "Near ${state.location.label}",
            )
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    listOf(
                        ToiletFilter.ALL to "All",
                        ToiletFilter.FREE to "Free",
                        ToiletFilter.ACCESSIBLE to "Accessible",
                        ToiletFilter.WOMEN to "Women's section",
                    ),
                ) { (filter, label) ->
                    JdFilterChip(
                        selected = state.filter == filter,
                        onClick = { viewModel.setFilter(filter) },
                        label = label,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }

        when {
            state.loading && state.items.isEmpty() -> item { LoadingState(message = "Finding public toilets…") }
            state.error != null && state.items.isEmpty() -> item {
                ErrorState(message = state.error ?: "Couldn't load toilets.", onRetry = viewModel::retry)
            }
            state.items.isEmpty() -> item {
                EmptyState(
                    icon = Icons.Outlined.Wc,
                    title = "No toilets found nearby",
                    subtitle = "Nothing matched in ${state.radiusM / 1000} km. Try a wider search or a different filter.",
                    actionLabel = if (state.radiusM < 5000) "Expand search to 5 km" else null,
                    onAction = if (state.radiusM < 5000) viewModel::expandRadius else null,
                )
            }
            else -> items(state.items, key = { it.id }) { toilet ->
                ToiletCard(
                    toilet = toilet,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun ToiletCard(toilet: ToiletOut, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    JdCard(modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RemoteImage(
                url = UrlResolver.resolve(BuildConfig.API_BASE_URL, toilet.image_url),
                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(14.dp)),
                contentDescription = "Photo of ${toilet.name}",
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = toilet.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = JdNavy,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = JdSlate,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = toilet.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = JdSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = JdSlate,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = toilet.open_hours ?: "Hours not listed",
                        style = MaterialTheme.typography.bodySmall,
                        color = JdSlate,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = Formatters.distanceAway(toilet.distance_meters),
                        style = MaterialTheme.typography.labelSmall,
                        color = JdGreenDark,
                    )
                    Text(
                        text = if (toilet.is_free) "Free" else "Paid",
                        style = MaterialTheme.typography.labelSmall,
                        color = JdNavy,
                    )
                }
            }
        }
        if (toilet.amenities.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                toilet.amenities.take(3).forEach { amenity ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .then(Modifier)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = amenity,
                            style = MaterialTheme.typography.labelSmall,
                            color = JdSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (toilet.is_accessible) Icon(Icons.Outlined.Accessible, contentDescription = "Wheelchair accessible", tint = JdNavy, modifier = Modifier.size(20.dp))
            if (toilet.has_women_section) Icon(Icons.Outlined.Woman, contentDescription = "Women's section available", tint = JdNavy, modifier = Modifier.size(20.dp))
            Spacer(Modifier.weight(1f))
            JdOutlinedButton(
                text = "Directions",
                onClick = {
                    val label = Uri.encode(toilet.name)
                    val geo = Uri.parse("geo:${toilet.latitude},${toilet.longitude}?q=${toilet.latitude},${toilet.longitude}($label)")
                    val fallback = Uri.parse(
                        "https://www.openstreetmap.org/?mlat=${toilet.latitude}&mlon=${toilet.longitude}#map=18/${toilet.latitude}/${toilet.longitude}",
                    )
                    val launched = runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, geo))
                    }.isSuccess
                    if (!launched) context.startActivity(Intent(Intent.ACTION_VIEW, fallback))
                },
                icon = Icons.Outlined.Directions,
            )
        }
    }
}
