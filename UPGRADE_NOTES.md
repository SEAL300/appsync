# Upgrading an existing AppSync folder to the two-variant layout

If you update by `git pull` / `git apply`, the moves are done for you. If you unzip over your folder, FIRST delete these old files
(they now live in `app/src/github` or `app/src/play`, and duplicates would not compile):

- app/src/main/java/com/appsync/app/shizuku/IInstallService.kt
- app/src/main/java/com/appsync/app/shizuku/InstallService.kt
- app/src/main/java/com/appsync/app/shizuku/ShizukuHelper.kt
- app/src/main/java/com/appsync/app/ads/AdsManager.kt
- app/src/main/java/com/appsync/app/ads/AdBanner.kt
- app/src/main/res/values/ads.xml

(`ShizukuState.kt` stays in main.) Then delete `app/build`, sync Gradle, and build:
- full app: `assembleGithubDebug`
- Play version: `assemblePlayDebug`
