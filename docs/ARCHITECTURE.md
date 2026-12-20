# Architecture

`rustyNEKO` follows **MVVM + Clean Architecture** organized into layered packages inside `:app`:

- `core/` — `AppResult`, `AppError`, `ProviderException`, and user-facing error mapping.
- `domain/` — Pure Kotlin models (`Anime`, `LibraryEntry`, `Provider`, `SyncConflict`), repository interfaces, `ArtworkResolver`, `SyncPlanner`, `AnimeMatcher`, and use cases.
- `data/` —
  - `local/` — Room database (`RustyNekoDatabase` v2), DAOs, entities, mappers, and `EncryptedTokenVault` (AES-256-GCM via AndroidKeyStore + DataStore).
  - `remote/` — `AniListRemoteDataSource` (GraphQL), `MalRemoteDataSource` (REST v2), `KitsuRemoteDataSource` (JSON:API), and shared `NetworkSupport`.
  - `repository/` — `AnimeRepositoryImpl`, `LibraryRepositoryImpl`, `ArtworkRepositoryImpl`, `PreferencesRepositoryImpl`, `AuthRepositoryImpl`, `SyncRepositoryImpl`.
- `di/` — Hilt modules (`DatabaseModule`, `NetworkModule`, `BindingsModule`, `DomainModule`).
- `ui/` — Liquid Glass theme & `AtmosphereExtractor`, reusable components, Navigation Compose shell, and feature screens (`home`, `discover`, `search`, `details`, `library`, `statistics`, `profile`, `settings`).
