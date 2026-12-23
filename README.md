<div align="center">

<img src="docs/assets/rustyneko-logo.jpg" alt="rustyNEKO Logo" width="116" />

# rustyNEKO

**Your anime. Your journey.**

*A native Android anime tracker built with Kotlin, Jetpack Compose, Material 3 Expressive, and a Liquid Glass interface.*

[![Latest Release](https://img.shields.io/badge/Release-v2.1.1-FF5A79?style=for-the-badge&logo=android&logoColor=white)](https://github.com/RustyBEAST1/rustyNEKO/releases/tag/v2.1.1)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Min SDK](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=for-the-badge&logo=android&logoColor=black)](https://developer.android.com)

[Download APK](#-download--install) • [Screenshots](#-screenshots) • [Features](#-features) • [Architecture](#-architecture) • [Docs](#-documentation)

<br />

<img src="docs/assets/rustyneko-showcase.jpg" alt="rustyNEKO Hero Showcase" width="100%" />

</div>

---

## 📱 Screenshots

<div align="center">
  <img src="docs/assets/rustyneko-screenshots.jpg" alt="rustyNEKO Discover, Anime Details, and Profile Screens" width="100%" />
</div>

> **Discover Hub • Anime Details with Dynamic Atmosphere • Customizable Profile & Library**

---

## ✨ Features

<div align="center">
  <img src="docs/assets/rustyneko-features.jpg" alt="rustyNEKO Feature Showcase" width="100%" />
</div>

<br />

| Area | What You Get |
| :--- | :--- |
| **🧭 Discover Hub** | Debounced multi-provider search, Featured Spotlight, deduplicated rails (*Trending*, *Currently Airing*, *Popular*, *Top Rated*, *This Season*, *Upcoming*), visual genre explorer, personalized picks, and **Anime Roulette**. |
| **🎨 Liquid Glass & Appearance** | Translucent floating surfaces, specular edge highlights, **Dark / Light / System / AMOLED** modes, 7 accent palettes + custom color picker, layout density, and **Appearance Studio** live preview. |
| **🖼️ BetterPoster + Dynamic Atmosphere** | Exclusive **BetterPoster** artwork with IMDb ID resolution, Room caching, clean title placeholders, and off-main-thread dominant color extraction for each anime's detail screen. |
| **👤 Custom Profile & Library** | Custom avatar, banner, bio, watch time estimates, status breakdown, favourite genres, animated Grid/List library layouts, and bulk status/remove actions. |
| **📓 Journal, Calendar & Milestones** | Personal anime journal (reviews, private notes, favourite characters & moments), airing release calendar, custom collections, and 7 trackable milestone achievements. |
| **📲 Home Widgets & Backup** | 4 native Android home screen widgets (*Watching*, *Progress*, *Next Airing*, *Rotating Poster*) plus SHA-256 verified JSON backup & restore. |
| **🔄 Multi-Provider Sync** | Connect **AniList**, **MyAnimeList**, and **Kitsu** with OAuth/PKCE, three-way baseline diffing, tombstone deletions, and manual conflict resolution. |

---

## 🏗️ Architecture

<div align="center">
  <img src="docs/assets/rustyneko-architecture.jpg" alt="rustyNEKO Architecture Diagram" width="100%" />
</div>

<details>
<summary><b>View Technical Stack & Module Breakdown</b></summary>

- **UI Layer**: Jetpack Compose, Material 3 Expressive, Navigation Compose, Coil `2.7.0`, custom `ModifierNodeElement` Liquid Glass rendering.
- **State & DI**: MVVM + Clean Architecture, Hilt `2.56.2`, Kotlin Coroutines & `Flow`.
- **Persistence**: Room `2.7.2` (offline-first database, schema `v6` with non-destructive migrations) + DataStore Preferences.
- **Networking**: Retrofit `2.11.0`, OkHttp `4.12.0`, Kotlin Serialization `1.8.1` for AniList GraphQL, MyAnimeList v2, Kitsu JSON:API, and BetterPoster.

</details>

---

## 📦 Download & Install

1. Download the latest APK from **[GitHub Releases (v2.1.1)](https://github.com/RustyBEAST1/rustyNEKO/releases/tag/v2.1.1)** (`rustyNEKO-2.1.1-debug.apk`).
2. Open the `.apk` on your Android device (Android 8.0 / API 26 or higher) and allow installation from your browser/file manager if prompted.
3. Launch **rustyNEKO** — you can track offline immediately or connect **AniList**, **MyAnimeList**, or **Kitsu** in **Settings**.

<details>
<summary><b>Build from Source (Android Studio / Gradle)</b></summary>

```powershell
git clone https://github.com/RustyBEAST1/rustyNEKO.git
cd rustyNEKO

# Optional: copy secrets.properties.example -> secrets.properties for local OAuth keys
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```

</details>

---

## 📚 Documentation

| Guide | Description |
| :--- | :--- |
| [Architecture](docs/ARCHITECTURE.md) | Clean Architecture layers, DI, and module structure |
| [Design System](docs/DESIGN_SYSTEM.md) | Liquid Glass tokens, typography, shapes, and motion |
| [Appearance Customization](docs/APPEARANCE_CUSTOMIZATION.md) | Theme modes, accent palettes, layout density, and live preview |
| [Artwork Integration](docs/ARTWORK_INTEGRATION.md) | BetterPoster pipeline, IMDb resolution, and Room caching |
| [API Integration](docs/API_INTEGRATION.md) | AniList GraphQL, MyAnimeList v2, and Kitsu clients |
| [Authentication](docs/AUTHENTICATION.md) | OAuth / PKCE callback handling and secure token storage |
| [Database](docs/DATABASE.md) | Room schema, entities, DAOs, and migrations |
| [Loading & Caching](docs/LOADING_AND_CACHING.md) | Lazy loading, Coil caching, and skeleton placeholders |
| [Performance](docs/PERFORMANCE.md) | Recomposition, frame pacing, and scroll optimizations |
| [UI Components](docs/UI_COMPONENTS.md) | Reusable glass cards, poster cards, and skeletons |
| [Testing](docs/TESTING.md) | Unit test suites and verification guide |
| [Project Status](docs/PROJECT_STATUS.md) | Milestone history and release notes |

---

<div align="center">
  <sub>Built with ❤️ in Kotlin & Jetpack Compose • <a href="CONTRIBUTING.md">Contributing</a> • <a href="https://github.com/RustyBEAST1/rustyNEKO/issues">Report an Issue</a></sub>
</div>
