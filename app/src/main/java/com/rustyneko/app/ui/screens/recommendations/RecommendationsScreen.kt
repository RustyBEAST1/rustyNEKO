package com.rustyneko.app.ui.screens.recommendations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.domain.recommendation.RecommendationCategory
import com.rustyneko.app.ui.components.BetterPosterImage
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.SkeletonBone
import com.rustyneko.app.ui.theme.LocalAppSpacing
import com.rustyneko.app.ui.theme.liquidGlass

@Composable
fun RecommendationsScreen(
    onBack: () -> Unit,
    onOpenAnime: (Long) -> Unit,
    viewModel: RecommendationsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val spacing = LocalAppSpacing.current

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
                    Text("Recommended For You", style = MaterialTheme.typography.headlineSmall)
                }
                IconButton(
                    onClick = viewModel::refresh,
                    modifier = Modifier.liquidGlass(shape = CircleShape),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh recommendations")
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "rec_all", contentType = "rec_filter") {
                    GlassPillChip(
                        label = "All",
                        selected = state.selectedCategory == null,
                        onClick = { viewModel.selectCategory(null) },
                    )
                }
                items(
                    items = RecommendationCategory.entries,
                    key = { it.name },
                    contentType = { "rec_filter" },
                ) { category ->
                    GlassPillChip(
                        label = category.label,
                        selected = state.selectedCategory == category,
                        onClick = { viewModel.selectCategory(category) },
                    )
                }
            }
        }

        when {
            state.isLoading -> {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(6) {
                        SkeletonBone(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp),
                            shape = RoundedCornerShape(18.dp),
                        )
                    }
                }
            }

            state.visibleItems.isEmpty() -> {
                EmptyStateView(
                    title = "No recommendations right now",
                    message = "Track or rate a few anime, or reset dismissed picks.",
                    actionLabel = "Reset Dismissed",
                    onAction = viewModel::resetDismissed,
                )
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = spacing.screenHorizontal,
                        end = spacing.screenHorizontal,
                        top = 4.dp,
                        bottom = 36.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        items = state.visibleItems,
                        key = { it.anime.id },
                        contentType = { "rec_card" },
                    ) { rec ->
                        GlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenAnime(rec.anime.id) },
                            elevated = true,
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                BetterPosterImage(
                                    anime = rec.anime,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .aspectRatio(0.67f)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = rec.category.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = rec.anime.preferredTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = rec.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { viewModel.dismiss(rec.anime.id) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss recommendation")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
