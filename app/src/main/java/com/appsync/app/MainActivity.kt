package com.appsync.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.appsync.app.ads.AdsManager
import com.appsync.app.ui.AppSyncApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { AppSyncApp() }
        if (savedInstanceState == null) AdsManager.start(this)
    }
}
