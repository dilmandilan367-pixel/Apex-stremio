package com.apex.stream

import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/**
 * JNI boundary into the Rust add-on engine. With the native library installed,
 * manifest discovery and catalog/meta/stream/subtitle HTTP requests all execute
 * in Rust. The HTTPS Kotlin fallback keeps Android Studio previews usable.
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
    @JvmStatic external fun fetchManifest(manifestUrl: String): String
    @JvmStatic external fun fetchResource(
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

    fun fetchManifestJson(manifestUrl: String): String {
        require(manifestUrl.startsWith("https://")) { "Apex requires HTTPS add-ons." }
        if (available) runCatching {
            val result = JSONObject(fetchManifest(manifestUrl))
            require(!result.has("error")) { result.optString("error", "Manifest request failed") }
            result.toString()
        }.getOrNull()?.let { return it }
        return readHttps(manifestUrl)
    }

    fun fetchResourceJson(
        manifestUrl: String,
        resource: String,
        mediaType: String,
        itemId: String
    ): JSONObject {
        require(manifestUrl.startsWith("https://")) { "Apex requires HTTPS add-ons." }
        if (available) runCatching {
            val result = JSONObject(fetchResource(manifestUrl, resource, mediaType, itemId))
            require(!result.has("error")) { result.optString("error", "Add-on resource request failed") }
            result
        }.getOrNull()?.let { return it }
        return JSONObject(readHttps(resourceUrl(manifestUrl, resource, mediaType, itemId)))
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

    private fun readHttps(input: String): String {
        val connection = URL(input).openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 12_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("Accept", "application/json")
            require(connection.responseCode in 200..299) { "Add-on returned HTTP ${connection.responseCode}" }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
