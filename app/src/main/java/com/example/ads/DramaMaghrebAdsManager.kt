package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.domain.model.AdFrequencyController
import com.example.domain.model.AdsConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DramaMaghrebAdsManager(
  private val appContext: Context,
) {
  private val initialized = AtomicBoolean(false)
  private val isInterstitialFlowActive = AtomicBoolean(false)
  private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val mainHandler = Handler(Looper.getMainLooper())
  private val frequencyController = AdFrequencyController()
  private var cachedInterstitial: InterstitialAd? = null

  fun initialize(activity: Activity? = null) {
    if (initialized.compareAndSet(false, true)) {
      initScope.launch {
        runCatching {
          MobileAds.initialize(appContext) { }
        }.onFailure {
          Log.w("DramaMaghrebAds", "MobileAds init skipped: ${it.localizedMessage}")
        }
      }
    }
    if (activity != null && !activity.isFinishing && !activity.isDestroyed) {
      activity.window?.decorView?.post {
        if (!activity.isFinishing && !activity.isDestroyed) {
          requestConsentIfNeeded(activity)
        }
      }
    }
  }

  private fun requestConsentIfNeeded(activity: Activity) {
    runCatching {
      val params = ConsentRequestParameters.Builder().build()
      val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
      consentInfo.requestConsentInfoUpdate(
        activity,
        params,
        {
          if (!activity.isFinishing && !activity.isDestroyed) {
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ -> }
          }
        },
        { err ->
          Log.d("DramaMaghrebAds", "UMP consent info update skipped: ${err.message}")
        },
      )
    }
  }

  fun preloadInterstitial(adsConfig: AdsConfig, isPremiumActive: Boolean = false) {
    if (!adsConfig.adsEnabled || (!adsConfig.preRollEnabled && !adsConfig.interstitialEnabled)) {
      cachedInterstitial = null
      return
    }
    if (cachedInterstitial != null) return
    val unitId = adsConfig.adMobInterstitialUnitId.trim()
    if (unitId.isBlank()) return

    initialize()
    InterstitialAd.load(
      appContext,
      unitId,
      AdRequest.Builder().build(),
      object : InterstitialAdLoadCallback() {
        override fun onAdLoaded(ad: InterstitialAd) {
          cachedInterstitial = ad
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
          cachedInterstitial = null
        }
      },
    )
  }

  /**
   * Attempts to show a single pre-episode AdMob interstitial before episode playback starts.
   * Always invokes [onComplete] (with a load timeout safeguard) so playback is never blocked
   * and never interrupted mid-video.
   */
  fun maybeShowEpisodeAd(
    activity: Activity?,
    adsConfig: AdsConfig,
    isPremiumActive: Boolean = false,
    isTransitionBetweenEpisodes: Boolean = false,
    onComplete: (adDisplayed: Boolean) -> Unit,
  ) {
    if (!adsConfig.adsEnabled || activity == null || activity.isFinishing || activity.isDestroyed) {
      onComplete(false)
      return
    }
    val allowedByCap = if (isTransitionBetweenEpisodes) {
      frequencyController.shouldShowInterstitial(isPremiumActive = false, adsConfig = adsConfig)
    } else {
      frequencyController.shouldShowPreRoll(isPremiumActive = false, adsConfig = adsConfig)
    }
    if (!allowedByCap) {
      onComplete(false)
      return
    }
    if (!isInterstitialFlowActive.compareAndSet(false, true)) {
      onComplete(false)
      return
    }

    val settled = AtomicBoolean(false)
    var timeoutRunnable: Runnable? = null

    fun finishOnce(adDisplayed: Boolean) {
      if (settled.compareAndSet(false, true)) {
        timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        isInterstitialFlowActive.set(false)
        onComplete(adDisplayed)
      }
    }

    val existing = cachedInterstitial
    if (existing != null) {
      cachedInterstitial = null
      existing.fullScreenContentCallback = object : FullScreenContentCallback() {
        override fun onAdDismissedFullScreenContent() {
          preloadInterstitial(adsConfig, isPremiumActive = false)
          finishOnce(true)
        }

        override fun onAdFailedToShowFullScreenContent(error: AdError) {
          preloadInterstitial(adsConfig, isPremiumActive = false)
          finishOnce(false)
        }
      }
      runCatching {
        existing.show(activity)
      }.onFailure {
        finishOnce(false)
      }
      return
    }

    val unitId = adsConfig.adMobInterstitialUnitId.trim()
    if (unitId.isBlank()) {
      finishOnce(false)
      return
    }

    val timeout = Runnable {
      // Timed out waiting for ad load — start episode cleanly without future mid-video interruption.
      finishOnce(false)
    }
    timeoutRunnable = timeout
    mainHandler.postDelayed(timeout, INTERSTITIAL_LOAD_TIMEOUT_MS)

    initialize(activity)
    InterstitialAd.load(
      activity,
      unitId,
      AdRequest.Builder().build(),
      object : InterstitialAdLoadCallback() {
        override fun onAdLoaded(ad: InterstitialAd) {
          if (settled.get()) {
            // Timeout already elapsed and video playback started; cache for the next episode instead.
            if (cachedInterstitial == null) {
              cachedInterstitial = ad
            }
            return
          }
          timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
          if (activity.isFinishing || activity.isDestroyed) {
            finishOnce(false)
            return
          }
          ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
              preloadInterstitial(adsConfig, isPremiumActive = false)
              finishOnce(true)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
              preloadInterstitial(adsConfig, isPremiumActive = false)
              finishOnce(false)
            }
          }
          runCatching {
            ad.show(activity)
          }.onFailure {
            finishOnce(false)
          }
        }

        override fun onAdFailedToLoad(error: LoadAdError) {
          finishOnce(false)
        }
      },
    )
  }

  fun showRewardedAd(
    activity: Activity?,
    userId: String,
    adsConfig: AdsConfig,
    onRewardEarned: (claimNonce: String, adUnitId: String) -> Unit,
    onDismissedWithoutReward: () -> Unit,
    onLoadOrShowFailed: (String) -> Unit,
  ) {
    onLoadOrShowFailed("REWARDED_ADS_DISABLED")
  }

  private companion object {
    const val INTERSTITIAL_LOAD_TIMEOUT_MS = 4_000L
  }
}
