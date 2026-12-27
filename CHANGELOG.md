# Changelog

## Unreleased
- Updated Android launcher icons to the new AppSync branding across adaptive and legacy launcher resources.
## Unreleased

### AppSync visual identity
- Added a scalable SVG AppSync wordmark and matching square app-icon artwork under `docs/assets/`.
- Updated the repository README and GitHub Pages website to present the new cyan-to-violet brand identity.
- Added an unchecked roadmap task for integrating the icon into Android launcher resources and validating the required adaptive, legacy-density, monochrome, and Play listing variants.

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
