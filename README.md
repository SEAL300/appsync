# AppSync

**Share and install Android apps across devices on your local network.**

<p align="center">
  <img src="https://github.com/user-attachments/assets/2040cef4-d69e-470c-87dc-3e9439aaa296" alt="Official AppSync logo — 3072 × 1728" width="760">
</p>

<p align="center">
  <img src="https://github.com/user-attachments/assets/2085431f-d661-40d0-ac88-106e5c863107" alt="Official AppSync app icon — 1024 × 1024" width="180">
</p>

AppSync helps Android devices discover each other over Wi-Fi or a mobile hotspot, compare installed apps, and transfer APKs or split APK packages without relying on a cloud upload service.

- **Website:** https://seal300.github.io/appsync/
- **Source code:** https://github.com/SEAL300/appsync
- **Privacy policy:** https://seal300.github.io/appsync/privacy-policy.html
- **Official brand artwork:** [Logo PNG (3072×1728)](https://github.com/user-attachments/assets/2040cef4-d69e-470c-87dc-3e9439aaa296) · [App icon PNG (1024×1024)](https://github.com/user-attachments/assets/2085431f-d661-40d0-ac88-106e5c863107)

> **Project status:** GitHub-flavor clean debug/release builds pass in GitHub Actions. The Play Debug variant and unit tests also pass against API 36. A signed Play Release App Bundle and end-to-end transfer/install testing on physical devices still require verification.

## Features

- Discover nearby devices on the same local network.
- Pair devices using a QR code or pairing code.
- Compare apps installed on connected devices.
- Send and receive APK and split-APK packages.
- Save, share, and install received packages.
- Install split APKs together using Android's package installer.
- Optional Shizuku-assisted silent installation in the GitHub build.
- Pause, resume, retry, and cancel transfers.
- View transfer progress, speed, and estimated time.
- Browse received files and manage stored transfers.
- Support for Wi-Fi and personal hotspots.

## Distribution variants

AppSync has two Android product flavors:

| Variant | Intended distribution | Ads | Shizuku |
| --- | --- | --- | --- |
| `github` | Direct APK distribution from GitHub | No | Included |
| `play` | Google Play distribution | AdMob + consent | Not included |

The GitHub variant is the full-featured, ad-free build. Shizuku is optional and requires the Shizuku service and appropriate authorization for supported silent-install operations. Normal Android installation flows remain available.

## Download

Download the latest published GitHub APK from:

**[AppSync Releases](https://github.com/SEAL300/appsync/releases)**

Choose the `*-github.apk` asset for the ad-free build with Shizuku support. Releases also include a SHA-256 checksum file.

## Automated GitHub releases

Maintainers can publish a verified GitHub APK without a personal access token:

1. Open the repository's **Actions** tab.
2. Select **Publish GitHub release**.
3. Choose **Run workflow** on the `main` branch.
4. Enter a new version tag such as `v2.0.1`, an Android `versionCode` greater than the current value (currently 4), a release title, and whether it is a pre-release.
5. Optionally provide custom release notes. If left blank, the workflow uses the top-level `## Unreleased` section from `CHANGELOG.md`.
6. Run the workflow.

The workflow sets the APK `versionName` from the tag (without the leading `v`) and `versionCode` from your input, clean-builds `assembleGithubRelease`, runs `testGithubDebugUnitTest`, then creates the GitHub Release and uploads the APK plus its SHA-256 checksum. It uses the repository-provided `GITHUB_TOKEN` with only `contents: write` permission. It only runs from `main`, rejects malformed or already-used tags, and does not need a personal access token or committed secret.

The GitHub release APK uses the signing configuration currently defined for the GitHub flavor. Review the signing configuration and test installation/upgrade behavior before distributing a release broadly.

## Requirements

- Android 7.0 (API 24) or newer.
- Both devices connected to the same Wi-Fi network or hotspot for local transfers.
- Network permissions and any Android permissions requested by the app.
- Shizuku service only if you want to use its optional installation functionality in the GitHub variant.

## Build from source

### Prerequisites

- Android Studio or a compatible Android Gradle environment.
- JDK 17.
- Android SDK installed.

### GitHub APK

Debug APK:

```bash
./gradlew assembleGithubDebug
```

Release APK:

```bash
./gradlew assembleGithubRelease
```

### Google Play build

Debug APK:

```bash
./gradlew assemblePlayDebug
```

Release Android App Bundle (requires API 36 build configuration):

```bash
./gradlew bundlePlayRelease -PplayBuild=true
```

The Play release build requires the real AdMob configuration. Add local signing and AdMob values in `keystore.properties` as appropriate. Do not commit signing keys, passwords, or private configuration files.

The project currently declares:

- Application ID: `com.appsync.app`
- Version name: `2.0.0`
- Version code: `4`
- Minimum SDK: `24`
- Java target: `17`

## How transfers work

AppSync runs a transfer server on the local network and uses device discovery and pairing to connect peers. Transfers are intended for devices on the same trusted Wi-Fi network or hotspot.

**Network security note:** Local transfer traffic currently uses plain HTTP and is not end-to-end encrypted. Use AppSync only on a network you trust. Do not use public or untrusted Wi-Fi for sensitive APK transfers.

The app applies transfer-size, available-storage, pairing, and package metadata checks. These checks do not replace Android's own package installer verification.

## Known limitations / roadmap

- Resume support for interrupted large transfers using HTTP Range is not yet complete.
- Pre-transfer ABI and minimum-Android-version compatibility checks can be improved.
- Transport encryption is not yet implemented; see the network security note above.
- Localization and right-to-left layout review remain to be completed.
- More protocol, malformed-request, and end-to-end tests are needed.
- Test transfers between multiple physical Android devices before relying on the app for important transfers.

See [PLAN.md](PLAN.md) and [PROJECT_MEMORY.md](PROJECT_MEMORY.md) for development priorities and project context.

## Contributing

Bug reports and focused pull requests are welcome. When reporting a problem, include:

- Android version and device models.
- AppSync variant (`github` or `play`).
- Steps to reproduce the issue.
- Relevant logs with personal information, pairing codes, tokens, and private file paths removed.

## Privacy

AppSync is designed for direct local-network transfers. It does not require uploading APK files to an AppSync cloud server. The Play variant includes advertising and consent components; the GitHub variant does not include the ads SDK.

See [PRIVACY_POLICY.md](PRIVACY_POLICY.md) for the project's privacy policy.

## License

No license has been specified in this repository yet. Unless a license is added, standard copyright restrictions apply.
