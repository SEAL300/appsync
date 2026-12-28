# AppSync project memory

Last updated: 2026-12-28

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
- Android launcher resource integration is still pending: create adaptive foreground artwork with safe-zone padding, legacy density-specific PNGs, monochrome artwork, and adaptive icon XML; verify the relevant branch build before marking the roadmap item complete.

## Build configuration
- Branch: `beta` is GitHub-only; do not add Play Store flavor code or dependencies here.
- Shizuku SDK/provider enabled; ads and Google UMP SDKs excluded.
- BuildConfig: `SHIZUKU_ENABLED=true`, `ADS_ENABLED=false`.
- Android SDK: compile/target API 34; Java/JVM target 17.
- Build commands: `./gradlew assembleDebug`, `./gradlew assembleRelease`.
- CI builds the GitHub debug/release APKs and runs `testDebugUnitTest`.

## Automated GitHub release publishing
- Workflow: `.github/workflows/publish-release.yml`.
- Trigger: manual `workflow_dispatch` from the `main` branch only.
- Inputs: new semantic version tag (for example `v2.0.1`), integer versionCode greater than the current baseline, release title, pre-release toggle, and optional custom release notes.
- Sets the APK `versionName` from the tag (removing the leading `v`) and versionCode from the supplied input.
- If custom notes are blank, the workflow extracts the `## Unreleased` section from `CHANGELOG.md`.
- Before publishing it validates tag syntax, rejects existing tags/releases, clean-builds `assembleRelease`, and runs `testDebugUnitTest` on `beta`.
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
- OLED, Dark, Light, and System themes with a preset accent-color chooser.

## Core feature summary
- **Local device sharing:** discover and pair nearby Android devices over Wi-Fi or a personal hotspot using QR codes, an 8-digit pairing code, a shared address, or manual connection details. Paired devices can exchange connection details and enable mutual sharing.
- **App management:** scan installed user/system apps, search, sort, filter, inspect package/version/signature details, hide selected apps with a persistent blacklist, and compare app versions across devices.
- **Updated-app sync:** compare both devices and transfer only newer user-app versions in the correct direction; exclude system apps and packages on the persistent hidden-app blacklist, avoid downgrades, and skip known signing-certificate mismatches.
- **Transfers and installs:** send and receive single APKs or split-APK packages; show per-transfer progress, speed, ETA, pause/resume, cancel, retry, and completion state; save/share/delete received files and install through Android PackageInstaller. Optional Shizuku-assisted silent installation is available in the GitHub beta build.
- **Backup and storage:** save received packages, optionally auto-save/auto-install, export the app inventory as CSV, back up installed user apps, inspect received-file metadata, and clear received files or share-cache storage.
- **Appearance and settings:** OLED, Dark, Light, and System themes; a preset accent chooser; theme-aware Home / Updates / Apps / Settings navigation labels and icons; network, storage, installation, permission, and About controls.
- **Distribution:** `beta` is the ad-free GitHub build with Shizuku; `store` is the Play build with ads/consent and without Shizuku.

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
- Connect and Sync compares both devices and sends only strictly newer compatible versions in the correct direction; it excludes system apps and packages hidden by the local Apps blacklist, never downgrades, and does not migrate missing apps through this update-only flow.
- Known signer mismatches are skipped; received packages use the normal validation and automatic-install preference. Unsupported apps, insufficient storage, disconnects, partial retries, and real-device behavior still require testing.
- Share this device includes a shortcut to the same Sync updated apps flow when a peer is connected.

### Appearance, navigation, and distribution
- Dark, OLED, Light, and System appearance modes; preset cyan, purple, green, orange, and pink accent colors; current beta palette uses true-black OLED surfaces and high-contrast text/outlined surfaces.
- Main destinations are Home, Apps, Updates, and Settings. Their bottom-navigation labels and icons use the active theme's text, icon, and indicator colors. The Home screen contains the transfer summary, Share this device, Connect/Compare, Connect and Sync, a Close app action, Share AppSync, and the Received files section.
- `beta` branch: GitHub-only, no ads, optional Shizuku support.
- `store` branch: Play-only, ads/consent enabled, no Shizuku SDK or provider.
- Settings include connection, storage, installation, appearance, permission, About, and optional GitHub-only support controls.

### Roadmap items that must not be mistaken for shipped features
- App widgets and Quick Settings tiles are future work.
- Authenticated encrypted transport is future work; current local transfer traffic is plain HTTP and not end-to-end encrypted.
- HTTP Range resume, full ABI/minimum-Android preflight, additional protocol/security tests, full localization/RTL review, and physical-device verification remain open.

## Performance review (2026-12-28)

- Audited the live `beta` source at commit `cff01ad50cad25381df222476b2debb0e0a8d5ba`; the uploaded ZIP was older and was not used as the write base.
- Static lag rating before optimization: **6/10** (moderate avoidable UI work). This is a source-level engineering estimate, not a measured FPS, frame-time, CPU, or memory benchmark.
- The Apps and Updates screens subscribed to `transferList` with `collectAsState()` but never read the collected value. Each transfer-progress emission could therefore recompose those screens unnecessarily. Those unused subscriptions are removed.
- The Apps screen now remembers its blacklist-filtered list while the app inventory and blacklist remain unchanged.
- The Updates screen now remembers its search-filtered comparison groups and current-tab package list while their inputs remain unchanged.
- App signer fingerprints are cached by package name and `lastUpdateTime`; missing/stale fingerprints are computed with a bounded four-worker executor. Removed packages are pruned from the signature cache. This avoids repeating sequential PackageManager signer lookups on every rescan.
- These changes preserve the existing navigation, visible UI, app filters, comparison results, transfer behavior, and installation flows.
- Remaining performance verification: benchmark app scanning, icon loading, list scrolling, and simultaneous transfer updates on physical Android devices with small and large app inventories. Do not describe a runtime lag score as measured until such profiling is completed.

## Current beta build update — 2026-12-28
- Added a Home-screen **Close app** button beside the retained Share AppSync shortcut. When transfers are active it warns the user to finish or cancel them first; when idle it stops the sharing server and foreground service, removes the task, and terminates the app process.
- Bottom-navigation colors use the active theme. Apps, Updates, and Settings page titles now explicitly use the theme's on-background color. Added Cyberpunk mode with neon magenta/cyan/violet roles and five new accent presets. Renamed Installing to Install options.
- Automatic updated-app sync filters the persistent Apps blacklist on both outgoing and incoming package lists. Existing system-app and signer-mismatch exclusions remain in place, and missing apps are still not migrated by this update-only flow.
- This update is being prepared on the `beta` branch for the user's next release build. Do not mark it released until CI succeeds and physical-device checks have been completed.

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
