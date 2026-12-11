# Add-on compatibility

Apex targets the Stremio HTTP add-on protocol.

- **catalog**: catalog item lists, including add-on-declared catalog descriptors and extra-property metadata.
- **meta**: full metadata for movies, series, and episodes, retaining unknown add-on metadata fields.
- **stream**: stream candidates, including direct URLs and the protocol's alternative stream identifiers.
- **subtitles**: subtitle tracks where declared by an add-on, plus subtitle tracks embedded in stream responses.

An add-on exposes a JSON manifest at `/manifest.json`. It declares `id`, `version`, `name`, `resources`, `types`, optional `idPrefixes`, catalog descriptors, and optional behavior hints. Resource requests use JSON route suffixes and are checked against the declared capabilities by the Rust engine.

## Implemented foundation

- Rust manifest parsing and resource/type/ID-prefix checks.
- Typed Rust response models for catalogs, metadata, streams, and subtitles.
- Unknown metadata fields are retained for add-on-specific details.
- Safe path-segment encoding for IDs containing reserved characters.
- Android JNI bridge for Rust manifest validation and canonical resource URL generation.
- Android catalog loading, metadata lookup, direct HTTP(S) stream resolution, and Media3 playback with external subtitle selection.

## Compatibility limits

A literal guarantee for every community add-on is not possible. Add-ons may depend on custom authentication, cookies, non-standard endpoints, external native apps, proprietary APIs, torrent engines, peer-to-peer transports, or DRM. The current Android player supports direct HTTP(S) media URLs; alternative stream identifiers and DRM-protected streams are not yet implemented. Add-ons with required catalog extra properties also need a complete filter UI and route support. Apex will not bypass DRM or access controls. Compatibility needs a diverse, permissioned add-on test suite before it can be called complete.
