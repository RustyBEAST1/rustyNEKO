# rustyNEKO

<p align="center">
  <img src="docs/assets/rustyneko-logo.jpg" alt="rustyNEKO Logo" width="110" />
</p>

![rustyNEKO Showcase](docs/assets/rustyneko-showcase.jpg)

## App Screenshots
![rustyNEKO App Screenshots](docs/assets/rustyneko-screenshots.jpg)

**Your anime. Your journey.**

`rustyNEKO` is a native Android anime tracking application built with Kotlin, Jetpack Compose, Material 3 Expressive, and a custom Liquid Glass design system. It integrates **AniList**, **MyAnimeList**, and **Kitsu** behind a unified domain model and offline-first Room database.

## Features
- **Liquid Glass + Material 3 Expressive UI**: Translucent glass surfaces, specular edge highlights, dark/light/AMOLED modes, Appearance Studio, floating navigation bar, and customizable accent palettes.
- **Redesigned Discover Hub**: Prominent debounced search, featured spotlight, curated deduplicated rails (Trending, Currently Airing, Popular, Top Rated, This Season, Upcoming), visual genre explorer, personalized recommendations, and **Anime Roulette**.
- **Exclusive BetterPoster Artwork**: Uses BetterPoster (`https://btttr.cc/poster-qa/imdb/poster-default/{imdb_id}.jpg`) with automatic IMDb ID resolution, Room caching, and clean text-based title placeholders.
- **Dynamic Anime Atmosphere**: Extracts dominant colors from anime artwork off the main thread and smoothly adapts screen accents and ambient lighting.
- **Customizable Profile & Library**: Custom avatar, banner, bio, watch time estimates, status breakdown, favourite genres, grid/list library layouts, and bulk library actions.
- **Journal, Collections, Calendar & Achievements**: Personal anime journal entries, custom collections, airing release calendar, and milestone achievements.
- **Home Screen Widgets & Backup**: Four native Android home screen widgets and SHA-256 verified JSON backup & restore.
- **Cross-Platform Sync**: Bidirectional synchronization with three-way baseline diffing, tombstone deletion tracking, and user-controlled conflict resolution.

## Build & Run
```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```
