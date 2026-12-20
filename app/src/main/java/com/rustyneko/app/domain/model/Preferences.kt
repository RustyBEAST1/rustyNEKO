package com.rustyneko.app.domain.model

enum class ConflictPolicy(val label: String, val description: String) {
    ASK("Ask me", "Pause and queue conflicts for manual resolution. Nothing is overwritten automatically."),
    PREFER_LOCAL("Keep rustyNEKO changes", "Local edits and deletions win conflicts."),
    PREFER_REMOTE("Keep provider changes", "Remote edits and deletions win conflicts."),
    NEWEST_WINS("Newest change wins", "Compare local edit time with the provider's updated timestamp."),
    PROVIDER_PRIORITY("Use provider priority", "The higher-priority source wins; direct local edits rank first."),
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class UserPreferences(
    val defaultCatalogProvider: Provider = Provider.ANILIST,
    val defaultLibraryProvider: Provider = Provider.ANILIST,
    val conflictPolicy: ConflictPolicy = ConflictPolicy.ASK,
    /** Highest priority first. Used only when conflictPolicy is PROVIDER_PRIORITY. */
    val providerPriority: List<Provider> = listOf(Provider.ANILIST, Provider.MYANIMELIST, Provider.KITSU),
    val autoSyncOnConnect: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val highQualityArtworkOnly: Boolean = true,
    val updatedAt: Long = 0L,
)