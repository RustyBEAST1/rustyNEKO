# Loading, Skeletons & Image Caching

## Skeleton Loading System (`ui/components/Skeletons.kt`)
All major screens render layout-matched skeletons during initial/pagination loading instead of generic spinners:
- `AnimePosterSkeleton`, `AnimeCardSkeleton`, `BannerSkeleton`
- `HomeScreenSkeleton`, `AnimeDetailSkeleton`, `LibraryGridSkeleton`, `SearchResultSkeleton`, `ProfileSkeleton`, `StatisticsSkeleton`

Skeletons use subtle accent-tinted shimmer and automatically switch to a static fill when Android reduced-motion (`ValueAnimator.areAnimatorsEnabled() == false`) is active.

## Coil Image Caching (`RustyNekoApplication.kt`)
- Configured `ImageLoaderFactory` with:
  - Memory cache: `20%` of available app memory.
  - Disk cache: `150 MB` at `cacheDir/coil_artwork_cache`.
  - Crossfade transitions and bounded request sizing (`480x720` for poster cards) to prevent memory bloat.

## Lazy Loading & Pagination
- `DiscoverScreen` uses `rememberLazyGridState()` with `derivedStateOf` prefetching (`lastVisible >= total - 4`) to incrementally load the next page.
- `DiscoverViewModel` and `SearchViewModel` cancel in-flight jobs on rapid filter/query changes and deduplicate active page requests.
- `LazyColumn`, `LazyRow`, and `LazyVerticalGrid` items declare stable `key` and `contentType` values to minimize recomposition.
