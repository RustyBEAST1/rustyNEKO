# Exclusive BetterPoster Artwork Policy

**BetterPosters** is the exclusive source of all anime posters, covers, and thumbnails across `rustyNEKO`.

## Exclusive Endpoint
`https://btttr.cc/poster-qa/imdb/poster-default/{imdb_id}.jpg`

- AniList, MyAnimeList, Kitsu, and TMDB image URLs are **never** displayed anywhere in the application.
- `AniListMapper`, `MalMapper`, and `KitsuMapper` strip all provider image URLs (`null`), and `BetterPosterUrl.sanitized(...)` enforces the exclusive URL pattern even for legacy database rows.
- When an IMDb ID cannot be resolved or BetterPoster fails, the app displays the local fallback placeholder (`artwork_fallback.xml`) without falling back to any other poster provider.

## Centralized Architecture (`data/artwork/`)
- `PosterModels.kt` — `BetterPosterUrl` validator/builder and `PosterResolution`.
- `PosterCache.kt` — In-memory cache + Room `anime.imdb_id` persistence (`MIGRATION_2_3`).
- `ImdbIdResolver.kt` — Resolves verified `tt...` IMDb IDs using stored Room metadata, BetterPosters anime catalogs (`tmdb-today-anime`, `tmdb-coming-anime`), `bp-search`, and `/meta/{type}/{id}.json` (`links` `category == "imdb"`), validated by normalized title, alternative titles, release year, and format.
- `BetterPosterProvider.kt` — Builds exclusive `poster-qa` URLs from resolved IMDb IDs.
- `PosterResolver.kt` & `BetterPosterRepository.kt` — Single source of truth with per-anime in-flight request deduplication.
- `BetterPosterImage` (`GlassComponents.kt`) — Shared Compose component used by Home, Discover, Search, Library, Profile Favourites, and Anime Details.
