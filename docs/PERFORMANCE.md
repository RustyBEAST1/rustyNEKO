# Performance

- **Off-Main-Thread Processing**: Dominant color extraction (`AtmosphereExtractor`) runs on `Dispatchers.Default` with `48x48` downsampling and `LruCache`. Artwork resolution and Room queries run off the main thread.
- **Compose Recomposition**: Stable `@Immutable` state models (`AppearanceSettings`, `AppSpacing`, `AppDimensions`), `key` + `contentType` on all lazy lists/grids, and `derivedStateOf` for scroll prefetching.
- **Low-End Device Support**: `GlassIntensity.SIMPLIFIED` disables extra gradient/shadow passes, and `AppMotion` disables shimmer/tween durations when system animations are off.
- **Memory & Network Efficiency**: Bounded Coil memory/disk caches, Room-first artwork caching (`CachedArtworkDao`), and negative caching in `BetterPosterProvider`.
