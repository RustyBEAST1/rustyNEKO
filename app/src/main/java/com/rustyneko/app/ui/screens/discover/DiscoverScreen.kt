package com.rustyneko.app.ui.screens.discover

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.ui.components.AnimePosterCard
import com.rustyneko.app.ui.components.AnimePosterSkeleton
import com.rustyneko.app.ui.components.BetterPosterImage
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.ErrorStateView
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.HomeScreenSkeleton
import com.rustyneko.app.ui.components.LibraryGridSkeleton
import com.rustyneko.app.ui.components.PrefetchBetterPosters
import com.rustyneko.app.ui.components.RatingBadge
import com.rustyneko.app.ui.components.gridCellsFor
import com.rustyneko.app.ui.theme.LocalAppearanceSettings
import com.rustyneko.app.ui.theme.LocalAppDimensions
import com.rustyneko.app.ui.theme.LocalAppSpacing
import com.rustyneko.app.ui.theme.liquidGlass

private val GENRE_TINTS = listOf(
    Color(0xFFFF5A79),
    Color(0xFF4C8DFF),
    Color(0xFF3FD68F),
    Color(0xFFF5B74F),
    Color(0xFF9C7BFF),
    Color(0xFF38BDF8),
)

@Composable
fun DiscoverScreen(
    onOpenAnime: (Long) -> Unit,
    viewModel: DiscoverViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val appearance = LocalAppearanceSettings.current
    val dims = LocalAppDimensions.current
    val spacing = LocalAppSpacing.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = dims.bottomBarClearance),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            // Top Header + Floating Search Bar + Provider Selector
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Discover",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Explore curated rails, genres & surprises",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = viewModel::spinRoulette,
                        enabled = state.allPool.isNotEmpty(),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Casino,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Roulette", style = MaterialTheme.typography.labelLarge)
                    }
                }

                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::onQueryChange,
                    placeholder = { Text("Search anime on ${state.provider.displayName}...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = viewModel::clearSearch) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboardController?.hide()
                            viewModel.submitQuery()
                        },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.32f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Suggestions while typing
                AnimatedVisibility(
                    visible = state.suggestions.isNotEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.suggestions, key = { it }) { suggestion ->
                            GlassPillChip(
                                label = suggestion,
                                selected = false,
                                onClick = {
                                    keyboardController?.hide()
                                    viewModel.submitQuery(suggestion)
                                },
                            )
                        }
                    }
                }

                // Provider chips + recent search chips when not searching
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Provider.entries, key = { it.name }) { provider ->
                        GlassPillChip(
                            label = provider.displayName,
                            selected = state.provider == provider,
                            onClick = { viewModel.selectProvider(provider) },
                        )
                    }
                    if (!state.isSearchMode && state.recentSearches.isNotEmpty()) {
                        items(state.recentSearches.take(4), key = { "recent_$it" }) { recent ->
                            GlassPillChip(
                                label = "↺ $recent",
                                selected = false,
                                onClick = { viewModel.submitQuery(recent) },
                            )
                        }
                    }
                }
            }

            // Main Content Mode
            when {
                state.isSearchMode -> {
                    DiscoverSearchGrid(
                        state = state,
                        onOpenAnime = onOpenAnime,
                        onQuickTrack = { viewModel.quickTrack(it) },
                        onLoadMore = viewModel::loadMoreSearch,
                        onRetry = viewModel::retry,
                    )
                }

                state.isGenreMode -> {
                    DiscoverGenreGrid(
                        state = state,
                        onSelectGenre = viewModel::selectGenre,
                        onSelectSort = viewModel::selectSort,
                        onOpenAnime = onOpenAnime,
                        onQuickTrack = { viewModel.quickTrack(it) },
                    )
                }

                state.isLoading && state.allPool.isEmpty() -> {
                    HomeScreenSkeleton()
                }

                state.errorMessage != null && state.allPool.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = spacing.screenHorizontal),
                        contentAlignment = Alignment.Center,
                    ) {
                        ErrorStateView(
                            message = state.errorMessage.orEmpty(),
                            onRetry = viewModel::retry,
                        )
                    }
                }

                else -> {
                    DiscoverExploreHub(
                        state = state,
                        onOpenAnime = onOpenAnime,
                        onSelectGenre = viewModel::selectGenre,
                        onQuickTrack = { viewModel.quickTrack(it) },
                        onSpinRoulette = viewModel::spinRoulette,
                    )
                }
            }
        }
    }

    // Anime Roulette Modal
    state.rouletteAnime?.let { picked ->
        val isTracked = picked.id in state.trackedIds
        AlertDialog(
            onDismissRequest = viewModel::dismissRoulette,
            shape = MaterialTheme.shapes.large,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text("Anime Roulette")
                }
            },
            text = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BetterPosterImage(
                        anime = picked,
                        contentDescription = picked.preferredTitle,
                        modifier = Modifier
                            .width(92.dp)
                            .aspectRatio(dims.posterAspectRatio)
                            .clip(MaterialTheme.shapes.small),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = picked.preferredTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = listOfNotNull(
                            picked.format.label.takeIf { it != "Unknown" },
                            picked.releaseYear?.toString(),
                            picked.episodeCount?.let { "$it eps" },
                        ).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        picked.averageRating?.let { RatingBadge(rating = it) }
                        if (picked.genres.isNotEmpty()) {
                            Text(
                                text = picked.genres.take(3).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isTracked) {
                        OutlinedButton(
                            onClick = { viewModel.quickTrack(picked) },
                            shape = CircleShape,
                        ) {
                            Text("+ Plan")
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.dismissRoulette()
                            onOpenAnime(picked.id)
                        },
                        shape = CircleShape,
                    ) {
                        Text("Open")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::spinRoulette) {
                    Text("Spin Again")
                }
            },
        )
    }
}

