package com.rustyneko.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rustyneko.app.R
import com.rustyneko.app.data.artwork.BetterPosterUrl
import com.rustyneko.app.data.artwork.PosterResolution
import com.rustyneko.app.domain.artwork.ArtworkPolicy
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AppearanceSettings
import com.rustyneko.app.domain.model.BackgroundStyle
import com.rustyneko.app.domain.model.GridColumns
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.ui.theme.AnimeAtmosphere
import com.rustyneko.app.ui.theme.AppDimensions
import com.rustyneko.app.ui.theme.AppMotion
import com.rustyneko.app.ui.theme.LocalAppearanceSettings
import com.rustyneko.app.ui.theme.LocalAppDimensions
import com.rustyneko.app.ui.theme.LocalLiquidGlass
import com.rustyneko.app.ui.theme.LocalPosterRepository
import com.rustyneko.app.ui.theme.RatingGold
import com.rustyneko.app.ui.theme.StatusCompleted
import com.rustyneko.app.ui.theme.StatusDropped
import com.rustyneko.app.ui.theme.StatusOnHold
import com.rustyneko.app.ui.theme.StatusPlanning
import com.rustyneko.app.ui.theme.StatusWatching
import com.rustyneko.app.ui.theme.liquidGlass
import com.rustyneko.app.ui.theme.pressScale
import java.util.Locale

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    elevated: Boolean = false,
    tint: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val dims = LocalAppDimensions.current
    val resolvedShape = shape ?: RoundedCornerShape(dims.cardCornerRadius)
    Box(
        modifier = modifier
            .liquidGlass(shape = resolvedShape, elevated = elevated, tint = tint)
            .padding(contentPadding),
        content = content,
    )
}

fun gridCellsFor(appearance: AppearanceSettings, dims: AppDimensions): GridCells =
    when (appearance.gridColumns) {
        GridColumns.AUTO -> GridCells.Adaptive(dims.posterWidth)
        else -> GridCells.Fixed(appearance.gridColumns.count)
    }

