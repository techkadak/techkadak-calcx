# CALCX Release & Update Guide

This guide covers the complete developer workflow for publishing new CALCX
versions and for existing users to discover and install them in-app.

> **Security principle:** the private Ed25519 signing key and the Java signing
> keystore **never** leave your release machine/CI secrets. Only the public key
> is embedded in the app.

---

## 1. Create a new release (overview)

```
1. Make your code changes
2. Bump versionCode + versionName
3. Generate a signed APK (play + direct)
4. Compute SHA-256 of the direct APK
5. Create + sign the update manifest
6. Upload APK + manifest to your update server
7. Publish (make it visible to users)
8. Users see the update in the in-app Update Center
```

---

## 2. Increment versionCode

`versionCode` must **increase** with every release. It is a plain integer.

`app/build.gradle.kts` reads it from Gradle properties, so you can bump it
either in the file or on the command line:

```bash
./gradlew :app:assembleDirectRelease -PCALCX_VERSION_NAME=1.2.0 -PCALCX_VERSION_CODE=12
```

Rules:

- Never reuse a `versionCode`.
- Never ship a lower `versionCode` than the last released one (the app rejects downgrades).
- `versionName` is for humans ("1.2.0"), `versionCode` is for the machine (12).

---

## 3. Generate a signed APK

### One-time keystore setup (for direct APK distribution)

```bash
keytool -genkeypair -v -keystore calcx-release.jks \
  -alias calcx -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass <password> -keypass <password> -dname "CN=CALCX"
```

Store the keystore + passwords in your release environment only
(GitHub Actions secrets or your own CI). In CI:

- `CALCX_KEYSTORE_BASE64` — `base64 -w0 calcx-release.jks`
- `CALCX_KEYSTORE_PASSWORD`
- `CALCX_KEY_ALIAS`
- `CALCX_KEY_PASSWORD`

### Build both distributions

```bash
# Play distribution (uses Google Play In-App Updates)
./gradlew :app:assemblePlayRelease -PCALCX_VERSION_NAME=1.2.0 -PCALCX_VERSION_CODE=12

# Direct APK distribution (self-update via official installer)
./gradlew :app:assembleDirectRelease -PCALCX_VERSION_NAME=1.2.0 -PCALCX_VERSION_CODE=12
```

Outputs:

- `app/build/outputs/apk/play/release/app-play-release.apk`
- `app/build/outputs/apk/direct/release/app-direct-release.apk`

> **Important:** the same signing certificate must be used for every release of
> the direct APK. If the certificate changes, the on-device verifier will
> reject the update (`APK is signed by a different certificate`).

---

## 4. Generate SHA-256

```bash
# after building
sha256sum app/build/outputs/apk/direct/release/app-direct-release.apk
# or
python3 tools/release_keys.py hash --file app/build/outputs/apk/direct/release/app-direct-release.apk
```

---

## 5. Sign the update manifest

The manifest is verified by the app using an **Ed25519 detached signature**.

### Generate the signing keypair (once)

```bash
pip install cryptography
python3 tools/release_keys.py genkeys --out ./keys
```

- `keys/ed25519_private.pem` — **keep secret, never commit**
- `keys/ed25519_public.pem` — public key
- The public key hex is printed; embed it in the app via the Gradle property
  `CALCX_MANIFEST_PUBKEY` (or the `BuildConfig` field).

### Sign a manifest

```bash
python3 tools/release_keys.py sign \
  --manifest server/stable/manifest.json \
  --key keys/ed25519_private.pem
# produces server/stable/manifest.json.sig (64 bytes)
```

### Verify a manifest signature

```bash
python3 tools/release_keys.py verify \
  --manifest server/stable/manifest.json \
  --sig server/stable/manifest.json.sig \
  --pub keys/ed25519_public.pem
```

---

## 6. Upload APK files

Copy the APK to your release server's `releases/` directory and make it
reachable over HTTPS:

```bash
cp app/build/outputs/apk/direct/release/app-direct-release.apk server/releases/calcx-1.2.0.apk
```

---

## 7. Create/update the remote manifest

Create `server/stable/manifest.json` (example):

