package com.rustyneko.app.ui.screens.journal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.data.local.entity.AnimeJournalEntity
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.ui.components.BetterPosterImage
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.theme.liquidGlass
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun JournalScreen(
    onBack: () -> Unit,
    onOpenAnime: (Long) -> Unit,
    viewModel: JournalViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var editingEntry by remember { mutableStateOf<AnimeJournalEntity?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var deletingEntry by remember { mutableStateOf<AnimeJournalEntity?>(null) }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
        floatingActionButton = {
            if (state.availableAnime.isNotEmpty() || state.filterAnimeId != null) {
                FloatingActionButton(
                    onClick = {
                        editingEntry = null
                        showEditorDialog = true
                    },
                    shape = CircleShape,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New journal entry")
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.liquidGlass(shape = CircleShape),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Anime Journal",
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Text(
                            text = state.filterAnimeTitle ?: "Reviews, private notes & favourite moments",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (state.isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (state.entries.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No journal entries yet",
                        message = "Record your reviews, private notes, favourite characters, and memorable episodes.",
                        actionLabel = if (state.availableAnime.isNotEmpty() || state.filterAnimeId != null) "Write First Entry" else null,
                        onAction = {
                            editingEntry = null
                            showEditorDialog = true
                        },
                    )
                }
            } else {
                items(state.entries, key = { it.entry.id }) { item ->
                    JournalEntryCard(
                        item = item,
                        onOpenAnime = { item.anime?.let { onOpenAnime(it.id) } },
                        onEdit = {
                            editingEntry = item.entry
                            showEditorDialog = true
                        },
                        onDelete = { deletingEntry = item.entry },
                    )
                }
            }
        }
    }

    if (showEditorDialog) {
        JournalEditorDialog(
            initialEntry = editingEntry,
            fixedAnimeId = state.filterAnimeId,
            availableAnime = state.availableAnime,
            onDismiss = { showEditorDialog = false },
            onSave = { animeId, review, privateNotes, rating, characters, moments, episodes ->
                viewModel.saveEntry(
                    id = editingEntry?.id ?: 0L,
                    animeId = animeId,
                    review = review,
                    privateNotes = privateNotes,
                    personalRating = rating,
                    favouriteCharacters = characters,
                    memorableMoments = moments,
                    favouriteEpisodes = episodes,
                )
                showEditorDialog = false
            },
        )
    }

    deletingEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { deletingEntry = null },
            title = { Text("Delete journal entry?") },
            text = { Text("This will permanently remove this journal entry from your local database.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteEntry(entry.id)
                        deletingEntry = null
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingEntry = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun JournalEntryCard(
    item: JournalEntryItem,
    onOpenAnime: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val entry = item.entry
    val dateLabel = remember(entry.updatedAt) {
        DateTimeFormatter.ofPattern("MMM d, yyyy")
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(entry.updatedAt))
    }

    GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item.anime?.let { anime ->
                    BetterPosterImage(
                        anime = anime,
                        contentDescription = anime.title,
                        modifier = Modifier
                            .size(width = 52.dp, height = 74.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenAnime),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.anime?.title ?: "Anime #${entry.animeId}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(enabled = item.anime != null, onClick = onOpenAnime),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        entry.personalRating?.let { rating ->
                            Text(
                                text = "★ ${"%.1f".format(rating)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit entry")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete entry")
                }
            }

            if (entry.review.isNotBlank()) {
                JournalFieldBlock(label = "Review", value = entry.review)
            }
            if (entry.privateNotes.isNotBlank()) {
                JournalFieldBlock(label = "Private Notes", value = entry.privateNotes)
            }
            if (entry.favouriteCharacters.isNotBlank()) {
                JournalFieldBlock(label = "Favourite Characters", value = entry.favouriteCharacters)
            }
            if (entry.memorableMoments.isNotBlank()) {
                JournalFieldBlock(label = "Memorable Moments", value = entry.memorableMoments)
            }
            if (entry.favouriteEpisodes.isNotBlank()) {
                JournalFieldBlock(label = "Favourite Episodes", value = entry.favouriteEpisodes)
            }
        }
    }
}

@Composable
private fun JournalFieldBlock(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun JournalEditorDialog(
    initialEntry: AnimeJournalEntity?,
    fixedAnimeId: Long?,
    availableAnime: List<Anime>,
    onDismiss: () -> Unit,
    onSave: (
        animeId: Long,
        review: String,
        privateNotes: String,
        rating: Double?,
        characters: String,
        moments: String,
        episodes: String,
    ) -> Unit,
) {
    val defaultAnimeId = initialEntry?.animeId ?: fixedAnimeId ?: availableAnime.firstOrNull()?.id ?: 0L
    var selectedAnimeId by remember { mutableStateOf(defaultAnimeId) }
    var animePickerExpanded by remember { mutableStateOf(false) }

    var review by remember { mutableStateOf(initialEntry?.review.orEmpty()) }
    var privateNotes by remember { mutableStateOf(initialEntry?.privateNotes.orEmpty()) }
    var ratingText by remember { mutableStateOf(initialEntry?.personalRating?.toString().orEmpty()) }
    var characters by remember { mutableStateOf(initialEntry?.favouriteCharacters.orEmpty()) }
    var moments by remember { mutableStateOf(initialEntry?.memorableMoments.orEmpty()) }
    var episodes by remember { mutableStateOf(initialEntry?.favouriteEpisodes.orEmpty()) }

    val selectedAnimeTitle = availableAnime.firstOrNull { it.id == selectedAnimeId }?.title
        ?: "Anime #$selectedAnimeId"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialEntry == null) "New Journal Entry" else "Edit Journal Entry") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (fixedAnimeId == null && initialEntry == null && availableAnime.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { animePickerExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = selectedAnimeTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        DropdownMenu(
                            expanded = animePickerExpanded,
                            onDismissRequest = { animePickerExpanded = false },
                        ) {
                            availableAnime.take(30).forEach { anime ->
                                DropdownMenuItem(
                                    text = { Text(anime.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = {
                                        selectedAnimeId = anime.id
                                        animePickerExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = ratingText,
                    onValueChange = { ratingText = it },
                    label = { Text("Personal Rating (0 - 10)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = review,
                    onValueChange = { review = it },
                    label = { Text("Review") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = privateNotes,
                    onValueChange = { privateNotes = it },
                    label = { Text("Private Notes") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = characters,
                    onValueChange = { characters = it },
                    label = { Text("Favourite Characters") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = moments,
                    onValueChange = { moments = it },
                    label = { Text("Memorable Moments") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = episodes,
                    onValueChange = { episodes = it },
                    label = { Text("Favourite Episodes") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = selectedAnimeId > 0L && (
                    review.isNotBlank() ||
                        privateNotes.isNotBlank() ||
                        characters.isNotBlank() ||
                        moments.isNotBlank() ||
                        episodes.isNotBlank() ||
                        ratingText.toDoubleOrNull() != null
                    ),
                onClick = {
                    val parsedRating = ratingText.trim().toDoubleOrNull()?.coerceIn(0.0, 10.0)
                    onSave(
                        selectedAnimeId,
                        review,
                        privateNotes,
                        parsedRating,
                        characters,
                        moments,
                        episodes,
                    )
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
