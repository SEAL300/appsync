package com.appsync.app.model

/** Stable received/share filename: versionCode avoids collisions when versionName is reused. */
object AppFileNames {
    fun forPackage(packageName: String, versionCode: Long, isSplitApk: Boolean): String =
        "${packageName}_v${versionCode}.${if (isSplitApk) "zip" else "apk"}"
}
