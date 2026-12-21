# Database & Offline Persistence

`RustyNekoDatabase` (Room v2, schema exported to `app/schemas/`) provides offline-first persistence across 11 tables:

- `anime` — Unified anime metadata with AniList, MAL, Kitsu, and resolved IMDb (`imdb_id`, `MIGRATION_2_3`) external IDs.
- `library_entries` — Personal tracking state, progress, rating, dates, notes, and `dirtyProviders`.
- `episode_progress` — Per-episode watch timestamps.
- `favourites` — Favourite anime IDs.
- `user_preferences` — Default providers, conflict policy, theme mode, artwork quality toggle.
- `connected_accounts` — Non-secret account metadata (tokens are stored separately in `EncryptedTokenVault`).
- `sync_history` — Audit log of sync runs and counts.
- `cached_artwork` — Resolved poster, banner, and alternative artwork selections.
- `sync_baselines` — Three-way sync fingerprints per provider & anime.
- `sync_conflicts` — Unresolved and resolved sync conflicts (`MIGRATION_1_2`).
- `library_tombstones` — Local deletion markers pending remote sync.
