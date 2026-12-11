package com.apex.stream

import org.json.JSONObject

/**
 * Thin JNI boundary: manifest parsing and canonical add-on resource URL
 * construction are shared with the Rust workspace. Install the native
 * library in jniLibs to enable it; Kotlin keeps a safe fallback for previews.
 */
object ApexNative {
    val available: Boolean = runCatching {
        System.loadLibrary("apex_android_bridge")
    }.isSuccess

    @JvmStatic external fun validateManifest(json: String): String
    @JvmStatic external fun buildResourceUrl(
        manifestUrl: String,
        resource: String,
        mediaType: String,
        itemId: String
    ): String

    fun validate(json: String): JSONObject {
        if (available) return JSONObject(validateManifest(json))
        val manifest = JSONObject(json)
        require(manifest.optString("id").isNotBlank()) { "Manifest is missing its ID." }
        require(manifest.optString("name").isNotBlank()) { "Manifest is missing its name." }
        return JSONObject().put("ok", true)
            .put("id", manifest.getString("id"))
            .put("name", manifest.getString("name"))
            .put("version", manifest.optString("version"))
            .put("description", manifest.optString("description"))
            .put("resources", manifest.optJSONArray("resources") ?: org.json.JSONArray())
            .put("types", manifest.optJSONArray("types") ?: org.json.JSONArray())
            .put("idPrefixes", manifest.optJSONArray("idPrefixes") ?: org.json.JSONArray())
            .put("catalogs", manifest.optJSONArray("catalogs") ?: org.json.JSONArray())
    }

    fun resourceUrl(manifestUrl: String, resource: String, mediaType: String, itemId: String): String {
        if (available) {
            val value = buildResourceUrl(manifestUrl, resource, mediaType, itemId)
            if (value.startsWith("{")) {
                throw IllegalArgumentException(JSONObject(value).optString("error", "Invalid add-on route"))
            }
            return value
        }
        val base = manifestUrl.removeSuffix("/manifest.json").trimEnd('/')
        val encodedId = java.net.URLEncoder.encode(itemId, Charsets.UTF_8.name()).replace("+", "%20")
        return "$base/$resource/$mediaType/$encodedId.json"
    }
}
