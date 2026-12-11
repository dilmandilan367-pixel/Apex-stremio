//! JNI bridge used by the Android app to validate manifests and construct
//! protocol resource URLs with the same Rust rules as the desktop/core client.
use apex_core::AddonManifest;
use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use serde_json::json;
use std::ptr;
use url::Url;

fn validate_manifest(input: &str) -> String {
    match serde_json::from_str::<AddonManifest>(input) {
        Ok(manifest) => serde_json::to_string(&json!({
            "ok": true,
            "id": manifest.id,
            "name": manifest.name,
            "version": manifest.version,
            "description": manifest.description,
            "resources": manifest.resources.iter().map(|r| r.name()).collect::<Vec<_>>(),
            "types": manifest.types,
            "idPrefixes": manifest.id_prefixes,
            "catalogs": manifest.catalogs
        })).unwrap_or_else(|_| r#"{"ok":false,"error":"Could not serialize manifest"}"#.into()),
        Err(error) => serde_json::to_string(&json!({
            "ok": false,
            "error": error.to_string()
        })).unwrap_or_else(|_| r#"{"ok":false,"error":"Invalid manifest"}"#.into()),
    }
}

fn resource_url(
    manifest_url: &str,
    resource: &str,
    media_type: &str,
    item_id: &str,
) -> Result<String, String> {
    if resource.is_empty() || media_type.is_empty() {
        return Err("Resource and media type are required".into());
    }
    let mut url = Url::parse(manifest_url).map_err(|e| e.to_string())?;
    if url.scheme() != "https" {
        return Err("Only HTTPS add-ons are supported by the Android client".into());
    }
    let base = url.path().strip_suffix("/manifest.json").unwrap_or(url.path())
        .trim_end_matches('/').to_owned();
    url.set_path(&base);
    {
        let mut segments = url.path_segments_mut().map_err(|_| "Invalid URL base")?;
        segments.pop_if_empty();
        segments.push(resource);
        segments.push(media_type);
        if !item_id.is_empty() {
            segments.push(item_id);
        }
        segments.push(""); // protocol response suffix is supplied by caller if needed
    }
    let path = url.path().trim_end_matches('/').to_owned();
    url.set_path(&path);
    Ok(url.to_string())
}

fn into_java_string(env: &mut JNIEnv, value: String) -> jstring {
    env.new_string(value).map(|s| s.into_raw()).unwrap_or(ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_apex_stream_ApexNative_validateManifest(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    let value = match env.get_string(&input) {
        Ok(value) => value.to_string_lossy().into_owned(),
        Err(_) => return into_java_string(&mut env, r#"{"ok":false,"error":"Could not read manifest JSON"}"#.into()),
    };
    into_java_string(&mut env, validate_manifest(&value))
}

#[no_mangle]
pub extern "system" fn Java_com_apex_stream_ApexNative_buildResourceUrl(
    mut env: JNIEnv,
    _class: JClass,
    manifest_url: JString,
    resource: JString,
    media_type: JString,
    item_id: JString,
) -> jstring {
    let read = |env: &mut JNIEnv, value: JString| {
        env.get_string(&value).map(|s| s.to_string_lossy().into_owned())
            .map_err(|e| e.to_string())
    };
    let result = (|| {
        let manifest_url = read(&mut env, manifest_url)?;
        let resource = read(&mut env, resource)?;
        let media_type = read(&mut env, media_type)?;
        let item_id = read(&mut env, item_id)?;
        resource_url(&manifest_url, &resource, &media_type, &item_id)
    })();
    let value = match result {
        Ok(url) => url,
        Err(error) => serde_json::json!({"error": error}).to_string(),
    };
    into_java_string(&mut env, value)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn validates_manifest_and_exposes_catalog_descriptors() {
        let json = r#"{"id":"demo","version":"1","name":"Demo","resources":["catalog","meta"],"types":["movie"],"catalogs":[{"type":"movie","id":"popular","name":"Popular"}]}"#;
        let result: serde_json::Value = serde_json::from_str(&validate_manifest(json)).unwrap();
        assert_eq!(result["ok"], true);
        assert_eq!(result["catalogs"][0]["id"], "popular");
    }

    #[test]
    fn rejects_invalid_manifest() {
        let result: serde_json::Value = serde_json::from_str(&validate_manifest("{}")).unwrap();
        assert_eq!(result["ok"], false);
    }

    #[test]
    fn encodes_slashes_in_item_id() {
        let url = resource_url(
            "https://addon.example/root/manifest.json",
            "meta",
            "movie",
            "tt123/extra",
        ).unwrap();
        assert!(url.ends_with("/root/meta/movie/tt123%2Fextra"));
    }
}
