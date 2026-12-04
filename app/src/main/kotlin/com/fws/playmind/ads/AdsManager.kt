package com.fws.playmind.ads

import android.app.Activity
import android.app.Application
import android.os.Handler
import android.os.Looper
import android.util.Log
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
import com.google.android.gms.ads.RequestConfiguration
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
 *
 * Độ tuổi ([AgeBand], từ Play Age Signals qua [AgeGate]): mặc định quảng cáo tối đa mức T (app khai báo 13+).
 * Dưới 18: mức PG và gắn cờ chưa đủ tuổi đồng ý. Dưới 13: mức G, gắn cờ trẻ em (AdMob chỉ phát quảng cáo
 * không cá nhân hóa, phù hợp gia đình).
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
    /** Lỗi tải quảng cáo có thưởng gần nhất (mã AdMob + thông báo), hiện trên thẻ để chẩn đoán; null khi tải được. */
    var lastLoadError by mutableStateOf<String?>(null); private set
    private val main = Handler(Looper.getMainLooper())
    private var appOpenFails = 0
    private var rewardedFails = 0

    /** Tải lỗi (mạng, không có quảng cáo phù hợp...): thử lại sau 30 s, 60 s, 120 s... tối đa 10 phút. */
    private fun retryDelay(fails: Int): Long = (30_000L shl (fails - 1).coerceIn(0, 5)).coerceAtMost(600_000L)

    private fun loadFailed(kind: String, e: LoadAdError) {
        Log.w(TAG, "tải quảng cáo $kind lỗi: code=${e.code} domain=${e.domain} msg=${e.message}")
    }

    /** Banner chỉ hiện khi đã được phép yêu cầu quảng cáo VÀ gói hiện tại không bỏ banner. */
    fun bannerAllowed(): Boolean = canRequestAds && !plan().noBanner

    /**
     * Màn chờ lúc mở app từ đầu: đợi quảng cáo mở app (tối đa [SPLASH_MS]) rồi mới vào trang chủ.
     * Không có màn này, quảng cáo thường tải xong sau khi trang chủ đã hiện và bị bỏ qua (hoặc bật đè lên lúc
     * người dùng đang thao tác, điều AdMob khuyên tránh). Tắt khi: quảng cáo đã hiện, tải lỗi, hoặc hết giờ.
     */
    var splashWaiting by mutableStateOf(false); private set
    private var coldStartHandled = false

    private fun endSplash() { splashWaiting = false; pendingActivity = null }

    /** Bắt đầu tải sớm ngay khi tiến trình khởi động (Application.onCreate) nếu lần trước đã được phép yêu cầu quảng cáo. */
    fun preload() {
        if (UserMessagingPlatform.getConsentInformation(app).canRequestAds()) start()
    }

    /** [coldStart]: activity tạo mới lần đầu (savedInstanceState == null), không phải xoay màn hình / tạo lại. */
    fun gatherConsent(activity: Activity, coldStart: Boolean) {
        if (coldStart && !coldStartHandled) {
            coldStartHandled = true
            if (!plan().noBanner) {
                pendingActivity = java.lang.ref.WeakReference(activity); pendingSince = System.currentTimeMillis()
                splashWaiting = true
                main.postDelayed({ endSplash() }, SPLASH_MS)
            }
        }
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

    /** Cấu hình AdMob theo nhóm tuổi; áp cho mọi lần yêu cầu quảng cáo sau đó (kể cả banner). */
    private fun applyAgeConfig(band: AgeBand) {
        val b = RequestConfiguration.Builder().setMaxAdContentRating(
            when (band) {
                AgeBand.CHILD -> RequestConfiguration.MAX_AD_CONTENT_RATING_G
                AgeBand.TEEN -> RequestConfiguration.MAX_AD_CONTENT_RATING_PG
                else -> RequestConfiguration.MAX_AD_CONTENT_RATING_T
            },
        )
        if (band == AgeBand.CHILD) b.setTagForChildDirectedTreatment(RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE)
        if (band == AgeBand.CHILD || band == AgeBand.TEEN) b.setTagForUnderAgeOfConsent(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE)
        MobileAds.setRequestConfiguration(b.build())
    }

    /** [AgeGate] báo nhóm tuổi mới: đổi cấu hình, bỏ quảng cáo đã tải theo cấu hình cũ rồi tải lại. */
    fun onAgeBand(band: AgeBand) {
        applyAgeConfig(band)
        if (!started) return
        appOpen = null; rewarded = null; rewardedReady = false
        loadAppOpen(); loadRewarded()
    }

    private fun start() {
        if (started) return
        started = true
        applyAgeConfig(prefs.ageBand)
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
            override fun onAdLoaded(ad: RewardedAd) { rewardedLoading = false; rewarded = ad; rewardedReady = true; rewardedFails = 0; lastLoadError = null }
            override fun onAdFailedToLoad(e: LoadAdError) {
                rewardedLoading = false; rewarded = null; rewardedReady = false
                lastLoadError = "${e.code} ${e.message}"; loadFailed("rewarded", e); rewardedFails++
                main.postDelayed({ loadRewarded() }, retryDelay(rewardedFails))
            }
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
        if (!canRequestAds || plan().noBanner || appOpenLoading || appOpen != null) return       // gói tháng/năm đều bỏ quảng cáo mở app
        appOpenLoading = true
        AppOpenAd.load(app, BuildConfig.ADMOB_APP_OPEN, AdRequest.Builder().build(), object : AppOpenAd.AppOpenAdLoadCallback() {
            override fun onAdLoaded(ad: AppOpenAd) {
                appOpenLoading = false; appOpenFails = 0
                appOpen = ad; appOpenLoadedAt = System.currentTimeMillis()
                // mở app từ đầu: quảng cáo thường tải xong sau onStart -> hiện ngay nếu màn chờ vẫn đang đợi
                val a = pendingActivity?.get()
                if (a != null && splashWaiting && !a.isFinishing && foreground && System.currentTimeMillis() - pendingSince <= SPLASH_MS) showAppOpenIfReady(a)
                endSplash()
            }
            override fun onAdFailedToLoad(e: LoadAdError) {
                appOpenLoading = false; appOpen = null; endSplash()
                loadFailed("app-open", e); appOpenFails++
                main.postDelayed({ loadAppOpen() }, retryDelay(appOpenFails))
            }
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
        endSplash()   // quảng cáo đã phủ màn hình; đóng quảng cáo là vào thẳng trang chủ
    }

    /** App đang ở trước mặt người dùng (MainActivity onStart/onStop). */
    var foreground = false

    /** Quảng cáo đang chiếm toàn màn hình (để không bật thêm gì đè lên). */
    val isShowingFullScreen: Boolean get() = fullScreenShowing

    private companion object { const val TAG = "PlayMindAds"; const val SPLASH_MS = 7_000L }
}
