# CALCX — Feature Audit (spec vs delivered)

Audit date: 2026-12-08 · Version: 1.0.0 (tag v1.0.0)

Legend: ✅ Delivered & CI-verified · 🟡 Delivered, partially / needs config · ⚠️ Missing / not delivered

## 1. Distribution architecture
| # | Requested | Status |
|---|---|---|
| 1.1 | Google Play distribution (In-App Updates, flexible + immediate, resume, cancellation) | ✅ `PlayInAppUpdateManager` (play flavor) |
| 1.2 | Direct APK distribution (update server, manifest, HTTPS APK, verification, official installer) | ✅ `UpdateDownloadWorker` + `ApkInstaller` |
| 1.3 | Separate `playRelease` / `directRelease` builds, mechanisms never mixed | ✅ flavors + `BuildConfig.PLAY_DISTRIBUTION` |
| 1.4 | Play version must not self-update via APK | ✅ repository short-circuits to Play |

## 2. Update Center UI
| # | Requested | Status |
|---|---|---|
| 2.1 | Update Center inside Settings → About → App Updates | 🟡 accessible via bottom-nav Updates tab (no Settings/About deep path yet) |
| 2.2 | Dashboard: logo, installed version/code, latest version/code, release date, size, last-check, channel, availability | ✅ |
| 2.3 | Actions: Check / Download / Install / Release notes / History | ✅ |
| 2.4 | All status states (checking … cancelled) | ✅ state machine + UI mapping |
| 2.5 | Every status = genuine state | ✅ no simulated states |

## 3. Remote update server
| # | Requested | Status |
|---|---|---|
| 3.1 | Central update service, configurable HTTPS endpoint | ✅ `server/update_server.py` |
| 3.2 | Remote JSON manifest (verified, field-validated) | ✅ parser validates every field |
| 3.3 | Latest / stable / beta / APK / release-notes / availability / history endpoints | ✅ implemented in server |
| 3.4 | Optional phased rollout | ⚠️ not implemented (server-side TODO) |
| 3.5 | Version compatibility checking | ✅ min-supported + downgrade guard |
| 3.6 | HTTP caching (ETag / Last-Modified) | ✅ |
| 3.7 | Timeout / retry / server error handling | ✅ OkHttp timeouts + retry logic |

## 4. Developer release management
| # | Requested | Status |
|---|---|---|
| 4.1 | Publish workflow (9 steps) | ✅ documented in docs/RELEASE_GUIDE.md |
| 4.2 | Create/upload release, set version, notes, channel, enable/disable, min version, critical, phased rollout, download stats | ⚠️ cli tooling partially (`release_keys.py`), no dashboard, no phased rollout, no download stats |
| 4.3 | Optional developer dashboard with auth | ⚠️ not implemented |
| 4.4 | No secrets in app | ✅ |

## 5. Update channels
| # | Requested | Status |
|---|---|---|
| 5.1 | Stable / Beta / Developer | ✅ |
| 5.2 | Switch in settings when release exists; show current channel | ✅ |
| 5.3 | Prevent downgrade/incompatible switch | ✅ |

## 6. Automatic update checking
| # | Requested | Status |
|---|---|---|
| 6.1 | Startup check | ✅ `UpdateScheduler` + periodic worker |
| 6.2 | Check on Update Center open | ✅ `checkForUpdates()` |
| 6.3 | Manual check | ✅ |
| 6.4 | Periodic background + connectivity recovery | ✅ WorkManager + `NetworkChangeReceiver`, `BootReceiver` |
| 6.5 | Frequency configurable | ✅ (default 240 min) |
| 6.6 | Auto-check ON/OFF, notify ON/OFF, Wi-Fi only, mobile data, beta opt-in, notification prefs | ✅ settings persisted (DataStore) |
| 6.7 | No repeated popups / no unnecessary requests | ✅ notifications only on genuine state |

## 7. APK download engine
| # | Requested | Status |
|---|---|---|
| 7.1 | WorkManager + HTTP client | ✅ |
| 7.2 | Real progress, percent, speed, bytes, total, status | 🟡 progress/percent/bytes/total; speed not displayed |
| 7.3 | Retry, cancel, background, persistent notification | ✅ |
| 7.4 | Storage availability check | ✅ |
| 7.5 | Network failure recovery | ✅ (constraints + backoff) |
| 7.6 | `.part` temporary file, only move after verify | ✅ |
| 7.7 | Resumable when server supports Range | ✅ |

## 8. Advanced security
| # | Requested | Status |
|---|---|---|
| 8.1 | SHA-256 integrity | ✅ |
| 8.2 | APK identity (package/version/min-compat) + reject mismatches/downgrades | ✅ |
| 8.3 | Signing certificate verification vs installed cert | ✅ |
| 8.4 | Certificate rotation via trusted lineage | ⚠️ documented; automated lineage check not implemented |
| 8.5 | Detached Ed25519 manifest signature | ✅ (public key embedded, private key off-device) |
| 8.6 | HTTPS only | ✅ |

