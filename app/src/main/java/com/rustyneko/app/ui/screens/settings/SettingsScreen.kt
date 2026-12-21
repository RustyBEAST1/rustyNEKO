package com.rustyneko.app.ui.screens.settings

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
import com.rustyneko.app.domain.model.ConflictPolicy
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

    if (state.showKitsuLoginDialog) {
        KitsuSignInDialog(
            onDismiss = viewModel::dismissKitsuDialog,
            onConfirm = viewModel::signInKitsu,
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            GlassPillChip(
                                label = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                selected = state.preferences.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                            )
                        }
                    }

                    Text("Accent Colour", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AccentPreset.entries.forEach { preset ->
                            GlassPillChip(
                                label = preset.label,
                                selected = state.accentPreset == preset,
                                onClick = { viewModel.setAccentPreset(preset) },
                                accentColor = preset.primaryDark,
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
                    Text("Data & About", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = viewModel::clearSearchHistory,
                        shape = CircleShape,
                    ) {
                        Text("Clear Search History")
                    }
                    RustyNekoWordmark()
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} • Your anime. Your journey.",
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
