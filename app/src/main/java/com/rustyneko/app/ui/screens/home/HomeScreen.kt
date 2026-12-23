package com.rustyneko.app.ui.screens.home

import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.HomeSectionType
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.ui.components.AnimePosterCard
import com.rustyneko.app.ui.components.AtmosphereBackdrop
import com.rustyneko.app.ui.components.BetterPosterImage
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.ErrorStateView
import com.rustyneko.app.ui.components.ExpressiveProgressBar
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSectionHeader
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.HomeScreenSkeleton
import com.rustyneko.app.ui.components.PrefetchBetterPosters
import com.rustyneko.app.ui.components.RatingBadge
import com.rustyneko.app.ui.components.RustyNekoWordmark
import com.rustyneko.app.ui.theme.AnimeAtmosphere
import com.rustyneko.app.ui.theme.AppMotion
import com.rustyneko.app.ui.theme.LocalAppDimensions
import com.rustyneko.app.ui.theme.LocalAppearanceSettings
import com.rustyneko.app.ui.theme.LocalAppSpacing
import com.rustyneko.app.ui.theme.animateAnimeAtmosphere
import com.rustyneko.app.ui.theme.liquidGlass
import com.rustyneko.app.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.absoluteValue

@Composable
fun HomeScreen(
    onOpenAnime: (Long) -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenCalendar: () -> Unit = {},
    onOpenRecommendations: () -> Unit = {},
    onOpenStatistics: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val appearance = LocalAppearanceSettings.current
    val spacing = LocalAppSpacing.current
    val listState = rememberLazyListState()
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

        if (state.isLoading && state.featured == null && state.trending.isEmpty()) {
            HomeScreenSkeleton()
            return@Box
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
        ) {
            item(key = "home_header", contentType = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        RustyNekoWordmark()
                        Text(
                            text = "$greeting • Your anime. Your journey.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onOpenCalendar,
                            modifier = Modifier.liquidGlass(shape = CircleShape, elevated = false),
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = "Release Calendar")
                        }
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

            item(key = "home_quick_actions", contentType = "chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = spacing.screenHorizontal),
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

            if (state.errorMessage != null && state.trending.isEmpty()) {
                item(key = "home_error", contentType = "error") {
                    ErrorStateView(
                        message = state.errorMessage!!,
                        onRetry = viewModel::refresh,
                    )
                }
            }

            appearance.homeSections.filter { it.visible }.forEach { section ->
                when (section.type) {
                    HomeSectionType.FEATURED -> {
                        if (state.featuredItems.isNotEmpty()) {
                            item(key = "sec_featured", contentType = "hero") {
                                FeaturedAnimeCarousel(
                                    items = state.featuredItems,
                                    atmosphere = atmosphere,
                                    onOpen = onOpenAnime,
                                    onAdd = viewModel::quickAddToPlanning,
                                )
                            }
                        }
                    }

                    HomeSectionType.CONTINUE_WATCHING -> {
                        if (state.continueWatching.isNotEmpty()) {
                            item(key = "sec_continue", contentType = "continue_rail") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GlassSectionHeader(
                                        title = "Continue Watching",
                                        subtitle = "Pick up right where you left off",
                                        actionLabel = "Library",
                                        onActionClick = onOpenLibrary,
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = spacing.screenHorizontal),
                                        horizontalArrangement = Arrangement.spacedBy(spacing.cardGap),
                                    ) {
                                        items(
                                            state.continueWatching,
                                            key = { it.anime.id },
                                            contentType = { "continue_card" },
                                        ) { item ->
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
                    }

                    HomeSectionType.TRENDING -> {
                        if (state.trending.isNotEmpty()) {
                            item(key = "sec_trending", contentType = "anime_rail") {
                                AnimeRailSection(
                                    title = "Trending Now",
                                    subtitle = "Most talked about on ${state.provider.displayName}",
                                    items = state.trending,
                                    onOpenAnime = onOpenAnime,
                                    onSeeAll = onOpenDiscover,
                                )
                            }
                        }
                    }

                    HomeSectionType.SEASONAL -> {
                        if (state.seasonal.isNotEmpty()) {
                            item(key = "sec_seasonal", contentType = "anime_rail") {
                                AnimeRailSection(
                                    title = "This Season",
                                    subtitle = "Currently airing & seasonal highlights",
                                    items = state.seasonal,
                                    onOpenAnime = onOpenAnime,
                                    onSeeAll = onOpenDiscover,
                                )
                            }
                        }
                    }

                    HomeSectionType.POPULAR -> {
                        if (state.popular.isNotEmpty()) {
                            item(key = "sec_popular", contentType = "anime_rail") {
                                AnimeRailSection(
                                    title = "All-Time Popular",
                                    subtitle = "Fan favourites across the community",
                                    items = state.popular,
                                    onOpenAnime = onOpenAnime,
                                    onSeeAll = onOpenDiscover,
                                )
                            }
                        }
                    }

                    HomeSectionType.RECENTLY_UPDATED -> {
                        if (state.recentlyUpdated.isNotEmpty()) {
                            item(key = "sec_recent", contentType = "anime_rail") {
                                val recentAnime = remember(state.recentlyUpdated) {
                                    state.recentlyUpdated.map { it.anime }
                                }
                                AnimeRailSection(
                                    title = "Recently Updated",
                                    subtitle = "Your latest library activity",
                                    items = recentAnime,
                                    onOpenAnime = onOpenAnime,
                                    onSeeAll = onOpenLibrary,
                                )
                            }
                        }
                    }
                }
            }

            if (state.recommendations.isNotEmpty()) {
                item(key = "sec_recommendations", contentType = "anime_rail") {
                    val recAnime = remember(state.recommendations) {
                        state.recommendations.map { it.anime }
                    }
                    AnimeRailSection(
                        title = "Recommended For You",
                        subtitle = state.recommendations.firstOrNull()?.reason ?: "Picked from your taste",
                        items = recAnime,
                        onOpenAnime = onOpenAnime,
                        onSeeAll = onOpenRecommendations,
                    )
                }
            }

            if (!state.isLoading && state.trending.isEmpty() && state.errorMessage == null) {
                item(key = "home_empty", contentType = "empty") {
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

private val HERO_BG_SIZE = 900 to 1350
private val HERO_THUMB_SIZE = 360 to 540

@Composable
private fun FeaturedAnimeCarousel(
    items: List<Anime>,
    atmosphere: AnimeAtmosphere,
    onOpen: (Long) -> Unit,
    onAdd: (Anime) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    val reducedMotion = rememberReducedMotion()
    val dims = LocalAppDimensions.current

    LaunchedEffect(pagerState.settledPage, pagerState.isScrollInProgress, items.size, reducedMotion) {
        if (items.size <= 1 || reducedMotion || pagerState.isScrollInProgress) return@LaunchedEffect
        delay(4500L)
        if (!pagerState.isScrollInProgress) {
            val next = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(next)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 14.dp,
            key = { index -> items[index].let { "${it.id}:${it.title}" } },
        ) { page ->
            val anime = items[page]

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dims.heroHeight)
                    .graphicsLayer {
                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
                        val scale = if (reducedMotion) 1f else lerp(0.94f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                        val alpha = if (reducedMotion) 1f else lerp(0.75f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                    .liquidGlass(shape = RoundedCornerShape(28.dp), elevated = true, tint = atmosphere.accent)
                    .clickable { onOpen(anime.id) },
            ) {
                BetterPosterImage(
                    anime = anime,
                    sizePx = HERO_BG_SIZE,
                    contentDescription = null,
                    showTitlePlaceholder = false,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val gradient = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.10f),
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Black.copy(alpha = 0.90f),
                                ),
                            )
                            onDrawBehind { drawRect(brush = gradient) }
                        },
                )

                anime.averageRating?.let { rating ->
                    RatingBadge(
                        rating = rating,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    BetterPosterImage(
                        anime = anime,
                        sizePx = HERO_THUMB_SIZE,
                        modifier = Modifier
                            .width(78.dp)
                            .aspectRatio(0.68f)
                            .liquidGlass(shape = RoundedCornerShape(14.dp), elevated = true),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = anime.genres.take(3).joinToString(" • ").ifEmpty { anime.format.label },
                            style = MaterialTheme.typography.labelMedium,
                            color = atmosphere.accent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = anime.preferredTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = { onOpen(anime.id) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = atmosphere.accent,
                                    contentColor = atmosphere.onAccent,
                                ),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Details", style = MaterialTheme.typography.labelLarge)
                            }
                            IconButton(
                                onClick = { onAdd(anime) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .liquidGlass(shape = CircleShape, elevated = true),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Add to Planning", tint = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (items.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.indices.forEach { idx ->
                    val active = pagerState.currentPage == idx
                    val width by animateDpAsState(
                        targetValue = if (active) 22.dp else 7.dp,
                        animationSpec = AppMotion.standardTween(240),
                        label = "carouselDot",
                    )
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(
                                if (active) atmosphere.accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                            ),
                    )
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
            BetterPosterImage(
                anime = item.anime,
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
        val railState = rememberLazyListState()
        PrefetchBetterPosters(listState = railState, items = items)
        GlassSectionHeader(
            title = title,
            subtitle = subtitle,
            actionLabel = "See all",
            onActionClick = onSeeAll,
        )
        LazyRow(
            state = railState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(
                items = items,
                key = { "${it.sourceProvider}:${it.id}:${it.title}" },
                contentType = { "anime_poster" },
            ) { anime ->
                AnimePosterCard(
                    anime = anime,
                    onClick = { onOpenAnime(anime.id) },
                )
            }
        }
    }
}
