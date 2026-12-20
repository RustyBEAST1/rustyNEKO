# Testing

Unit tests are located under `app/src/test/java/com/rustyneko/app/`:
- `domain/sync/SyncPlannerTest.kt` — Three-way sync planning, conflict detection, and cross-provider `AnimeMatcher`.
- `domain/artwork/ArtworkResolverTest.kt` — URL validation, poster/banner resolution, fallback handling.
- `data/remote/MappersTest.kt` — AniList, MAL, and Kitsu JSON payload mapping.
- `data/remote/RemoteDataSourcesTest.kt` — `MockWebServer` integration tests for HTTP requests and rate-limit error handling.
- `ui/theme/AtmosphereExtractorTest.kt` — Robolectric bitmap dominant color extraction.

Run all unit tests with:
```powershell
.\gradlew.bat :app:testDebugUnitTest
```
