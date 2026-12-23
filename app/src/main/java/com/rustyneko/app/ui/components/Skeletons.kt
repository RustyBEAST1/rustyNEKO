package com.rustyneko.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rustyneko.app.ui.theme.LocalAppDimensions
import com.rustyneko.app.ui.theme.LocalAppSpacing
import com.rustyneko.app.ui.theme.LocalLiquidGlass
import com.rustyneko.app.ui.theme.rememberReducedMotion

object SharedShimmerClock {
    private val activeCount = mutableIntStateOf(0)
    val offset = mutableFloatStateOf(-250f)
    val elapsedMs = mutableLongStateOf(0L)

    fun register() {
        activeCount.intValue += 1
    }

    fun unregister() {
        activeCount.intValue = (activeCount.intValue - 1).coerceAtLeast(0)
    }

    @Composable
    fun Driver() {
        val isActive = activeCount.intValue > 0
        LaunchedEffect(isActive) {
            if (!isActive) return@LaunchedEffect
            val startMs = withFrameMillis { it }
            while (true) {
                withFrameMillis { now ->
                    val totalElapsed = now - startMs
                    elapsedMs.longValue = totalElapsed
                    val elapsed = totalElapsed % 1350L
                    val fraction = elapsed / 1350f
                    offset.floatValue = -250f + fraction * 1200f
                }
            }
        }
    }
}

@Composable
fun CatPosterLoadingPlaceholder(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    catSize: Dp = 32.dp,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        SkeletonBone(modifier = Modifier.fillMaxSize(), shape = shape)
        AnimatedRustyNekoCat(
            size = catSize,
            alpha = 0.78f,
            useSharedClock = true,
        )
    }
}

@Composable
fun SkeletonBone(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
) {
    val dims = LocalAppDimensions.current
    val resolvedShape = shape ?: RoundedCornerShape((dims.cardCornerRadius.value * 0.6f).dp)
    val tokens = LocalLiquidGlass.current
    val reducedMotion = rememberReducedMotion()
    val accentTint = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)

    val base = if (tokens.isDark) {
        androidx.compose.ui.graphics.Color(0xFF181C26)
    } else {
        androidx.compose.ui.graphics.Color(0xFFE7E3DD)
    }

    if (reducedMotion) {
        Box(
            modifier = modifier
                .clip(resolvedShape)
                .background(base)
                .background(accentTint),
        )
        return
    }

    DisposableEffect(Unit) {
        SharedShimmerClock.register()
        onDispose { SharedShimmerClock.unregister() }
    }

    val highlight = if (tokens.isDark) {
        androidx.compose.ui.graphics.Color(0xFF252B3B)
    } else {
        androidx.compose.ui.graphics.Color(0xFFF4F1EC)
    }

    Box(
        modifier = modifier
            .clip(resolvedShape)
            .drawBehind {
                val t = SharedShimmerClock.offset.floatValue
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(base, highlight, base),
                        start = Offset(t, 0f),
                        end = Offset(t + 240f, 240f),
                    ),
                )
                drawRect(accentTint)
            },
    )
}

@Composable
fun AnimePosterSkeleton(
    modifier: Modifier = Modifier,
    width: Dp = LocalAppDimensions.current.posterWidth,
    aspectRatio: Float = LocalAppDimensions.current.posterAspectRatio,
) {
    val dims = LocalAppDimensions.current
    Column(
        modifier = modifier.width(width),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CatPosterLoadingPlaceholder(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio),
            shape = RoundedCornerShape(dims.cardCornerRadius),
        )
        SkeletonBone(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .height(14.dp),
            shape = CircleShape,
        )
        SkeletonBone(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .height(11.dp),
            shape = CircleShape,
        )
    }
}

@Composable
fun AnimeCardSkeleton(
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        elevated = false,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonBone(
                modifier = Modifier
                    .width(62.dp)
                    .height(88.dp),
                shape = RoundedCornerShape(14.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SkeletonBone(
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(16.dp),
                    shape = CircleShape,
                )
                SkeletonBone(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(12.dp),
                    shape = CircleShape,
                )
                SkeletonBone(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    shape = CircleShape,
                )
            }
        }
    }
}

@Composable
fun BannerSkeleton(
    modifier: Modifier = Modifier,
) {
    val dims = LocalAppDimensions.current
    SkeletonBone(
        modifier = modifier
            .fillMaxWidth()
            .height(dims.heroHeight),
        shape = RoundedCornerShape((dims.cardCornerRadius.value + 6).dp),
    )
}

