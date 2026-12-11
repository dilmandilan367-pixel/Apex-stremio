# Architecture

- **Rust domain core** (apex-core): shared serializable models and rules.
- **Rust add-on engine** (apex-addon-engine): manifest discovery, capability checks, and HTTP resource calls.
- **Android host** (planned): Kotlin/Jetpack Compose shell calling Rust through JNI or UniFFI after the FFI boundary is selected.
- **Playback adapter** (planned): Android Media3/ExoPlayer integration. Stream resolution and playback stay separate so unsupported protocols can be reported cleanly.
- **TV interaction** (planned): D-pad focus, remote select/back, readable 10-foot layouts, and no touch-only flows.

Keep credentials in platform secure storage. Never persist add-on secrets in plain-text settings or include them in logs.
