package com.jandrishti.app.feature.toilets

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Accessible
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Wc
import androidx.compose.material.icons.outlined.Woman
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import com.jandrishti.app.core.designsystem.JdOutlinedButton
import com.jandrishti.app.core.designsystem.JdScreenHeader
import com.jandrishti.app.core.designsystem.JdTheme
import com.jandrishti.app.core.designsystem.RemoteImage
import com.jandrishti.app.core.designsystem.ReportListSkeleton
import com.jandrishti.app.core.network.ToiletOut

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToiletsScreen(
    modifier: Modifier = Modifier,
    viewModel: ToiletsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.loading && state.items.isNotEmpty(),
            onRefresh = viewModel::retry,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                item {
                    JdScreenHeader(
                        title = "Public toilets",
                        subtitle = "Near ${state.location.label} · within ${state.radiusM / 1000} km",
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
                item { Spacer(Modifier.height(10.dp)) }

                when {
                    state.loading && state.items.isEmpty() -> item { ReportListSkeleton() }
                    state.error != null && state.items.isEmpty() -> item {
                        ErrorState(
                            message = state.error ?: "Couldn't load public toilets.",
                            onRetry = viewModel::retry,
                        )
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToiletCard(toilet: ToiletOut, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val semantic = JdTheme.semantic
    JdCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RemoteImage(
                url = UrlResolver.resolve(BuildConfig.API_BASE_URL, toilet.image_url),
                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)),
                contentDescription = "Photo of ${toilet.name}",
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = toilet.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = toilet.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = toilet.open_hours ?: "Hours not listed",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = Formatters.distanceAway(toilet.distance_meters),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = semantic.verifiedFg,
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (toilet.is_free) semantic.reviewBg else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = if (toilet.is_free) "Free" else "Paid",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (toilet.is_free) semantic.reviewFg else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
        if (toilet.amenities.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                toilet.amenities.take(4).forEach { amenity ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = amenity,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (toilet.is_accessible) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Accessible,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            "Accessible",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
            if (toilet.has_women_section) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Outlined.Woman,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            "Women's",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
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
