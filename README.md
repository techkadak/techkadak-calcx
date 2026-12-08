# CALCX — Advanced Calculator

Premium Android calculator with an integrated, production-ready **OTA update
center**: Google Play In-App Updates (play build) and a secure direct-APK
self-update flow (direct build) with Ed25519-signed manifests, SHA-256
verification, certificate checks, background downloads, update history and
notifications.

> **Note:** this repository contains the source, release tooling and a minimal
> reference update server. Release signing keys are never stored here.

---

## Features

- **Calculator** — basic + scientific modes, BigDecimal precision, history.
- **Update Center** — dashboard, release notes, update history, channels
  (Stable / Beta / Developer), automatic checks and notifications.
- **Two independent distributions**:
  - `play` — Google Play In-App Updates (flexible + immediate).
  - `direct` — self-update via the official Android PackageInstaller flow.
- **Security**:
  - Ed25519 detached signature verification of the update manifest.
  - SHA-256 checksum verification of every downloaded APK.
  - Package-name and signing-certificate verification against the installed app.
  - Downgrade protection, HTTPS-only downloads.
- **Reliability** — WorkManager background download, `.part` files, retry,
  storage checks, network recovery, persistent foreground notification.
- **History** — Room-backed update history (success / cancelled / failed).

## Getting started (developers)

```bash
# Build direct release (unsigned without keystore env vars)
./gradlew :app:assembleDirectRelease -PCALCX_VERSION_NAME=1.0.0 -PCALCX_VERSION_CODE=1

# Build play release
./gradlew :app:assemblePlayRelease -PCALCX_VERSION_NAME=1.0.0 -PCALCX_VERSION_CODE=1

# Run unit tests
./gradlew :app:testDirectReleaseUnitTest
```

See **[docs/RELEASE_GUIDE.md](docs/RELEASE_GUIDE.md)** for the full publish
workflow, signing, manifest creation and troubleshooting.

## Repository layout

```
app/                    Android app (Kotlin + Compose)
  src/main/java/com/calcx/app/
    calc/               calculator engine + view model
    update/             update system (repository, checker, verifier, download, install)
    install/            official APK installer
    notify/             notification manager
    ui/                 premium Compose UI (calculator, update center, release notes)
  src/play/java/        Play In-App Updates (play flavor only)
server/                 minimal Python update server (stdlib)
tools/                  release tooling (Ed25519 keys, sign, hash)
docs/                   documentation
.github/workflows/      CI + release workflows
```

## Architecture

MVVM + Repository pattern with:

- Kotlin Coroutines & StateFlow
- WorkManager (downloads + periodic checks)
- Room (calculate history + update history)
- DataStore (update preferences)
- Hilt (DI)
- OkHttp (network)

## License

See [LICENSE](LICENSE).
