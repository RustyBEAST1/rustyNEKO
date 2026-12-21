# API Integration

`rustyNEKO` integrates anime metadata, tracking, and synchronization providers independently of artwork display:

| Provider | Role | Protocol | Poster Display |
|---|---|---|---|
| **AniList** | Metadata, Search, Discovery, User Lists, OAuth | GraphQL (`https://graphql.anilist.co/`) | Prohibited (metadata only) |
| **MyAnimeList** | Metadata, Search, Rankings, Seasonal, User Lists, OAuth PKCE | REST v2 (`https://api.myanimelist.net/v2/`) | Prohibited (metadata only) |
| **Kitsu** | Metadata, Search, Categories, User Library | JSON:API (`https://kitsu.io/api/edge/`) | Prohibited (metadata only) |
| **BetterPosters** | Exclusive Poster Source & IMDb ID Lookup | Stremio Addon + `poster-qa/imdb/poster-default/{imdb_id}.jpg` | Exclusive source |

## Local Credentials (`local.properties` / Environment Variables)
Configured in `app/build.gradle.kts` (`local.properties` is in `.gitignore`; secrets are never committed or logged):
- `ANILIST_CLIENT_ID`, `ANILIST_CLIENT_SECRET`, `ANILIST_REDIRECT_URI` (default: `https://github.com/RustyBEAST1/rustyNEKO`)
- `MAL_CLIENT_ID`, `MAL_REDIRECT_URI` (default: `rustyneko://mal-callback`)
