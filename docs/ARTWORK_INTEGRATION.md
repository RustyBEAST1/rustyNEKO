# Artwork & BetterPoster Integration

**BetterPosters** is the primary poster provider throughout `rustyNEKO`, with automatic verified fallback to AniList, MyAnimeList, and Kitsu artwork when BetterPosters lacks a match or returns an error.

## Primary Poster Endpoint
`https://btttr.cc/poster-qa/imdb/poster-default/{imdb_id}.jpg`

## IMDb ID Resolution (`ImdbIdResolver`)
1. Checks stored Room `anime.imdb_id` (`MIGRATION_2_3`) and in-memory `PosterCache`.
2. Checks BetterPosters anime catalogs (`tmdb-today-anime`, `tmdb-coming-anime`) and `bp-search` + `/meta/{type}/{id}.json` (`links` `category == "imdb"`).
3. Falls back to Stremio Cinemeta (`v3-cinemeta.strem.io`) IMDb search validated by title, alternative titles, release year (±1), format, and Animation genre (`MIN_CONFIDENCE = 0.72`).

## Resolution & Fallback Flow (`BetterPosterImage`)
1. **Primary**: BetterPoster `poster-qa` URL for the resolved IMDb ID.
2. **Automatic Fallback**: If no confident IMDb ID exists or Coil reports an HTTP error (`onError`), `PosterCache` marks the failed URL and `BetterPosterImage` automatically switches to the verified AniList/MAL/Kitsu artwork.
3. **Placeholder**: `artwork_fallback.xml` when no verified artwork exists.
