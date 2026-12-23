package com.rustyneko.app.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rustyneko.app.BuildConfig
import com.rustyneko.app.domain.model.AccentPalette
import com.rustyneko.app.domain.model.ConflictPolicy
import com.rustyneko.app.domain.model.ExtendedThemeMode
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.ThemeMode
import com.rustyneko.app.ui.components.GlassPillChip
import com.rustyneko.app.ui.components.GlassSurface
import com.rustyneko.app.ui.components.RustyNekoWordmark
import com.rustyneko.app.ui.theme.AccentPreset
import com.rustyneko.app.ui.theme.liquidGlass

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.prepareRestoreFromUri(uri)
    }

    if (state.showKitsuLoginDialog) {
        KitsuSignInDialog(
            onDismiss = viewModel::dismissKitsuDialog,
            onConfirm = viewModel::signInKitsu,
        )
    }

    state.pendingRestoreSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = viewModel::cancelRestore,
            title = { Text("Restore Backup?") },
            text = {
                Text(
                    "Found $summary. Choose whether to overwrite matching local entries or only add missing items.",
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmRestore(overwriteExisting = true) }) {
                    Text("Restore & Overwrite")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = viewModel::cancelRestore) {
                        Text("Cancel")
                    }
                    TextButton(onClick = { viewModel.confirmRestore(overwriteExisting = false) }) {
                        Text("Merge Missing Only")
                    }
                }
            },
        )
    }

    if (state.showAniListCallbackDialog) {
        AniListRedirectDialog(
            onDismiss = viewModel::dismissAniListDialog,
            onConfirm = viewModel::completeAniListRedirect,
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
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
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
            }
        }

        state.statusMessage?.let { msg ->
            item {
                GlassSurface(modifier = Modifier.fillMaxWidth(), tint = MaterialTheme.colorScheme.primary) {
                    Text(text = msg, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Appearance Studio Entry
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Appearance Studio", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Themes, AMOLED, custom accents, Liquid Glass, typography, layout & live preview",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(onClick = onOpenAppearance, shape = CircleShape) {
                            Text("Customize")
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ExtendedThemeMode.entries.forEach { mode ->
                            GlassPillChip(
                                label = mode.label,
                                selected = state.extendedThemeMode == mode,
                                onClick = { viewModel.setExtendedThemeMode(mode) },
                            )
                        }
                    }

                    Text("Accent Colour", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AccentPalette.entries.forEach { palette ->
                            GlassPillChip(
                                label = palette.label,
                                selected = state.accentPalette == palette,
                                onClick = { viewModel.setAccentPalette(palette) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("High-Quality Artwork Only", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Prefer crisp posters & banners over low-res thumbnails",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.preferences.highQualityArtworkOnly,
                            onCheckedChange = viewModel::setHighQualityArtworkOnly,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show Anime Trailers", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Display trailer thumbnails and watch links on anime details",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.showTrailers,
                            onCheckedChange = viewModel::setShowTrailers,
                        )
                    }
                }
            }
        }

        // Connected Accounts
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Connected Accounts", style = MaterialTheme.typography.titleMedium)
                    Provider.entries.forEach { provider ->
                        val account = state.accounts[provider]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(provider.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = account?.username ?: "Not connected",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (account == null) {
                                Button(
                                    onClick = { viewModel.connectProvider(provider) },
                                    shape = CircleShape,
                                ) {
                                    Text("Connect")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { viewModel.disconnectProvider(provider) },
                                    shape = CircleShape,
                                ) {
                                    Text("Disconnect")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sync & Catalog Preferences
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Catalog & Synchronization", style = MaterialTheme.typography.titleMedium)
                    Text("Default Catalog Provider", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Provider.entries.forEach { provider ->
                            GlassPillChip(
                                label = provider.displayName,
                                selected = state.preferences.defaultCatalogProvider == provider,
                                onClick = { viewModel.setDefaultCatalogProvider(provider) },
                            )
                        }
                    }

                    Text("Conflict Policy", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ConflictPolicy.entries.forEach { policy ->
                            GlassPillChip(
                                label = policy.label,
                                selected = state.preferences.conflictPolicy == policy,
                                onClick = { viewModel.setConflictPolicy(policy) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Auto-sync on connect", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = state.preferences.autoSyncOnConnect,
                            onCheckedChange = viewModel::setAutoSyncOnConnect,
                        )
                    }
                }
            }
        }

        // Data & About
        item {
            GlassSurface(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Backup & Restore", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Automatic local backup", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Saves a local JSON snapshot in app storage.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.autoBackupEnabled,
                            onCheckedChange = viewModel::setAutoBackupEnabled,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("rustyneko-backup.json") },
                            shape = CircleShape,
                        ) {
                            Text("Export Backup")
                        }
                        OutlinedButton(
                            onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = CircleShape,
                        ) {
                            Text("Restore Backup")
                        }
                    }

                    Text("Data & About", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = viewModel::clearSearchHistory,
                        shape = CircleShape,
                    ) {
                        Text("Clear Search History")
                    }
                    RustyNekoWordmark(iconSize = 32.dp)
                    Text(
                        text = "rustyNEKO 2.0 • Version ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Your anime. Your journey.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AniListRedirectDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var callbackInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Complete AniList Sign-In") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "After authorizing in the browser, paste the redirected URL (or authorization code) here if it did not return automatically.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = callbackInput,
                    onValueChange = { callbackInput = it },
                    label = { Text("Redirect URL or Code") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(callbackInput) },
                enabled = callbackInput.isNotBlank(),
            ) {
                Text("Connect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun KitsuSignInDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect Kitsu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Sign in with your Kitsu email or username and password. Your password is never stored.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Email or Username") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(username, password) },
                enabled = username.isNotBlank() && password.isNotBlank(),
            ) {
                Text("Sign In")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
