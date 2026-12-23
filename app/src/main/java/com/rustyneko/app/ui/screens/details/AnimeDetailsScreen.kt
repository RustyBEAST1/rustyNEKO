package com.rustyneko.app.ui.screens.details

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rustyneko.app.domain.model.TrackingStatus
import com.rustyneko.app.ui.components.AnimeDetailSkeleton
import com.rustyneko.app.ui.components.AnimePosterCard
import com.rustyneko.app.ui.components.AtmosphereBackdrop
import com.rustyneko.app.ui.components.BetterPosterImage
import com.rustyneko.app.ui.components.ErrorStateView
import com.rustyneko.app.ui.components.ExpressiveProgressBar
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.RatingBadge
import com.rustyneko.app.ui.components.StatusPill
import com.rustyneko.app.ui.components.statusColor
import com.rustyneko.app.ui.theme.AnimeAtmosphere
import com.rustyneko.app.ui.theme.LocalAppearanceSettings
import com.rustyneko.app.ui.theme.animateAnimeAtmosphere
import com.rustyneko.app.ui.theme.liquidGlass
import java.util.Locale
import kotlin.math.roundToInt

private val DETAILS_BG_SIZE = 900 to 1350

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimeDetailsScreen(
    onBack: () -> Unit,
    onOpenAnime: (Long) -> Unit = {},
    onOpenJournal: (Long) -> Unit = {},
    viewModel: AnimeDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val appearance = LocalAppearanceSettings.current
    val targetAtmosphere = if (appearance.dynamicDetailAtmosphere) {
        state.atmosphere ?: AnimeAtmosphere.default(MaterialTheme.colorScheme.primary)
    } else {
        AnimeAtmosphere.default(MaterialTheme.colorScheme.primary)
    }
    val atmosphere = animateAnimeAtmosphere(targetAtmosphere)

    var synopsisExpanded by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AtmosphereBackdrop(atmosphere = atmosphere)

        if (state.isLoading && state.anime == null) {
            AnimeDetailSkeleton()
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .liquidGlass(shape = CircleShape, elevated = true),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                )
            }
            return
        }

        if (state.anime == null) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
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
                }
                ErrorStateView(
                    message = state.errorMessage ?: "Anime details could not be loaded.",
                    onRetry = viewModel::retry,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            return
        }

        val anime = state.anime!!
        val entry = state.libraryEntry

        var notesDraft by rememberSaveable(entry?.animeId ?: anime.id, entry?.notes ?: "") {
            mutableStateOf(entry?.notes.orEmpty())
        }
        var showDiscardNotesDialog by remember { mutableStateOf(false) }
        val hasUnsavedNotes = entry != null && notesDraft != entry.notes
        val requestBack: () -> Unit = {
            if (hasUnsavedNotes) {
                showDiscardNotesDialog = true
            } else {
                onBack()
            }
        }
        BackHandler(enabled = hasUnsavedNotes) {
            showDiscardNotesDialog = true
        }
        if (showDiscardNotesDialog && entry != null) {
            AlertDialog(
                onDismissRequest = { showDiscardNotesDialog = false },
                title = { Text("Unsaved notes") },
                text = { Text("Save your personal notes before leaving this screen?") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.updateNotes(notesDraft)
                            showDiscardNotesDialog = false
                            onBack()
                        },
                    ) { Text("Save & Leave") }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showDiscardNotesDialog = false
                            onBack()
                        },
                    ) { Text("Discard") }
                },
            )
        }

        var showCollectionsDialog by remember { mutableStateOf(false) }

        if (showCollectionsDialog) {
            var newColName by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showCollectionsDialog = false },
                title = { Text("Add to Collection") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.collections.forEach { col ->
                            val checked = col.id in state.animeCollectionIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.toggleCollectionMembership(col.id) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { viewModel.toggleCollectionMembership(col.id) },
                                )
                                Text(col.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            }
                        }
                        OutlinedTextField(
                            value = newColName,
                            onValueChange = { newColName = it },
                            label = { Text("New collection name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (newColName.isNotBlank()) {
                                viewModel.createAndAddToCollection(newColName)
                                newColName = ""
                            }
                            showCollectionsDialog = false
                        },
                    ) { Text(if (newColName.isNotBlank()) "Create & Add" else "Done") }
                },
                dismissButton = {
                    TextButton(onClick = { showCollectionsDialog = false }) { Text("Close") }
                },
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Cinematic BetterPoster Backdrop + Poster Header
            item(key = "details-header", contentType = "header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                ) {
                    BetterPosterImage(
                        anime = anime,
                        sizePx = DETAILS_BG_SIZE,
                        contentDescription = null,
                        showTitlePlaceholder = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                    val bg = MaterialTheme.colorScheme.background
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val gradient = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.25f),
                                        bg.copy(alpha = 0.65f),
                                        bg,
                                    ),
                                )
                                onDrawBehind { drawRect(brush = gradient) }
                            },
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
                            onClick = requestBack,
                            modifier = Modifier.liquidGlass(shape = CircleShape, elevated = true),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = { onOpenJournal(anime.id) },
                                modifier = Modifier.liquidGlass(shape = CircleShape, elevated = true),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoStories,
                                    contentDescription = "Anime Journal",
                                    tint = Color.White,
                                )
                            }
                            IconButton(
                                onClick = { showCollectionsDialog = true },
                                modifier = Modifier.liquidGlass(shape = CircleShape, elevated = true),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CollectionsBookmark,
                                    contentDescription = "Add to collection",
                                    tint = if (state.animeCollectionIds.isNotEmpty()) atmosphere.accent else Color.White,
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
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        BetterPosterImage(
                            anime = anime,
                            sizePx = 600 to 900,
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
                                items(
                                    items = TrackingStatus.entries,
                                    key = { it.name },
                                    contentType = { "status_chip" },
                                ) { status ->
                                    GlassPillChip(
                                        label = status.label,
                                        selected = entry.status == status,
                                        onClick = { viewModel.addOrUpdateStatus(status) },
                                        accentColor = statusColor(status),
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
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        IconButton(
                                            onClick = viewModel::decrementEpisode,
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .liquidGlass(shape = CircleShape),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease episode", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        val totalStr = entry.totalEpisodes?.toString() ?: "?"
                                        var showEpisodeDialog by remember { mutableStateOf(false) }
                                        Row(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(CircleShape)
                                                .clickable { showEpisodeDialog = true }
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Text(
                                                text = "${entry.currentEpisode} / $totalStr",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Edit episode number",
                                                tint = atmosphere.accent,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                        if (showEpisodeDialog) {
                                            var epText by remember(entry.currentEpisode) {
                                                mutableStateOf(entry.currentEpisode.toString())
                                            }
                                            var epError by remember { mutableStateOf<String?>(null) }
                                            val submitEpisode = {
                                                val parsed = epText.trim().toIntOrNull()
                                                when {
                                                    parsed == null || parsed < 0 -> {
                                                        epError = "Enter a whole number (0 or greater)"
                                                    }
                                                    entry.totalEpisodes != null && parsed > entry.totalEpisodes -> {
                                                        epError = "Cannot exceed ${entry.totalEpisodes} episodes"
                                                    }
                                                    else -> {
                                                        viewModel.setEpisode(parsed)
                                                        showEpisodeDialog = false
                                                    }
                                                }
                                            }
                                            AlertDialog(
                                                onDismissRequest = { showEpisodeDialog = false },
                                                title = { Text("Set Episode Progress") },
                                                text = {
                                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        OutlinedTextField(
                                                            value = epText,
                                                            onValueChange = { raw ->
                                                                if (raw.all { it.isDigit() } && raw.length <= 5) {
                                                                    epText = raw
                                                                    epError = null
                                                                }
                                                            },
                                                            label = { Text("Current episode") },
                                                            supportingText = {
                                                                val hint = entry.totalEpisodes?.let { "0 – $it" } ?: "0 or higher"
                                                                Text(epError ?: "Valid range: $hint")
                                                            },
                                                            isError = epError != null,
                                                            singleLine = true,
                                                            keyboardOptions = KeyboardOptions(
                                                                keyboardType = KeyboardType.Number,
                                                                imeAction = ImeAction.Done,
                                                            ),
                                                            keyboardActions = KeyboardActions(onDone = { submitEpisode() }),
                                                            modifier = Modifier.fillMaxWidth(),
                                                        )
                                                    }
                                                },
                                                confirmButton = {
                                                    Button(onClick = submitEpisode) {
                                                        Text("Save")
                                                    }
                                                },
                                                dismissButton = {
                                                    TextButton(onClick = { showEpisodeDialog = false }) {
                                                        Text("Cancel")
                                                    }
                                                },
                                            )
                                        }
                                        IconButton(
                                            onClick = viewModel::incrementEpisode,
                                            modifier = Modifier.size(48.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .liquidGlass(shape = CircleShape, elevated = true, tint = atmosphere.accent),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = "Increase episode", modifier = Modifier.size(18.dp))
                                            }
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
                                val committedScore = (entry.personalRating ?: 0.0).toFloat()
                                var sliderScore by remember(entry.animeId, entry.personalRating) {
                                    mutableFloatStateOf(committedScore)
                                }
                                val snappedScore = (sliderScore * 2f).roundToInt() / 2.0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Personal Rating",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = if (snappedScore > 0.0) {
                                            String.format(Locale.US, "%.1f / 10", snappedScore)
                                        } else {
                                            "Unrated"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = atmosphere.accent,
                                    )
                                }
                                Slider(
                                    value = sliderScore,
                                    onValueChange = { raw -> sliderScore = raw },
                                    onValueChangeFinished = {
                                        val finalSnapped = (sliderScore * 2f).roundToInt() / 2.0
                                        viewModel.updateRating(if (finalSnapped <= 0.0) null else finalSnapped)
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
                item(key = "details-synopsis", contentType = "synopsis") {
                    val formattedSynopsis = remember(anime.synopsis) {
                        SynopsisFormatter.format(anime.synopsis.orEmpty())
                    }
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
                                text = formattedSynopsis,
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

            // Related Anime
            if (state.relations.isNotEmpty()) {
                item(key = "details-relations", contentType = "related_anime") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Related Anime",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(
                                items = state.relations,
                                key = { "${it.relationType}:${it.anime.sourceProvider}:${it.anime.anilistId}:${it.anime.malId}:${it.anime.title}" },
                                contentType = { "related_poster" },
                            ) { relation ->
                                AnimePosterCard(
                                    anime = relation.anime,
                                    onClick = { viewModel.openRelatedAnime(relation.anime, onOpenAnime) },
                                    badgeText = relation.relationType,
                                )
                            }
                        }
                    }
                }
            }

            // Trailer (Phase 5, non-autoplay, controlled by Settings toggle)
            val trailer = state.extras.trailer
            if (state.showTrailers && trailer != null) {
                item(key = "details-trailer", contentType = "trailer") {
                    val context = LocalContext.current
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clickable {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trailer.watchUrl))
                                try {
                                    context.startActivity(intent)
                                } catch (_: ActivityNotFoundException) {
                                    // No browser or video app installed
                                }
                            },
                        tint = atmosphere.accent,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Trailer", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Watch on ${trailer.site}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = atmosphere.accent,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (trailer.thumbnailUrl != null) {
                                    val thumbReq = remember(trailer.thumbnailUrl) {
                                        ImageRequest.Builder(context)
                                            .data(trailer.thumbnailUrl)
                                            .crossfade(true)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = thumbReq,
                                        contentDescription = "${anime.preferredTitle} trailer thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play trailer",
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Characters & Voice Actors (Phase 4)
            if (state.extras.characters.isNotEmpty()) {
                item(key = "details-characters", contentType = "characters") {
                    val context = LocalContext.current
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Characters & Voice Actors",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(
                                items = state.extras.characters,
                                key = { "${it.id}:${it.name}" },
                                contentType = { "character_card" },
                            ) { character ->
                                GlassSurface(
                                    modifier = Modifier.width(220.dp),
                                    tint = atmosphere.accent,
                                    contentPadding = PaddingValues(12.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (character.imageUrl != null) {
                                                    AsyncImage(
                                                        model = remember(character.imageUrl) {
                                                            ImageRequest.Builder(context)
                                                                .data(character.imageUrl)
                                                                .crossfade(true)
                                                                .build()
                                                        },
                                                        contentDescription = character.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize(),
                                                    )
                                                } else {
                                                    Icon(Icons.Rounded.Person, contentDescription = null)
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = character.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = character.role,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        character.voiceActor?.let { va ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 40.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(atmosphere.accent.copy(alpha = 0.12f))
                                                    .clickable(enabled = va.id != null) {
                                                        va.id?.let(viewModel::openStaffProfile)
                                                    }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = va.name,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = atmosphere.accent,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "Voice Actor • Tap for profile",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Staff & Original Creators (Phase 4)
            if (state.extras.staff.isNotEmpty()) {
                item(key = "details-staff", contentType = "staff") {
                    val context = LocalContext.current
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Staff & Creators",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(
                                items = state.extras.staff,
                                key = { "${it.id}:${it.role}:${it.name}" },
                                contentType = { "staff_card" },
                            ) { member ->
                                GlassSurface(
                                    modifier = Modifier
                                        .width(196.dp)
                                        .clickable(enabled = member.id != null) {
                                            member.id?.let(viewModel::openStaffProfile)
                                        },
                                    tint = atmosphere.accent,
                                    contentPadding = PaddingValues(12.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (member.imageUrl != null) {
                                                AsyncImage(
                                                    model = remember(member.imageUrl) {
                                                        ImageRequest.Builder(context)
                                                            .data(member.imageUrl)
                                                            .crossfade(true)
                                                            .build()
                                                    },
                                                    contentDescription = member.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            } else {
                                                Icon(Icons.Rounded.Person, contentDescription = null)
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = member.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = atmosphere.accent,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = member.role,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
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

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        )

        if (state.isLoadingStaff || state.selectedStaffProfile != null) {
            val profile = state.selectedStaffProfile
            val context = LocalContext.current
            AlertDialog(
                onDismissRequest = viewModel::dismissStaffProfile,
                title = {
                    if (profile == null) {
                        Text("Loading profile...")
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (profile.imageUrl != null) {
                                AsyncImage(
                                    model = remember(profile.imageUrl) {
                                        ImageRequest.Builder(context)
                                            .data(profile.imageUrl)
                                            .crossfade(true)
                                            .build()
                                    },
                                    contentDescription = profile.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape),
                                )
                            }
                            Column {
                                Text(profile.name, style = MaterialTheme.typography.titleMedium)
                                profile.nativeName?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                },
                text = {
                    if (profile == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = atmosphere.accent)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (profile.primaryOccupations.isNotEmpty()) {
                                Text(
                                    text = profile.primaryOccupations.joinToString(" • "),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = atmosphere.accent,
                                )
                            }
                            profile.description?.let { rawBio ->
                                val bio = remember(rawBio) { SynopsisFormatter.format(rawBio) }
                                Text(
                                    text = bio,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 8,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (profile.notableWorks.isNotEmpty()) {
                                Text(
                                    text = "Notable & Other Works",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(
                                        items = profile.notableWorks,
                                        key = { "${it.anime.anilistId}:${it.role}:${it.anime.title}" },
                                        contentType = { "staff_work" },
                                    ) { work ->
                                        val badge = if (work.isNotable) "Notable • ${work.role}" else work.role
                                        AnimePosterCard(
                                            anime = work.anime,
                                            onClick = {
                                                viewModel.dismissStaffProfile()
                                                viewModel.openRelatedAnime(work.anime, onOpenAnime)
                                            },
                                            cardWidth = 112.dp,
                                            badgeText = badge,
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = viewModel::dismissStaffProfile) {
                        Text("Close")
                    }
                },
            )
        }
    }
}
