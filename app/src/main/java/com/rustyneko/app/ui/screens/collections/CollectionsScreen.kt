package com.rustyneko.app.ui.screens.collections

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.data.repository.AnimeCollectionSummary
import com.rustyneko.app.ui.components.BetterPosterImage
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.theme.LocalAppSpacing
import com.rustyneko.app.ui.theme.StatusDropped
import com.rustyneko.app.ui.theme.liquidGlass

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectionsScreen(
    onBack: () -> Unit,
    onOpenAnime: (Long) -> Unit,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val spacing = LocalAppSpacing.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingCollection by remember { mutableStateOf<AnimeCollectionSummary?>(null) }
    var deletingCollection by remember { mutableStateOf<AnimeCollectionSummary?>(null) }

    val selected = state.selectedCollection

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                IconButton(
                    onClick = {
                        if (selected != null) viewModel.selectCollection(null) else onBack()
                    },
                    modifier = Modifier.liquidGlass(shape = CircleShape),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selected?.name ?: "Custom Collections",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (selected != null && selected.description.isNotBlank()) {
                        Text(
                            text = selected.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (selected == null) {
                IconButton(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.liquidGlass(shape = CircleShape, elevated = true),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create collection")
                }
            } else {
                IconButton(
                    onClick = { editingCollection = selected },
                    modifier = Modifier.liquidGlass(shape = CircleShape),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit collection")
                }
            }
        }

        if (selected == null) {
            if (state.collections.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    EmptyStateView(
                        title = "No custom collections yet",
                        message = "Create your own lists or start from a template below.",
                        actionLabel = "New Collection",
                        onAction = { showCreateDialog = true },
                    )
                    Text("Quick Templates", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.suggestedTemplates.forEach { template ->
                            GlassPillChip(
                                label = "+ $template",
                                selected = false,
                                onClick = { viewModel.createCollection(template) },
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        items = state.collections,
                        key = { it.id },
                        contentType = { "collection_row" },
                    ) { col ->
                        GlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.selectCollection(col.id) },
                            elevated = true,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(col.name, style = MaterialTheme.typography.titleMedium)
                                    if (col.description.isNotBlank()) {
                                        Text(
                                            text = col.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "${col.itemCount} anime",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Row {
                                    IconButton(onClick = { editingCollection = col }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Rename collection")
                                    }
                                    IconButton(onClick = { deletingCollection = col }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete collection",
                                            tint = StatusDropped,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (state.selectedEntries.isEmpty()) {
                EmptyStateView(
                    title = "Collection is empty",
                    message = "Open any anime's detail page and tap Add to Collection.",
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(
                        items = state.selectedEntries,
                        key = { _, entry -> entry.anime.id },
                        contentType = { _, _ -> "collection_anime" },
                    ) { index, entry ->
                        GlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenAnime(entry.anime.id) },
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                BetterPosterImage(
                                    anime = entry.anime,
                                    modifier = Modifier
                                        .width(56.dp)
                                        .aspectRatio(0.67f)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "#${index + 1} • ${entry.anime.preferredTitle}",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    entry.anime.releaseYear?.let { year ->
                                        Text(
                                            text = "${entry.anime.format.label} • $year",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { viewModel.moveEntry(selected.id, entry.anime.id, -1) },
                                        enabled = index > 0,
                                    ) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                                    }
                                    IconButton(
                                        onClick = { viewModel.moveEntry(selected.id, entry.anime.id, 1) },
                                        enabled = index < state.selectedEntries.lastIndex,
                                    ) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                                    }
                                    IconButton(
                                        onClick = { viewModel.removeFromCollection(selected.id, entry.anime.id) },
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove from collection",
                                            tint = StatusDropped,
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

    if (showCreateDialog || editingCollection != null) {
        val target = editingCollection
        var name by remember(target) { mutableStateOf(target?.name.orEmpty()) }
        var desc by remember(target) { mutableStateOf(target?.description.orEmpty()) }
        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
                editingCollection = null
            },
            title = { Text(if (target == null) "New Collection" else "Edit Collection") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Collection Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description (optional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (target == null) {
                            viewModel.createCollection(name, desc)
                        } else {
                            viewModel.renameCollection(target.id, name, desc)
                        }
                        showCreateDialog = false
                        editingCollection = null
                    },
                    enabled = name.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreateDialog = false
                        editingCollection = null
                    },
                ) { Text("Cancel") }
            },
        )
    }

    deletingCollection?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingCollection = null },
            title = { Text("Delete \"${target.name}\"?") },
            text = { Text("This removes the collection without deleting anime from your library.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCollection(target.id)
                        deletingCollection = null
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingCollection = null }) { Text("Cancel") }
            },
        )
    }
}
