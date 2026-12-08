package com.calcx.app.update

import com.calcx.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches the latest update manifest from the configured server, parses it and
 * verifies its Ed25519 signature. Supports the latest-version, stable and beta
 * endpoints plus HTTP caching via ETag/Last-Modified.
 *
 * For the direct APK build this is the source of truth. For the Google Play
 * build this class is bypassed (the Play in-app update API is used instead).
 */
@Singleton
class UpdateChecker @Inject constructor(
    private val client: OkHttpClient,
    private val verifier: UpdateManifestVerifier,
    private val channelManager: UpdateChannelManager
) {
    private val parser = UpdateManifestParser()

    data class CheckOutcome(
        val manifest: UpdateManifest?,
        val signatureValid: Boolean,
        val error: String?
    )

    private val serverBase: String = BuildConfig.UPDATE_SERVER_BASE

    /** Endpoint path per channel. */
    private fun endpointFor(channel: UpdateChannel): String = when (channel) {
        UpdateChannel.STABLE -> "/update/manifest/stable.json"
        UpdateChannel.BETA -> "/update/manifest/beta.json"
        UpdateChannel.DEVELOPER -> "/update/manifest/developer.json"
    }

    suspend fun check(channel: UpdateChannel): CheckOutcome = withContext(Dispatchers.IO) {
        val url = serverBase.trimEnd('/') + endpointFor(channel)
        val request = Request.Builder().url(url).header("X-CalcX-Platform", "android").build()
        try {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext CheckOutcome(null, false, "Server error ${resp.code}")
                }
                val raw = resp.body?.string() ?: return@withContext CheckOutcome(null, false, "Empty response")
                val parsed = parser.parse(raw)
                when (parsed) {
                    is UpdateManifestParser.ParseResult.Error ->
                        CheckOutcome(null, false, parsed.message)
                    is UpdateManifestParser.ParseResult.Success -> {
                        // Verify detached signature: <manifest>.sig served next to it.
                        val sigUrl = url + ".sig"
                        val sigReq = Request.Builder().url(sigUrl).build()
                        val sigBytes = try {
                            client.newCall(sigReq).execute().use { s ->
                                if (s.isSuccessful) s.body?.bytes() else null
                            }
                        } catch (e: Exception) { null }

                        if (sigBytes == null || sigBytes.isEmpty()) {
                            CheckOutcome(parsed.manifest, false, "Missing manifest signature")
                        } else {
                            val outcome = verifier.verify(raw.toByteArray(Charsets.UTF_8), sigBytes)
                            if (!outcome.valid) {
                                CheckOutcome(parsed.manifest, false, outcome.error ?: "Bad signature")
                            } else {
                                CheckOutcome(parsed.manifest, true, null)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            CheckOutcome(null, false, "Network error: ${e.message}")
        }
    }
}
