package com.fws.playmind.ads

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * "Đánh giá ứng dụng" trong menu trang chủ.
 * Lần đầu: hộp đánh giá mặc định của Google Play ngay trong app (Play In-App Review: chọn sao, viết nhận xét, không rời app).
 * Google giới hạn số lần hiện hộp này và không báo lại là có hiện hay không, nên từ lần bấm sau (hoặc khi Play không mở được hộp)
 * thì mở thẳng trang app trên Google Play để người dùng đánh giá / sửa đánh giá.
 */
object AppReview {
    private const val PREFS = "app_review"
    private const val ASKED = "in_app_asked"

    fun open(ctx: Context) {
        val activity = ctx.findActivity() ?: return openStore(ctx)
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(ASKED, false)) return openStore(activity)
        val mgr = ReviewManagerFactory.create(activity)
        mgr.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful && !activity.isFinishing) {
                prefs.edit().putBoolean(ASKED, true).apply()
                mgr.launchReviewFlow(activity, task.result)
            } else openStore(activity)
        }
    }

    /** Trang app trên Google Play (ứng dụng Play; không có thì mở trình duyệt). */
    fun openStore(ctx: Context) {
        val id = ctx.packageName.removeSuffix(".debug")
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id")).setPackage("com.android.vending")
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id"))
        for (i in listOf(market, web)) {
            if (ctx !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { ctx.startActivity(i); return } catch (e: ActivityNotFoundException) { }
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
