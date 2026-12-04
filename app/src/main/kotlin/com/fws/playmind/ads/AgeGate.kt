package com.fws.playmind.ads

import android.app.Activity
import android.app.Application
import android.util.Log
import com.fws.playmind.data.Prefs
import com.google.android.play.agesignals.AgeSignalsAccessRequest
import com.google.android.play.agesignals.AgeSignalsManager
import com.google.android.play.agesignals.AgeSignalsManagerFactory
import com.google.android.play.agesignals.AgeSignalsRequest
import com.google.android.play.agesignals.AgeSignalsResult
import com.google.android.play.agesignals.ApplicableAgeFeaturesRequest
import com.google.android.play.agesignals.model.AgeSignalsStatus
import com.google.android.play.agesignals.model.ApplicableAgeFeature

/** Nhóm tuổi người dùng. UNKNOWN: Play không trả tín hiệu (vùng không áp dụng luật, máy không có Play, lỗi mạng...). */
enum class AgeBand { UNKNOWN, CHILD, TEEN, ADULT }

/**
 * Play Age Signals API (luật độ tuổi trên cửa hàng ứng dụng: California AB 1043, Texas, Alabama, Brazil ECA Digital...).
 * Mỗi lần mở app hỏi Google Play khoảng tuổi người dùng và báo nhóm tuổi cho [AdsManager] để chỉnh quảng cáo.
 * Không có tín hiệu thì giữ nhóm đã biết lần trước (hoặc UNKNOWN), app chạy như bình thường.
 * Chỉ ở nơi Play báo bắt buộc chia sẻ độ tuổi (MANDATORY_SHARING) mà chưa có tín hiệu, app mới mở lời nhắc
 * chia sẻ độ tuổi của Play (tối đa một lần mỗi phiên). App không tự hỏi hay lưu ngày sinh.
 */
class AgeGate(private val app: Application, private val prefs: Prefs, private val onBand: (AgeBand) -> Unit) {
    private val manager: AgeSignalsManager? by lazy { runCatching { AgeSignalsManagerFactory.create(app) }.getOrNull() }
    private var checking = false
    private var askedThisSession = false

    val band: AgeBand get() = prefs.ageBand

    fun check(activity: Activity?) {
        val m = manager ?: return
        if (checking) return
        checking = true
        runCatching {
            m.checkAgeSignals(AgeSignalsRequest.builder().build())
                .addOnSuccessListener { r ->
                    checking = false
                    val b = bandOf(r)
                    if (b != AgeBand.UNKNOWN) set(b) else if (activity != null) askIfMandatory(m, activity)
                }
                .addOnFailureListener { e ->
                    checking = false
                    Log.i(TAG, "không có tín hiệu độ tuổi: ${e.message}")
                    if (activity != null) askIfMandatory(m, activity)
                }
        }.onFailure { checking = false }
    }

    private fun askIfMandatory(m: AgeSignalsManager, activity: Activity) {
        if (askedThisSession || activity.isFinishing) return
        askedThisSession = true
        runCatching {
            m.getApplicableAgeFeatures(ApplicableAgeFeaturesRequest.builder().build())
                .addOnSuccessListener { f ->
                    if (ApplicableAgeFeature.MANDATORY_SHARING !in f.features() || activity.isFinishing) return@addOnSuccessListener
                    m.requestAgeSignalsAccess(AgeSignalsAccessRequest.builder().setActivity(activity).build())
                        .addOnSuccessListener { a -> if (a.ageSignalsStatus() == AgeSignalsStatus.SHARED) check(null) }
                        .addOnFailureListener { e -> Log.i(TAG, "lời nhắc chia sẻ độ tuổi lỗi: ${e.message}") }
                }
                .addOnFailureListener { e -> Log.i(TAG, "không đọc được tính năng độ tuổi: ${e.message}") }
        }
    }

    private fun set(b: AgeBand) {
        if (b == prefs.ageBand) return
        prefs.ageBand = b
        onBand(b)
    }

    companion object {
        private const val TAG = "PlayMindAge"

        /** Theo cận dưới của khoảng tuổi (thận trọng): chưa rõ cận dưới mà có cận trên thì coi như trẻ em. */
        fun bandOf(lower: Int?, upper: Int?): AgeBand {
            if (lower == null && upper == null) return AgeBand.UNKNOWN
            val lo = lower ?: 0
            return when {
                lo < 13 -> AgeBand.CHILD
                lo < 18 -> AgeBand.TEEN
                else -> AgeBand.ADULT
            }
        }

        private fun bandOf(r: AgeSignalsResult): AgeBand = bandOf(r.ageLower(), r.ageUpper())
    }
}