```json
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
  "download_url": "https://update.calcx.app/releases/calcx-1.2.0.apk",
  "sha256": "<REAL_APK_SHA256>",
  "signing_certificate_sha256": "<optional: expected APK cert fingerprint>",
  "release_notes": [
    "New calculator features",
    "Improved private vault",
    "Security improvements"
  ]
}
```

Then sign it (step 5). The app will:

1. Fetch the manifest over HTTPS.
2. Verify the Ed25519 signature against the embedded public key.
3. Validate schema, fields, HTTPS URL and checksum length.
4. Compare the version/package against the installed app.
5. Download, re-verify SHA-256 and certificate, then install.

---

## 8. Publish a stable release

```bash
# 1. Build + checksum + manifest + sign (steps 3-7)
# 2. Commit the new manifest + .sig to the server repo
# 3. Deploy (restart/update the server process)
# 4. (Optional) GitHub Release for public visibility:
git tag v1.2.0 && git push origin v1.2.0
```

Users with automatic checking enabled will see the update at next startup or
within the check interval. Opening the Update Center checks immediately.

---

## 9. Publish a beta release

Same flow, but write to `server/beta/manifest.json`. Users opt into Beta in
**Update Center → Settings → Beta**. Beta releases are only served to users
whose channel is Beta.

---

## 10. Test update detection

Local end-to-end test:

```bash
# 1. Run the local server (plain HTTP is fine for a localhost test)
python3 server/update_server.py --dir server --port 8080

# 2. Point the app at it (debug build):
./gradlew :app:assembleDirectDebug \
  -PCALCX_UPDATE_SERVER=http://10.0.2.2:8080 \
  -PCALCX_VERSION_NAME=1.0.0 -PCALCX_VERSION_CODE=1

# 3. Publish a newer manifest (1.2.0/12)
# 4. Install the debug app, open Update Center → Check for Updates
```

Verify:

- Status changes to `New update available`.
- Download shows real progress.
- After download, "Update ready" appears.
- Install launches the official Android confirmation.
- After install, version is updated and history records success.

---

## 11. Troubleshoot installation problems

| Symptom | Cause | Fix |
|---|---|---|
| "Checksum mismatch" | APK changed after manifest was created | Regenerate manifest with the exact SHA-256 |
| "Package name mismatch" | manifest `package_name` differs from installed app | Set `com.calcx.app` |
| "Version downgrade blocked" | `version_code` ≤ installed code | Bump `version_code` |
| "APK is signed by a different certificate" | different keystore used | Always use the original keystore |
| Install button greyed out | Unknown sources not allowed (API 24-25) | Guide user to allow unknown sources |
| "Server error 404" | wrong manifest path/deployment | Check `server/<channel>/manifest.json` |
| "Signature verification failed" | manifest edited after signing | Re-sign after any edit |
| Update stuck at 0% | server lacks `Accept-Ranges`/ETag? no — download requires reachable URL | Verify URL in a browser |

---

## 12. Manage signing keys securely

- Store `ed25519_private.pem` and `calcx-release.jks` **only** in your secure
  release infrastructure (password manager / encrypted CI secrets).
- Never commit them to any repository, and never embed the private key in the app.
- Rotate the Ed25519 key by updating `CALCX_MANIFEST_PUBKEY` in the app build
  and publishing a new manifest signed with the new key.
- If you rotate the Java signing certificate you must release a **full
  reinstall** (the verifier requires the signing lineage to match the installed app).

---

## Channels

| Channel | File | Audience |
|---|---|---|
| Stable | `server/stable/manifest.json` | All users |
| Beta | `server/beta/manifest.json` | Opt-in users |
| Developer | `server/developer/manifest.json` | Authorized testers |

## Server endpoints (implemented in `server/update_server.py`)

| Endpoint | Purpose |
|---|---|
| `GET /update/manifest/{channel}.json` | latest manifest |
| `GET /update/manifest/{channel}.json.sig` | detached signature |
| `GET /update/history/{channel}.json` | release history |
| `GET /releases/{file}.apk` | APK download (range supported) |

All production endpoints must be HTTPS.
