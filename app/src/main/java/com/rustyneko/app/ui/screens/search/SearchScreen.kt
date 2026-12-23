package com.rustyneko.app.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.ui.components.AnimePosterCard
import com.rustyneko.app.ui.components.AnimePosterSkeleton
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.ErrorStateView
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.PrefetchBetterPosters
import com.rustyneko.app.ui.components.SearchResultSkeleton
import com.rustyneko.app.ui.components.gridCellsFor
import com.rustyneko.app.ui.theme.LocalAppearanceSettings
import com.rustyneko.app.ui.theme.LocalAppDimensions
import com.rustyneko.app.ui.theme.LocalAppSpacing
import com.rustyneko.app.ui.theme.liquidGlass

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    onOpenAnime: (Long) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val appearance = LocalAppearanceSettings.current
    val dims = LocalAppDimensions.current
    val spacing = LocalAppSpacing.current
    val gridState = rememberLazyGridState()
    val gridCells = gridCellsFor(appearance, dims)
    PrefetchBetterPosters(gridState = gridState, items = state.visibleResults)

    LaunchedEffect(state.provider, state.sort, state.selectedGenre, state.selectedFormat) {
        gridState.scrollToItem(0)
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Search",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = { Text("Search anime titles, studios...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.submitSearch() }),
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(shape = CircleShape, elevated = true),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Provider.entries.forEach { provider ->
                    GlassPillChip(
                        label = provider.displayName,
                        selected = state.provider == provider,
                        onClick = { viewModel.selectProvider(provider) },
                    )
                }
            }

            val formats = remember(state.results) {
                state.results.map { it.format }.filter { it.name != "UNKNOWN" }.distinct()
            }
            if (state.results.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        items = SearchSort.entries,
                        key = { it.name },
                        contentType = { "search_sort" },
                    ) { sort ->
                        GlassPillChip(
                            label = sort.label,
                            selected = state.sort == sort,
                            onClick = { viewModel.selectSort(sort) },
                        )
                    }
                    items(
                        items = formats,
                        key = { "fmt_${it.name}" },
                        contentType = { "search_format" },
                    ) { format ->
                        GlassPillChip(
                            label = format.label,
                            selected = state.selectedFormat == format,
                            onClick = { viewModel.selectFormat(format) },
                        )
                    }
                }
            }

            val genres = remember(state.results) {
                state.results.flatMap { it.genres }.distinct().take(12)
            }
            if (genres.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        items = genres,
                        key = { it },
                        contentType = { "search_genre" },
                    ) { genre ->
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
                SearchResultSkeleton(columns = gridCells)
            }

            state.errorMessage != null -> {
                ErrorStateView(
                    message = state.errorMessage!!,
                    onRetry = viewModel::submitSearch,
                    modifier = Modifier.padding(bottom = 96.dp),
                )
            }

            !state.hasSearched && state.query.isBlank() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (state.history.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Recent Searches",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            TextButton(onClick = viewModel::clearHistory) {
                                Text("Clear")
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.history.forEach { term ->
                                GlassPillChip(
                                    label = term,
                                    selected = false,
                                    onClick = { viewModel.selectHistory(term) },
                                )
                            }
                        }
                    }

                    Text(
                        text = "Popular Suggestions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.suggestions.forEach { term ->
                            GlassPillChip(
                                label = term,
                                selected = false,
                                onClick = { viewModel.selectHistory(term) },
                            )
                        }
                    }
                }
            }

            state.hasSearched && state.visibleResults.isEmpty() -> {
                if (state.results.isNotEmpty() && (state.selectedGenre != null || state.selectedFormat != null)) {
                    EmptyStateView(
                        title = "No matching results",
                        message = "Clear active filters to view all ${state.results.size} results.",
                        actionLabel = "Clear Filters",
                        onAction = viewModel::clearFilters,
                        modifier = Modifier.padding(bottom = 96.dp),
                    )
                } else {
                    EmptyStateView(
                        title = "No results found",
                        message = "No anime matched \"${state.query}\" on ${state.provider.displayName}.",
                        modifier = Modifier.padding(bottom = 96.dp),
                    )
                }
            }

            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = gridCells,
                    contentPadding = PaddingValues(
                        start = spacing.screenHorizontal,
                        end = spacing.screenHorizontal,
                        top = 6.dp,
                        bottom = 110.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(spacing.cardGap),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    items(
                        state.visibleResults,
                        key = { "${it.id}:${it.title}" },
                        contentType = { "anime_poster" },
                    ) { anime ->
                        AnimePosterCard(
                            anime = anime,
                            onClick = { onOpenAnime(anime.id) },
                            cardWidth = null,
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
