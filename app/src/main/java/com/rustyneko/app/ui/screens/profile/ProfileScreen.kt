package com.rustyneko.app.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rustyneko.app.R
import com.rustyneko.app.domain.model.ConflictResolution
import com.rustyneko.app.ui.components.AnimePosterCard
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.RustyNekoEmblem
import com.rustyneko.app.ui.theme.StatusOnHold
import com.rustyneko.app.ui.theme.liquidGlass

@Composable
fun ProfileScreen(
    onOpenAnime: (Long) -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val primaryAccount = state.accounts.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onOpenStatistics,
                        modifier = Modifier.liquidGlass(shape = CircleShape),
                    ) {
                        Icon(Icons.Rounded.BarChart, contentDescription = "Statistics")
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.liquidGlass(shape = CircleShape),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                }
            }
        }

        // User Card
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (primaryAccount?.avatarUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(primaryAccount.avatarUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = primaryAccount.username,
                            placeholder = painterResource(R.drawable.artwork_fallback),
                            error = painterResource(R.drawable.artwork_fallback),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        RustyNekoEmblem(size = 56.dp)
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = primaryAccount?.username ?: "Local Tracker",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = if (state.accounts.isEmpty()) {
                                "Offline mode • Connect accounts in Settings"
                            } else {
                                "Connected: ${state.accounts.joinToString(", ") { it.provider.displayName }}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Quick Stats
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    MiniStat("Anime", state.totalAnime.toString())
                    MiniStat("Completed", state.completedAnime.toString())
                    MiniStat("Episodes", state.episodesWatched.toString())
                }
            }
        }

        // Sync Controls
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Account Sync", style = MaterialTheme.typography.titleMedium)
                        Button(
                            onClick = viewModel::syncAll,
                            enabled = !state.isSyncing,
                            shape = CircleShape,
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (state.isSyncing) "Syncing..." else "Sync Now")
                        }
                    }
                    state.syncMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Pending Conflicts
        if (state.conflicts.isNotEmpty()) {
            item {
                Text(
                    text = "Sync Conflicts (${state.conflicts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = StatusOnHold,
                )
            }
            items(state.conflicts, key = { it.id }) { conflict ->
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    tint = StatusOnHold,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${conflict.animeTitle} (${conflict.provider.displayName})",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "${conflict.reason.label} • Fields: ${conflict.conflictingFields.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { viewModel.resolveConflict(conflict.id, ConflictResolution.USE_LOCAL) },
                                shape = CircleShape,
                            ) {
                                Text("Keep Local")
                            }
                            OutlinedButton(
                                onClick = { viewModel.resolveConflict(conflict.id, ConflictResolution.USE_REMOTE) },
                                shape = CircleShape,
                            ) {
                                Text("Use ${conflict.provider.displayName}")
                            }
                        }
                    }
                }
            }
        }

        // Favourites
        if (state.favourites.isNotEmpty()) {
            item {
                Text("Favourites", style = MaterialTheme.typography.titleLarge)
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(state.favourites, key = { it.anime.id }) { item ->
                        AnimePosterCard(
                            anime = item.anime,
                            onClick = { onOpenAnime(item.anime.id) },
                            isFavourite = true,
                        )
                    }
                }
            }
        } else {
            item {
                EmptyStateView(
                    title = "No favourites yet",
                    message = "Tap the heart on any anime details screen to showcase your favourites here.",
                )
            }
        }

        // Recent Sync History
        if (state.syncHistory.isNotEmpty()) {
            item {
                Text("Recent Sync Activity", style = MaterialTheme.typography.titleMedium)
            }
            items(state.syncHistory, key = { it.id }) { record ->
                GlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${record.provider.displayName} • ${record.status.name}",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = record.message ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
