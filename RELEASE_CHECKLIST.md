# AppSync release checklist

AppSync has two variants (Gradle product flavors):

| | **github** (full app) | **play** (Google Play) |
|---|---|---|
| Features | everything, including Shizuku silent install | everything except Shizuku |
| Ads | none, no ad SDK | AdMob banner + Google consent form |
| Debug build | `./gradlew assembleGithubDebug` | `./gradlew assemblePlayDebug` |
| Release | `./gradlew assembleGithubRelease` (APK) | `./gradlew bundlePlayRelease -PplayBuild=true` (AAB) |
| Output | `app/build/outputs/apk/github/release/` | `app/build/outputs/bundle/playRelease/` |
| Target SDK | 34 (36 if you add `-PplayBuild=true`) | **36** (needs `-PplayBuild=true`) |

`-PplayBuild=true` raises compile/target SDK to 36. Install "Android 16 / API 36" in the SDK manager first.
`assembleDebug` / `assembleRelease` with no variant name build BOTH variants.

## A. Before any public release
1. **Real signing key** (keep it safe; every update must use the same key):
   `keytool -genkeypair -v -keystore appsync.jks -alias appsync -keyalg RSA -keysize 2048 -validity 10000`
   Copy `keystore.properties.example` to `keystore.properties` and fill it in. Both are git-ignored. Never commit them.
2. **AdMob ids (Play variant)**: verify that the AdMob app is registered for Android package `com.appsync.app`. The configured App ID is `ca-app-pub-3014127140592916~6166972880`; the adaptive banner unit is `ca-app-pub-3014127140592916/1318291689`. These are the defaults in `app/build.gradle.kts` and `keystore.properties.example`; you may override them in the ignored `keystore.properties`. Debug builds always use Google's test IDs. Test with Google's test ads and verify consent/privacy behavior before publishing.
3. **Privacy policy page**: on GitHub go to Settings > Pages > Deploy from branch `main`, folder `/docs`. The in-app link is `https://seal300.github.io/SyncDrop/privacy-policy.html`.
4. **app-ads.txt** (optional, helps ad revenue): publish `store/app-ads.txt` at the root of the website you list in the Play Console developer profile.
5. Test a **release** build on two phones: R8 is on.

## B. Google Play (play variant)
Policy facts (checked Dec 2026): new apps must target API 36; the install-packages permission is allowed for file sharing / transfer / phone-migration apps where that is the core purpose; all-apps visibility needs a declaration.
1. Developer account ($25 one time). New personal accounts may need a closed test (about 12 testers, 14 days) before production: check the current rule in Play Console.
2. Create the app, upload the `.aab`, turn on Play App Signing.
3. Store listing: text `store/listing.md`, icon `store/icon-512.png`, feature graphic `store/feature-graphic-1024x500.png`, 2+ phone screenshots (yours), contact email bishoy3012@gmail.com.
4. App content: privacy policy URL, **Ads = Yes**, audience 18+, content rating, Data safety (section C).
5. Permission declarations: `QUERY_ALL_PACKAGES`, `REQUEST_INSTALL_PACKAGES` (core purpose: transferring apps between two devices, installs are user-initiated), foreground service type **dataSync** (Play may ask for a short screen recording).
6. If a declaration is rejected, publish the github variant instead.

## C. Data safety form
- Collected by the app itself: **nothing** is sent to the developer.
- Collected by the AdMob SDK (declare collected + shared, purpose Advertising): device or other IDs (advertising ID), approximate location (from IP), app interactions, diagnostics.
- Encryption in transit: local transfers are plain HTTP on the local network (do not claim encrypted).
- Data deletion: no account; uninstalling removes app data.

## D. GitHub (github variant)
- Attach the signed APK from `assembleGithubRelease` to a GitHub Release.
- F-Droid is not an option for the play variant (AdMob); the github variant has no ads SDK.

## E. Good to know
- Transfers are unencrypted HTTP protected by a pair code; the policy says so.
- Apps signed with a different key can't update each other (the Updates page can hide them).
- Android 15+ ends data-sync services after about 6 hours; AppSync stops itself cleanly at 5.5 h.
- The two variants share the package name `com.appsync.app`. Play App Signing uses its own key, so a GitHub install and a Play install can't update each other. The package rename from `com.syncdrop.app` creates a new app identity and cannot update old SyncDrop installations.
