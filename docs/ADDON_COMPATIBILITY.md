# Add-on compatibility

Apex targets the Stremio add-on HTTP protocol.

- **catalog**: discoverable item lists, optionally filtered by extra properties.
- **meta**: metadata for movies, series, and episodes.
- **stream**: stream candidates for a supported item.
- **subtitles**: subtitle tracks where declared by an add-on.

An add-on exposes a JSON manifest at /manifest.json. It declares id, version, name, resources, types, optional idPrefixes, and optional catalog descriptors. Resource requests follow the declared resource routes and return JSON envelopes such as metas or streams.

The initial engine implements manifest discovery, resource capability checks, and generic JSON resource requests. Response normalization, complete protocol edge cases, configurable authentication, add-on installation/deep links, and a complete UI remain future work.

## Compatibility limits

"Every add-on" cannot be guaranteed. Community add-ons may depend on custom authentication, cookies, non-standard endpoints, external native apps, proprietary APIs, unsupported streaming protocols, or DRM. Apex will not bypass DRM or access controls. Compatibility must be tested against a diverse, permissioned add-on test suite before support is claimed.
