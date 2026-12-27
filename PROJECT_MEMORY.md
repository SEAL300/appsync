# AppSync project memory

Last updated: 2026-12-27

## Project identity
- App name: **AppSync**.
- Android namespace and application ID: `com.appsync.app`.
- Canonical public repository: https://github.com/SEAL300/appsync
- Default branch: `main`.\n- Active development branch for the current UI/pairing work: `beta`; keep `main` unchanged unless explicitly requested.
- Project website: https://seal300.github.io/appsync/
- Privacy policy: https://seal300.github.io/appsync/privacy-policy.html
- Android package migration from the former SyncDrop identity to `com.appsync.app` is a new Android identity; it does not update an installation using the old package ID.

## Brand identity
- Official visual direction: dark navy/black backgrounds with a translucent cyan-to-blue-to-violet interwoven knot icon and a clean white APPSYNC wordmark.
- Official logo artwork: 3072×1728 PNG, uploaded to GitHub issue #2 as https://github.com/user-attachments/assets/2040cef4-d69e-470c-87dc-3e9439aaa296.
- Official app icon artwork: 1024×1024 PNG, uploaded to GitHub issue #2 as https://github.com/user-attachments/assets/2085431f-d661-40d0-ac88-106e5c863107. A 512×512 variant is also attached to the issue.
- The repository README and GitHub Pages website use the official uploaded images directly. The source PNGs are currently hosted as GitHub issue attachment assets, not committed as binary files under `docs/assets/`.
- Android launcher resource integration is still pending: create adaptive foreground artwork with safe-zone padding, legacy density-specific PNGs, monochrome artwork, and adaptive icon XML; verify both product flavors before marking the roadmap item complete.

## Build configuration
- Product flavors:
  - `github`: Shizuku integration enabled; ads disabled.
  - `play`: Shizuku disabled; AdMob and UMP consent enabled.
- Current declared version: `versionCode 4`, `versionName 2.0.0`.
- Minimum SDK: 24 (Android 7.0).
- Java/JVM target: 17.
- Gradle wrapper: 8.13; Android Gradle Plugin: 8.13.0; Kotlin: 2.3.0.
- Standard build commands:
  - `./gradlew assembleGithubDebug`
  - `./gradlew assembleGithubRelease`
  - `./gradlew assemblePlayDebug`
  - `./gradlew bundlePlayRelease -PplayBuild=true`
- The Play bundle command uses API 36 configuration. GitHub Actions has successfully built the Play Debug APK against API 36 and run Play unit tests.
- CI verifies that `bundlePlayRelease` fails with the explicit missing-configuration guard when local `keystore.properties` is absent. A signed Play Release App Bundle still needs verification with the maintainer's local keystore and real AdMob values.
- GitHub Actions workflow `.github/workflows/android-build.yml` runs JDK 17, Android SDK setup, wrapper validation, GitHub debug/release builds, Play API 36 debug build, and flavor unit tests.

## Automated GitHub release publishing
- Workflow: `.github/workflows/publish-release.yml`.
- Trigger: manual `workflow_dispatch` from the `main` branch only.
- Inputs: new semantic version tag (for example `v2.0.1`), integer versionCode greater than the current baseline, release title, pre-release toggle, and optional custom release notes.
- Sets the APK `versionName` from the tag (removing the leading `v`) and versionCode from the supplied input.
- If custom notes are blank, the workflow extracts the `## Unreleased` section from `CHANGELOG.md`.
- Before publishing it validates tag syntax, rejects existing tags/releases, clean-builds `assembleGithubRelease`, and runs `testGithubDebugUnitTest`.
- Publishes one APK named `AppSync-<tag>-github.apk` and a `SHA256SUMS.txt` file as release assets.
- Uses the repository-provided `GITHUB_TOKEN` with workflow permission `contents: write`; no personal access token or committed secret is required.
- Release automation was verified end-to-end: GitHub Actions run #2 completed successfully and published the versioned release with APK and SHA-256 assets.
- The GitHub release APK follows the existing GitHub flavor signing configuration. Review signing and installation/upgrade behavior before broad distribution.