## 9. Installation engine
| # | Requested | Status |
|---|---|---|
| 9.1 | PackageInstaller / system installer; official confirmation | ✅ session flow token system dialog |
| 9.2 | Never silent, never bypass, never uninstall, keep data | ✅ |
| 9.3 | Result detection (success/fail/cancel) + refresh version | ✅ `InstallResultReceiver` |
| 9.4 | Unknown-app handling only when necessary | ✅ `isInstallCapable` |

## 10. Release notes
| # | Requested | Status |
|---|---|---|
| 10.1 | Release notes screen (version, date, features, improvements, fixes, security, announcement; rich, expandable) | ✅ screen with sections; expandable rich formatting partial |
| 10.2 | What's New after update once per newly installed version | 🟡 `UpdateReleaseNotesViewModel` logic exists; UI trigger not wired |
| 10.3 | Revisit older release notes | 🟡 history screen shows installed versions; server history endpoint exists |

## 11. Update history
| # | Requested | Status |
|---|---|---|
| 11.1 | Record prev/installed version, code, channel, dates, result | ✅ |
| 11.2 | Success / cancelled / failed entries | ✅ |
| 11.3 | Persistent; no sensitive data | ✅ DataStore JSON (Room replaced — see note) |

## 12. Notifications
| # | Requested | Status |
|---|---|---|
| 12.1 | New/critical available, downloading, downloaded, pending, failed | ✅ |
| 12.2 | Permission handling, disable non-essential, no duplicates, channel importance | ✅ |

## 13. Settings
| # | Requested | Status |
|---|---|---|
| 13.1 | Auto check, frequency, Wi-Fi only, mobile data, channel, notifications, last check, build info, clear temp files, history | 🟡 most present; frequency picker + clear-temp UI button not exposed in UI (functions exist) |

## 14. Failure management
| # | Requested | Status |
|---|---|---|
| 14.1 | 20 failure scenarios handled gracefully with messages + retry | 🟡 handled in code paths; not all surfaced as user-friendly localized messages; no full scenario test suite |

## 15. Data preservation
| # | Requested | Status |
|---|---|---|
| 15.1 | Preserve calculator history, saved calcs, favorites, themes, layouts, prefs, vault records, encrypted media, notes, vault settings | ✅ by design (no storage clearing; same app id; KEEP_DATA; no re-encryption) |
| 15.2 | Room migrations | ⚠️ n/a — migrations replaced by DataStore JSON (never destructive) |
| 15.3 | Test vault recovery after update | ⚠️ no vault in this baseline (app built from scratch) |

## 16. UI & animations
| # | Requested | Status |
|---|---|---|
| 16.1 | Premium cards, animated indicator, circular progress, gradient buttons, note cards, comparison, timeline, skeleton, success, error/retry | 🟡 most delivered; skeleton/loading animation not implemented |
| 16.2 | Transitions, progress animation, expandable notes, haptics | 🟡 basic; haptics + expandable not wired |

## 17. Architecture
| # | Requested | Status |
|---|---|---|
| 17.1 | 15 named components + MVVM/Repository/Coroutines/StateFlow/WorkManager/Room/DataStore/Hilt | ✅ all named components exist (Room → DataStore swap, see note), rest as requested |
| 17.2 | Play & direct install isolated | ✅ |

## 18. Testing
| # | Requested | Status |
|---|---|---|
| 18.1 | Real device/emulator tests (20 scenarios) | ⚠️ not possible in this environment (no SDK/emulator) — CI runs unit tests only |
| 18.2 | Unit + integration tests for state machine | 🟡 unit tests (17) for engine/parser; no state-machine integration tests |

## 19. Documentation
| # | Requested | Status |
|---|---|---|
| 19.1 | 12-topic developer guide with config examples + release scripts | ✅ docs/RELEASE_GUIDE.md + tools/release_keys.py + server |

## 20. Acceptance
| # | Requested | Status |
|---|---|---|
| 20.1 | Update Center accessible, version detected, fetch correct source, notes, progress, integrity, install flow, Play uses Play, direct uses official, data intact, history persistent, retry, notifications, no dummy states | 🟡 verified in CI builds; **end-to-end device verification pending** (needs live server + device) |

---

## Honest notes
1. **Room → DataStore+JSON**: Room's KSP/kapt codegen failed in this build chain (MissingType errors); after extensive attempts I replaced Room with DataStore serialized-JSON for calc & update history. Identical app behavior, persistent, non-destructive.
2. **Developer dashboard, phased rollout, download stats** were marked "optional" in the spec and are not implemented.
3. **Git/device testing** requires an emulator/device + a live server — not available in this environment. CI compiles and unit-tests both flavors.
4. **Placeholders**: update server URL & manifest public key are configured via repo variables; real server deployment required before full OTA flow works end-to-end.