@Composable
fun GlassPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
) {
    val shape = CircleShape
    val tint = if (selected) accentColor.copy(alpha = 0.28f) else null
    val interactionSource = androidx.compose.runtime.remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(interactionSource)
            .liquidGlass(shape = shape, elevated = selected, tint = tint, elevation = if (selected) 6.dp else 2.dp)
            .clip(shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) accentColor else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun GlassSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
fun RatingBadge(
    rating: Double,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .liquidGlass(shape = CircleShape, elevated = true, elevation = 3.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Star,
            contentDescription = null,
            tint = RatingGold,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = String.format(Locale.US, "%.1f", rating),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun StatusPill(
    status: TrackingStatus,
    modifier: Modifier = Modifier,
) {
    val color = statusColor(status)
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

fun statusColor(status: TrackingStatus): Color = when (status) {
    TrackingStatus.WATCHING -> StatusWatching
    TrackingStatus.COMPLETED -> StatusCompleted
    TrackingStatus.PLANNING -> StatusPlanning
    TrackingStatus.ON_HOLD -> StatusOnHold
    TrackingStatus.DROPPED -> StatusDropped
}

@Composable
fun ExpressiveProgressBar(
    current: Int,
    total: Int?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val targetProgress = when {
        total != null && total > 0 -> (current.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        current > 0 -> 0.35f
        else -> 0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = AppMotion.standardTween(320),
        label = "episodeProgress",
    )
    LinearProgressIndicator(
        progress = { animatedProgress },
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape),
        color = color,
        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    )
}

/**
 * Centralized poster component:
 * 1. Always attempts BetterPoster (`https://btttr.cc/poster-qa/imdb/poster-default/{imdb_id}.jpg`) first.
 * 2. If BetterPoster has no IMDb match or fails HTTP loading, silently falls back to the verified
 *    AniList/MAL/Kitsu high-quality image, or the local placeholder when unavailable.
 */
@Composable
fun BetterPosterImage(
    anime: Anime,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    sizePx: Pair<Int, Int> = 480 to 720,
    onResolvedUrl: ((String?) -> Unit)? = null,
) {
    val posterRepo = LocalPosterRepository.current
    val initialPrimary = remember(anime.id, anime.imdbId, anime.posterImage) {
        BetterPosterUrl.forImdb(anime.imdbId) ?: BetterPosterUrl.sanitized(anime.posterImage)
    }
    val initialFallback = remember(anime.id, anime.posterImage, anime.coverImage, anime.bannerImage) {
        listOfNotNull(anime.posterImage, anime.coverImage, anime.bannerImage)
            .firstOrNull { ArtworkPolicy.isValidImageUrl(it) }
    }

    val resolvedState by produceState(
        initialValue = (initialPrimary != null) to PosterResolution(
            animeId = anime.id,
            imdbId = anime.imdbId,
            primaryUrl = initialPrimary,
            fallbackUrl = initialFallback,
        ),
        key1 = anime.id,
        key2 = anime.imdbId,
        key3 = anime.title,
    ) {
        if (initialPrimary != null) {
            value = true to value.second
            onResolvedUrl?.invoke(initialPrimary)
            return@produceState
        }
        val resolution = posterRepo?.resolvePoster(anime)
            ?: PosterResolution(animeId = anime.id, fallbackUrl = initialFallback)
        value = true to resolution
        onResolvedUrl?.invoke(resolution.primaryUrl ?: resolution.fallbackUrl ?: initialFallback)
    }

    val (finished, resolution) = resolvedState
    var primaryFailed by remember(resolution.primaryUrl) { mutableStateOf(false) }

    if (!finished && resolution.fallbackUrl == null) {
        SkeletonBone(modifier = modifier)
        return
    }

    val activeUrl = when {
        !primaryFailed && resolution.primaryUrl != null -> resolution.primaryUrl
        else -> resolution.fallbackUrl ?: initialFallback
    }

    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(activeUrl)
            .crossfade(true)
            .size(sizePx.first, sizePx.second)
            .build(),
        contentDescription = anime.preferredTitle,
        placeholder = painterResource(R.drawable.artwork_fallback),
        error = painterResource(R.drawable.artwork_fallback),
        fallback = painterResource(R.drawable.artwork_fallback),
        onError = {
            if (!primaryFailed && activeUrl == resolution.primaryUrl) {
                posterRepo?.markBetterPosterFailed(resolution.primaryUrl)
                primaryFailed = true
                onResolvedUrl?.invoke(resolution.fallbackUrl ?: initialFallback)
            }
        },
        contentScale = contentScale,
        modifier = modifier,
    )
}

@Composable
fun AnimePosterCard(
    anime: Anime,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = LocalAppDimensions.current.posterWidth,
    aspectRatio: Float = LocalAppDimensions.current.posterAspectRatio,
    badgeText: String? = null,
    isFavourite: Boolean = false,
) {
    val dims = LocalAppDimensions.current
    val cardShape = RoundedCornerShape(dims.cardCornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .width(cardWidth)
            .pressScale(interactionSource)
            .clip(cardShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .liquidGlass(shape = cardShape, elevated = true),
        ) {
            BetterPosterImage(
                anime = anime,
                modifier = Modifier.fillMaxSize(),
            )

            // Bottom subtle vignette for legibility
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                        ),
                    ),
            )

            anime.averageRating?.let { rating ->
                RatingBadge(
                    rating = rating,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                )
            }

            if (isFavourite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            if (!badgeText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.58f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = anime.preferredTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val meta = buildList {
            anime.format.takeIf { it.name != "UNKNOWN" }?.let { add(it.label) }
            anime.releaseYear?.let { add(it.toString()) }
        }.joinToString(" • ")
        if (meta.isNotEmpty()) {
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AtmosphereBackdrop(
    atmosphere: AnimeAtmosphere,
    modifier: Modifier = Modifier,
) {
    val bg = MaterialTheme.colorScheme.background
    val appearance = LocalAppearanceSettings.current
    val style = appearance.backgroundStyle
    if (style == BackgroundStyle.SOLID) {
        Box(modifier = modifier.fillMaxSize().background(bg))
        return
    }
    val glowAlpha = if (style == BackgroundStyle.SUBTLE_TINT) {
        (appearance.backgroundTintStrength * 0.45f).coerceIn(0.05f, 0.22f)
    } else {
        (appearance.backgroundTintStrength * 1.1f).coerceIn(0.10f, 0.42f)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        atmosphere.accent.copy(alpha = glowAlpha),
                        atmosphere.surfaceTint.copy(alpha = glowAlpha * 0.3f),
                        bg,
                    ),
                    center = Offset(300f, 180f),
                    radius = 1200f,
                ),
            ),
    )
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translate by transition.animateFloat(
        initialValue = -200f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerOffset",
    )
    val tokens = LocalLiquidGlass.current
    val base = if (tokens.isDark) Color(0xFF1A1F2B) else Color(0xFFE6E2DC)
    val highlight = if (tokens.isDark) Color(0xFF282F40) else Color(0xFFF5F3EF)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(translate, 0f),
                    end = Offset(translate + 240f, 240f),
                ),
            ),
    )
}

@Composable
fun EmptyStateView(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        elevated = false,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            RustyNekoEmblem(size = 40.dp)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onAction,
                    shape = CircleShape,
                ) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

@Composable
fun ErrorStateView(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        tint = StatusDropped,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Something went wrong",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onRetry,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry")
            }
        }
    }
}
