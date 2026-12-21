# Design System

`rustyNEKO` uses a centralized, token-driven design system in `ui/theme/`:

- **`RustyNekoTheme`** (`Theme.kt`): Single root theme provider consuming `AppearanceSettings` via `CompositionLocalProvider` (`LocalAppearanceSettings`, `LocalAppSpacing`, `LocalAppDimensions`, `LocalLiquidGlass`).
- **`AppColors`** (`DesignSystem.kt` & `Color.kt`): Dark, Light, and true `#000000` AMOLED Black surfaces paired with 8 accent palettes (including custom ARGB).
- **`AppTypography`** (`DesignSystem.kt`): Dynamic font scaling (`0.85x`–`1.25x`), font weight presets (`LIGHT`–`BOLD`), and density-aware line heights.
- **`AppShapes` & `AppDimensions`** (`DesignSystem.kt`): Configurable corner radius (`8dp`–`28dp`), poster sizes, aspect ratios, and hero dimensions.
- **`AppMotion`** (`DesignSystem.kt`): Animation helpers respecting Android reduced-motion (`ValueAnimator.areAnimatorsEnabled()`).
- **`LiquidGlass`** (`LiquidGlass.kt`): Compose-native translucent surfaces with specular top-edge highlights, depth shadows, and a `SIMPLIFIED` mode for lower-end devices.
- **`AtmosphereExtractor`** (`Atmosphere.kt`): Off-main-thread dominant color extraction with `LruCache` and smooth animated transitions.
