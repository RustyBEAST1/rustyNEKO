# Project Status

## Completed Phases
- **Phase 1 — Project Audit**: Audited `DEP1/rustyNEKO`, SDK 36, Gradle 8.14.3, Room v2, and domain contracts.
- **Phase 2 — Design System**: Built Liquid Glass system (`LiquidGlass.kt`), Material 3 Expressive typography/shapes/colors, `AccentPreset`, `RustyNekoEmblem`, and `AtmosphereExtractor`.
- **Phase 3 — Core Application**: Built `RustyNekoApplication`, `MainActivity`, Hilt DI modules, Navigation Compose shell, and all 8 screens (Home, Discover, Search, Anime Details, My Library, Statistics, Profile, Settings).
- **Phase 4 — AniList**: Wired `AniListRemoteDataSource` + OAuth Implicit Grant.
- **Phase 5 — Tracking**: Implemented `LibraryRepositoryImpl` & `AnimeRepositoryImpl` backed by Room.
- **Phase 6 — Artwork**: Implemented `ArtworkRepositoryImpl`, `BetterPosterProvider` (`community.betterposters`), `ArtworkResolver`, and `AtmosphereExtractor`.
- **Phase 7 — MAL & Kitsu**: Implemented `MalApi`/`MalMapper`/`MalRemoteDataSource` (PKCE) and `KitsuApi`/`KitsuMapper`/`KitsuRemoteDataSource` (JSON:API).
- **Phase 8 — Synchronization**: Implemented `SyncRepositoryImpl` with `SyncPlanner`, baselines, tombstones, and conflict resolution.
- **Phase 9 — Polish**: Added shimmer loading states, empty/error states, animated atmosphere transitions, and artwork source attribution.
- **Phase 10 — QA & Delivery**: Added unit test suite (including `BetterPosterProviderTest` and `AppearanceSettingsTest`), documentation, and versioned APK export (`releases/v0.1.0/`).
- **Phase 11 — Lazy Loading, Skeletons & Deep Appearance**: Implemented centralized `DesignSystem` + `AppearanceSettings` (AMOLED, 8 accent palettes + custom RGB, Liquid Glass controls, typography/layout/nav/home customization, Live Preview, undo/reset), 9-component Skeleton Loading System with reduced-motion support, Coil memory/disk caching, and scroll prefetch pagination.
- **Phase 12 — Invisible BetterPoster Default, Motion & Simplified Appearance**: Made BetterPosters the default thumbnail source with catalog indexing (`tmdb-today-anime`, `tmdb-coming-anime`) and 100% invisible fallback, added `NavHost` screen transitions and `pressScale` micro-interactions, and refactored `AppearanceScreen` into 4 main categories (Theme, Colour, Style presets, Layout) plus a collapsed-by-default Advanced section.
- **Phase 13 — Strict Exclusive BetterPoster-Only Policy & v0.2.0**: Enforced `https://btttr.cc/poster-qa/imdb/poster-default/{imdb_id}.jpg` as the sole poster URL across all screens, added `ImdbIdResolver` + `PosterCache` + `PosterResolver` + `BetterPosterRepository` + `BetterPosterImage`, added Room `MIGRATION_2_3` (`anime.imdb_id`), stripped AniList/MAL/Kitsu poster URLs from mappers, configured local `ANILIST_CLIENT_ID`/`ANILIST_CLIENT_SECRET`/`MAL_CLIENT_ID` support, and bumped to `v0.2.0` (`versionCode = 2`).
