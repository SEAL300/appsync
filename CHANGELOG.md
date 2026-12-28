# Changelog

## Unreleased — Theme, headers, and app exit follow-up (2026-12-29)
- Fixed Apps, Updates, and Settings page titles to explicitly use the active theme's on-background color.
- Added Cyberpunk appearance mode with a violet-black palette and neon magenta, cyan, and violet roles.
- Expanded accent choices from five to ten: cyan, purple, green, orange, pink, red, yellow, indigo, mint, and coral.
- Renamed the Installing settings section to **Install options**.
- Close app now stops sharing and its foreground service, removes the task, and terminates AppSync's process after a short cleanup delay. Active transfers remain protected.
- Android does not expose a normal self-service API to place an app in the system Force stop state; process termination is the strongest safe in-app exit and does not override Android's force-stop controls.

## Unreleased — Home exit, theme navigation, and sync exclusions (2026-12-28)
- Added a **Close app** action at the bottom of Home while retaining the Share AppSync shortcut.
- The close action stops sharing and the foreground service when idle; it warns the user to finish or cancel active transfers instead of interrupting them.
- Applied the active theme's color scheme to the bottom navigation surface, icons, selection indicator, and Home / Updates / Apps / Settings labels so they remain readable in Dark and OLED modes.
- Automatic **Sync updated apps** now skips packages hidden with the persistent Apps blacklist in both send and receive directions, in addition to its existing system-app and signing-mismatch exclusions.
- CI and physical-device verification are required before this update is treated as release-ready.

## Unreleased — Performance and scan efficiency (2026-12-28)
- Removed unused transfer-progress subscriptions from Apps and Updates so frequent progress events no longer trigger pointless screen recompositions.
- Memoized the Apps blacklist filter and the Updates search/comparison result lists to avoid rebuilding them on unrelated state changes.
- Cached signer fingerprints by package and app update timestamp, and computed cache misses with a bounded four-worker pool instead of sequential PackageManager lookups.
- Preserved all existing app, transfer, pairing, installation, navigation, and theme behavior. Runtime profiling and physical-device verification remain required.

## Unreleased — Pairing and auto-sync refinements
- Reduced the idle Transfers message to one compact line.
- Automatic synchronization now excludes system apps and opens the pairing QR code when enabled.
- Added an authenticated pairing exchange so connected AppSync devices can share their address and pair code and establish the reverse connection automatically.


## Unreleased — Automatic sync and compact navigation
- Made the Apps alphabet rail swipeable so users can scrub through letters and jump to matching app groups.
- Added a Home-screen automatic updated-app sync control. It enables device sharing and starts the existing bidirectional newer-version sync automatically after a connection is established.
- Replaced text-heavy accent-color chips with compact circular swatches and made the appearance theme selector horizontally scrollable on narrow screens.

## Unreleased — Beta transfer and Apps UI follow-up (2026-12-27)
- Fixed the app-list item animation to use the supported Compose `Modifier.animateItem()` API so CI compilation can proceed.
- Restored an always-accessible **Close after complete** control in the Transfers card, backed by the existing transfer-completion shutdown behavior.
- Added **Sync updated apps** to Share this device; it invokes the existing bidirectional comparison flow, which sends only strictly newer compatible versions and avoids downgrades.
- Added persistent app blacklisting with Send, Save, Share, and Blacklist actions; hidden packages are excluded from the Apps list and can be restored together.
- Added animated placement for app-list items and a Restore hidden apps action.
- Increased secondary-text and outline contrast in Dark and OLED palettes.
- Build, visual inspection, and two-device transfer verification are still required before treating these changes as release-verified.

## Unreleased
- Added a GitHub-flavor-only Settings option to set Google Play (`com.android.vending`) as the installer attribution for Shizuku installs. This is attribution only; it does not install through Play Store or grant Play licensing, ownership, or Integrity status.
- Scanning a valid AppSync QR now automatically starts Share this device on the scanning phone without opening its own QR dialog, then connects to the peer that is already sharing.
- Implemented privileged Shizuku installer attribution using Android's package-manager install-session `-i` option; the option is restricted to the GitHub flavor and explicitly does not bypass Play licensing/Integrity checks. — Home-screen integration and faster reconnection (2026-12-27)
- App widgets and Quick Settings tiles remain future roadmap items.
- Current implementation scope is saved trusted pairings, startup discovery with per-device auto-sync, automatic QR scanner dismissal, and mutual sharing after successful pairing (C–F).
- Work is restricted to `ui/visual-refresh-dark-light`; `main` is intentionally untouched.


