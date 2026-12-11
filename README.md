# Apex

A local-first streaming client foundation built around a shared Rust core and a native Android interface for phones and Android TV.

> **Status: early development.** Apex now includes Stremio-oriented Rust manifest/catalog/metadata/stream/subtitle models, a typed Rust add-on client, an Android JNI bridge, catalog browsing, metadata lookup, direct HTTPS stream selection, Media3 playback, and external subtitle selection. It is not yet a complete Stremio replacement: custom add-on authentication/configuration, catalog extra-property filters, torrent/peer-to-peer playback, alternative stream identifiers, DRM, and broad device testing remain unfinished.

## Product direction

- **No sign-in or account system.** Apex is designed to work locally without registration.
- Rust domain core shared across platforms.
- Stremio-compatible add-on manifest and resource protocol: `catalog`, `meta`, `stream`, and `subtitles`.
- Multiple locally installed community add-ons.
- Android phone and Android TV interface foundations.
- Android Media3 playback for direct HTTPS media URLs, with selectable external subtitle tracks.

## Compatibility

Apex aims for broad compatibility with add-ons that follow the documented Stremio HTTP add-on protocol. No client can honestly guarantee every community add-on: some depend on custom authentication, cookies, proprietary APIs, unsupported transports, external apps, or DRM. The current Android player handles direct HTTPS streams; torrent, peer-to-peer, YouTube-ID, external-app, and DRM playback are not implemented. Add-ons with required catalog extra properties need additional filter UI and route support. Use only add-ons and streams you are authorized to access.

## Repository layout

- `crates/apex-core`: shared manifest, catalog, metadata, stream, and subtitle models.
- `crates/apex-addon-engine`: manifest discovery, capability checks, and typed HTTP resource requests.
- `crates/apex-android-bridge`: JNI functions that expose Rust manifest validation and resource URL construction to Kotlin.
- `apps/android`: Compose interface, local add-on manager, catalogs, and Media3 playback.
- `docs`: architecture and compatibility notes.

## Build Rust

Requirements: Rust stable.

```sh
cargo test --workspace
cargo build --workspace
```

## Build Android on Windows

Install Android Studio with the Android SDK and NDK, plus Rust stable. From PowerShell in the repository root:

```powershell
.\scripts\build-android-rust.ps1
```

Then open `apps/android` in Android Studio and run the app. The script builds ARM64 and x86_64 JNI libraries into the app's `jniLibs` folder. The Rust bridge is used by the Android app for manifest validation and canonical resource URL generation.

GitHub Actions builds the Rust workspace and a debug Android APK. Download the APK from the workflow run's Artifacts section after a successful run.

## Security

Treat add-on URLs and returned stream URLs as untrusted input. Android currently requires HTTPS for add-ons, media, and external subtitles. Never disable TLS verification or log add-on secrets. Add-ons can observe requests made to their servers.

## License

This project is currently unlicensed. Add a license before distributing binaries.
