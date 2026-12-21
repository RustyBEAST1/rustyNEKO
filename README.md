# rustyNEKO

**Your anime. Your journey.**

`rustyNEKO` is a native Android anime tracking application built with Kotlin, Jetpack Compose, Material 3 Expressive, and a custom Liquid Glass design system. It integrates **AniList**, **MyAnimeList**, and **Kitsu** behind a unified domain model and offline-first Room database.

## Features
- **Liquid Glass + Material 3 Expressive UI**: Translucent glass surfaces, specular edge highlights, dark/light/AMOLED modes, Appearance Studio, and customizable accent palettes.
- **Exclusive BetterPoster Artwork**: Uses BetterPoster (`https://btttr.cc/poster-qa/imdb/poster-default/{imdb_id}.jpg`) with automatic IMDb ID resolution and Room caching.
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