## Unreleased — Connect and Sync (2026-12-27)
- Added a Home-screen **Connect and Sync** action for connected devices with sharing enabled on both phones.
- Compares apps installed on both devices and queues only strictly newer versions in the correct direction; it does not migrate missing apps or downgrade apps.
- Skips apps with known signing-certificate mismatches and uses the existing receive validation and automatic-install preference.


## Unreleased — Home and theme refinement (2026-12-27)
- Set Dark as the first-install default while preserving OLED, Light, and System choices.
- Made OLED backgrounds and primary surfaces true black, with subtle elevated surfaces and cyan/violet accents.
- Kept the existing Home screen features and moved Share AppSync to a compact icon-only button at the bottom.
- Reduced the in-app AppSync mark size slightly; retained the official branding assets.


## Unreleased
- Refresh the app's visual system with a deep navy, cyan, and violet palette, gradient ambience, and softer outlined cards.
- Replace the in-app and adaptive launcher mark with the updated AppSync-inspired ribbon symbol; reduce its launcher foreground footprint for safer icon spacing.

## Unreleased

### Official AppSync branding
- Replaced the previous approximate README and website artwork with the official AppSync logo (3072×1728) and app icon (1024×1024) supplied in GitHub issue #2.
- Updated the GitHub repository README and GitHub Pages website header, hero logo, and favicon to use the official artwork.
- Kept Android launcher resource integration as an unchecked roadmap item; adaptive, legacy-density, monochrome, and Play listing resources still require implementation and device verification.

### Automated GitHub releases
- Successfully executed the manual release workflow; GitHub Actions run #2 published the versioned release with the APK and SHA-256 checksum assets.
- Added a manual GitHub Actions release workflow that clean-builds the GitHub Release APK and runs debug unit tests before publishing.
- The workflow creates a versioned GitHub Release, attaches the APK and SHA-256 checksum file, and uses the repository-scoped `GITHUB_TOKEN` with `contents: write` permission.
- Release notes default to this Unreleased changelog section; optional custom notes and pre-release publishing are supported.
- Release tags set the APK versionName, and a required versionCode input sets the APK versionCode.
- Added tag-format validation and checks that prevent reusing an existing release tag.

### Play build and release verification
- Confirmed the Play Debug APK builds against Android API 36 and Play debug unit tests pass in GitHub Actions.
- Added a CI check that confirms a Play Release bundle is rejected when local signing and AdMob configuration is absent.
- Added Git ignore rules for `local.properties`, `keystore.properties`, JKS/keystore files, and Android build output so private signing material is not accidentally committed.
- A signed Play Release App Bundle still requires validation with the maintainer's local keystore and AdMob configuration.

### CI build verification
- Fixed GitHub Actions Gradle wrapper invocation by running the wrapper through Bash.
- Verified a clean GitHub-flavor CI build: `assembleGithubDebug`, `assembleGithubRelease`, and `testGithubDebugUnitTest` all passed.
- Uploaded the GitHub debug and release APK artifact successfully.
- Added Android API 36 Play Debug build and Play unit-test tasks to CI; Play release signing remains a separate local configuration requirement.

### Repository and Settings updates
- Corrected project documentation to use the canonical repository `SEAL300/appsync`.
- Updated project memory with current repository, website, privacy, build, distribution, security, and verification details.
- Refreshed the roadmap to prioritize reliable builds, transfer recovery, compatibility checks, transport encryption, and physical-device testing.
- Documented the GitHub-flavor-only optional PayPal and Bitcoin support section in Settings.

## 2.0.0 — AppSync modernization
- Renamed app to AppSync and package ID to `com.appsync.app`.
- Kept GitHub and Play Store variants separate; wired the provided production AdMob App ID and adaptive banner unit for Play release while retaining test ads in debug.
- Replaced cross-thread Compose snapshot transfer writes with `MutableStateFlow`; added bounded parallel transfers, retry, speed/ETA, and immediate server socket cancellation.
- Hardened pairing and uploads with 8-digit codes, per-IP lockout, bounded server threads, local-interface binding, upload limits/free-space checks, exact length validation, and package/signature validation.
- Added real-CIDR subnet logic, mDNS discovery/advertising, app scan caching/parallelization, and icon-load deduplication.
- Added browser downloads, QR display improvements, app filters/sorting, received-file share/cleanup, storage cleanup, System/Material You theme options, network-state updates, and package-install rescan.
- Added IPv4 CIDR and versionCode filename unit tests and project memory documentation.
