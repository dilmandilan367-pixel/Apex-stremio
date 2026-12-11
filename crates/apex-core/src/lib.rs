//! Shared domain types for Apex.
use serde::{Deserialize, Serialize};
use url::Url;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct AddonDescriptor { pub manifest_url: Url, pub manifest: AddonManifest }

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct AddonManifest {
    pub id: String,
    pub version: String,
    pub name: String,
    #[serde(default)] pub description: Option<String>,
    #[serde(default)] pub resources: Vec<ResourceCapability>,
    #[serde(default)] pub types: Vec<String>,
    #[serde(rename = "idPrefixes", default)] pub id_prefixes: Vec<String>,
    #[serde(default)] pub catalogs: Vec<CatalogDescriptor>,
    #[serde(default)] pub behavior_hints: Option<serde_json::Value>,
    #[serde(default)] pub logo: Option<String>,
    #[serde(default)] pub background: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(untagged)]
pub enum ResourceCapability {
    Name(String),
    Detailed { name: String, #[serde(default)] types: Vec<String>, #[serde(rename = "idPrefixes", default)] id_prefixes: Vec<String> },
}
impl ResourceCapability { pub fn name(&self) -> &str { match self { Self::Name(n) => n, Self::Detailed { name, .. } => name } } }

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct CatalogDescriptor {
    #[serde(rename = "type")] pub media_type: String,
    pub id: String,
    #[serde(default)] pub name: Option<String>,
    #[serde(default)] pub extra: Vec<ExtraProp>,
}
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct ExtraProp { pub name: String, #[serde(default)] pub is_required: Option<bool> }

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct MetaPreview {
    pub id: String,
    #[serde(rename = "type")] pub media_type: String,
    pub name: String,
    #[serde(default)] pub poster: Option<String>,
    #[serde(default)] pub description: Option<String>,
    #[serde(default)] pub release_info: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct StreamItem {
    #[serde(default)] pub name: Option<String>,
    #[serde(default)] pub title: Option<String>,
    #[serde(default)] pub url: Option<String>,
    #[serde(default)] pub yt_id: Option<String>,
    #[serde(default)] pub info_hash: Option<String>,
    #[serde(default)] pub file_idx: Option<u32>,
    #[serde(default)] pub subtitles: Vec<SubtitleItem>,
    #[serde(default)] pub behavior_hints: Option<serde_json::Value>,
}
#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct SubtitleItem {
    pub id: String, pub url: String, pub lang: String,
    #[serde(default)] pub label: Option<String>,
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
}
