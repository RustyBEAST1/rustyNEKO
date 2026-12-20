# Authentication & Security

Tokens are encrypted using **AES-256-GCM** via `AndroidKeyStoreTokenCipher` and persisted in DataStore (`EncryptedTokenVault`). Passwords are never stored.

## Provider Setup
1. **AniList**:
   - Create an API client at https://anilist.co/settings/developer
   - Set Redirect URL to `rustyneko://anilist-callback`
   - Add `RUSTYNEKO_ANILIST_CLIENT_ID=<your-id>` to `gradle.properties` or environment variables.
2. **MyAnimeList**:
   - Create an API client at https://myanimelist.net/apiconfig
   - Set App Redirect URL to `rustyneko://mal-callback`
   - Add `RUSTYNEKO_MAL_CLIENT_ID=<your-id>` to `gradle.properties` or environment variables.
3. **Kitsu**:
   - Uses OAuth 2.0 Password Grant (`https://kitsu.io/api/oauth/token`) directly from the Settings dialog.
   - `RUSTYNEKO_KITSU_CLIENT_ID` and `RUSTYNEKO_KITSU_CLIENT_SECRET` are optional.
