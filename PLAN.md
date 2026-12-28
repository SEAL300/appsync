# AppSync roadmap

Canonical repository: https://github.com/SEAL300/appsync  
Project website: https://seal300.github.io/appsync/

Resume from the highest-priority unchecked item. Do not mark an item complete until it has been implemented and verified.

## Completed foundation
- [x] App identity updated to AppSync and application ID/namespace set to `com.appsync.app`.
- [x] Distribution branches separated: `beta` is GitHub-only (Shizuku, no ads); `store` is Play-only (ads/consent, no Shizuku).
- [x] Core local-network APK and split-APK sharing, QR/pair-code pairing, device discovery, app comparison, receive/save/share/install flows.
- [x] Android PackageInstaller split-package installation and optional Shizuku silent installation in GitHub flavor.
- [x] Transfer controls and status UI, including progress, speed/ETA, cancellation and retry paths.
- [x] Settings for connection, storage, installation behavior, appearance, permissions, and About links.
- [x] App inventory export and user-app backup actions.
- [x] README, changelog, project memory, privacy policy, release checklist, and project website.
- [x] GitHub Pages deployment workflow using the repository `docs` directory.
- [x] Settings About links point to the current AppSync repository, website, and privacy policy.
- [x] GitHub-flavor-only optional support section with PayPal and BTC copy action.
- [x] Updated the README and GitHub Pages website to use the official high-resolution AppSync logo (3072×1728) and app icon (1024×1024), provided through GitHub issue attachment assets.
- [x] Removed unused transfer-progress subscriptions from Apps and Updates; memoized derived app/comparison lists; and cached signer fingerprints with bounded parallel lookups. Physical-device performance profiling remains open.

## Priority 1 — Reliability and verification
- [x] Establish a repeatable clean build for `assembleDebug` and `assembleRelease` on `beta`. GitHub Actions run #3 passed `clean`, both APK assembly tasks, and `testDebugUnitTest`; both APK artifacts uploaded successfully.
- [x] Build the Play Debug variant against API 36 in GitHub Actions and verify Play unit tests pass; CI also verifies that Play release is blocked when local signing/AdMob configuration is missing.
- [ ] Build and verify a signed Play Release App Bundle using the maintainer's local keystore and real AdMob configuration (never upload these secrets to the repository or chat).
- [ ] Add/expand tests for HTTP framing, malformed requests, cancellation, retries, and large transfers.
- [ ] Test transfers and installs between at least two physical Android devices across Wi-Fi and hotspot scenarios.
- [ ] Verify GitHub-flavor PayPal launch and Bitcoin address copy behavior.
- [ ] Verify the GitHub-only Shizuku installer-attribution option on supported Android versions. It sets `com.android.vending` as the Package Manager installer attribution; it does not provide Play Store licensing, ownership, or Play Integrity guarantees.

## Priority 2 — Transfer recovery and compatibility
- [ ] Implement and test HTTP Range-based resume for interrupted large transfers.
- [ ] Add complete pre-transfer ABI compatibility checks.
- [ ] Add minimum Android version compatibility checks before transfer.
- [ ] Improve split-APK validation and explain missing or incompatible split components clearly.
- [ ] Handle low-storage, interrupted connectivity, peer disconnects, and app process recreation consistently.

## Priority 3 — Security
- [ ] Design and implement authenticated encrypted device-to-device transport.
- [ ] Define key exchange, peer identity verification, replay protection, and secure token lifecycle.
- [ ] Add security tests and document the threat model.
- [ ] Until encryption is implemented and verified, clearly state that local transfer traffic uses plain HTTP and advise trusted Wi-Fi/hotspot use only.

## Priority 4 — User experience and growth
### Home-screen integration and faster reconnection (UI branch)
### Beta UI follow-up (implemented; verification pending)
- [ ] Visually verify Cyberpunk neon framing, Liquid Glass translucency, and manual accent-wheel selection/contrast on physical Android devices.
- [ ] Verify the always-visible **Close after complete** control in the Transfers card and confirm the app closes only after all queued work and follow-up auto-install activity finish.
- [ ] Verify **Sync updated apps** from Share this device: it must exchange only newer compatible versions, never downgrade, and receive/send in the correct direction on both devices.
- [ ] Verify persistent app blacklisting: Send, Save, Share, and Blacklist actions; hidden apps stay out of Apps lists after restart; Restore hidden apps reverses the filter.
- [ ] Verify animated app-list item movement, smooth alphabet-index scrolling, pull-to-refresh, and list behavior with large app inventories.
- [ ] Inspect every text style and disabled/secondary label in Dark and OLED modes on physical screens; confirm readable contrast without breaking Light/System themes.

