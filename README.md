# Apex

A cross-platform streaming client foundation built around a Rust core and a native Android interface for phones and Android TV.

> **Status: early development.** The Android shell now has a local add-on manager that fetches HTTPS manifests and persists installed add-on entries on-device. The Rust add-on client validates declared resource capabilities and safely encodes request path segments. This is still not a finished Stremio replacement: account authentication/sync, catalog browsing, Rust-to-Android integration, playback, and subtitle selection remain planned work.

## Goals

- Rust domain core shared across platforms.
- Stremio-compatible add-on manifest and resource protocol (`catalog`, `meta`, `stream`, and `subtitles`).
- Multiple user-installed add-ons, configurable base URLs, and support for add-on authentication headers where an add-on's protocol permits them.
- Android phone and Android TV interfaces, with remote/keyboard navigation.
- Clear separation between metadata, catalogs, streams, subtitles, and playback.

## Compatibility promise

Apex aims for broad compatibility with add-ons that implement the documented Stremio HTTP add-on protocol. No client can honestly guarantee every community add-on: some rely on proprietary APIs, custom login flows, unsupported transports, DRM, or server-side behavior outside the protocol. Apex will report unsupported capabilities rather than silently claiming compatibility. Use only add-ons and streams you are authorized to access.

## Repository layout

- `crates/apex-core`: shared Rust models and application logic.
- `crates/apex-addon-engine`: manifest discovery and protocol client.
- `apps/android`: Android application shell and on-device HTTPS add-on manager (phone + TV navigation scaffold).
- `docs`: architecture and compatibility notes.

## Development

Requirements: Rust stable, Android Studio with Android SDK, and a recent JDK. Build the Rust workspace with:

```sh
cargo test --workspace
cargo build --workspace
```

The Android app is an early shell and requires Android Studio/Gradle setup before it can be installed. The add-on manager currently validates and stores manifest details in the Android layer; it is not yet connected to the Rust add-on engine. Android packaging and device testing are not yet configured in CI.

## Add-ons

Add-on manifests are discovered from an add-on base URL ending in `/manifest.json`. Resource requests use the add-on's declared `resources`, `types`, and `idPrefixes`; Apex validates capabilities before making a request. See [docs/ADDON_COMPATIBILITY.md](docs/ADDON_COMPATIBILITY.md).

## Security

Treat add-on URLs and returned stream URLs as untrusted input. Prefer HTTPS, do not disable TLS verification, and never log passwords, tokens, or authorization headers. Add-ons can expose third-party content and may observe requests made to their servers.

## License

This project is currently unlicensed. Add a license before distributing binaries.