## Product capabilities documented in the repository
- Local Wi-Fi/hotspot discovery and device pairing using QR codes or pairing codes.
- Installed-app comparison between connected Android devices.
- APK and split-APK send, receive, save, share, and installation flows.
- Android PackageInstaller session support for split APK installation.
- Optional Shizuku-assisted silent installation in the GitHub flavor.
- Transfer pause, resume controls where supported by the current transfer flow, cancel, retry, progress, speed, and ETA.
- Received-file management, storage/cache cleanup, app inventory export, and app backup actions.
- System theme and optional Material You colors.

## Complete product feature inventory (preserve existing behavior)

### Device discovery, pairing, and connection
- Local Wi-Fi and personal-hotspot networking; local address detection and subnet-aware device discovery, including mDNS advertisement/discovery.
- Pair/connect using an 8-digit pairing code, QR code/link, manual IP/address entry, nearby-device discovery, and token-authenticated requests.
- Share this device mode exposes the pairing code, local address, copy actions, and QR display.
- Saved trusted pairings, startup discovery, per-device auto-sync, automatic QR scanner dismissal, and mutual sharing after pairing are tracked as beta work; do not describe each as complete until device verification is finished.

### App inventory and comparison
- Scan installed user and system apps; search by app name/package; filter by category, split APK, outdated, and missing status; sort by name, size, and last update.
- Alphabetical sticky sections and letter-index navigation; pull-to-refresh and app information including package, version, update date, APK-part count, size, and signer fingerprint.
- Persistent blacklist hides selected packages from the Apps list; the current beta UI supports Send, Save, Share, and Blacklist actions plus restoring all hidden apps.
- Compare installed apps with a connected peer and distinguish same, newer, older, and missing versions.

### Transfer, receiving, backup, and installation
- Send APKs and split-APK ZIP packages; receive, save to a chosen folder, share through Android Sharesheet, and install received packages.
- Track per-app and overall progress, transfer speed, ETA, queued/running/paused/done/failed states, pause/resume, cancel, retry, and clear finished transfers.
- Automatic receive, optional automatic save/install, install-after-receive, delete-after-install, and optional Shizuku-assisted silent install in the GitHub flavor.
- Android PackageInstaller sessions support split-package installation; package/signature/version validation protects single APK updates.
- Export app inventory as CSV; back up installed apps; manage received files and shared cache; view received metadata/icons and clean storage.
- Close after complete: optional app shutdown after all queued transfer work has finished; the beta UI exposes the control in the Transfers card.

### Automatic update synchronization
- Connect and Sync compares both devices and sends only strictly newer compatible versions in the correct direction; never downgrade and do not migrate missing apps through this update-only flow.
- Known signer mismatches are skipped; received packages use the normal validation and automatic-install preference. Unsupported apps, insufficient storage, disconnects, partial retries, and real-device behavior still require testing.
- Share this device includes a shortcut to the same Sync updated apps flow when a peer is connected.

### Appearance, navigation, and distribution
- Dark, OLED, Light, and System appearance modes; optional Material You colors; current beta palette uses true-black OLED surfaces and high-contrast text/outlined surfaces.
- Main destinations include Home, Apps, Updates, Received files, and Settings; Home includes transfer summary, Share this device, Connect/Compare, Connect and Sync, and Share AppSync.
- GitHub flavor: no ads and optional Shizuku support; Play flavor: ads/consent and no Shizuku.
- Settings include connection, storage, installation, appearance, permission, About, and optional GitHub-only support controls.

### Roadmap items that must not be mistaken for shipped features
- App widgets and Quick Settings tiles are future work.
- Authenticated encrypted transport is future work; current local transfer traffic is plain HTTP and not end-to-end encrypted.
- HTTP Range resume, full ABI/minimum-Android preflight, additional protocol/security tests, full localization/RTL review, and physical-device verification remain open.

