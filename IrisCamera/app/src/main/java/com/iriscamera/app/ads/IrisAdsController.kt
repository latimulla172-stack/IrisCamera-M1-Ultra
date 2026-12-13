package com.iriscamera.app.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Consent-aware, test-only ad integration. No code in this package is called by the camera engine. */
class IrisAdsController(context: Context) {
    private val appContext = context.applicationContext
    private val background = Executors.newSingleThreadExecutor()
    @Volatile private var initialized = false
    @Volatile private var canRequestAds = false
    private var consentInformation: ConsentInformation? = null

    fun requestConsent(activity: Activity, callback: (Boolean) -> Unit) {
        val information = UserMessagingPlatform.getConsentInformation(activity)
        consentInformation = information
        val once = AtomicBoolean(false)
        fun finish(allowed: Boolean) {
            canRequestAds = allowed
            if (once.compareAndSet(false, true)) callback(allowed)
        }
        val params = ConsentRequestParameters.Builder().build()
        information.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    finish(information.canRequestAds())
                }
            },
            {
                // UMP retains the last valid consent state; never assume permission after an error.
                finish(information.canRequestAds())
            }
        )
    }

    fun initializeIfAllowed(callback: (Boolean) -> Unit = {}) {
        if (!canRequestAds) {
            callback(false)
            return
        }
        if (initialized) {
            callback(true)
            return
        }
        background.execute {
            runCatching {
                MobileAds.initialize(
                    appContext,
                    InitializationConfig.Builder(TEST_APP_ID).build()
                ) { }
            }.onSuccess {
                initialized = true
                callback(true)
            }.onFailure {
                Log.w(TAG, "GMA initialization failed; camera remains independent", it)
                callback(false)
            }
        }
    }

    fun showPrivacyOptions(activity: Activity, callback: (Boolean, String?) -> Unit = { _, _ -> }) {
        val information = consentInformation
        if (information == null) {
            callback(false, "Privacy consent information is not available yet.")
            return
        }
        if (!isPrivacyOptionsRequired()) {
            callback(information.canRequestAds(), null)
            return
        }
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            canRequestAds = information.canRequestAds()
            callback(canRequestAds, error?.message)
        }
    }

    val isInitialized: Boolean get() = initialized

    fun isPrivacyOptionsRequired(): Boolean =
        consentInformation?.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showRewardedAd(activity: Activity, onRewardEarned: () -> Unit, onUnavailable: (String) -> Unit) {
        if (!canRequestAds || !initialized) {
            onUnavailable("Ads are unavailable until privacy consent and SDK initialization are complete.")
            return
        }
        RewardedAd.load(
            AdRequest.Builder(REWARDED_TEST_UNIT_ID).build(),
            object : AdLoadCallback<RewardedAd> {
                override fun onAdLoaded(ad: RewardedAd) {
                    val rewardDelivered = AtomicBoolean(false)
                    ad.adEventCallback = object : RewardedAdEventCallback {
                        override fun onAdShowedFullScreenContent() = Unit
                        override fun onAdDismissedFullScreenContent() = Unit
                        override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                            Log.w(TAG, "Rewarded ad failed to show: ${fullScreenContentError.message}")
                            onUnavailable("The rewarded ad could not be shown.")
                        }
                        override fun onAdImpression() = Unit
                        override fun onAdClicked() = Unit
                    }
                    ad.show(activity) {
                        if (rewardDelivered.compareAndSet(false, true)) onRewardEarned()
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.w(TAG, "Rewarded ad failed to load: ${adError.message}")
                    onUnavailable("No rewarded ad is available right now.")
                }
            }
        )
    }

    fun shutdown() {
        background.shutdown()
    }

    companion object {
        private const val TAG = "IRIS-Ads"
        // Google-provided sample application ID and test rewarded unit. Replace only after publisher setup.
        const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
        const val REWARDED_TEST_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
        const val BANNER_TEST_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"
    }
}
