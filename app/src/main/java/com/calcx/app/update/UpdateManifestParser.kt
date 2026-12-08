package com.calcx.app.update

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

/**
 * Parses the remote JSON update manifest into [UpdateManifest].
 * Validates required fields and rejects malformed payloads.
 */
class UpdateManifestParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
        encodeDefaults = true
        @OptIn(ExperimentalSerializationApi::class)
        namingStrategy = JsonNamingStrategy.SnakeCase
    }

    sealed class ParseResult {
        data class Success(val manifest: UpdateManifest) : ParseResult()
        data class Error(val message: String) : ParseResult()
    }

    fun parse(raw: String): ParseResult {
        return try {
            val manifest = json.decodeFromString(UpdateManifest.serializer(), raw)
            when {
                manifest.schemaVersion != 1 -> ParseResult.Error("Unsupported manifest schema version ${manifest.schemaVersion}")
                manifest.packageName.isBlank() -> ParseResult.Error("Missing package name")
                manifest.versionName.isBlank() -> ParseResult.Error("Missing version name")
                manifest.versionCode <= 0 -> ParseResult.Error("Invalid version code")
                manifest.downloadUrl.isBlank() -> ParseResult.Error("Missing APK download URL")
                !manifest.downloadUrl.startsWith("https://") ->
                    ParseResult.Error("APK download URL must use HTTPS")
                manifest.sha256.isBlank() -> ParseResult.Error("Missing sha256 checksum")
                manifest.sha256.length != 64 -> ParseResult.Error("Invalid sha256 checksum length")
                manifest.fileSizeBytes <= 0 -> ParseResult.Error("Invalid file size")
                manifest.rolloutPercent != null && (manifest.rolloutPercent < 0 || manifest.rolloutPercent > 100) ->
                    ParseResult.Error("Invalid rollout percent")
                else -> ParseResult.Success(manifest)
            }
        } catch (e: Exception) {
            ParseResult.Error("Invalid JSON: ${e.message}")
        }
    }
}
