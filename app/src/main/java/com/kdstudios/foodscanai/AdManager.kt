package com.kdstudios.foodscanai

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

object AdManager {
    private const val TAG = "AdManager"
    private val INTERSTITIAL_AD_UNIT_ID = BuildConfig.ADMOB_INTERSTITIAL_ID
    
    private var mInterstitialAd: InterstitialAd? = null
    private var isAdLoading = false

    fun initialize(context: Context) {
        MobileAds.initialize(context) {
            Handler(Looper.getMainLooper()).post {
                Log.d(TAG, "MobileAds initialized")
                loadInterstitialAd(context)
            }
        }
    }

    fun loadInterstitialAd(context: Context) {
        Handler(Looper.getMainLooper()).post {
            if (!isAdLoading && mInterstitialAd == null) {
                isAdLoading = true
                val adRequest = AdRequest.Builder().build()

                InterstitialAd.load(
                    context,
                    INTERSTITIAL_AD_UNIT_ID,
                    adRequest,
                    object : InterstitialAdLoadCallback() {
                        override fun onAdFailedToLoad(adError: LoadAdError) {
                            Log.d(TAG, "Ad failed to load: ${adError.message}")
                            mInterstitialAd = null
                            isAdLoading = false
                        }

                        override fun onAdLoaded(interstitialAd: InterstitialAd) {
                            Log.d(TAG, "Ad was loaded.")
                            mInterstitialAd = interstitialAd
                            isAdLoading = false
                        }
                    }
                )
            }
        }
    }

    fun showInterstitialAd(activity: Activity, onAdDismissed: () -> Unit) {
        if (activity.isFinishing || activity.isDestroyed) {
            onAdDismissed()
            return
        }
        activity.runOnUiThread {
            if (activity.isFinishing || activity.isDestroyed) {
                onAdDismissed()
                return@runOnUiThread
            }
            val ad = mInterstitialAd
            if (ad != null) {
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        Log.d(TAG, "Ad was dismissed.")
                        mInterstitialAd = null
                        loadInterstitialAd(activity.applicationContext)
                        activity.runOnUiThread { onAdDismissed() }
                    }

                    override fun onAdFailedToShowFullScreenContent(adError: com.google.android.gms.ads.AdError) {
                        Log.d(TAG, "Ad failed to show: ${adError.message}")
                        mInterstitialAd = null
                        loadInterstitialAd(activity.applicationContext)
                        activity.runOnUiThread { onAdDismissed() }
                    }

                    override fun onAdShowedFullScreenContent() {
                        Log.d(TAG, "Ad showed full screen content.")
                    }
                }
                ad.show(activity)
            } else {
                Log.d(TAG, "The interstitial ad wasn't ready yet.")
                loadInterstitialAd(activity.applicationContext)
                onAdDismissed()
            }
        }
    }
}
