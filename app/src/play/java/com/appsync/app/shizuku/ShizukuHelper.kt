package com.appsync.app.shizuku

import android.content.Context
import java.io.File

/** Play Store build: silent install through Shizuku is not part of this version. Everything is a no-op. */
object ShizukuHelper {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val DOWNLOAD_URL = "https://shizuku.rikka.app/download/"

    fun isAppInstalled(context: Context): Boolean = false
    fun hasPermission(): Boolean = false
    fun state(context: Context): ShizukuState = ShizukuState.NOT_INSTALLED
    fun permissionPermanentlyDenied(): Boolean = false
    fun requestPermission() {}
    fun addListeners(onStateChanged: () -> Unit, onPermissionResult: (granted: Boolean) -> Unit) {}
    fun removeListeners() {}
    suspend fun install(context: Context, file: File, showAsPlayStore: Boolean = false): String? = "Silent install is not available in this version"
}
