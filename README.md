# DramaFlow

Android app for a free, ad-free (as built) short-video and short-drama catalog. Kotlin + Jetpack Compose + Media3 ExoPlayer + Room.

## Release

- v0.1.0 preview: https://github.com/eq67137/drama-flow-android/releases/tag/v0.1.0
- APK SHA-256: `1c8ed8871460c05ec3f11b52d0d8f5f0687fb79b5f66100e1ee5e0b5f49092c4`

## Current build

- `app-release-signed.apk` — release-signed, minSdk 24, targetSdk 34
- `app-debug.apk` — debug build
- Catalog: `app/src/main/assets/catalog.json` (2 openly licensed Blender clips)
- App ID: `com.dramaflow.app`

## What works in this build

- Five tabs: Home, AI Shorts, Short Dramas, Discover, Library.
- Remote catalog fetch (falls back to the bundled JSON). Point `REMOTE` in `data/Models.kt` at your hosted `catalog.json`.
- ExoPlayer playback, next-title handoff, 5-second progress saves.
- Favorites and continue-watching in Room.
- Search and genre filtering in Discover.
- Every catalog entry carries source, license, license URL, verification status and AI-generated flag.

## What is not in this build

- **No AI-generated or short-drama catalog.** The seed titles are openly licensed Blender animations. The AI Shorts and Short Dramas tabs are intentionally empty until verified titles exist; the app does not fabricate content.
- Local file playback (device storage) is not wired up yet.
- No hosted catalog/update service is deployed, so the remote URL currently falls back to the bundled file.
- Runtime UI was not visually verified: the Android emulator hit a System UI ANR, so only install/launch and build are confirmed.

## Build

```bat
gradle assembleDebug
gradle assembleRelease
```

Toolchain already on this PC: JDK 17 (`AndroidTools\jdk-17.0.20.1+1`), Gradle 8.7, Android SDK 34, build-tools 34.0.0.

Release signing uses `dramaflow-release.jks` and `keystore.properties`. Keep the keystore safe — losing it means you cannot update the published app under the same signature.

## Catalog schema

Each item: `id, title, description, type (AI_SHORT|DRAMA|FILM), genre, language, aiGenerated, source, license, licenseUrl, verification (UNVERIFIED|...|CREATIVE_COMMONS_VERIFIED|...), durationSec, thumbnail, streams[{url,quality,format}]`.

Add items only after checking the source's streaming/embedding terms. Do not proxy, rehost or bypass DRM.
