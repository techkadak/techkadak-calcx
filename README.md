<div align="center">

<img src="docs/banner.svg" alt="CALCX banner" width="100%" />

# ⚡ CALCX — Advanced Calculator

**Premium Android calculator with a production-ready OTA Update Center.**

Google Play In-App Updates _(play build)_ · Secure direct-APK self-update _(direct build)_

[![CI](https://github.com/techkadak/techkadak-calcx/actions/workflows/ci.yml/badge.svg)](https://github.com/techkadak/techkadak-calcx/actions/workflows/ci.yml)
[![Release](https://github.com/techkadak/techkadak-calcx/actions/workflows/release.yml/badge.svg)](https://github.com/techkadak/techkadak-calcx/actions/workflows/release.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.10-7F52FF.svg)](https://kotlinlang.org)
[![Gradle](https://img.shields.io/badge/Gradle-8.9-green.svg)](https://gradle.org)
[![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84.svg)](https://developer.android.com)

**1.0.0 · `versionCode 1` · minSdk 24 · targetSdk 34 · compileSdk 34**

</div>

---

## ✨ Highlights

| | |
|---|---|
| 🧮 **Calculator** | Basic + Scientific modes, BigDecimal precision, live history |
| 🔄 **Update Center** | Dashboard, statuses, release notes, history, channels |
| 🛡️ **Security-first** | Ed25519-signed manifests, SHA-256 verification, certificate checks |
| 🔒 **Two isolated distributions** | `play` → Google Play In-App Updates · `direct` → official installer |
| ⚙️ **Reliability** | WorkManager background download, `.part` resume, retry, notifications |
| 🎨 **Premium UI** | Dark glass design, gradients, animations, themed to your accent |

---

## 📸 Screenshots

| Calculator | Update Center | Release Notes & History |
|---|---|---|
| <img src="docs/screenshot-calculator.svg" width="240" /> | <img src="docs/screenshot-updatecenter.svg" width="240" /> | <img src="docs/screenshot-historical.svg" width="240" /> |

---

## 🚀 Quick start (developers)

```bash
# 1. Clone
git clone https://github.com/techkadak/techkadak-calcx.git
cd techkadak-calcx

# 2. Build direct release (unsigned without keystore env vars)
./gradlew :app:assembleDirectRelease -PCALCX_VERSION_NAME=1.0.0 -PCALCX_VERSION_CODE=1

# 3. Build play release
./gradlew :app:assemblePlayRelease -PCALCX_VERSION_NAME=1.0.0 -PCALCX_VERSION_CODE=1

# 4. Run unit tests (14 engine + 5 manifest tests)
./gradlew :app:testDirectReleaseUnitTest
```

> 📖 **Full publish workflow** (signing, manifest, server, troubleshooting):  
> [`docs/RELEASE_GUIDE.md`](docs/RELEASE_GUIDE.md)

---

## 🗺️ Distribution architecture

CALCX ships as **two independent configurations**; their update mechanics never mix.

| Flavor | Update discovery | Installation |
|---|---|---|
| **`play`** | Google Play In-App Updates (flexible + immediate) | Google Play handles install/restart |
| **`direct`** | Your HTTPS update server (signed manifest) | Official Android PackageInstaller session flow |

Both flavors keep the **same application ID** (`com.calcx.app`) and must use the
**same signing certificate** across releases so installed updates verify.

---

## 🛡️ Security model (direct build)

1. **Manifest authentication** — detached **Ed25519** signature verified against an embedded public key.
2. **Transport** — HTTPS only; non-HTTPS download URLs are rejected.
3. **File integrity** — every APK re-verified with **SHA-256** after download.
4. **Identity** — package name must match installed app; **downgrades blocked**.
5. **Signature** — APK signing certificate must match the installed certificate.
6. **Installation** — official system confirmation; never silent, never bypassed.

---

## 🧱 Architecture

**MVVM + Repository**, with:

- Kotlin Coroutines & `StateFlow`
- Hilt (DI)
- WorkManager (downloads + periodic checks)
- DataStore (preferences + serialized JSON history)
- OkHttp (network, ETag / range support)
- `kotlinx.serialization` (manifest parsing)

```
app/src/main/java/com/calcx/app/
├── calc/            calculator engine (BigDecimal), view model
├── data/            HistoryStore, ApkStore (cache/partial/ready)
├── di/              Hilt modules
├── install/         ApkInstaller (official session flow) + result receiver
├── notify/          notification manager + action receiver
├── update/          UpdateRepository, UpdateChecker, ManifestParser + Verifier,
│                    ChannelManager, DownloadManager/Worker, ApkVerifier,
│                    SettingsRepository, HistoryRepository, Scheduler, receivers
└── ui/              Compose UI (calculator, update center, release notes, history)
app/src/play/java/   PlayInAppUpdateManager (play flavor only)
server/              minimal Python update server (stdlib, no deps)
tools/               Ed25519 key/sign/hash tooling
```

---

## 🗂️ Repository layout

```
📁 techkadak-calcx/
├── app/                 Android app (Kotlin + Compose)
├── server/              update server (stable/beta/developer endpoints)
├── tools/               release tooling (release_keys.py)
├── docs/                RELEASE_GUIDE.md + banners/screenshots
├── .github/workflows/   CI + signed release workflows
├── gradle/              wrapper
└── README.md / LICENSE
```

---

## 🤖 CI / release workflows

| Workflow | When | Produces |
|---|---|---|
| `ci.yml` | push / PR / manual | Tests + compile both flavors + unsigned APK artifacts |
| `release.yml` | manual (tag or dispatch) | **Signed** play/direct APKs, SHA-256 lists, GitHub Release |

> Release secrets (never committed): `CALCX_KEYSTORE_BASE64`,
> `CALCX_KEYSTORE_PASSWORD`, `CALCX_KEY_ALIAS`, `CALCX_KEY_PASSWORD`,
> optional `CALCX_UPDATE_SERVER`, `CALCX_MANIFEST_PUBKEY`.

---

## 📜 License

MIT © 2026 Tech Kadak / CALCX contributors — see [LICENSE](LICENSE).
