package com.rustyneko.app.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.ui.components.BetterPosterImage
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.ErrorStateView
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.SkeletonBone
import com.rustyneko.app.ui.theme.LocalAppSpacing
import com.rustyneko.app.ui.theme.StatusWatching
import com.rustyneko.app.ui.theme.liquidGlass
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CalendarScreen(
    onBack: () -> Unit,
    onOpenAnime: (Long) -> Unit,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val spacing = LocalAppSpacing.current
    val dayChipFormatter = remember { DateTimeFormatter.ofPattern("EEE d", Locale.getDefault()) }
    val sectionDateFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()) }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val zone = remember { ZoneId.systemDefault() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                    Column {
                        Text(
                            text = "Release Calendar",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = zone.id,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = viewModel::refresh,
                    modifier = Modifier.liquidGlass(shape = CircleShape),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh schedule")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    items = CalendarViewMode.entries,
                    key = { it.name },
                    contentType = { "calendar_mode" },
                ) { mode ->
                    GlassPillChip(
                        label = mode.label,
                        selected = state.viewMode == mode,
                        onClick = { viewModel.selectViewMode(mode) },
                    )
                }
                item(key = "watching_only", contentType = "calendar_filter") {
                    GlassPillChip(
                        label = "Watching Only",
                        selected = state.watchingOnly,
                        onClick = viewModel::toggleWatchingOnly,
                        accentColor = StatusWatching,
                    )
                }
            }

            if (state.viewMode == CalendarViewMode.DAILY) {
                val today = LocalDate.now()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        items = state.days,
                        key = { it.toString() },
                        contentType = { "calendar_day" },
                    ) { day ->
                        val label = if (day == today) "Today" else day.format(dayChipFormatter)
                        GlassPillChip(
                            label = label,
                            selected = state.selectedDate == day,
                            onClick = { viewModel.selectDate(day) },
                        )
                    }
                }
            }
        }

        when {
            state.isLoading && state.entries.isEmpty() -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(6) {
                        SkeletonBone(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp),
                            shape = RoundedCornerShape(18.dp),
                        )
                    }
                }
            }

            state.errorMessage != null && state.entries.isEmpty() -> {
                ErrorStateView(
                    message = state.errorMessage!!,
                    onRetry = viewModel::refresh,
                )
            }

            state.visibleEntries.isEmpty() -> {
                EmptyStateView(
                    title = "No releases scheduled",
                    message = if (state.watchingOnly) {
                        "None of your Watching anime air in this window."
                    } else {
                        "No upcoming episodes found for this timeframe."
                    },
                    actionLabel = if (state.watchingOnly) "Show All Anime" else "Refresh",
                    onAction = if (state.watchingOnly) viewModel::toggleWatchingOnly else viewModel::refresh,
                )
            }

            else -> {
                val grouped = remember(state.visibleEntries) {
                    state.visibleEntries.groupBy { it.localDate }
                }
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = spacing.screenHorizontal,
                        end = spacing.screenHorizontal,
                        top = 4.dp,
                        bottom = 36.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    grouped.forEach { (date, dayItems) ->
                        if (state.viewMode == CalendarViewMode.WEEKLY) {
                            item(key = "header_$date", contentType = "day_header") {
                                Text(
                                    text = if (date == LocalDate.now()) "Today • ${date.format(sectionDateFormatter)}" else date.format(sectionDateFormatter),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }
                        items(
                            items = dayItems,
                            key = { "${it.item.anime.id}:${it.item.episode}:${it.item.airingAtEpochSec}" },
                            contentType = { "calendar_entry" },
                        ) { entry ->
                            val airTime = Instant.ofEpochSecond(entry.item.airingAtEpochSec)
                                .atZone(zone)
                                .format(timeFormatter)
                            GlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (entry.item.anime.id > 0L) {
                                            onOpenAnime(entry.item.anime.id)
                                        }
                                    },
                                elevated = entry.isWatching,
                                tint = if (entry.isWatching) StatusWatching else null,
                                contentPadding = PaddingValues(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    BetterPosterImage(
                                        anime = entry.item.anime,
                                        modifier = Modifier
                                            .width(64.dp)
                                            .aspectRatio(0.67f)
                                            .clip(RoundedCornerShape(12.dp)),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = entry.item.anime.preferredTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "Episode ${entry.item.episode} • $airTime",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (entry.isWatching) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(StatusWatching.copy(alpha = 0.18f))
                                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    text = "Watching",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = StatusWatching,
                                                    fontWeight = FontWeight.SemiBold,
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
        }
    }
}
