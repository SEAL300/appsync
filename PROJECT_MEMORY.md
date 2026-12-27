# AppSync project memory

Last updated: 2026-12-27

## Project identity
- App name: **AppSync**.
- Android namespace and application ID: `com.appsync.app`.
- Canonical public repository: https://github.com/SEAL300/appsync
- Default branch: `main`.
- Project website: https://seal300.github.io/appsync/
- Privacy policy: https://seal300.github.io/appsync/privacy-policy.html
- Android package migration from the former SyncDrop identity to `com.appsync.app` is a new Android identity; it does not update an installation using the old package ID.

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
- The Play bundle command uses API 36 configuration. A Play release requires the local AdMob and signing configuration described in `keystore.properties.example` and the release checklist.
- GitHub Actions workflow `.github/workflows/android-build.yml` runs JDK 17, Android SDK setup, wrapper validation, GitHub debug/release builds, Play API 36 debug build, and flavor unit tests.

## Automated GitHub release publishing
- Workflow: `.github/workflows/publish-release.yml`.
- Trigger: manual `workflow_dispatch` from the `main` branch only.
- Inputs: new semantic version tag (for example `v2.0.1`), integer versionCode greater than the current baseline, release title, pre-release toggle, and optional custom release notes.
- Sets the APK versionName from the tag (removing the leading `v`) and versionCode from the supplied input.
- If custom notes are blank, the workflow extracts the `## Unreleased` section from `CHANGELOG.md`.
- Before publishing it validates tag syntax, rejects existing tags/releases, clean-builds `assembleGithubRelease`, and runs `testGithubDebugUnitTest`.
- Publishes one APK named `AppSync-<tag>-github.apk` and a `SHA256SUMS.txt` file as release assets.
- Uses the repository-provided `GITHUB_TOKEN` with workflow permission `contents: write`; no personal access token or committed secret is required.
- Release automation is implemented but must be manually run once to verify end-to-end publication.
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
- Never commit signing keys, passwords, tokens, or private local configuration. Keep `keystore.properties` and `local.properties` out of Git.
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
- Keep the app's About links and repository website URLs synchronized when URLs change.

## Verification status
- GitHub Actions run #3 passed the clean GitHub build and debug unit-test task.
- The later CI workflow includes the Play API 36 Debug build and Play unit tests; check the latest Actions run before relying on that status.
- Release-publishing workflow is committed on `main`, but no release has yet been published through it.
- Still verify transfers/installations on at least two physical Android devices, and verify PayPal launch and Bitcoin copy behavior in a GitHub-flavor build.

## Next priorities
1. Build the Play variant with API 36 configuration and validate required local AdMob/signing configuration.
2. Expand protocol tests for HTTP framing, malformed requests, cancellation, retries, and large transfers.
3. Test transfers and installs between at least two physical Android devices across Wi-Fi and hotspot scenarios.
4. Complete and test interrupted-transfer recovery using HTTP Range/resume.
5. Add stronger transport security, preferably authenticated encrypted device-to-device transfers.
6. Improve ABI and minimum Android version compatibility checks before transfer.
7. Review localization and right-to-left layouts.
8. Improve multi-app migration workflow and transfer history after core reliability/security work.

## Working rules for future changes
- Inspect the current `main` branch before editing; do not rely on stale local copies.
- Preserve Git history. Do not force-push or delete/reinitialize `.git`.
- Fetch the current file SHA before updating an existing GitHub file.
- Never commit credentials, signing material, tokens, or private user data.
- Update this file, `CHANGELOG.md`, and `PLAN.md` when project status or architecture materially changes.
