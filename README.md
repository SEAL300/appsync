<p align="center">
  <img src="https://github.com/user-attachments/assets/2040cef4-d69e-470c-87dc-3e9439aaa296" alt="AppSync — Android app sharing" width="100%">
</p>

<h1 align="center">AppSync</h1>

<p align="center">
  <strong>Move Android apps between your devices. Directly. Simply.</strong><br>
  Discover nearby phones, compare installed apps, and transfer APKs or split APK packages over your local network.
</p>

<p align="center">
  <a href="https://github.com/SEAL300/appsync/releases"><img src="https://img.shields.io/github/v/release/SEAL300/appsync?style=for-the-badge&logo=github&color=8B80F9&label=LATEST%20RELEASE" alt="Latest release"></a>
  <a href="https://github.com/SEAL300/appsync/releases"><img src="https://img.shields.io/github/downloads/SEAL300/appsync/total?style=for-the-badge&logo=android&color=20B8A5&label=DOWNLOADS" alt="Downloads"></a>
  <a href="https://github.com/SEAL300/appsync/actions/workflows"><img src="https://img.shields.io/github/actions/workflow/status/SEAL300/appsync/android.yml?style=for-the-badge&logo=githubactions&label=BUILD" alt="Build status"></a>
  <a href="https://seal300.github.io/appsync/"><img src="https://img.shields.io/badge/WEBSITE-OPEN-5B9CF5?style=for-the-badge&logo=googlechrome&logoColor=white" alt="Website"></a>
</p>

<p align="center">
  <a href="https://github.com/SEAL300/appsync/releases"><strong>⬇ Download AppSync</strong></a>
  &nbsp;·&nbsp;
  <a href="https://seal300.github.io/appsync/">Website</a>
  &nbsp;·&nbsp;
  <a href="https://seal300.github.io/appsync/privacy-policy.html">Privacy</a>
  &nbsp;·&nbsp;
  <a href="https://github.com/SEAL300/appsync/issues">Report a problem</a>
</p>

---

## What is AppSync?

AppSync makes sharing Android apps between your own devices straightforward. Connect phones on the same Wi-Fi network or hotspot, find the apps you need, and send their installation packages directly — without uploading them to an AppSync cloud service.

<p align="center">
  <img src="https://github.com/user-attachments/assets/2085431f-d661-40d0-ac88-106e5c863107" alt="AppSync app icon" width="112">
</p>

## ✦ Features

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>⌁ Nearby device discovery</h3>
      Find AppSync devices on your local Wi-Fi network or personal hotspot and connect with a pairing code or QR code.
    </td>
    <td width="50%" valign="top">
      <h3>⇄ Direct app transfer</h3>
      Send and receive APK files and split-APK packages directly between Android devices.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>▤ Installed app comparison</h3>
      Compare apps across connected devices to identify what is available to share.
    </td>
    <td width="50%" valign="top">
      <h3>◉ Flexible installation</h3>
      Use Android's package installer, or optional Shizuku-assisted silent installation in the GitHub build.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>↻ Transfer controls</h3>
      Track progress, speed and estimated time. Pause, resume, retry or cancel supported transfers.
    </td>
    <td width="50%" valign="top">
      <h3>▣ Local file management</h3>
      Browse received packages and manage files stored on your device.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>⇄ Update-only device sync</h3>
      Compare both phones and exchange only newer compatible app versions in the correct direction, without downgrades.
    </td>
    <td width="50%" valign="top">
      <h3>◉ App list controls</h3>
      Search, sort, browse alphabetically, and hide apps with a persistent blacklist that can be restored.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>▣ Transfer completion</h3>
      Optionally close AppSync after queued transfers and follow-up work complete.
    </td>
    <td width="50%" valign="top">
      <h3>◈ Appearance</h3>
      Choose Dark, OLED, Light, or System themes with optional Material You colors.
    </td>
  </tr>
</table>

## Get AppSync

<p align="center">
  <a href="https://github.com/SEAL300/appsync/releases">
    <img src="https://img.shields.io/badge/DOWNLOAD-LATEST%20APK-8B80F9?style=for-the-badge&logo=android&logoColor=white" alt="Download latest APK">
  </a>
</p>

1. Open **[Releases](https://github.com/SEAL300/appsync/releases)**.
2. Download the asset ending in `-github.apk`.
3. Install it on your Android device. If Android asks, allow installation from your browser or file manager.

**Tip:** Release assets may also include a SHA-256 checksum so you can verify the downloaded APK.

## Build variants

| Variant | Distribution | Ads | Shizuku |
|:--|:--|:--:|:--:|
| **GitHub** | Direct APK from GitHub | No | Yes |
| **Play** | Google Play | Yes | No |

The GitHub variant includes optional Shizuku functionality and is ad-free. The Play variant is maintained separately for Google Play distribution.

## How it works

```text
Phone A                         Phone B
  │                               │
  ├──── Discover / pair ──────────┤
  │       QR code or code         │
  │                               │
  ├──── Compare installed apps ───┤
  │                               │
  ├──── Transfer APK package ────►│
  │                               │
  │                         Install package
  │                               │
```

Both devices should be connected to the same trusted Wi-Fi network or hotspot. AppSync transfers files directly over the local network.

## Compatibility

- **Android:** 7.0 (API 24) or newer.
- **Network:** Same Wi-Fi network or personal hotspot for local discovery and transfer.
- **Shizuku:** Optional; required only for supported silent-install operations in the GitHub build.

## Build from source

### Requirements

- Android Studio or a compatible Android Gradle environment
- JDK 17
- Android SDK

### Build the GitHub APK

```bash
./gradlew assembleGithubDebug
./gradlew assembleGithubRelease
```

### Build the Google Play variant

```bash
./gradlew assemblePlayDebug
./gradlew bundlePlayRelease -PplayBuild=true
```

The Play release bundle requires the appropriate signing and AdMob configuration. Keep signing keys, passwords and private configuration files out of version control.

## Project status

AppSync is actively developed. CI builds and automated tests are used during development; new features still require real-device testing before they can be considered fully verified.

See the [development plan](PLAN.md), [changelog](CHANGELOG.md), and [open issues](https://github.com/SEAL300/appsync/issues) for current work.

## Security and privacy

- Transfers are designed for direct local-network communication; APKs are not uploaded to an AppSync cloud server.
- Current transfer traffic uses **plain HTTP and is not end-to-end encrypted**. Use a trusted private network, not public Wi-Fi, when transferring sensitive files.
- Android's package installer continues to perform package signature verification.
- The GitHub build does not include the Play variant's advertising SDK.

Read the [Privacy Policy](https://seal300.github.io/appsync/privacy-policy.html).

## Contributing

Bug reports and focused pull requests are welcome. When reporting an issue, include:

- Device model and Android version
- AppSync variant (GitHub or Play)
- Steps to reproduce the issue
- Relevant logs with pairing codes, tokens and personal information removed

## License

No license has been specified in this repository yet. Unless a license is added, standard copyright restrictions apply.

---

<p align="center">
  <strong>AppSync</strong><br>
  <sub>Share apps. Keep control. Stay local.</sub><br>
  <a href="https://github.com/SEAL300/appsync">GitHub</a> ·
  <a href="https://seal300.github.io/appsync/">Website</a>
</p>
