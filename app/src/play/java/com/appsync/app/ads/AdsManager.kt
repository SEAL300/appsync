package com.appsync.app.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Ads only start after Google's consent flow (UMP) says they may.
 * Flow: ask for consent info -> show the consent form if the user's region needs it -> initialise AdMob.
 */
object AdsManager {
    /** True once AdMob is initialised AND consent allows ads. The banner only draws when this is true. */
    var canShowAds by mutableStateOf(false); private set

    /** True when the user's region requires an "Ad privacy choices" entry in Settings. */
    var privacyOptionsRequired by mutableStateOf(false); private set

    private val initialized = AtomicBoolean(false)

    fun start(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ -> afterConsent(activity, info) }
            },
            { _ -> afterConsent(activity, info) }
        )
        // A returning user who already gave consent can see ads straight away.
        if (info.canRequestAds()) initialize(activity)
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ ->
            val info = UserMessagingPlatform.getConsentInformation(activity)
            privacyOptionsRequired = requiresPrivacyEntry(info)
            canShowAds = initialized.get() && info.canRequestAds()
            if (info.canRequestAds()) initialize(activity)
        }
    }

    private fun afterConsent(activity: Activity, info: ConsentInformation) {
        privacyOptionsRequired = requiresPrivacyEntry(info)
        if (info.canRequestAds()) initialize(activity) else canShowAds = false
    }

    private fun requiresPrivacyEntry(info: ConsentInformation): Boolean =
        info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    private fun initialize(context: Context) {
        val app = context.applicationContext
        if (initialized.compareAndSet(false, true)) {
            // Google recommends initialising off the main thread.
            Thread {
                MobileAds.initialize(app) {
                    Handler(Looper.getMainLooper()).post { canShowAds = true }
                }
            }.start()
        } else {
            Handler(Looper.getMainLooper()).post { canShowAds = true }
        }
    }
}
