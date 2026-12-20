# API Integration

`rustyNEKO` abstracts all external anime providers behind `ProviderDataSource` and `RemoteLibraryDataSource` so UI and domain layers remain provider-agnostic.

| Provider | Protocol | Catalog | User Auth | List Sync | Favourites |
|---|---|---|---|---|---|
| **AniList** | GraphQL (`https://graphql.anilist.co/`) | Yes | OAuth 2.0 Implicit | Yes | Yes |
| **MyAnimeList** | REST v2 (`https://api.myanimelist.net/v2/`) | Requires Client ID | OAuth 2.0 PKCE | Yes | No |
| **Kitsu** | JSON:API (`https://kitsu.io/api/edge/`) | Yes | OAuth Password Grant | Yes | No |

All HTTP errors, rate limits (`429` with `Retry-After`), and parse failures are mapped into `AppError` via `NetworkSupport.apiCall`.
