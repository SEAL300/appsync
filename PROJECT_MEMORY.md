# AppSync project memory

## Identity and build variants
- Display name: **AppSync**.
- Android namespace and application ID: `com.appsync.app`.
- GitHub repository remains `https://github.com/SEAL300/SyncDrop` (the repo name was not changed).
- Gradle flavors: `github` (full feature set including Shizuku, no ads) and `play` (Play Store distribution, AdMob + UMP consent, no Shizuku).
- Build commands: `./gradlew assembleGithubDebug`, `./gradlew assembleGithubRelease`, `./gradlew assemblePlayDebug`, `./gradlew bundlePlayRelease -PplayBuild=true`.
- `playBuild=true` raises compile/target SDK to 36. Current baseline: minSdk 24, versionCode 4, versionName 2.0.0.
- Package migration from `com.syncdrop.app` to `com.appsync.app` is a new Android identity; it cannot update the old installed package.

## AdMob configuration
- App ID: `ca-app-pub-3014127140592916~6166972880`.
- Adaptive banner unit: `ca-app-pub-3014127140592916/1318291689`.
- Play release uses these defaults; `keystore.properties` can override. Debug builds intentionally use Google's test IDs. Confirm the AdMob app registration matches `com.appsync.app`.
- Play build has UMP consent and anchored adaptive banner integration, placed on Home and Settings. GitHub flavor compiles a no-op ads implementation and excludes the ads SDK.

## Core product features already present
- Local-network APK/split-APK sharing over hotspot/Wi-Fi.
- Pair-code QR, device discovery, peer app comparison, send/receive/save/share/install.
- Native split APK installation through one `PackageInstaller.Session`; GitHub flavor additionally supports Shizuku silent install.
- Pause/resume/cancel, foreground `dataSync` service, notification controls, wake lock and Wi-Fi lock.
- Signing-certificate hashes are compared during app comparison.
- Separate `github` and `play` flavors with different ads/Shizuku policies.

## Modernization changes completed in current working copy
1. Identity/build hygiene: AppSync label, `com.appsync.app`, Gradle 8.13 with AGP 8.13 and Kotlin 2.3, executable `gradlew`, proguard package rules updated, unused version catalog entries removed, version bumped to 4 / 2.0.0.
2. Reliability/security: `MutableStateFlow` transfer state, latest-transfer index, 2-worker transfer concurrency, retry, server-side cancellation, fixed-length APK uploads, 256 KiB buffers, strict upload byte count, max upload size, free-space check, package/signature archive validation, 8-digit pair code, per-IP auth lockout, bounded server executor, local-interface binding for local-only mode, real CIDR subnet matching.
3. Discovery/performance: mDNS `_syncdrop._tcp.` advertisement/discovery with fallback sweep, app scan cache and parallel metadata scan, user apps first, density-aware deduplicated icon loads.
4. UX: speed/ETA, async QR with white quiet-zone card and keep-screen-on, browser download page, Show all received files, share/clear received files, storage usage/cache cleanup, system theme + optional Material You, actual network interface label, copy IP/code, collapse connect form after connection, live network callback, package-change rescan, app sort and quick filters, sent-awaiting-install status.
5. Added IPv4 CIDR and versionCode filename unit tests.

## Important implementation notes
- Local server uses plain HTTP on the local network; do not describe transfers as encrypted. QR pairing stores the code in the URL fragment (not the query string); requests send it in `X-AppSync-Token` (legacy `X-SyncDrop-Token` is accepted for compatibility).
- Local-network-only mode binds the server socket to the selected local IPv4 address and checks the real interface prefix.
- Uploads are limited to 2 GiB and checked against available disk space. Incoming APK metadata is validated against advertised package name and signer hash when provided.
- Browser downloads use authenticated fetch + Blob; this is convenient for small/medium apps but can consume browser memory for very large APKs.
- Transfer concurrency is deliberately capped at 2 to avoid saturating low-memory phones or Wi-Fi.
- The current `SyncServer` remains a small custom HTTP server; test protocol framing and malformed requests carefully before public release.

## Outstanding roadmap
- HTTP Range/resume for interrupted large transfers.
- More complete ABI/minSdk pre-transfer compatibility checks.
- Full string-resource localization/RTL review.
- HTTP Range/resume support and expanded protocol/end-to-end tests.
- Run Android Gradle builds/tests on a network-enabled Android build environment and test two physical devices.
