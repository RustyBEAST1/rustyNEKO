package com.rustyneko.app.ui.screens.library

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.LibrarySort
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.ui.components.AnimePosterCard
import com.rustyneko.app.ui.components.BetterPosterImage
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.ExpressiveProgressBar
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.StatusPill
import com.rustyneko.app.ui.components.gridCellsFor
import com.rustyneko.app.ui.theme.LocalAppearanceSettings
import com.rustyneko.app.ui.theme.LocalAppDimensions
import com.rustyneko.app.ui.theme.LocalAppSpacing
import com.rustyneko.app.ui.theme.liquidGlass

@Composable
fun LibraryScreen(
    onOpenAnime: (Long) -> Unit,
    onOpenDiscover: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val appearance = LocalAppearanceSettings.current
    val dims = LocalAppDimensions.current
    val spacing = LocalAppSpacing.current
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val gridCells = gridCellsFor(appearance, dims)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "My Library",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    state.counts?.let { c ->
                        Text(
                            text = "${c.total} titles • ${c.watching} watching • ${c.completed} completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        IconButton(
                            onClick = { sortMenuExpanded = true },
                            modifier = Modifier.liquidGlass(shape = CircleShape),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                        ) {
                            LibrarySort.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = { Text(sort.label) },
                                    onClick = {
                                        viewModel.selectSort(sort)
                                        sortMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = viewModel::toggleViewMode,
                        modifier = Modifier.liquidGlass(shape = CircleShape),
                    ) {
                        Icon(
                            imageVector = if (state.isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = "Toggle View",
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.query.search,
                onValueChange = viewModel::updateSearch,
                placeholder = { Text("Filter your library...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = CircleShape),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    GlassPillChip(
                        label = "All",
                        selected = state.query.status == null,
                        onClick = { viewModel.selectStatus(null) },
                    )
                }
                items(TrackingStatus.entries) { status ->
                    GlassPillChip(
                        label = status.label,
                        selected = state.query.status == status,
                        onClick = { viewModel.selectStatus(status) },
                    )
                }
                item {
                    GlassPillChip(
                        label = "Favourites",
                        selected = state.query.favouritesOnly,
                        onClick = viewModel::toggleFavouritesOnly,
                    )
                }
            }
        }

        if (state.items.isEmpty()) {
            EmptyStateView(
                title = "Nothing here yet",
                message = "Add anime from Discover or Search, or sync your connected accounts.",
                actionLabel = "Explore Discover",
                onAction = onOpenDiscover,
            )
        } else if (state.isGridView) {
            LazyVerticalGrid(
                state = gridState,
                columns = gridCells,
                contentPadding = PaddingValues(
                    start = spacing.screenHorizontal,
                    end = spacing.screenHorizontal,
                    top = 8.dp,
                    bottom = 110.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(spacing.cardGap),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(
                    state.items,
                    key = { it.anime.id },
                    contentType = { "library_poster" },
                ) { item ->
                    val total = item.entry.totalEpisodes?.toString() ?: "?"
                    AnimePosterCard(
                        anime = item.anime,
                        onClick = { onOpenAnime(item.anime.id) },
                        cardWidth = dims.posterWidth,
                        badgeText = "Ep ${item.entry.currentEpisode}/$total",
                        isFavourite = item.entry.isFavourite,
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = spacing.screenHorizontal,
                    end = spacing.screenHorizontal,
                    top = 8.dp,
                    bottom = 110.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(
                    state.items,
                    key = { it.anime.id },
                    contentType = { "library_row" },
                ) { item ->
                    LibraryListRow(
                        item = item,
                        onOpen = { onOpenAnime(item.anime.id) },
                        onIncrement = { viewModel.incrementEpisode(item.anime.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryListRow(
    item: LibraryItem,
    onOpen: () -> Unit,
    onIncrement: () -> Unit,
) {
    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        elevated = true,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BetterPosterImage(
                anime = item.anime,
                modifier = Modifier
                    .width(62.dp)
                    .height(88.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.anime.preferredTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(status = item.entry.status)
                    val total = item.entry.totalEpisodes?.toString() ?: "?"
                    Text(
                        text = "${item.entry.currentEpisode} / $total eps",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ExpressiveProgressBar(
                    current = item.entry.currentEpisode,
                    total = item.entry.totalEpisodes,
                )
            }
            GlassPillChip(
                label = "+1",
                selected = true,
                onClick = onIncrement,
            )
        }
    }
}
