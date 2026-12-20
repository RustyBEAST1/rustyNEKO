package com.rustyneko.app.ui.screens.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rustyneko.app.R
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.ui.components.AnimePosterCard
import com.rustyneko.app.ui.components.AtmosphereBackdrop
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.ErrorStateView
import com.rustyneko.app.ui.components.ExpressiveProgressBar
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSectionHeader
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.RatingBadge
import com.rustyneko.app.ui.components.RustyNekoWordmark
import com.rustyneko.app.ui.components.ShimmerBox
import com.rustyneko.app.ui.theme.AnimeAtmosphere
import com.rustyneko.app.ui.theme.animateAnimeAtmosphere
import com.rustyneko.app.ui.theme.liquidGlass
import java.time.LocalTime

@Composable
fun HomeScreen(
    onOpenAnime: (Long) -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val targetAtmosphere = state.featuredAtmosphere
        ?: AnimeAtmosphere.default(MaterialTheme.colorScheme.primary)
    val atmosphere = animateAnimeAtmosphere(targetAtmosphere)

    val greeting = remember {
        val hour = LocalTime.now().hour
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AtmosphereBackdrop(atmosphere = atmosphere)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        RustyNekoWordmark()
                        Text(
                            text = "$greeting • Your anime. Your journey.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onOpenStatistics,
                            modifier = Modifier.liquidGlass(shape = CircleShape, elevated = false),
                        ) {
                            Icon(Icons.Rounded.BarChart, contentDescription = "Statistics")
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.liquidGlass(shape = CircleShape, elevated = false),
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                        }
                    }
                }
            }

            if (state.isLoading && state.featured == null) {
                item {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .padding(horizontal = 20.dp),
                        shape = RoundedCornerShape(28.dp),
                    )
                }
            } else if (state.featured != null) {
                item {
                    FeaturedHeroCard(
                        anime = state.featured!!,
                        atmosphere = atmosphere,
                        onOpen = { onOpenAnime(state.featured!!.id) },
                        onAdd = { viewModel.quickAddToPlanning(state.featured!!) },
                    )
                }
            }

            // Quick Library & Discover Actions
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        GlassPillChip(
                            label = "My Library",
                            selected = true,
                            onClick = onOpenLibrary,
                            accentColor = atmosphere.accent,
                        )
                    }
                    item {
                        GlassPillChip(
                            label = "Explore Discover",
                            selected = false,
                            onClick = onOpenDiscover,
                        )
                    }
                    item {
                        GlassPillChip(
                            label = "Watch Stats",
                            selected = false,
                            onClick = onOpenStatistics,
                        )
                    }
                    item {
                        GlassPillChip(
                            label = "Refresh Feed",
                            selected = false,
                            onClick = viewModel::refresh,
                        )
                    }
                }
            }

            if (state.continueWatching.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassSectionHeader(
                            title = "Continue Watching",
                            subtitle = "Pick up right where you left off",
                            actionLabel = "Library",
                            onActionClick = onOpenLibrary,
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(state.continueWatching, key = { it.anime.id }) { item ->
                                ContinueWatchingCard(
                                    item = item,
                                    onOpen = { onOpenAnime(item.anime.id) },
                                    onIncrement = { viewModel.incrementEpisode(item.anime.id) },
                                )
                            }
                        }
                    }
                }
            }

            if (state.errorMessage != null && state.trending.isEmpty()) {
                item {
                    ErrorStateView(
                        message = state.errorMessage!!,
                        onRetry = viewModel::refresh,
                    )
                }
            }

            if (state.trending.isNotEmpty()) {
                item {
                    AnimeRailSection(
                        title = "Trending Now",
                        subtitle = "Most talked about on ${state.provider.displayName}",
                        items = state.trending,
                        onOpenAnime = onOpenAnime,
                        onSeeAll = onOpenDiscover,
                    )
                }
            }

            if (state.seasonal.isNotEmpty()) {
                item {
                    AnimeRailSection(
                        title = "This Season",
                        subtitle = "Currently airing & seasonal highlights",
                        items = state.seasonal,
                        onOpenAnime = onOpenAnime,
                        onSeeAll = onOpenDiscover,
                    )
                }
            }

            if (state.popular.isNotEmpty()) {
                item {
                    AnimeRailSection(
                        title = "All-Time Popular",
                        subtitle = "Fan favourites across the community",
                        items = state.popular,
                        onOpenAnime = onOpenAnime,
                        onSeeAll = onOpenDiscover,
                    )
                }
            }

            if (state.recentlyUpdated.isNotEmpty()) {
                item {
                    AnimeRailSection(
                        title = "Recently Updated",
                        subtitle = "Your latest library activity",
                        items = state.recentlyUpdated.map { it.anime },
                        onOpenAnime = onOpenAnime,
                        onSeeAll = onOpenLibrary,
                    )
                }
            } else if (!state.isLoading && state.trending.isEmpty() && state.errorMessage == null) {
                item {
                    EmptyStateView(
                        title = "Your feed is ready",
                        message = "Connect an account in Settings or tap Refresh to load live anime feeds.",
                        actionLabel = "Refresh",
                        onAction = viewModel::refresh,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedHeroCard(
    anime: Anime,
    atmosphere: AnimeAtmosphere,
    onOpen: () -> Unit,
    onAdd: () -> Unit,
) {
    val imageUrl = anime.bannerImage ?: anime.posterImage ?: anime.coverImage
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(268.dp)
            .liquidGlass(shape = RoundedCornerShape(28.dp), elevated = true, tint = atmosphere.accent)
            .clickable(onClick = onOpen),
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(imageUrl)
                .crossfade(true)
                .build(),
            contentDescription = anime.preferredTitle,
            placeholder = painterResource(R.drawable.artwork_fallback),
            error = painterResource(R.drawable.artwork_fallback),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.12f),
                            Color.Black.copy(alpha = 0.45f),
                            Color.Black.copy(alpha = 0.88f),
                        ),
                    ),
                ),
        )

        anime.averageRating?.let { rating ->
            RatingBadge(
                rating = rating,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = anime.genres.take(3).joinToString(" • ").ifEmpty { anime.format.label },
                style = MaterialTheme.typography.labelMedium,
                color = atmosphere.accent,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = anime.preferredTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onOpen,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = atmosphere.accent,
                        contentColor = atmosphere.onAccent,
                    ),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("View Details")
                }
                IconButton(
                    onClick = onAdd,
                    modifier = Modifier.liquidGlass(shape = CircleShape, elevated = true),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add to Planning", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: LibraryItem,
    onOpen: () -> Unit,
    onIncrement: () -> Unit,
) {
    val imageUrl = item.primaryArtwork ?: item.anime.posterImage ?: item.anime.coverImage
    GlassSurface(
        modifier = Modifier
            .width(260.dp)
            .clickable(onClick = onOpen),
        elevated = true,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(imageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.anime.preferredTitle,
                placeholder = painterResource(R.drawable.artwork_fallback),
                error = painterResource(R.drawable.artwork_fallback),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(64.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.anime.preferredTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val totalLabel = item.entry.totalEpisodes?.let { "/ $it" } ?: ""
                Text(
                    text = "Ep ${item.entry.currentEpisode} $totalLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ExpressiveProgressBar(
                    current = item.entry.currentEpisode,
                    total = item.entry.totalEpisodes,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    GlassPillChip(
                        label = "+1 Ep",
                        selected = true,
                        onClick = onIncrement,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimeRailSection(
    title: String,
    subtitle: String,
    items: List<Anime>,
    onOpenAnime: (Long) -> Unit,
    onSeeAll: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassSectionHeader(
            title = title,
            subtitle = subtitle,
            actionLabel = "See all",
            onActionClick = onSeeAll,
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(items, key = { "${it.sourceProvider}:${it.id}:${it.title}" }) { anime ->
                AnimePosterCard(
                    anime = anime,
                    onClick = { onOpenAnime(anime.id) },
                )
            }
        }
    }
}
