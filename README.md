# AppSync

<<<<<<< HEAD
Compare the apps on two Android phones over your local network (hotspot / Wi-Fi), then send, receive, save or install
the ones that are missing or newer. Handles normal `.apk` files and split apps (`.zip`).

## Pages
Home · Updates · Apps · Settings (swipe or tap the bottom bar)

## Build
Open in Android Studio (JDK 17), sync, run. `minSdk 24`. Package ID: `com.appsync.app`.
Two variants: `github` (full app, no ads) and `play` (Google Play, ads + UMP consent). See `RELEASE_CHECKLIST.md`.
- GitHub debug: `./gradlew assembleGithubDebug`
- Play Store debug: `./gradlew assemblePlayDebug`
- Play Store release bundle: `./gradlew bundlePlayRelease -PplayBuild=true`

The Play release uses the configured AdMob App ID `ca-app-pub-3014127140592916~6166972880` and adaptive banner unit `ca-app-pub-3014127140592916/1318291689`. Debug builds intentionally use Google's test ad IDs. Confirm the AdMob app is registered for package `com.appsync.app` before publishing.

**Package migration:** `com.appsync.app` is a new Android package identity. It cannot update an already installed `com.syncdrop.app` build; users must install AppSync as a separate app. The GitHub and Play flavors share `com.appsync.app`.

## First push
```
git init
git add .
git commit -m "AppSync: first commit"
git branch -M main
git remote add origin https://github.com/SEAL300/SyncDrop.git
git push -u origin main
```
=======
Android app for sharing and synchronizing installed APKs over a local network.

>>>>>>> 025244032c6c64ef557d3fded0ffd8a626aa199c
