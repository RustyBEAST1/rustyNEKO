# Release & APK Rules

- Never overwrite existing APKs or place multiple versions in one folder.
- Always export APKs into `releases/v<versionName>/rustyNEKO-<versionName>-<buildType>.apk`.
- If `releases/v<versionName>/` already contains that APK, bump `versionName` and `versionCode` in `app/build.gradle.kts` (or ask) before building.
