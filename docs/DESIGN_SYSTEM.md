# Design System

## Liquid Glass
Implemented in `ui/theme/LiquidGlass.kt` using Compose-native rendering (`Modifier.liquidGlass`):
- Translucent surface fills (`surfaceFill`, `elevatedFill`) with ambient accent tinting.
- Specular top-edge reflection highlight and diagonal gradient border.
- Soft elevation shadows without expensive per-frame `RenderEffect` blurs.

## Dynamic Anime Atmosphere
Implemented in `ui/theme/Atmosphere.kt`:
- `AtmosphereExtractor` downsamples artwork off the main thread (`Dispatchers.Default`), quantizes pixels into 5-bit RGB buckets, scores saturated mid-luminance colors, and caches results in an `LruCache`.
- `animateAnimeAtmosphere` smoothly transitions `dominant`, `accent`, `ambientGlow`, `surfaceTint`, and contrast-aware `onAccent` colors.
