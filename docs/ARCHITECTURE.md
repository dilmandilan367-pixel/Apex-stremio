# Architecture

- **Rust domain core** (`apex-core`): shared serializable Stremio manifest, catalog, metadata, stream, and subtitle models. Unknown metadata properties are retained instead of discarded.
- **Rust add-on engine** (`apex-addon-engine`): manifest discovery, declared capability checks, safe path-segment encoding, and typed catalog/meta/stream/subtitle requests.
- **Android JNI bridge** (`apex-android-bridge`): exposes Rust manifest validation and canonical resource URL construction to Kotlin. The Android app calls this bridge when its native library is present.
- **Android host** (`apps/android`): Kotlin/Jetpack Compose UI, add-on installation, catalog browsing, metadata lookup, and Android Media3 playback with selectable external subtitle tracks.
- **TV interaction**: D-pad focus and Leanback launcher entry are scaffolded; device-specific remote testing and layout refinement remain necessary.

## Build the native bridge on Windows

Install Rust, Android Studio, and the Android NDK. In PowerShell from the repository root run:

```powershell
.\scripts\build-android-rust.ps1
```

Then open `apps/android` in Android Studio and build/run the app. The script places the Rust JNI libraries in the Android app's `jniLibs` directory. GitHub Actions also builds a debug APK and native libraries for ARM64 and x86_64.

## Design constraints

- No account or sign-in flow: Apex is local-first.
- Treat add-on URLs and returned stream URLs as untrusted input. Android currently accepts HTTPS add-ons and HTTPS media/subtitle URLs.
- Keep stream resolution separate from playback so unsupported transports can be reported instead of silently failing.
- Do not bypass DRM, access controls, or add-on authentication.
