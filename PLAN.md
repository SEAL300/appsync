# AppSync roadmap (resume from the first unchecked step)

- [x] 1. OLED pure black theme + 4-page layout (Home, Updates, Apps, Settings); Updates page with Send / Receive / Missing tabs
- [x] 2. Installer engine: .apk and split .zip via PackageInstaller, install all, success detection, delete file after install
- [x] 3. Settings switches (auto install, delete after install) + permission onboarding (install apps, notifications, save folder)
- [x] 4. Shizuku: enable button in Settings, silent install, auto-install-by-Shizuku switch asking permission on first press
- [x] 5. Background: foreground service (server + transfers + notifications), battery-optimization prompt
- [~] 6. Repo: .gitignore + README done; push to https://github.com/SEAL300/SyncDrop.git is done by the owner
- [x] 7. Ads (AdMob + UMP consent), privacy policy, Play build switch (-PlayBuild), release checklist. Owner still has to: real AdMob ids, email in privacy policy, GitHub Pages, real keystore, Play Console forms (see RELEASE_CHECKLIST.md)

## Round 2
- [x] A. Two variants: github (full, Shizuku, no ads) and play (ads + consent, no Shizuku)
- [x] B. Pause / resume / cancel per app and for all (Home transfers list)
- [x] C. Save received apps to the save folder (per file, "Save all", and an auto-save switch)
- [x] D. "Close when done" (Home chip + notification action): stops sharing, service and the app process when all transfers finish
- [x] E. Privacy policy email, app-ads.txt, release checklist for both variants


## AppSync modernization round (2026-12)
- [x] Rename display name to AppSync and application ID/namespace to `com.appsync.app`; keep `github` and `play` product flavors.
- [x] Fix wrapper executable bit and align Gradle 8.13 with AGP 8.13 and Kotlin 2.3.
- [x] Replace Compose snapshot transfer map with thread-safe `MutableStateFlow`; add O(1) latest-transfer lookup and retry.
- [x] Add bounded transfer worker concurrency (2 simultaneous transfers), 256 KiB copy buffers, fixed-length APK uploads, progress speed and ETA.
- [x] Harden local server: bind to selected local interface when local-only is enabled, 8-digit pairing code, per-IP auth lockout, bounded HTTP worker pool, upload size/disk checks, exact Content-Length validation, package/signature validation, and server socket cancellation.
- [x] Use actual interface CIDR prefix for subnet checks; add mDNS advertise/discovery with subnet-sweep fallback.
- [x] Cache and parallelize app scanning; density-aware, deduplicated icon loads.
- [x] Improve QR rendering, keep display awake during QR dialog, add browser download page, received-file Show all/share/clear, storage cleanup, theme/system/dynamic color options, copy actions, actual interface label, live network callback, package-change rescan, and Apps filters/sort.
- [x] Add pure Kotlin IPv4 CIDR and versionCode filename unit tests.
- [ ] Still planned: resumable HTTP Range transfers, full ABI/minSdk preflight checks, received-file archive metadata icons, full localization/resource extraction, A–Z fast-scroll rail/pull-to-refresh, app-info sheet/export inventory, and expanded integration tests.
- [ ] Build/test verification remains pending because this environment could not download Gradle 8.13.
