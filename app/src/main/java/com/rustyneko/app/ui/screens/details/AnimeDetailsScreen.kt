package com.rustyneko.app.ui.screens.details

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.ui.components.AtmosphereBackdrop
import com.rustyneko.app.ui.components.ExpressiveProgressBar
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.RatingBadge
import com.rustyneko.app.ui.components.StatusPill
import com.rustyneko.app.ui.theme.AnimeAtmosphere
import com.rustyneko.app.ui.theme.animateAnimeAtmosphere
import com.rustyneko.app.ui.theme.liquidGlass
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimeDetailsScreen(
    onBack: () -> Unit,
    viewModel: AnimeDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val targetAtmosphere = state.atmosphere
        ?: AnimeAtmosphere.default(MaterialTheme.colorScheme.primary)
    val atmosphere = animateAnimeAtmosphere(targetAtmosphere)

    var synopsisExpanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        AtmosphereBackdrop(atmosphere = atmosphere)

        if (state.isLoading || state.anime == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = atmosphere.accent)
            }
            return
        }

        val anime = state.anime!!
        val entry = state.libraryEntry
        val bannerUrl = state.resolvedArtwork?.banner?.url ?: anime.bannerImage ?: anime.posterImage ?: anime.coverImage
        val posterUrl = state.resolvedArtwork?.poster?.url ?: anime.posterImage ?: anime.coverImage

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Cinematic Banner + Poster Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(bannerUrl)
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
                                        Color.Black.copy(alpha = 0.25f),
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                                        MaterialTheme.colorScheme.background,
                                    ),
                                ),
                            ),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.liquidGlass(shape = CircleShape, elevated = true),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                            )
                        }
                        if (entry != null) {
                            IconButton(
                                onClick = viewModel::toggleFavourite,
                                modifier = Modifier.liquidGlass(shape = CircleShape, elevated = true),
                            ) {
                                Icon(
                                    imageVector = if (entry.isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favourite",
                                    tint = if (entry.isFavourite) atmosphere.accent else Color.White,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(posterUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = anime.preferredTitle,
                            placeholder = painterResource(R.drawable.artwork_fallback),
                            error = painterResource(R.drawable.artwork_fallback),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(124.dp)
                                .aspectRatio(0.68f)
                                .liquidGlass(shape = RoundedCornerShape(18.dp), elevated = true, tint = atmosphere.accent),
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            anime.averageRating?.let { RatingBadge(rating = it) }
                            Text(
                                text = anime.preferredTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!anime.japaneseTitle.isNullOrBlank()) {
                                Text(
                                    text = anime.japaneseTitle!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val meta = listOfNotNull(
                                anime.format.takeIf { it.name != "UNKNOWN" }?.label,
                                anime.releaseYear?.toString(),
                                anime.episodeCount?.let { "$it eps" },
                                anime.airingStatus.takeIf { it.name != "UNKNOWN" }?.label,
                            ).joinToString(" • ")
                            if (meta.isNotEmpty()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = atmosphere.accent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // Tracking Controls Card
            item {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    elevated = true,
                    tint = atmosphere.accent,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (entry == null) {
                            Text(
                                text = "Track this anime",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Button(
                                onClick = { viewModel.addOrUpdateStatus(TrackingStatus.WATCHING) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = atmosphere.accent,
                                    contentColor = atmosphere.onAccent,
                                ),
                            ) {
                                Text("Add to Library (Watching)")
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(TrackingStatus.entries.filter { it != TrackingStatus.WATCHING }) { status ->
                                    GlassPillChip(
                                        label = status.label,
                                        selected = false,
                                        onClick = { viewModel.addOrUpdateStatus(status) },
                                        accentColor = atmosphere.accent,
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(status = entry.status)
                                OutlinedButton(
                                    onClick = viewModel::removeFromLibrary,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Remove", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            // Status Switcher
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(TrackingStatus.entries) { status ->
                                    GlassPillChip(
                                        label = status.label,
                                        selected = entry.status == status,
                                        onClick = { viewModel.addOrUpdateStatus(status) },
                                        accentColor = atmosphere.accent,
                                    )
                                }
                            }

                            // Episode Progress Stepper
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Episodes",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        IconButton(
                                            onClick = viewModel::decrementEpisode,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .liquidGlass(shape = CircleShape),
                                        ) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease episode", modifier = Modifier.size(18.dp))
                                        }
                                        val totalStr = entry.totalEpisodes?.toString() ?: "?"
                                        Text(
                                            text = "${entry.currentEpisode} / $totalStr",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        IconButton(
                                            onClick = viewModel::incrementEpisode,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .liquidGlass(shape = CircleShape, elevated = true, tint = atmosphere.accent),
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Increase episode", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                ExpressiveProgressBar(
                                    current = entry.currentEpisode,
                                    total = entry.totalEpisodes,
                                    color = atmosphere.accent,
                                )
                            }

                            // Personal Rating Slider
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val score = (entry.personalRating ?: 0.0).toFloat()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Personal Rating",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = entry.personalRating?.let {
                                            String.format(Locale.US, "%.1f / 10", it)
                                        } ?: "Unrated",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = atmosphere.accent,
                                    )
                                }
                                Slider(
                                    value = score,
                                    onValueChange = { raw ->
                                        val snapped = (raw * 2f).roundToInt() / 2.0
                                        viewModel.updateRating(if (snapped <= 0.0) null else snapped)
                                    },
                                    valueRange = 0f..10f,
                                    steps = 19,
                                    colors = SliderDefaults.colors(
                                        thumbColor = atmosphere.accent,
                                        activeTrackColor = atmosphere.accent,
                                    ),
                                )
                            }

                            // Notes editor
                            var notesDraft by remember(entry.animeId, entry.notes) {
                                mutableStateOf(entry.notes)
                            }
                            OutlinedTextField(
                                value = notesDraft,
                                onValueChange = { notesDraft = it },
                                label = { Text("Personal Notes") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                            )
                            if (notesDraft != entry.notes) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(onClick = { viewModel.updateNotes(notesDraft) }) {
                                        Text("Save Notes", color = atmosphere.accent)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Synopsis
            if (!anime.synopsis.isNullOrBlank()) {
                item {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .animateContentSize()
                            .clickable { synopsisExpanded = !synopsisExpanded },
                        tint = atmosphere.accent,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Synopsis",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = anime.synopsis!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (synopsisExpanded) Int.MAX_VALUE else 5,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (synopsisExpanded) "Show less" else "Read more",
                                style = MaterialTheme.typography.labelLarge,
                                color = atmosphere.accent,
                            )
                        }
                    }
                }
            }

            // Genres & Studios
            if (anime.genres.isNotEmpty() || anime.studios.isNotEmpty()) {
                item {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        tint = atmosphere.accent,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (anime.genres.isNotEmpty()) {
                                Text("Genres", style = MaterialTheme.typography.titleSmall)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    anime.genres.forEach { genre ->
                                        GlassPillChip(
                                            label = genre,
                                            selected = false,
                                            onClick = {},
                                            accentColor = atmosphere.accent,
                                        )
                                    }
                                }
                            }
                            if (anime.studios.isNotEmpty()) {
                                Text("Studios", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = anime.studios.joinToString(", "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
