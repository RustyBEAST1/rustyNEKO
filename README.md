# rustyNEKO

**Your anime. Your journey.**

`rustyNEKO` is a native Android anime tracking application built with Kotlin, Jetpack Compose, Material 3 Expressive, and a custom Liquid Glass design system. It integrates **AniList**, **MyAnimeList**, and **Kitsu** behind a unified domain model and offline-first Room database.

## Features
- **Liquid Glass + Material 3 Expressive UI**: Translucent glass surfaces, specular edge highlights, dark/light modes, and customizable accent presets.
- **Dynamic Anime Atmosphere**: Extracts dominant colors from anime artwork off the main thread and smoothly adapts screen accents and ambient lighting.
- **Multi-Provider Catalog**: Browse trending, popular, seasonal, and search results across AniList (GraphQL), MyAnimeList (API v2), and Kitsu (JSON:API).
- **Offline-First Library Tracking**: Track Watching, Completed, Planning, On Hold, and Dropped entries with episode progress, personal ratings, dates, notes, and favourites.
- **Cross-Platform Sync**: Bidirectional synchronization with three-way baseline diffing, tombstone deletion tracking, and user-controlled conflict resolution.
- **Statistics & Profile**: Watch time estimates, genre breakdown, monthly activity, connected accounts, and sync history.

## Build & Run
```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

### Optional OAuth Credentials
Catalog browsing (search, trending, popular, seasonal, details) on AniList and Kitsu works without credentials. To enable account login or MAL catalog requests, configure your client IDs in `gradle.properties` or environment variables:
- `RUSTYNEKO_ANILIST_CLIENT_ID` (redirect URI: `rustyneko://anilist-callback`)
- `RUSTYNEKO_MAL_CLIENT_ID` (redirect URI: `rustyneko://mal-callback`)
- `RUSTYNEKO_KITSU_CLIENT_ID` / `RUSTYNEKO_KITSU_CLIENT_SECRET` (optional for Kitsu password grant)

See [docs/AUTHENTICATION.md](docs/AUTHENTICATION.md) for full setup instructions.