@Composable
private fun DiscoverExploreHub(
    state: DiscoverUiState,
    onOpenAnime: (Long) -> Unit,
    onSelectGenre: (String) -> Unit,
    onQuickTrack: (Anime) -> Unit,
    onSpinRoulette: () -> Unit,
) {
    val dims = LocalAppDimensions.current
    val spacing = LocalAppSpacing.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = dims.bottomBarClearance),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        // Featured Anime Hero
        state.featured?.let { hero ->
            item(key = "discover_hero", contentType = "hero") {
                DiscoverHeroCard(
                    anime = hero,
                    isTracked = hero.id in state.trackedIds,
                    onOpen = { onOpenAnime(hero.id) },
                    onQuickTrack = { onQuickTrack(hero) },
                    modifier = Modifier.padding(horizontal = spacing.screenHorizontal),
                )
            }
        }

        // Visual Genre Explorer
        if (state.genres.isNotEmpty()) {
            item(key = "discover_genres", contentType = "genre_explorer") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Explore by Genre",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = spacing.screenHorizontal),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = spacing.screenHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = state.genres,
                            key = { "genre_$it" },
                            contentType = { "genre_card" },
                        ) { genre ->
                            val tint = GENRE_TINTS[kotlin.math.abs(genre.hashCode()) % GENRE_TINTS.size]
                            GlassSurface(
                                tint = tint,
                                shape = MaterialTheme.shapes.medium,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                modifier = Modifier.clickable { onSelectGenre(genre) },
                            ) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Personalized Recommendations
        if (state.personalized.isNotEmpty()) {
            item(key = "discover_personalized", contentType = "rail") {
                val recAnime = remember(state.personalized) { state.personalized.map { it.anime } }
                DiscoverRailSection(
                    title = "Picked For You",
                    subtitle = "Based on your library & ratings",
                    items = recAnime,
                    trackedIds = state.trackedIds,
                    onOpenAnime = onOpenAnime,
                    onQuickTrack = onQuickTrack,
                )
            }
        }

        // Trending Now
        if (state.trending.isNotEmpty()) {
            item(key = "discover_trending", contentType = "rail") {
                DiscoverRailSection(
                    title = "Trending Now",
                    subtitle = "Most talked about right now",
                    items = state.trending,
                    trackedIds = state.trackedIds,
                    onOpenAnime = onOpenAnime,
                    onQuickTrack = onQuickTrack,
                )
            }
        }

        // Currently Airing
        if (state.currentlyAiring.isNotEmpty()) {
            item(key = "discover_airing", contentType = "rail") {
                DiscoverRailSection(
                    title = "Currently Airing",
                    subtitle = "New episodes releasing weekly",
                    items = state.currentlyAiring,
                    trackedIds = state.trackedIds,
                    onOpenAnime = onOpenAnime,
                    onQuickTrack = onQuickTrack,
                )
            }
        }

        // Popular All-Time
        if (state.popular.isNotEmpty()) {
            item(key = "discover_popular", contentType = "rail") {
                DiscoverRailSection(
                    title = "Popular All-Time",
                    subtitle = "Community favourites",
                    items = state.popular,
                    trackedIds = state.trackedIds,
                    onOpenAnime = onOpenAnime,
                    onQuickTrack = onQuickTrack,
                )
            }
        }

        // Top Rated
        if (state.topRated.isNotEmpty()) {
            item(key = "discover_top_rated", contentType = "rail") {
                DiscoverRailSection(
                    title = "Top Rated",
                    subtitle = "Critically acclaimed series & films",
                    items = state.topRated,
                    trackedIds = state.trackedIds,
                    onOpenAnime = onOpenAnime,
                    onQuickTrack = onQuickTrack,
                )
            }
        }

        // This Season
        if (state.seasonal.isNotEmpty()) {
            item(key = "discover_seasonal", contentType = "rail") {
                DiscoverRailSection(
                    title = "This Season",
                    subtitle = "Fresh seasonal premieres",
                    items = state.seasonal,
                    trackedIds = state.trackedIds,
                    onOpenAnime = onOpenAnime,
                    onQuickTrack = onQuickTrack,
                )
            }
        }

        // Upcoming
        if (state.upcoming.isNotEmpty()) {
            item(key = "discover_upcoming", contentType = "rail") {
                DiscoverRailSection(
                    title = "Upcoming",
                    subtitle = "Next season & announced titles",
                    items = state.upcoming,
                    trackedIds = state.trackedIds,
                    onOpenAnime = onOpenAnime,
                    onQuickTrack = onQuickTrack,
                )
            }
        }

        // Bottom Roulette prompt
        item(key = "discover_roulette_cta", contentType = "cta") {
            GlassSurface(
                elevated = true,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.screenHorizontal)
                    .clickable(onClick = onSpinRoulette),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("Can't decide what to watch?", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Spin Anime Roulette for a surprise recommendation.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(onClick = onSpinRoulette, shape = CircleShape) {
                        Text("Spin")
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverHeroCard(
    anime: Anime,
    isTracked: Boolean,
    onOpen: () -> Unit,
    onQuickTrack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dims = LocalAppDimensions.current
    GlassSurface(
        elevated = true,
        contentPadding = PaddingValues(0.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BetterPosterImage(
                    anime = anime,
                    contentDescription = anime.preferredTitle,
                    modifier = Modifier
                        .width(116.dp)
                        .aspectRatio(dims.posterAspectRatio)
                        .clip(MaterialTheme.shapes.small),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "FEATURED SPOTLIGHT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = anime.preferredTitle,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = listOfNotNull(
                        anime.format.label.takeIf { it != "Unknown" },
                        anime.releaseYear?.toString(),
                        anime.episodeCount?.let { "$it eps" },
                    ).joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        anime.averageRating?.let { RatingBadge(rating = it) }
                        if (anime.genres.isNotEmpty()) {
                            Text(
                                text = anime.genres.take(2).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpen,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text("Explore", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = onQuickTrack,
                            enabled = !isTracked,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = if (isTracked) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isTracked) "Tracked" else "Plan", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverRailSection(
    title: String,
    subtitle: String,
    items: List<Anime>,
    trackedIds: Set<Long>,
    onOpenAnime: (Long) -> Unit,
    onQuickTrack: (Anime) -> Unit,
) {
    val spacing = LocalAppSpacing.current
    val rowState = rememberLazyListState()
    PrefetchBetterPosters(listState = rowState, items = items)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal)) {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(spacing.cardGap),
        ) {
            items(
                items = items,
                key = { "${title}_${it.id}" },
                contentType = { "discover_poster" },
            ) { anime ->
                val isTracked = anime.id in trackedIds
                Box {
                    AnimePosterCard(
                        anime = anime,
                        onClick = { onOpenAnime(anime.id) },
                    )
                    IconButton(
                        onClick = { if (!isTracked) onQuickTrack(anime) },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .size(28.dp)
                            .liquidGlass(shape = CircleShape, elevated = true),
                    ) {
                        Icon(
                            imageVector = if (isTracked) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = if (isTracked) "In library" else "Add to Planning",
                            tint = if (isTracked) MaterialTheme.colorScheme.primary else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverGenreGrid(
    state: DiscoverUiState,
    onSelectGenre: (String?) -> Unit,
    onSelectSort: (DiscoverSort) -> Unit,
    onOpenAnime: (Long) -> Unit,
    onQuickTrack: (Anime) -> Unit,
) {
    val appearance = LocalAppearanceSettings.current
    val dims = LocalAppDimensions.current
    val spacing = LocalAppSpacing.current
    val gridState = rememberLazyGridState()
    val gridCells = gridCellsFor(appearance, dims)
    PrefetchBetterPosters(gridState = gridState, items = state.genreItems)

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "clear_genre") {
                GlassPillChip(
                    label = "✕ ${state.selectedGenre}",
                    selected = true,
                    onClick = { onSelectGenre(null) },
                )
            }
            items(DiscoverSort.entries, key = { it.name }) { sort ->
                GlassPillChip(
                    label = sort.label,
                    selected = state.sort == sort,
                    onClick = { onSelectSort(sort) },
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (state.genreItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.screenHorizontal),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStateView(
                    title = "No matches for ${state.selectedGenre}",
                    message = "Try another genre or clear the filter to explore all sections.",
                    actionLabel = "Clear Genre",
                    onAction = { onSelectGenre(null) },
                )
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = gridCells,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = spacing.screenHorizontal,
                    end = spacing.screenHorizontal,
                    top = 4.dp,
                    bottom = dims.bottomBarClearance,
                ),
                horizontalArrangement = Arrangement.spacedBy(spacing.cardGap),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(
                    items = state.genreItems,
                    key = { "genre_item_${it.id}" },
                    contentType = { "anime_poster_grid" },
                ) { anime ->
                    val isTracked = anime.id in state.trackedIds
                    Box {
                        AnimePosterCard(
                            anime = anime,
                            onClick = { onOpenAnime(anime.id) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        IconButton(
                            onClick = { if (!isTracked) onQuickTrack(anime) },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .size(28.dp)
                                .liquidGlass(shape = CircleShape, elevated = true),
                        ) {
                            Icon(
                                imageVector = if (isTracked) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = if (isTracked) "In library" else "Add to Planning",
                                tint = if (isTracked) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverSearchGrid(
    state: DiscoverUiState,
    onOpenAnime: (Long) -> Unit,
    onQuickTrack: (Anime) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
) {
    val appearance = LocalAppearanceSettings.current
    val dims = LocalAppDimensions.current
    val spacing = LocalAppSpacing.current
    val gridState = rememberLazyGridState()
    val gridCells = gridCellsFor(appearance, dims)
    PrefetchBetterPosters(gridState = gridState, items = state.searchResults)

    val shouldPrefetch = remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }
    }
    LaunchedEffect(shouldPrefetch.value, state.searchHasNextPage, state.isSearchingMore) {
        if (shouldPrefetch.value && state.searchHasNextPage && !state.isSearchingMore) {
            onLoadMore()
        }
    }

    when {
        state.isSearching && state.searchResults.isEmpty() -> {
            LibraryGridSkeleton(modifier = Modifier.fillMaxSize())
        }

        state.searchError != null && state.searchResults.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.screenHorizontal),
                contentAlignment = Alignment.Center,
            ) {
                ErrorStateView(
                    message = state.searchError,
                    onRetry = onRetry,
                )
            }
        }

        state.searchResults.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = spacing.screenHorizontal),
                contentAlignment = Alignment.Center,
            ) {
                EmptyStateView(
                    title = "No anime found",
                    message = "No results for \"${state.query}\" on ${state.provider.displayName}. Try another title or provider.",
                )
            }
        }

        else -> {
            LazyVerticalGrid(
                state = gridState,
                columns = gridCells,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = spacing.screenHorizontal,
                    end = spacing.screenHorizontal,
                    top = 4.dp,
                    bottom = dims.bottomBarClearance,
                ),
                horizontalArrangement = Arrangement.spacedBy(spacing.cardGap),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(
                    items = state.searchResults,
                    key = { "search_${it.id}_${it.anilistId ?: it.malId ?: it.kitsuId ?: it.title}" },
                    contentType = { "anime_poster_grid" },
                ) { anime ->
                    val isTracked = anime.id in state.trackedIds
                    Box {
                        AnimePosterCard(
                            anime = anime,
                            onClick = { onOpenAnime(anime.id) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        IconButton(
                            onClick = { if (!isTracked) onQuickTrack(anime) },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .size(28.dp)
                                .liquidGlass(shape = CircleShape, elevated = true),
                        ) {
                            Icon(
                                imageVector = if (isTracked) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = if (isTracked) "In library" else "Add to Planning",
                                tint = if (isTracked) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                if (state.isSearchingMore) {
                    items(count = 2, key = { "search_skeleton_$it" }) {
                        AnimePosterSkeleton(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(dims.posterAspectRatio),
                        )
                    }
                }
            }
        }
    }
}
