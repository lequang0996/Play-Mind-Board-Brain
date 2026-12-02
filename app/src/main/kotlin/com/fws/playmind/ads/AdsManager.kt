package com.fws.playmind.ads

import android.app.Activity
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fws.playmind.BuildConfig
import com.fws.playmind.data.Plan
import com.fws.playmind.data.Prefs
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * AdMob + UMP. Quảng cáo chỉ được yêu cầu sau khi có sự đồng ý hợp lệ (người dùng EEA/UK/…).
 * App dùng 3 loại quảng cáo: banner (màn hình chính, [BuildConfig.ADMOB_BANNER]), quảng cáo mở app
 * ([BuildConfig.ADMOB_APP_OPEN]) và quảng cáo có thưởng do người dùng tự bấm xem ([BuildConfig.ADMOB_REWARDED]:
 * +1 kim cương mỗi lần, tối đa 5 lần/ngày, xem WalletRepo.adsLeftToday). Không có quảng cáo xen kẽ.
 */
class AdsManager(private val app: Application, private val prefs: Prefs, private val plan: () -> Plan = { Plan.NONE }) {
    var canRequestAds by mutableStateOf(false); private set
    private var started = false
    private var appOpen: AppOpenAd? = null
    private var appOpenLoadedAt = 0L
    private var appOpenLoading = false
    private var lastAppOpenAt = 0L
    private var fullScreenShowing = false
    /** Activity đang chờ hiện quảng cáo mở app lần đầu (khi quảng cáo tải xong sau lúc app đã mở). */
    private var pendingActivity: java.lang.ref.WeakReference<Activity>? = null
    private var pendingSince = 0L
    private var rewarded: RewardedAd? = null
    private var rewardedLoading = false
    /** Quảng cáo có thưởng đã tải xong, sẵn sàng hiện. */
    var rewardedReady by mutableStateOf(false); private set

    /** Banner chỉ hiện khi đã được phép yêu cầu quảng cáo VÀ gói hiện tại không bỏ banner. */
    fun bannerAllowed(): Boolean = canRequestAds && !plan().noBanner

    fun gatherConsent(activity: Activity) {
        pendingActivity = java.lang.ref.WeakReference(activity); pendingSince = System.currentTimeMillis()
        val ci = UserMessagingPlatform.getConsentInformation(activity)
        ci.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(), {
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ -> if (ci.canRequestAds()) start() }
        }, { _ -> if (ci.canRequestAds()) start() })
        if (ci.canRequestAds()) start()
    }

    fun privacyOptionsRequired(activity: Activity) =
        UserMessagingPlatform.getConsentInformation(activity).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) { UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ -> } }

    private fun start() {
        if (started) return
        started = true
        MobileAds.initialize(app) {}
        canRequestAds = true
        loadAppOpen()
        loadRewarded()
    }

    /** Tải quảng cáo có thưởng (mọi gói đều xem được, trừ gói năm vì gói năm không dùng kim cương). */
    fun loadRewarded() {
        if (!canRequestAds || rewardedLoading || rewarded != null || plan() == Plan.YEARLY) return
        rewardedLoading = true
        RewardedAd.load(app, BuildConfig.ADMOB_REWARDED, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) { rewardedLoading = false; rewarded = ad; rewardedReady = true }
            override fun onAdFailedToLoad(e: LoadAdError) { rewardedLoading = false; rewarded = null; rewardedReady = false }
        })
    }

    /** Hiện quảng cáo có thưởng; [onReward] chạy khi người dùng xem đủ để nhận thưởng (do AdMob báo). */
    fun showRewarded(activity: Activity, onReward: () -> Unit) {
        val ad = rewarded ?: run { loadRewarded(); return }
        if (fullScreenShowing) return
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { fullScreenShowing = false; prefs.lastAdAt = System.currentTimeMillis(); loadRewarded() }
            override fun onAdFailedToShowFullScreenContent(e: AdError) { fullScreenShowing = false; loadRewarded() }
        }
        rewarded = null; rewardedReady = false
        fullScreenShowing = true; lastAppOpenAt = System.currentTimeMillis()   // không bật quảng cáo mở app ngay sau đó
        ad.show(activity) { _ -> onReward() }
    }

    private fun loadAppOpen() {
        if (plan().noBanner || appOpenLoading) return       // gói tháng/năm đều bỏ quảng cáo mở app
        appOpenLoading = true
        AppOpenAd.load(app, BuildConfig.ADMOB_APP_OPEN, AdRequest.Builder().build(), object : AppOpenAd.AppOpenAdLoadCallback() {
            override fun onAdLoaded(ad: AppOpenAd) {
                appOpenLoading = false
                appOpen = ad; appOpenLoadedAt = System.currentTimeMillis()
                // lần mở app đầu tiên: quảng cáo thường tải xong sau onStart -> hiện nếu vẫn đang trong lúc khởi động (<= 5 giây)
                val a = pendingActivity?.get(); pendingActivity = null
                if (a != null && !a.isFinishing && System.currentTimeMillis() - pendingSince <= 5_000L) showAppOpenIfReady(a)
            }
            override fun onAdFailedToLoad(e: LoadAdError) { appOpenLoading = false; appOpen = null; pendingActivity = null }
        })
    }

    /** Gọi khi app quay lại màn hình. Chỉ hiện nếu: chưa trả phí, quảng cáo còn mới (< 4 giờ), cách lần trước >= 3 phút. */
    fun showAppOpenIfReady(activity: Activity) {
        if (!canRequestAds || plan().noBanner || fullScreenShowing) return
        val ad = appOpen ?: run { loadAppOpen(); return }
        val now = System.currentTimeMillis()
        if (now - appOpenLoadedAt > 4 * 3_600_000L) { appOpen = null; loadAppOpen(); return }
        if (now - lastAppOpenAt < 3 * 60_000L) return
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { fullScreenShowing = false; appOpen = null; loadAppOpen() }
            override fun onAdFailedToShowFullScreenContent(e: AdError) { fullScreenShowing = false; appOpen = null; loadAppOpen() }
        }
        fullScreenShowing = true; lastAppOpenAt = now; prefs.lastAdAt = now
        ad.show(activity)
    }

    /** Quảng cáo đang chiếm toàn màn hình (để không bật thêm gì đè lên). */
    val isShowingFullScreen: Boolean get() = fullScreenShowing
}
