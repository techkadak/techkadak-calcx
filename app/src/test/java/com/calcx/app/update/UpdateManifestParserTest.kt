package com.calcx.app.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UpdateManifestParserTest {

    private val validJson = """
        {
          "schema_version": 1,
          "app_name": "CALCX",
          "package_name": "com.calcx.app",
          "channel": "stable",
          "version_name": "1.2.0",
          "version_code": 12,
          "minimum_supported_version_code": 10,
          "published_at": "2026-12-08T10:00:00Z",
          "mandatory": false,
          "priority": 2,
          "file_size_bytes": 26214400,
          "download_url": "https://example.com/releases/calcx-1.2.0.apk",
          "sha256": "${"a".repeat(64)}",
          "signing_certificate_sha256": "${"b".repeat(64)}",
          "release_notes": ["New features", "Bug fixes"]
        }
    """.trimIndent()

    @Test
    fun `parses valid manifest`() {
        val result = UpdateManifestParser().parse(validJson)
        assertThat(result).isInstanceOf(UpdateManifestParser.ParseResult.Success::class.java)
        val manifest = (result as UpdateManifestParser.ParseResult.Success).manifest
        assertThat(manifest.versionName).isEqualTo("1.2.0")
        assertThat(manifest.versionCode).isEqualTo(12)
        assertThat(manifest.packageName).isEqualTo("com.calcx.app")
        assertThat(manifest.releaseNotes).hasSize(2)
    }

    @Test
    fun `rejects unsupported schema version`() {
        val bad = validJson.replace(""""schema_version": 1""", """"schema_version": 2""")
        val result = UpdateManifestParser().parse(bad)
        assertThat(result).isInstanceOf(UpdateManifestParser.ParseResult.Error::class.java)
    }

    @Test
    fun `rejects non-https download url`() {
        val bad = validJson.replace("https://example.com", "http://example.com")
        val result = UpdateManifestParser().parse(bad)
        assertThat(result).isInstanceOf(UpdateManifestParser.ParseResult.Error::class.java)
    }

    @Test
    fun `rejects bad sha256 length`() {
        val bad = validJson.replace("\"${"a".repeat(64)}\"", "\"abc\"")
        val result = UpdateManifestParser().parse(bad)
        assertThat(result).isInstanceOf(UpdateManifestParser.ParseResult.Error::class.java)
    }

    @Test
    fun `rejects invalid json`() {
        val result = UpdateManifestParser().parse("not json at all")
        assertThat(result).isInstanceOf(UpdateManifestParser.ParseResult.Error::class.java)
    }

    @Test
    fun `accepts rollout percent`() {
        val withRollout = validJson.replaceFirst(
            "\"release_notes\"",
            "\"rollout_percent\": 25, \"release_notes\""
        )
        val result = UpdateManifestParser().parse(withRollout)
        assertThat(result).isInstanceOf(UpdateManifestParser.ParseResult.Success::class.java)
        val manifest = (result as UpdateManifestParser.ParseResult.Success).manifest
        assertThat(manifest.rolloutPercent).isEqualTo(25)
    }

    @Test
    fun `rejects rollout percent out of range`() {
        val bad = validJson.replaceFirst(
            "\"release_notes\"",
            "\"rollout_percent\": 125, \"release_notes\""
        )
        val result = UpdateManifestParser().parse(bad)
        assertThat(result).isInstanceOf(UpdateManifestParser.ParseResult.Error::class.java)
    }
}
