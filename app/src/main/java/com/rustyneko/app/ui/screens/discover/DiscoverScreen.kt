package com.rustyneko.app.ui.screens.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.ui.components.AnimePosterCard
import com.rustyneko.app.ui.components.AnimePosterSkeleton
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.ErrorStateView
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.LibraryGridSkeleton
import com.rustyneko.app.ui.components.gridCellsFor
import com.rustyneko.app.ui.theme.LocalAppearanceSettings
import com.rustyneko.app.ui.theme.LocalAppDimensions
import com.rustyneko.app.ui.theme.LocalAppSpacing

@Composable
fun DiscoverScreen(
    onOpenAnime: (Long) -> Unit,
    viewModel: DiscoverViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val appearance = LocalAppearanceSettings.current
    val dims = LocalAppDimensions.current
    val spacing = LocalAppSpacing.current
    val gridState = rememberLazyGridState()
    val gridCells = gridCellsFor(appearance, dims)

    val shouldPrefetch = remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }
    }
    LaunchedEffect(shouldPrefetch.value, state.hasNextPage, state.isLoadingMore) {
        if (shouldPrefetch.value && state.hasNextPage && !state.isLoadingMore) {
            viewModel.loadNextPage()
        }
    }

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
            Text(
                text = "Discover",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            // Provider selector
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Provider.entries.forEach { provider ->
                    GlassPillChip(
                        label = provider.displayName,
                        selected = state.provider == provider,
                        onClick = { viewModel.selectProvider(provider) },
                    )
                }
            }

            // Category selector
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DiscoverCategory.entries) { category ->
                    GlassPillChip(
                        label = category.label,
                        selected = state.category == category,
                        onClick = { viewModel.selectCategory(category) },
                    )
                }
                items(DiscoverSort.entries) { sort ->
                    GlassPillChip(
                        label = sort.label,
                        selected = state.sort == sort,
                        onClick = { viewModel.selectSort(sort) },
                    )
                }
            }

            // Genre filter chips
            if (state.genres.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.genres.take(20)) { genre ->
                        GlassPillChip(
                            label = genre,
                            selected = state.selectedGenre.equals(genre, ignoreCase = true),
                            onClick = { viewModel.selectGenre(genre) },
                        )
                    }
                }
            }
        }

        when {
            state.isLoading -> {
                LibraryGridSkeleton(columns = gridCells)
            }

            state.errorMessage != null && state.items.isEmpty() -> {
                ErrorStateView(
                    message = state.errorMessage!!,
                    onRetry = viewModel::retry,
                )
            }

            state.visibleItems.isEmpty() -> {
                EmptyStateView(
                    title = "No matching anime",
                    message = "Try clearing your genre filter or switching providers.",
                    actionLabel = "Clear Filter",
                    onAction = { viewModel.selectGenre(null) },
                )
            }

            else -> {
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
                        state.visibleItems,
                        key = { "${it.id}:${it.title}" },
                        contentType = { "anime_poster" },
                    ) { anime ->
                        AnimePosterCard(
                            anime = anime,
                            onClick = { onOpenAnime(anime.id) },
                            cardWidth = dims.posterWidth,
                        )
                    }

                    if (state.isLoadingMore) {
                        items(3, contentType = { "poster_skeleton" }) {
                            AnimePosterSkeleton()
                        }
                    } else if (state.hasNextPage) {
                        item(span = { GridItemSpan(maxLineSpan) }, contentType = "load_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Button(onClick = viewModel::loadNextPage, shape = CircleShape) {
                                    Text("Load More")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
