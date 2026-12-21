# Appearance Customization

`AppearanceSettings` (`domain/model/AppearanceSettings.kt`) is persisted in DataStore (`PreferencesRepositoryImpl`) and exposed as a `StateFlow<AppearanceSettings>` so every change applies immediately without restarting the app.

## Four Main Categories (`AppearanceScreen.kt`)
1. **Theme**: Dark, Light, System Default, AMOLED Black (`#000000` true black).
2. **Colour**: Crimson, Violet, Azure, Emerald, Amber, Rose, Monochrome, and Custom (swatches + RGB sliders).
3. **Style**:
   - **Minimal**: Clean flat surfaces, `SIMPLIFIED` glass, `SOLID` background, `14dp` radius.
   - **Liquid Glass**: Translucent depth, specular highlights, `SUBTLE_TINT` background, `20dp` radius.
   - **Cinematic**: Rich ambient artwork glow, `RICH` glass, `24dp` radius.
4. **Layout**: Compact, Comfortable, Spacious density + Poster Size (`Compact`, `Medium`, `Large`).

## Expandable Advanced Section (Collapsed by Default)
- **Glass & Surfaces**: Glass intensity, opacity, corner radius, border highlights, depth shadows.
- **Background & Motion**: Background style, tint strength, detail artwork ambience, animation intensity (`Reduced`, `Balanced`, `Fluid`), reduced-motion toggle.
- **Typography & Grid**: Font scale (`85%`–`125%`), font weight presets, grid columns (`Auto`, `2`, `3`, `4`), poster aspect ratio (`2:3`, `3:4`, `5:7`).
- **Navigation & Home**: Navigation bar style (`Floating Pill`, `Docked Bar`, `Compact`), label visibility, and reorderable/toggleable Home sections.

## Live Preview & Recovery
- Live Preview card at the top of Appearance Studio updates in real time.
- Includes **Restore Defaults** and **Restore Previous** actions.
