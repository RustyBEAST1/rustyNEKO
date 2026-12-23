# Contributing to rustyNEKO

Thank you for your interest in **rustyNEKO**!

## Development Setup
1. Clone the repository:
   ```bash
   git clone https://github.com/RustyBEAST1/rustyNEKO.git
   ```
2. Open the project in Android Studio (JDK 17+, Android SDK 36).
3. *(Optional)* Copy `secrets.properties.example` to `secrets.properties` and add your AniList / MyAnimeList / Kitsu OAuth credentials if testing account sync.
4. Build and run unit tests:
   ```powershell
   .\gradlew.bat :app:testDebugUnitTest
   .\gradlew.bat :app:assembleDebug
   ```

## Guidelines
- Keep **BetterPoster** as the exclusive displayed poster artwork source.
- Preserve offline-first Room data and existing AniList/MAL/Kitsu sync flows.
- Follow the centralized Material 3 Expressive + Liquid Glass design system in `ui/theme/`.
- Run `:app:testDebugUnitTest` before opening a pull request.
