package com.rustyneko.app.ui.screens.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.ui.components.AnimePosterCard
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.StatisticsSkeleton
import com.rustyneko.app.ui.theme.StatusCompleted
import com.rustyneko.app.ui.theme.StatusDropped
import com.rustyneko.app.ui.theme.StatusOnHold
import com.rustyneko.app.ui.theme.StatusPlanning
import com.rustyneko.app.ui.theme.StatusWatching
import com.rustyneko.app.ui.theme.liquidGlass
import java.util.Locale

@Composable
fun StatisticsScreen(
    onBack: () -> Unit,
    onOpenAnime: (Long) -> Unit = {},
    viewModel: StatisticsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.isLoading) {
        StatisticsSkeleton()
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.liquidGlass(shape = CircleShape),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Statistics",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        if (state.totalAnime == 0) {
            item {
                EmptyStateView(
                    title = "No tracking stats yet",
                    message = "Start tracking anime in your library to see watch time, ratings, and genre insights.",
                )
            }
            return@LazyColumn
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatCard(
                    title = "Total Anime",
                    value = state.totalAnime.toString(),
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    title = "Completed",
                    value = state.completedAnime.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatCard(
                    title = "Episodes",
                    value = state.episodesWatched.toString(),
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    title = "Watch Time",
                    value = "${state.estimatedWatchHours}h (${String.format(Locale.US, "%.1fd", state.estimatedWatchDays)})",
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    title = "Avg Rating",
                    value = state.averageRating?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Library Breakdown", style = MaterialTheme.typography.titleMedium)
                    val total = state.totalAnime.coerceAtLeast(1)
                    StatusBreakdownRow("Watching", state.watchingAnime, total, StatusWatching)
                    StatusBreakdownRow("Completed", state.completedAnime, total, StatusCompleted)
                    StatusBreakdownRow("Planning", state.planningAnime, total, StatusPlanning)
                    StatusBreakdownRow("On Hold", state.onHoldAnime, total, StatusOnHold)
                    StatusBreakdownRow("Dropped", state.droppedAnime, total, StatusDropped)
                }
            }
        }

        if (state.favouriteGenres.isNotEmpty()) {
            item {
                GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Favourite Genres", style = MaterialTheme.typography.titleMedium)
                        val maxCount = state.favouriteGenres.maxOf { it.count }.coerceAtLeast(1)
                        state.favouriteGenres.forEach { genre ->
                            StatusBreakdownRow(
                                label = genre.genre,
                                count = genre.count,
                                total = maxCount,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        if (state.favouriteStudios.isNotEmpty()) {
            item(key = "stats_studios", contentType = "studios") {
                GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Favourite Studios", style = MaterialTheme.typography.titleMedium)
                        val maxCount = state.favouriteStudios.maxOf { it.count }.coerceAtLeast(1)
                        state.favouriteStudios.forEach { studio ->
                            StatusBreakdownRow(
                                label = studio.genre,
                                count = studio.count,
                                total = maxCount,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }
        }

        if (state.highestRatedAnime.isNotEmpty()) {
            item(key = "stats_top_rated", contentType = "top_rated") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Highest Rated",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(
                            items = state.highestRatedAnime,
                            key = { it.anime.id },
                            contentType = { "top_rated_poster" },
                        ) { rated ->
                            AnimePosterCard(
                                anime = rated.anime,
                                onClick = { onOpenAnime(rated.anime.id) },
                                cardWidth = 118.dp,
                                badgeText = String.format(Locale.US, "%.1f", rated.rating),
                            )
                        }
                    }
                }
            }
        }

        if (state.monthlyActivity.isNotEmpty() || state.yearlyActivity.isNotEmpty()) {
            item(key = "stats_activity", contentType = "activity_chart") {
                var showYearly by remember { mutableStateOf(false) }
                val chartItems = if (showYearly && state.yearlyActivity.isNotEmpty()) {
                    state.yearlyActivity
                } else {
                    state.monthlyActivity
                }
                GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (showYearly) "Yearly Activity" else "Monthly Activity",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GlassPillChip(
                                    label = "Monthly",
                                    selected = !showYearly,
                                    onClick = { showYearly = false },
                                )
                                GlassPillChip(
                                    label = "Yearly",
                                    selected = showYearly,
                                    onClick = { showYearly = true },
                                )
                            }
                        }
                        val maxActivity = chartItems.maxOf { it.count }.coerceAtLeast(1)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            chartItems.forEach { item ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = item.count.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    val fraction = (item.count.toFloat() / maxActivity.toFloat()).coerceIn(0.12f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .height((72 * fraction).dp)
                                            .width(14.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    GlassSurface(modifier = modifier, elevated = true, contentPadding = PaddingValues(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusBreakdownRow(
    label: String,
    count: Int,
    total: Int,
    color: androidx.compose.ui.graphics.Color,
) {
    val fraction = (count.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = color,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
