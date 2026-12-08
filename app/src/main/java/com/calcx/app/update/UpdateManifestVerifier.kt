package com.calcx.app.update

import java.security.MessageDigest
import java.security.Signature

/**
 * Verifies detached Ed25519 signatures over the release manifest using a
 * trusted public key. The private key never leaves the developer's release
 * infrastructure; only the public key is embedded in the app.
 *
 * Wire format expected from the update server:
 *   manifest.json          - canonical UTF-8 JSON (the exact bytes that are signed)
 *   manifest.json.sig      - 64-byte Ed25519 signature, DER PKCS#8 or raw
 *   manifest.json.pub      - (optional) public key, ignored if the embedded key is used
 *
 * The signature covers the raw manifest bytes, not the re-parsed JSON, so the
 * server must sign the exact bytes it serves.
 */
class UpdateManifestVerifier {

    private data class VerifyOutcome(val valid: Boolean, val error: String?)

    /**
     * Verify [manifestBytes] against [signatureBytes] with [publicKeyHex].
     *
     * @param publicKeyHex hex-encoded Ed25519 public key (64 hex chars).
     */
    fun verify(
        manifestBytes: ByteArray,
        signatureBytes: ByteArray,
        publicKeyHex: String
    ): VerifyOutcome {
        val key = try {
            decodePublicKey(publicKeyHex)
        } catch (e: Exception) {
            return VerifyOutcome(false, "Invalid public key: ${e.message}")
        }
        val sig = try {
            Signature.getInstance("Ed25519")
        } catch (e: Exception) {
            return VerifyOutcome(false, "Ed25519 not available: ${e.message}")
        }
        return try {
            sig.initVerify(key)
            sig.update(manifestBytes)
            val valid = sig.verify(signatureBytes)
            VerifyOutcome(valid, if (valid) null else "Signature verification failed")
        } catch (e: Exception) {
            VerifyOutcome(false, "Signature error: ${e.message}")
        }
    }

    fun verify(manifestBytes: ByteArray, signatureBytes: ByteArray): VerifyOutcome =
        verify(manifestBytes, signatureBytes, BuildConfigUpdate.manifestPublicKey)

    private fun decodePublicKey(hex: String): java.security.PublicKey {
        val clean = hex.replace(" ", "").replace(":", "").lowercase()
        require(clean.length == 64) { "Public key must be 64 hex chars" }
        val raw = clean.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val spec = java.security.spec.X509EncodedKeySpec(wrapSubjectPublicKeyInfo(raw))
        val kf = java.security.KeyFactory.getInstance("Ed25519")
        return kf.generatePublic(spec)
    }

    /** Wrap raw 32-byte Ed25519 key into DER SubjectPublicKeyInfo. */
    private fun wrapSubjectPublicKeyInfo(rawKey: ByteArray): ByteArray {
        require(rawKey.size == 32) { "Ed25519 public key must be 32 bytes" }
        // OID 1.3.101.112 (Ed25519) in DER
        val algId = byteArrayOf(
            0x30, 0x05, 0x06, 0x03, 0x2B.toByte(), 0x65.toByte(), 0x70.toByte()
        )
        val spkiAlg = byteArrayOf(
            0x30, 0x2A.toByte(), 0x30, 0x05, 0x06, 0x03, 0x2B.toByte(), 0x65.toByte(),
            0x70.toByte(), 0x03, 0x21, 0x00
        )
        val spki = spkiAlg + rawKey
        return byteArrayOf(0x30, 0x2A.toByte()) + spki
    }
}
