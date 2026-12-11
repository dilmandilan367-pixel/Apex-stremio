//! Stremio-style HTTP add-on discovery and resource requests.
use apex_core::{AddonDescriptor, AddonManifest, ResourceCapability};
use reqwest::Client;
use serde::de::DeserializeOwned;
use thiserror::Error;
use url::Url;

#[derive(Debug, Error)]
pub enum AddonError {
    #[error("invalid add-on URL: {0}")] InvalidUrl(String),
    #[error("add-on request failed: {0}")] Http(#[from] reqwest::Error),
    #[error("invalid add-on response: {0}")] Json(#[from] serde_json::Error),
    #[error("add-on does not declare resource {0}")] UnsupportedResource(String),
    #[error("invalid resource path segment")] InvalidSegment,
}

#[derive(Clone)]
pub struct AddonClient { http: Client }
impl Default for AddonClient {
    fn default() -> Self {
        Self { http: Client::builder().user_agent(concat!("Apex/", env!("CARGO_PKG_VERSION"))).build().expect("HTTP client construction") }
    }
}
impl AddonClient {
    pub async fn discover(&self, input: &str) -> Result<AddonDescriptor, AddonError> {
        let mut url = Url::parse(input).map_err(|e| AddonError::InvalidUrl(e.to_string()))?;
        if !matches!(url.scheme(), "https" | "http") { return Err(AddonError::InvalidUrl("only HTTP(S) add-ons are supported".into())); }
        if !url.path().ends_with("/manifest.json") {
            let path = format!("{}/manifest.json", url.path().trim_end_matches('/'));
            url.set_path(&path);
        }
        let manifest = self.http.get(url.clone()).send().await?.error_for_status()?.json::<AddonManifest>().await?;
        Ok(AddonDescriptor { manifest_url: url, manifest })
    }

    pub fn supports(manifest: &AddonManifest, resource: &str, media_type: Option<&str>, item_id: Option<&str>) -> bool {
        let resource_ok = manifest.resources.iter().any(|r| match r {
            ResourceCapability::Name(n) => n == resource,
            ResourceCapability::Detailed { name, types, id_prefixes } => name == resource
                && media_type.map_or(true, |t| types.is_empty() || types.iter().any(|v| v == t))
                && item_id.map_or(true, |id| id_prefixes.is_empty() || id_prefixes.iter().any(|p| id.starts_with(p))),
        });
        resource_ok
            && media_type.map_or(true, |t| manifest.types.is_empty() || manifest.types.iter().any(|v| v == t))
            && item_id.map_or(true, |id| manifest.id_prefixes.is_empty() || manifest.id_prefixes.iter().any(|p| id.starts_with(p)))
    }

    pub async fn resource<T: DeserializeOwned>(
        &self, addon: &AddonDescriptor, resource: &str, media_type: &str,
        id: Option<&str>, extra: &[(&str, &str)],
    ) -> Result<T, AddonError> {
        if !Self::supports(&addon.manifest, resource, Some(media_type), id) {
            return Err(AddonError::UnsupportedResource(resource.into()));
        }
        let mut url = addon.manifest_url.clone();
        let mut path = url.path().trim_end_matches("/manifest.json").trim_end_matches('/').to_string();
        path.push('/'); path.push_str(resource); path.push('/'); path.push_str(media_type);
        if let Some(id) = id {
            if id.is_empty() { return Err(AddonError::InvalidSegment); }
            path.push('/'); path.push_str(id);
        }
        url.set_path(&path);
        { let mut pairs = url.query_pairs_mut(); for (k, v) in extra { if !k.is_empty() && !v.is_empty() { pairs.append_pair(k, v); } } }
        Ok(self.http.get(url).send().await?.error_for_status()?.json::<T>().await?)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn checks_resource_and_type_support() {
        let m: AddonManifest = serde_json::from_str(r#"{"id":"a","version":"1","name":"A","resources":["catalog","meta","stream"],"types":["movie"]}"#).unwrap();
        assert!(AddonClient::supports(&m, "stream", Some("movie"), None));
        assert!(!AddonClient::supports(&m, "stream", Some("series"), None));
    }
}
