//! Shared domain types for Apex.
use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;
use url::Url;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct AddonDescriptor {
    pub manifest_url: Url,
    pub manifest: AddonManifest,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct AddonManifest {
    pub id: String,
    pub version: String,
    pub name: String,
    #[serde(default)]
    pub description: Option<String>,
    #[serde(default)]
    pub resources: Vec<ResourceCapability>,
    #[serde(default)]
    pub types: Vec<String>,
    #[serde(rename = "idPrefixes", default)]
    pub id_prefixes: Vec<String>,
    #[serde(default)]
    pub catalogs: Vec<CatalogDescriptor>,
    #[serde(rename = "behaviorHints", default)]
    pub behavior_hints: Option<serde_json::Value>,
    #[serde(default)]
    pub logo: Option<String>,
    #[serde(default)]
    pub background: Option<String>,
    #[serde(rename = "contactEmail", default)]
    pub contact_email: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(untagged)]
pub enum ResourceCapability {
    Name(String),
    Detailed {
        name: String,
        #[serde(default)]
        types: Vec<String>,
        #[serde(rename = "idPrefixes", default)]
        id_prefixes: Vec<String>,
    },
}
impl ResourceCapability {
    pub fn name(&self) -> &str {
        match self {
            Self::Name(n) => n,
            Self::Detailed { name, .. } => name,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct CatalogDescriptor {
    #[serde(rename = "type")]
    pub media_type: String,
    pub id: String,
    #[serde(default)]
    pub name: Option<String>,
    #[serde(default)]
    pub extra: Vec<ExtraProp>,
    #[serde(rename = "extraSupported", default)]
    pub extra_supported: Vec<String>,
}
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct ExtraProp {
    pub name: String,
    #[serde(rename = "isRequired", default)]
    pub is_required: Option<bool>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct CatalogResponse {
    #[serde(default)]
    pub metas: Vec<MetaItem>,
    #[serde(rename = "cacheMaxAge", default)]
    pub cache_max_age: Option<u64>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct MetaResponse {
    #[serde(default)]
    pub meta: Option<MetaItem>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct MetaItem {
    pub id: String,
    #[serde(rename = "type")]
    pub media_type: String,
    pub name: String,
    #[serde(default)]
    pub poster: Option<String>,
    #[serde(rename = "posterShape", default)]
    pub poster_shape: Option<String>,
    #[serde(default)]
    pub background: Option<String>,
    #[serde(default)]
    pub logo: Option<String>,
    #[serde(default)]
    pub description: Option<String>,
    #[serde(rename = "releaseInfo", default)]
    pub release_info: Option<String>,
    #[serde(default)]
    pub released: Option<String>,
    #[serde(default)]
    pub runtime: Option<String>,
    #[serde(rename = "imdbRating", default)]
    pub imdb_rating: Option<String>,
    #[serde(default)]
    pub genres: Vec<String>,
    #[serde(default)]
    pub director: Vec<String>,
    #[serde(default)]
    pub cast: Vec<String>,
    #[serde(default)]
    pub country: Option<String>,
    #[serde(default)]
    pub language: Option<String>,
    #[serde(default)]
    pub website: Option<String>,
    #[serde(default)]
    pub videos: Vec<MetaVideo>,
    #[serde(default)]
    pub links: Vec<MetaLink>,
    #[serde(default)]
    pub behavior_hints: Option<serde_json::Value>,
    #[serde(flatten)]
    pub extra: BTreeMap<String, serde_json::Value>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct MetaVideo {
    pub id: String,
    #[serde(default)]
    pub title: Option<String>,
    #[serde(default)]
    pub season: Option<u32>,
    #[serde(default)]
    pub episode: Option<u32>,
    #[serde(default)]
    pub released: Option<String>,
    #[serde(default)]
    pub overview: Option<String>,
    #[serde(default)]
    pub thumbnail: Option<String>,
    #[serde(default)]
    pub available: Option<bool>,
    #[serde(flatten)]
    pub extra: BTreeMap<String, serde_json::Value>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct MetaLink {
    pub name: String,
    pub category: String,
    pub url: String,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct StreamResponse {
    #[serde(default)]
    pub streams: Vec<StreamItem>,
    #[serde(default)]
    pub cache_max_age: Option<u64>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct SubtitleResponse {
    #[serde(default)]
    pub subtitles: Vec<SubtitleItem>,
    #[serde(default)]
    pub cache_max_age: Option<u64>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub struct StreamItem {
    #[serde(default)]
    pub name: Option<String>,
    #[serde(default)]
    pub title: Option<String>,
    #[serde(default)]
    pub url: Option<String>,
    #[serde(default, rename = "ytId")]
    pub yt_id: Option<String>,
    #[serde(default, rename = "infoHash")]
    pub info_hash: Option<String>,
    #[serde(default, rename = "fileIdx")]
    pub file_idx: Option<u32>,
    #[serde(default, rename = "externalUrl")]
    pub external_url: Option<String>,
    #[serde(default)]
    pub subtitles: Vec<SubtitleItem>,
    #[serde(default)]
    pub behavior_hints: Option<serde_json::Value>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct SubtitleItem {
    pub id: String,
    pub url: String,
    pub lang: String,
    #[serde(default)]
    pub label: Option<String>,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_manifest_resource_names() {
        let json = r#"{"id":"demo","version":"1","name":"Demo","resources":["catalog","meta","stream"],"types":["movie"]}"#;
        let m: AddonManifest = serde_json::from_str(json).unwrap();
        assert_eq!(m.resources[1].name(), "meta");
    }

    #[test]
    fn parses_detailed_resource_capability() {
        let json = r#"{"name":"stream","types":["movie"],"idPrefixes":["tt"]}"#;
        let r: ResourceCapability = serde_json::from_str(json).unwrap();
        assert_eq!(r.name(), "stream");
    }

    #[test]
    fn parses_catalog_metadata_and_keeps_unknown_fields() {
        let json = r#"{"metas":[{"id":"tt123","type":"movie","name":"Demo Film","poster":"https://img.example/p.jpg","genres":["Drama"],"imdbRating":"8.2","customField":{"source":"addon"}}]}"#;
        let response: CatalogResponse = serde_json::from_str(json).unwrap();
        let meta = &response.metas[0];
        assert_eq!(meta.name, "Demo Film");
        assert_eq!(meta.imdb_rating.as_deref(), Some("8.2"));
        assert!(meta.extra.contains_key("customField"));
    }

    #[test]
    fn parses_series_episode_metadata() {
        let json = r#"{"meta":{"id":"series:1","type":"series","name":"Show","videos":[{"id":"ep1","season":1,"episode":2,"title":"Pilot"}]}}"#;
        let response: MetaResponse = serde_json::from_str(json).unwrap();
        assert_eq!(response.meta.unwrap().videos[0].episode, Some(2));
    }

    #[test]
    fn parses_stream_and_subtitle_variants() {
        let json = r#"{"streams":[{"name":"HD","title":"1080p","url":"https://cdn.example/video.m3u8","subtitles":[{"id":"en","url":"https://cdn.example/en.vtt","lang":"eng","label":"English"}]}]}"#;
        let response: StreamResponse = serde_json::from_str(json).unwrap();
        assert_eq!(response.streams[0].subtitles[0].lang, "eng");
    }
}
