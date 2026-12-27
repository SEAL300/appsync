# Changelog

## Unreleased — Repository and Settings updates (2026-12-27)
- Corrected project documentation to use the canonical repository `SEAL300/appsync`.
- Updated project memory with current repository, website, privacy, build, distribution, security, and verification details.
- Refreshed the roadmap to prioritize reliable builds, transfer recovery, compatibility checks, transport encryption, and physical-device testing.
- Documented the GitHub-flavor-only optional PayPal and Bitcoin support section in Settings.
- Recorded the current verification limitation: the latest source still needs a successful clean build and physical-device testing.

## 2.0.0 — AppSync modernization
- Renamed app to AppSync and package ID to `com.appsync.app`.
- Kept GitHub and Play Store variants separate; wired the provided production AdMob App ID and adaptive banner unit for Play release while retaining test ads in debug.
- Replaced cross-thread Compose snapshot transfer writes with `MutableStateFlow`; added bounded parallel transfers, retry, speed/ETA, and immediate server socket cancellation.
- Hardened pairing and uploads with 8-digit codes, per-IP lockout, bounded server threads, local-interface binding, upload limits/free-space checks, exact length validation, and package/signature validation.
- Added real-CIDR subnet logic, mDNS discovery/advertising, app scan caching/parallelization, and icon-load deduplication.
- Added browser downloads, QR display improvements, app filters/sorting, received-file share/cleanup, storage cleanup, System/Material You theme options, network-state updates, and package-install rescan.
- Added IPv4 CIDR and versionCode filename unit tests and project memory documentation.
