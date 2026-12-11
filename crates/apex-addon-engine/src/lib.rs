//! Stremio-style HTTP add-on discovery and resource requests.
use apex_core::{AddonDescriptor, AddonManifest, ResourceCapability};
use reqwest::Client;
use serde::de::DeserializeOwned;
use thiserror::Error;
use url::Url;

#[derive(Debug, Error)]
pub enum AddonError {
    #[error("invalid add-on URL: {0}")]
    InvalidUrl(String),
    #[error("add-on request failed: {0}")]
    Http(#[from] reqwest::Error),
    #[error("invalid add-on response: {0}")]
    Json(#[from] serde_json::Error),
    #[error("add-on does not declare resource {0}")]
    UnsupportedResource(String),
    #[error("invalid resource path segment")]
    InvalidSegment,
}

#[derive(Clone)]
pub struct AddonClient {
    http: Client,
}

impl Default for AddonClient {
    fn default() -> Self {
        Self {
            http: Client::builder()
                .user_agent(concat!("Apex/", env!("CARGO_PKG_VERSION")))
                .build()
                .expect("HTTP client construction"),
        }
    }
}

impl AddonClient {
    /// Fetch an add-on manifest. A base URL may include or omit /manifest.json.
    pub async fn discover(&self, input: &str) -> Result<AddonDescriptor, AddonError> {
        let mut url = Url::parse(input).map_err(|e| AddonError::InvalidUrl(e.to_string()))?;
        if !matches!(url.scheme(), "https" | "http") || url.host_str().is_none() {
            return Err(AddonError::InvalidUrl(
                "only absolute HTTP(S) URLs are supported".into(),
            ));
        }
        if !url.path().ends_with("/manifest.json") {
            let path = format!("{}/manifest.json", url.path().trim_end_matches('/'));
            url.set_path(&path);
        }
        let manifest = self
            .http
            .get(url.clone())
            .send()
            .await?
            .error_for_status()?
            .json::<AddonManifest>()
            .await?;
        Ok(AddonDescriptor {
            manifest_url: url,
            manifest,
        })
    }

    pub fn supports(
        manifest: &AddonManifest,
        resource: &str,
        media_type: Option<&str>,
        item_id: Option<&str>,
    ) -> bool {
        let resource_ok = manifest.resources.iter().any(|r| match r {
            ResourceCapability::Name(name) => name == resource,
            ResourceCapability::Detailed {
                name,
                types,
                id_prefixes,
            } => {
                name == resource
                    && media_type.map_or(true, |t| {
                        types.is_empty() || types.iter().any(|v| v == t)
                    })
                    && (resource == "catalog"
                        || item_id.map_or(true, |id| {
                            id_prefixes.is_empty() || id_prefixes.iter().any(|p| id.starts_with(p))
                        }))
            }
        });
        resource_ok
            && media_type.map_or(true, |t| {
                manifest.types.is_empty() || manifest.types.iter().any(|v| v == t)
            })
            && (resource == "catalog"
                || item_id.map_or(true, |id| {
                    manifest.id_prefixes.is_empty()
                        || manifest.id_prefixes.iter().any(|p| id.starts_with(p))
                }))
    }

    /// Build a protocol URL while encoding every path segment independently.
    /// This prevents IDs containing '/', spaces, '?' or '#' from changing the route.
    fn resource_url(
        manifest_url: &Url,
        resource: &str,
        media_type: &str,
        id: Option<&str>,
        extra: &[(&str, &str)],
    ) -> Result<Url, AddonError> {
        if resource.is_empty() || media_type.is_empty() || id.is_some_and(str::is_empty) {
            return Err(AddonError::InvalidSegment);
        }

        let mut url = manifest_url.clone();
        let base = url
            .path()
            .strip_suffix("/manifest.json")
            .unwrap_or(url.path())
            .trim_end_matches('/')
            .to_owned();

        url.set_path(&base);
        {
            let mut segments = url
                .path_segments_mut()
                .map_err(|_| AddonError::InvalidSegment)?;
            segments.pop_if_empty();
            segments.push(resource);
            segments.push(media_type);
            if let Some(item_id) = id {
                segments.push(&format!("{item_id}.json"));
            } else {
                segments.push(&format!("{media_type}.json"));
            }
        }
        {
            let mut pairs = url.query_pairs_mut();
            for (key, value) in extra {
                if !key.is_empty() && !value.is_empty() {
                    pairs.append_pair(key, value);
                }
            }
        }
        Ok(url)
    }

    /// Typed catalog request. The response preserves add-on-specific metadata fields.
    pub async fn catalog(
        &self,
        addon: &AddonDescriptor,
        media_type: &str,
        catalog_id: &str,
        extra: &[(&str, &str)],
    ) -> Result<apex_core::CatalogResponse, AddonError> {
        self.resource(addon, "catalog", media_type, Some(catalog_id), extra).await
    }

    /// Fetch full metadata for a movie, series, or episode.
    pub async fn metadata(
        &self,
        addon: &AddonDescriptor,
        media_type: &str,
        item_id: &str,
    ) -> Result<apex_core::MetaResponse, AddonError> {
        self.resource(addon, "meta", media_type, Some(item_id), &[]).await
    }

    /// Resolve stream candidates for an item.
    pub async fn streams(
        &self,
        addon: &AddonDescriptor,
        media_type: &str,
        item_id: &str,
    ) -> Result<apex_core::StreamResponse, AddonError> {
        self.resource(addon, "stream", media_type, Some(item_id), &[]).await
    }

    /// Resolve subtitle candidates for an item.
    pub async fn subtitles(
        &self,
        addon: &AddonDescriptor,
        media_type: &str,
        item_id: &str,
    ) -> Result<apex_core::SubtitleResponse, AddonError> {
        self.resource(addon, "subtitles", media_type, Some(item_id), &[]).await
    }

    pub async fn resource<T: DeserializeOwned>(
        &self,
        addon: &AddonDescriptor,
        resource: &str,
        media_type: &str,
        id: Option<&str>,
        extra: &[(&str, &str)],
    ) -> Result<T, AddonError> {
        if !Self::supports(&addon.manifest, resource, Some(media_type), id) {
            return Err(AddonError::UnsupportedResource(resource.into()));
        }
        let url = Self::resource_url(&addon.manifest_url, resource, media_type, id, extra)?;
        Ok(self
            .http
            .get(url)
            .send()
            .await?
            .error_for_status()?
            .json::<T>()
            .await?)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn manifest() -> AddonManifest {
        serde_json::from_str(
            r#"{
                "id":"demo",
                "version":"1",
                "name":"Demo",
                "resources":[
                    "catalog",
                    {"name":"stream","types":["movie"],"idPrefixes":["tt"]}
                ],
                "types":["movie"]
            }"#,
        )
        .unwrap()
    }

    #[test]
    fn checks_resource_type_and_id_prefix() {
        let m = manifest();
        assert!(AddonClient::supports(&m, "stream", Some("movie"), Some("tt123")));
        assert!(!AddonClient::supports(&m, "stream", Some("series"), Some("tt123")));
        assert!(!AddonClient::supports(&m, "stream", Some("movie"), Some("other")));
        assert!(!AddonClient::supports(&m, "subtitles", Some("movie"), Some("tt123")));
    }

    #[test]
    fn catalog_ids_are_not_filtered_by_media_id_prefixes() {
        let m: AddonManifest = serde_json::from_str(
            r#"{"id":"demo","version":"1","name":"Demo","resources":["catalog"],"types":["movie"],"idPrefixes":["tt"]}"#
        ).unwrap();
        assert!(AddonClient::supports(&m, "catalog", Some("movie"), Some("popular")));
    }

    #[test]
    fn encodes_id_as_one_path_segment_and_preserves_query() {
        let manifest_url = Url::parse("https://addons.example/root/manifest.json?token=abc").unwrap();
        let url = AddonClient::resource_url(
            &manifest_url,
            "stream",
            "movie",
            Some("tt123/part 2?x#y"),
            &[("behavior", "compact mode")],
        )
        .unwrap();

        assert_eq!(url.path(), "/root/stream/movie/tt123%2Fpart%202%3Fx%23y.json");
        assert_eq!(url.query_pairs().find(|(k, _)| k == "token").unwrap().1, "abc");
        assert_eq!(
            url.query_pairs().find(|(k, _)| k == "behavior").unwrap().1,
            "compact mode"
        );
    }

    #[test]
    fn rejects_empty_resource_segments() {
        let manifest_url = Url::parse("https://addons.example/manifest.json").unwrap();
        assert!(matches!(
            AddonClient::resource_url(&manifest_url, "", "movie", None, &[]),
            Err(AddonError::InvalidSegment)
        ));
        assert!(matches!(
            AddonClient::resource_url(&manifest_url, "stream", "movie", Some(""), &[]),
            Err(AddonError::InvalidSegment)
        ));
    }
}
