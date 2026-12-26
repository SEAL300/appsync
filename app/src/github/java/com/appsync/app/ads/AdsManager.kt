package com.appsync.app.ads

import android.app.Activity

/** GitHub build: no ads, no ads SDK. Same API as the Play build so the rest of the app is identical. */
object AdsManager {
    val canShowAds: Boolean = false
    val privacyOptionsRequired: Boolean = false
    fun start(activity: Activity) {}
    fun showPrivacyOptions(activity: Activity) {}
}
