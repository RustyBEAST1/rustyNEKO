package com.rustyneko.app.ui.screens.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.rustyneko.app.domain.model.ConflictResolution
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.ui.components.AnimePosterCard
import com.rustyneko.app.ui.components.EmptyStateView
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.ProfileSkeleton
import com.rustyneko.app.ui.components.RustyNekoEmblem
import com.rustyneko.app.ui.theme.LocalAppDimensions
import com.rustyneko.app.ui.theme.LocalAppSpacing
import com.rustyneko.app.ui.theme.StatusCompleted
import com.rustyneko.app.ui.theme.StatusDropped
import com.rustyneko.app.ui.theme.StatusOnHold
import com.rustyneko.app.ui.theme.StatusPlanning
import com.rustyneko.app.ui.theme.StatusWatching
import com.rustyneko.app.ui.theme.liquidGlass
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    onOpenAnime: (Long) -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenJournal: () -> Unit = {},
    onOpenAchievements: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dims = LocalAppDimensions.current
    val spacing = LocalAppSpacing.current
    val primaryAccount = state.accounts.firstOrNull()
    var showEditDialog by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.setProfileAvatar(uri)
    }
    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.setProfileBanner(uri)
    }

    if (state.isLoading) {
        ProfileSkeleton()
        return
    }

    val displayName = state.userProfile.displayName.ifBlank {
        primaryAccount?.username ?: "Local Tracker"
    }
    val handle = state.userProfile.username.ifBlank {
        primaryAccount?.username?.lowercase()?.replace(" ", "_") ?: "rustyneko"
    }
    val avatarSource = state.userProfile.avatarUri ?: primaryAccount?.avatarUrl

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = spacing.screenHorizontal,
            end = spacing.screenHorizontal,
            top = 12.dp,
            bottom = dims.bottomBarClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "profile_top_bar") {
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
                        onClick = { showEditDialog = true },
                        modifier = Modifier.liquidGlass(shape = CircleShape),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit profile")
                    }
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

        // Overlapping Banner + Avatar Header Card
        item(key = "profile_header_card") {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                elevated = true,
                contentPadding = PaddingValues(0.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                    ) {
                        if (!state.userProfile.bannerUri.isNullOrBlank()) {
                            val context = LocalContext.current
                            val bannerRequest = remember(state.userProfile.bannerUri) {
                                ImageRequest.Builder(context)
                                    .data(state.userProfile.bannerUri)
                                    .crossfade(true)
                                    .build()
                            }
                            AsyncImage(
                                model = bannerRequest,
                                contentDescription = "Profile banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                            ),
                                        ),
                                    ),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                        ),
                                    ),
                                ),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .offset(y = (-28).dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                                .border(3.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (avatarSource != null) {
                                val context = LocalContext.current
                                val avatarRequest = remember(avatarSource) {
                                    ImageRequest.Builder(context)
                                        .data(avatarSource)
                                        .crossfade(true)
                                        .build()
                                }
                                AsyncImage(
                                    model = avatarRequest,
                                    contentDescription = displayName,
                                    placeholder = painterResource(R.drawable.artwork_fallback),
                                    error = painterResource(R.drawable.artwork_fallback),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                RustyNekoEmblem(
                                    size = 56.dp,
                                    contentDescription = "rustyNEKO profile emblem",
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "@$handle",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.userProfile.bio.isNotBlank()) {
                            Text(
                                text = state.userProfile.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = "Tap Edit Profile to customize your bio, avatar, and banner.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Quick Stats
        item(key = "profile_quick_stats") {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    MiniStat("Anime", state.totalAnime.toString())
                    MiniStat("Completed", state.completedAnime.toString())
                    MiniStat("Episodes", state.episodesWatched.toString())
                    MiniStat("Watch Time", "${state.estimatedWatchHours}h")
                }
            }
        }

        // Status Breakdown & Ratings
        item(key = "profile_status_breakdown") {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Library Breakdown", style = MaterialTheme.typography.titleMedium)
                        state.averageRating?.let { avg ->
                            Text(
                                text = "Avg ★ ${String.format(Locale.US, "%.1f", avg)} (${state.ratedCount})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatusCountBadge("Watching", state.watchingCount, StatusWatching)
                        StatusCountBadge("Completed", state.completedAnime, StatusCompleted)
                        StatusCountBadge("Planning", state.planningCount, StatusPlanning)
                        StatusCountBadge("On Hold", state.onHoldCount, StatusOnHold)
                        StatusCountBadge("Dropped", state.droppedCount, StatusDropped)
                    }
                }
            }
        }

        // Favourite Genres
        if (state.favouriteGenres.isNotEmpty()) {
            item(key = "profile_favourite_genres") {
                GlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Favourite Genres", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.favouriteGenres.forEach { (genre, count) ->
                                GlassPillChip(
                                    label = "$genre ($count)",
                                    selected = true,
                                    onClick = {},
                                )
                            }
                        }
                    }
                }
            }
        }

        // Journal & Achievements shortcuts
        item(key = "profile_shortcuts") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenJournal,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Journal")
                }
                OutlinedButton(
                    onClick = onOpenAchievements,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Achievements")
                }
            }
        }

        // Connected Accounts & Sync Controls
        item(key = "profile_sync_controls") {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Connected Accounts", style = MaterialTheme.typography.titleMedium)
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
                            Text("Sync All")
                        }
                    }

                    val accountsByProvider = state.accounts.associateBy { it.provider }
                    Provider.entries.forEach { provider ->
                        val account = accountsByProvider[provider]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(provider.displayName, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = account?.username ?: "Not connected",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (account != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (account != null) {
                                GlassPillChip(
                                    label = "Sync",
                                    selected = false,
                                    onClick = { viewModel.syncProviderAccount(provider) },
                                )
                            } else {
                                GlassPillChip(
                                    label = "Connect",
                                    selected = false,
                                    onClick = onOpenSettings,
                                )
                            }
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
            item(key = "profile_conflicts_header") {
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
            item(key = "profile_favourites_header") {
                Text("Favourites", style = MaterialTheme.typography.titleLarge)
            }
            item(key = "profile_favourites_rail") {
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
            item(key = "profile_favourites_empty") {
                EmptyStateView(
                    title = "No favourites yet",
                    message = "Tap the heart on any anime details screen to showcase your favourites here.",
                )
            }
        }

        // Recent Sync History
        if (state.syncHistory.isNotEmpty()) {
            item(key = "profile_sync_history_header") {
                Text("Recent Activity", style = MaterialTheme.typography.titleMedium)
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

    if (showEditDialog) {
        EditProfileDialog(
            initialDisplayName = state.userProfile.displayName,
            initialUsername = state.userProfile.username,
            initialBio = state.userProfile.bio,
            onPickAvatar = {
                avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onPickBanner = {
                bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onResetImages = viewModel::resetProfileImages,
            onDismiss = { showEditDialog = false },
            onSave = { name, user, bio ->
                viewModel.updateProfile(name, user, bio)
                showEditDialog = false
            },
        )
    }
}

@Composable
private fun StatusCountBadge(label: String, count: Int, color: Color) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = "$label: $count",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
        )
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

@Composable
private fun EditProfileDialog(
    initialDisplayName: String,
    initialUsername: String,
    initialBio: String,
    onPickAvatar: () -> Unit,
    onPickBanner: () -> Unit,
    onResetImages: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    var displayName by remember { mutableStateOf(initialDisplayName) }
    var username by remember { mutableStateOf(initialUsername) }
    var bio by remember { mutableStateOf(initialBio) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    prefix = { Text("@") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Bio") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onPickAvatar,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Avatar")
                    }
                    OutlinedButton(
                        onClick = onPickBanner,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Banner")
                    }
                }
                TextButton(onClick = onResetImages) {
                    Text("Reset Avatar & Banner")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(displayName, username, bio) },
                shape = CircleShape,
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
