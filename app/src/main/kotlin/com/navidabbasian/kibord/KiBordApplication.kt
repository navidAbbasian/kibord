package com.navidabbasian.kibord

import android.app.Application
import android.os.StrictMode
import com.navidabbasian.kibord.core.crash.CrashReporter

/** نقطه‌ی شروع اپ: نصب نگهبان کرش برای گزارش‌گیری در اجرای بعدی */
class KiBordApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        if (BuildConfig.DEBUG) enableStrictMode()
    }

    /**
     * فقط در دیباگ: کار سنگین روی نخ اصلی و نشت منابع در لاگ‌کت دیده می‌شود
     * (بدون کرش‌دادن اپ) تا ANR و لگ‌ها زود پیدا شوند.
     */
    private fun enableStrictMode() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectLeakedSqlLiteObjects().penaltyLog().build(),
        )
    }
}