## Current Settings and distribution links
The Settings screen on `main` includes:
- Project GitHub link: https://github.com/SEAL300/appsync
- Website link: https://seal300.github.io/appsync/
- Privacy policy link: https://seal300.github.io/appsync/privacy-policy.html
- GitHub-flavor-only Support AppSync section:
  - PayPal: https://www.paypal.com/ncp/payment/9X58FB7C9ZPTW
  - Bitcoin address (Bitcoin network / BTC only): `bc1qydw7v2k44rdhx9729ledhjtku2ygv0pdsukaq33ha8jvd052fplqm5zmq3`
  - The BTC address is displayed with a copy action and a network/irreversibility warning.
- Support links are gated by `BuildConfig.SHIZUKU_ENABLED`; they appear in the GitHub flavor and not the Play flavor.
- These are optional support methods, not required payments or app functionality.

## Ads and local configuration
- AdMob App ID: `ca-app-pub-3014127140592916~6166972880`.
- Adaptive banner unit: `ca-app-pub-3014127140592916/1318291689`.
- Debug builds use Google's test ad IDs.
- Play release configuration can be overridden through local `keystore.properties`.
- Never commit signing keys, passwords, tokens, or private local configuration. `keystore.properties` and `local.properties` are excluded from Git.
- Confirm the AdMob app registration matches `com.appsync.app` before Play distribution.

## Network and security notes
- Local transfer traffic currently uses plain HTTP and is **not encrypted**. Do not claim that transfers are encrypted.
- Recommend use only on a trusted Wi-Fi network or personal hotspot; avoid public/untrusted networks for sensitive transfers.
- QR pairing carries the pairing token in the URL fragment; requests use the `X-AppSync-Token` header. Legacy `X-SyncDrop-Token` compatibility is documented in the implementation notes.
- Existing upload limits, available-storage checks, pairing protections, and package metadata checks do not replace transport encryption or Android package verification.
- Treat protocol parsing, malformed requests, and large-file transfer behavior as areas requiring continued testing.

## Completed repository and documentation work
- Canonical repository is `SEAL300/appsync` on `main`; do not refer to `SEAL300/SyncDrop` as the current repository.
- README, changelog, roadmap, release checklist, privacy policy, and this project memory are maintained in the repository.
- GitHub Pages website is deployed from the `docs` directory using GitHub Actions.
- Settings screen links now point to the AppSync repository and AppSync Pages site.
- GitHub flavor Settings includes PayPal and Bitcoin support options.
- README and GitHub Pages now display the official high-resolution logo and app icon from GitHub issue #2.
- Keep the app's About links and repository website URLs synchronized when URLs change.

## Verification status
- GitHub Actions run #3 passed the clean GitHub build and debug unit-test task.
- GitHub Actions run #26 passed the Play API 36 Debug build and Play unit tests. The CI workflow now also verifies that a Play Release is blocked without local signing/AdMob configuration.
- GitHub Actions run #2 successfully published the GitHub release and its APK/checksum assets.
- A signed Play Release App Bundle has not yet been built because the maintainer's local signing keystore and credentials are not available in CI.
- Still verify transfers/installations on at least two physical Android devices, and verify PayPal launch and Bitcoin copy behavior in a GitHub-flavor build.

## Next priorities
1. Build and verify a signed Play Release App Bundle using the maintainer's local AdMob and signing configuration.
2. Expand protocol tests for HTTP framing, malformed requests, cancellation, retries, and large transfers.
3. Test transfers and installs between at least two physical Android devices across Wi-Fi and hotspot scenarios.
4. Complete and test interrupted-transfer recovery using HTTP Range/resume.
5. Add stronger transport security, preferably authenticated encrypted device-to-device transfers.
6. Improve ABI and minimum Android version compatibility checks before transfer.
7. Review localization and right-to-left layouts.
8. Integrate and verify the official AppSync launcher icon across adaptive, legacy-density, monochrome, and Play listing resources.
9. Improve multi-app migration workflow and transfer history after core reliability/security work.

## Working rules for future changes
- Inspect the current `main` branch before editing; do not rely on stale local copies.
- Preserve Git history. Do not force-push or delete/reinitialize `.git`.
- Fetch the current file SHA before updating an existing GitHub file.
- Never commit credentials, signing material, tokens, or private user data.
- Update this file, `CHANGELOG.md`, and `PLAN.md` when project status or architecture materially changes.
