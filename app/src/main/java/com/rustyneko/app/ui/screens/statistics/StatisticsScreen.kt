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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.GlassSurface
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
    viewModel: StatisticsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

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
                    value = "${state.estimatedWatchHours}h",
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

        if (state.monthlyActivity.isNotEmpty()) {
            item {
                GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Monthly Activity", style = MaterialTheme.typography.titleMedium)
                        val maxMonthly = state.monthlyActivity.maxOf { it.count }.coerceAtLeast(1)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            state.monthlyActivity.forEach { item ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = item.count.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                    val fraction = (item.count.toFloat() / maxMonthly.toFloat()).coerceIn(0.12f, 1f)
                                    Box(
                                        modifier = Modifier
                                            .height((72 * fraction).dp)
                                            .fillMaxWidth(0.08f)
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
    GlassSurface(modifier = modifier, elevated = true) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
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
