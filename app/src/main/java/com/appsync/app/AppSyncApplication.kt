package com.appsync.app

import android.app.Application
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.appsync.app.service.SyncNotifier

/**
 * Owns the SyncViewModel so the server and transfers live as long as the process,
 * not as long as the Activity. The foreground service keeps the process alive.
 */
class AppSyncApplication : Application(), ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()

    override fun onCreate() {
        super.onCreate()
        SyncNotifier.ensureChannels(this)
    }
}