@Composable
fun AnimeDetailSkeleton(
    modifier: Modifier = Modifier,
) {
    val spacing = LocalAppSpacing.current
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp),
        ) {
            SkeletonBone(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(0.dp),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.screenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                SkeletonBone(
                    modifier = Modifier
                        .width(124.dp)
                        .aspectRatio(0.68f),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SkeletonBone(modifier = Modifier.width(64.dp).height(24.dp), shape = CircleShape)
                    SkeletonBone(modifier = Modifier.fillMaxWidth(0.9f).height(22.dp), shape = CircleShape)
                    SkeletonBone(modifier = Modifier.fillMaxWidth(0.6f).height(14.dp), shape = CircleShape)
                }
            }
        }
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SkeletonBone(modifier = Modifier.fillMaxWidth(0.4f).height(18.dp), shape = CircleShape)
                SkeletonBone(modifier = Modifier.fillMaxWidth().height(44.dp), shape = CircleShape)
            }
        }
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBone(modifier = Modifier.fillMaxWidth(0.3f).height(16.dp), shape = CircleShape)
                SkeletonBone(modifier = Modifier.fillMaxWidth().height(14.dp), shape = CircleShape)
                SkeletonBone(modifier = Modifier.fillMaxWidth(0.92f).height(14.dp), shape = CircleShape)
                SkeletonBone(modifier = Modifier.fillMaxWidth(0.7f).height(14.dp), shape = CircleShape)
            }
        }
    }
}

@Composable
fun LibraryGridSkeleton(
    columns: GridCells = GridCells.Adaptive(140.dp),
    count: Int = 9,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalAppSpacing.current
    LazyVerticalGrid(
        columns = columns,
        modifier = modifier,
        contentPadding = PaddingValues(
            start = spacing.screenHorizontal,
            end = spacing.screenHorizontal,
            top = 8.dp,
            bottom = 110.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(spacing.cardGap),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        userScrollEnabled = false,
    ) {
        items(count) {
            AnimePosterSkeleton(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun SearchResultSkeleton(
    modifier: Modifier = Modifier,
    columns: GridCells = GridCells.Adaptive(140.dp),
) {
    LibraryGridSkeleton(columns = columns, count = 6, modifier = modifier)
}

@Composable
fun ProfileSkeleton(
    modifier: Modifier = Modifier,
) {
    val spacing = LocalAppSpacing.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkeletonBone(modifier = Modifier.width(120.dp).height(28.dp), shape = CircleShape)
        GlassSurface(modifier = Modifier.fillMaxWidth()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBone(modifier = Modifier.size(64.dp), shape = CircleShape)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBone(modifier = Modifier.width(140.dp).height(18.dp), shape = CircleShape)
                    SkeletonBone(modifier = Modifier.width(190.dp).height(13.dp), shape = CircleShape)
                }
            }
        }
        GlassSurface(modifier = Modifier.fillMaxWidth()) {
            SkeletonBone(modifier = Modifier.fillMaxWidth().height(56.dp), shape = CircleShape)
        }
    }
}

@Composable
fun StatisticsSkeleton(
    modifier: Modifier = Modifier,
) {
    val spacing = LocalAppSpacing.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkeletonBone(modifier = Modifier.width(140.dp).height(28.dp), shape = CircleShape)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBone(modifier = Modifier.weight(1f).height(88.dp))
            SkeletonBone(modifier = Modifier.weight(1f).height(88.dp))
        }
        SkeletonBone(modifier = Modifier.fillMaxWidth().height(180.dp))
    }
}

@Composable
fun HomeScreenSkeleton(
    modifier: Modifier = Modifier,
) {
    val spacing = LocalAppSpacing.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.screenHorizontal),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SkeletonBone(modifier = Modifier.width(140.dp).height(24.dp), shape = CircleShape)
            SkeletonBone(modifier = Modifier.width(210.dp).height(13.dp), shape = CircleShape)
        }

        BannerSkeleton(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))

        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            userScrollEnabled = false,
        ) {
            items(4) {
                SkeletonBone(modifier = Modifier.width(96.dp).height(34.dp), shape = CircleShape)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SkeletonBone(
                modifier = Modifier
                    .padding(horizontal = spacing.screenHorizontal)
                    .width(150.dp)
                    .height(20.dp),
                shape = CircleShape,
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = spacing.screenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(spacing.cardGap),
                userScrollEnabled = false,
            ) {
                items(4) {
                    AnimePosterSkeleton()
                }
            }
        }
    }
}