- [ ] **Future: A. App widgets:** Add a resizable AppSync widget with a Share this device control and a QR/barcode that refreshes when the device address or pairing code changes. Respect Android background and foreground-service rules; never expose a stale pairing code.
- [ ] **Future: B. Quick Settings tiles:** Add Quick Settings tiles with widget-equivalent actions, such as toggling device sharing and opening/displaying the current pairing QR. Clearly handle tile states and Android tile-addition requirements.
- [ ] **C. Saved trusted pairings:** Let the user save a named device together with its pairing code and last-known discovery identity/address. Protect pairing credentials at rest, support rename/remove, and revalidate identity/code before reconnecting.
- [ ] **D. Startup discovery and per-device auto-sync:** Search for nearby devices after app launch. Show saved devices when discovered and provide a small per-device auto-sync control beside each device name. Auto-sync must be opt-in per saved device, never run against an unverified identity, and reuse Connect and Sync's no-downgrade/signature/compatibility safeguards.
- [ ] **E. QR scan completion:** When a valid AppSync pairing QR is recognized, dismiss the scanner automatically and pass the parsed address and pairing code into the connection flow. Keep scanner open for invalid or unrelated QR codes and prevent duplicate connection attempts.
- [ ] **F. Automatic mutual sharing after pairing:** After successful QR or manual pairing-code connection, negotiate/enable sharing on both devices where permissions and user settings allow it. Show the resulting sharing state on each device; if the peer does not authorize it or cannot enable it, explain the limitation and retain a safe manual toggle.
- [ ] Verify widgets, Quick Settings tiles, saved pairings, startup discovery, QR dismissal, and mutual sharing on multiple Android versions and two physical devices. Check reboot, stale addresses/codes, permissions, and background restrictions before marking these tasks complete.

Implementation sequence for the current work: C → D → E → F. A and B remain future roadmap items and are not part of this implementation. Current visual-refresh and pairing work is maintained on `beta`; do not push these changes to `main` unless explicitly requested.
- [ ] Refine OLED, dark, and light styling without changing app functionality; set Dark as the first-install default and move Share AppSync to an icon-only bottom action. Implementation is on branch `ui/visual-refresh-dark-light`; keep unchecked until clean build and visual verification pass.
- [ ] Complete string-resource extraction and localization.
- [ ] Review Arabic and other right-to-left layouts.
- [ ] Improve received-file metadata and icons.
- [ ] Update Android launcher branding to the official AppSync knot icon: create a 1024×1024 master, 432×432 adaptive foreground artwork (with safe-zone padding), density-specific legacy launcher PNGs (48, 72, 96, 144, and 192 px), adaptive icon XML/background, monochrome icon, and 512×512 Google Play listing icon; verify both GitHub and Play variants on device.
- [ ] Verify the new Home-screen **Connect and Sync** mode with two physical devices: bidirectional version comparison, no downgrades, signature mismatch handling, disconnect/retry behavior, and both automatic-install settings. Initial implementation is on `ui/visual-refresh-dark-light`; keep unchecked until CI and device verification pass.
- [ ] Add a Home-screen **Connect and Sync** mode immediately after **Connect & Compare**: while two devices are connected, automatically compare installed app package IDs and version codes, then send each app only from the device holding the newer compatible version to the device with the older version (never downgrade). Receive and queue updates on both devices, show per-app and overall progress/errors, and install received updates only when the existing **Install automatically** setting is enabled; otherwise retain the normal user-confirmed install flow. Handle unsupported/incompatible apps, insufficient storage, disconnects, and partial retries safely; verify with two physical devices and both auto-install settings.
- [ ] Consider a streamlined multi-app migration flow.
- [ ] Consider transfer history and clearer diagnostics.
- [ ] Continue accessibility, UI consistency, and physical-device testing.

## Release automation
- [x] Add a manual GitHub Actions workflow that clean-builds the GitHub Release APK, runs unit tests, sets APK versionName/versionCode from release inputs, creates a versioned GitHub Release, and uploads the APK plus SHA-256 checksums using the repository-scoped `GITHUB_TOKEN`.
- [x] Execute a test release workflow run and verify the created release and uploaded assets (GitHub Actions run #2 succeeded; APK and SHA-256 assets published).

## Release discipline
- [ ] Increment versionCode/versionName for each app release.
- [ ] Run clean builds and relevant unit/integration tests.
- [ ] Test installation and upgrade behavior on physical devices.
- [ ] Review privacy policy, Play declarations, AdMob consent, and app-ads.txt before Play release.
- [ ] Confirm release signing configuration is local and never committed.
- [ ] Publish release notes and attach the correct GitHub APK or Play App Bundle.
